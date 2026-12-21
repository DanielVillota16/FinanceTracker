package doug.financetracker.ui.screens.addtransaction

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import doug.financetracker.R
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

private enum class Stage { IDLE, STARTING, SPEAK, FINISHING, PERMISSION, UNAVAILABLE, FAILED, LANGUAGE }

/** One recognizer per attempt. Audio stays with Android's recognizer; never write it to disk. */
private class Dictation(private val context: Context, val accept: (String) -> Unit) {
    val local = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    val system = SpeechRecognizer.isRecognitionAvailable(context)
    var stage by mutableStateOf(Stage.IDLE)
    var partial by mutableStateOf("")
    var level by mutableFloatStateOf(0f)
    var attempt by mutableIntStateOf(0)
    private var engine: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    val active get() = stage == Stage.STARTING || stage == Stage.SPEAK || stage == Stage.FINISHING

    fun close(next: Stage = Stage.IDLE) {
        handler.removeCallbacksAndMessages(null)
        val previous = engine
        engine = null
        stage = next
        level = 0f
        previous?.destroy()
    }

    fun finish() {
        if (stage != Stage.SPEAK) return
        stage = Stage.FINISHING
        engine?.stopListening()
    }

    fun start(useSystem: Boolean) {
        if (active) return
        partial = ""
        attempt++
        stage = Stage.STARTING
        try {
            val recognizer = when {
                useSystem && system -> SpeechRecognizer.createSpeechRecognizer(context)
                !useSystem && Build.VERSION.SDK_INT >= 31 && local ->
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else -> return close(Stage.UNAVAILABLE)
            }
            engine = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                private fun best(data: Bundle?) =
                    data?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }?.trim()?.take(500).orEmpty()

                override fun onReadyForSpeech(params: Bundle?) {
                    if (engine === recognizer) stage = Stage.SPEAK
                }
                override fun onBeginningOfSpeech() {
                    if (engine === recognizer) stage = Stage.SPEAK
                }
                override fun onRmsChanged(rmsdB: Float) {
                    if (engine === recognizer) level = ((rmsdB + 2) / 12).coerceIn(0f, 1f)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    if (engine === recognizer) best(partialResults).takeIf { it.isNotEmpty() }?.let { partial = it }
                }
                override fun onEndOfSpeech() {
                    if (engine === recognizer) stage = Stage.FINISHING
                }
                override fun onResults(results: Bundle?) {
                    if (engine !== recognizer) return
                    val text = best(results)
                    if (text.isEmpty()) return close(Stage.FAILED)
                    close()
                    accept(text)
                }
                override fun onError(error: Int) {
                    if (engine !== recognizer) return
                    close(when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> Stage.PERMISSION
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> Stage.LANGUAGE
                        else -> Stage.FAILED
                    })
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !useSystem)
            }
            if (!useSystem && Build.VERSION.SDK_INT >= 33) {
                startWithInstalledSpanish(recognizer, request)
            } else recognizer.startListening(request)
        } catch (_: SecurityException) {
            close(Stage.PERMISSION)
        } catch (_: RuntimeException) {
            close(Stage.UNAVAILABLE)
        }
    }

    // Some phones have an offline Spanish model for another region only.
    // A missing or slow support query must not block the Colombian default.
    @androidx.annotation.RequiresApi(33)
    private fun startWithInstalledSpanish(recognizer: SpeechRecognizer, request: Intent) {
        var started = false
        fun listen(languages: List<String> = emptyList()) {
            if (engine !== recognizer || started) return
            started = true
            handler.removeCallbacksAndMessages(null)
            val spanish = languages.map { it.replace('_', '-') }
                .filter { it.substringBefore('-').equals("es", ignoreCase = true) }
            val preferred = spanish.firstOrNull { it.equals("es-CO", ignoreCase = true) }
                ?: spanish.firstOrNull() ?: "es-CO"
            try {
                recognizer.startListening(request.putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferred))
            } catch (_: RuntimeException) {
                close(Stage.UNAVAILABLE)
            }
        }
        handler.postDelayed({ listen() }, 700L)
        recognizer.checkRecognitionSupport(request, context.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) = listen(support.installedOnDeviceLanguages)
            override fun onError(error: Int) = listen()
        })
    }
}

@Composable
internal fun VoiceCapture(onResult: (String) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val result by rememberUpdatedState(onResult)
    val speech = remember { Dictation(context.applicationContext) { result(it) } }
    var requested by rememberSaveable { mutableStateOf(false) }
    var systemAttempt by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) speech.start(systemAttempt)
        else speech.close(Stage.PERMISSION)
    }
    fun begin(system: Boolean) {
        systemAttempt = system
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            speech.start(system)
        } else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    DisposableEffect(lifecycle, speech) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && speech.active) speech.close()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); speech.close() }
    }
    LaunchedEffect(Unit) {
        if (!requested) {
            requested = true
            if (speech.local) begin(false) else speech.close(Stage.UNAVAILABLE)
        }
    }
    LaunchedEffect(speech.attempt, speech.stage) {
        if (speech.active) {
            delay(if (speech.stage == Stage.SPEAK) 30_000L else 10_000L)
            if (speech.stage == Stage.SPEAK) speech.finish() else speech.close(Stage.FAILED)
        }
    }
    val status = when (speech.stage) {
        Stage.IDLE -> R.string.voice_title
        Stage.STARTING -> R.string.voice_start
        Stage.SPEAK -> R.string.voice_listen
        Stage.FINISHING -> R.string.voice_finish
        Stage.PERMISSION -> R.string.voice_permission
        Stage.UNAVAILABLE -> R.string.voice_unavailable
        Stage.LANGUAGE -> R.string.voice_language
        Stage.FAILED -> R.string.voice_failed
    }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        val mint = MaterialTheme.colorScheme.primary
        Icon(Icons.Default.Mic, null, Modifier.size(44.dp), tint = mint)
        Text(stringResource(status), style = MaterialTheme.typography.headlineSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (speech.active) {
            val level by animateFloatAsState(speech.level, tween(100), label = "Mic level")
            Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                repeat(31) { index ->
                    val x = (index + 0.5f) * size.width / 31
                    val envelope = 1f - abs(index - 15) / 16f
                    val h = 2.dp.toPx() + size.height * envelope * (0.1f + level * 0.35f) *
                        (0.45f + 0.55f * abs(sin(index * 2f)))
                    drawLine(mint, Offset(x, center.y - h), Offset(x, center.y + h), 4.dp.toPx(), StrokeCap.Round)
                }
            }
            Text(speech.partial.ifEmpty { stringResource(R.string.voice_example) },
                style = MaterialTheme.typography.titleMedium,
                color = if (speech.partial.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else mint)
            if (speech.stage == Stage.SPEAK) {
                Button(onClick = speech::finish) { Text(stringResource(R.string.voice_stop)) }
            }
        } else {
            if (speech.local) {
                Button(onClick = { begin(false) }) { Text(stringResource(R.string.voice_local)) }
            }
            if (speech.system) {
                Text(stringResource(R.string.voice_system_notice), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { begin(true) }) { Text(stringResource(R.string.voice_system)) }
            }
            OutlinedTextField(
                value = speech.partial,
                onValueChange = { speech.partial = it.take(500) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.voice_phrase)) },
                placeholder = { Text(stringResource(R.string.voice_example)) }
            )
            Button(onClick = { result(speech.partial.trim()) }, enabled = speech.partial.isNotBlank()) {
                Text(stringResource(R.string.voice_review))
            }
        }
        TextButton(onClick = { speech.close(); onCancel() }) { Text(stringResource(R.string.action_cancel)) }
    }
}
