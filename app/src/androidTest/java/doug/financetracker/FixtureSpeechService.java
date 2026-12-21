package doug.financetracker;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Collections;

/** Only in the test APK. Drives the real Android speech callbacks without recording audio. */
public class FixtureSpeechService extends RecognitionService {
    protected String partial() { return "Gasté quince mil"; }
    protected String transcript() { return "Gasté quince mil en un Uber en efectivo"; }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private static Bundle text(String value) {
        Bundle result = new Bundle();
        result.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,
            new ArrayList<>(Collections.singletonList(value)));
        return result;
    }

    @Override protected void onStartListening(Intent intent, Callback callback) {
        try {
            if (!"es-CO".equals(intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))) {
                callback.error(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED);
                return;
            }
            callback.readyForSpeech(new Bundle());
            callback.beginningOfSpeech();
            callback.rmsChanged(8f);
            callback.partialResults(text(partial()));
            handler.postDelayed(() -> onStopListening(callback), 1500);
        } catch (RemoteException ignored) { }
    }

    @Override protected void onStopListening(Callback callback) {
        handler.removeCallbacksAndMessages(null);
        try {
            callback.endOfSpeech();
            callback.results(text(transcript()));
        } catch (RemoteException ignored) { }
    }

    @Override protected void onCancel(Callback callback) {
        handler.removeCallbacksAndMessages(null);
    }
}
