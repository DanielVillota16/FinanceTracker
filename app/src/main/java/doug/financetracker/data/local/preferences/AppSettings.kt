package doug.financetracker.data.local.preferences

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

private val Context.appSettingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_settings"
)

/**
 * In-app language choice (System default / English / Español), stored locally
 * and never synced. Applied through the framework per-app-locale API
 * ([LocaleManager], no backport needed at this minSdk).
 */
class AppSettings(
    private val store: DataStore<Preferences>
) {
    companion object {
        private val APP_LANGUAGE = stringPreferencesKey("app_language")

        fun create(context: Context): AppSettings =
            AppSettings(context.applicationContext.appSettingsStore)
    }

    enum class AppLanguage(val tag: String?) {
        SYSTEM(null),
        ENGLISH("en"),
        SPANISH("es");

        companion object {
            fun ofTag(tag: String?): AppLanguage =
                entries.firstOrNull { it.tag == tag } ?: SYSTEM
        }
    }

    fun observeLanguage(): Flow<AppLanguage> =
        store.data.map { AppLanguage.ofTag(it[APP_LANGUAGE]) }

    suspend fun setLanguage(language: AppLanguage) {
        store.edit {
            if (language.tag == null) it.remove(APP_LANGUAGE)
            else it[APP_LANGUAGE] = language.tag
        }
    }

    /**
     * Reads the stored choice synchronously for startup. Brief blocking read
     * with a timeout; falls back to system language on any failure.
     */
    fun storedLanguageBlocking(): AppLanguage = runBlocking {
        withTimeoutOrNull(1_000L) {
            AppLanguage.ofTag(store.data.first()[APP_LANGUAGE])
        } ?: AppLanguage.SYSTEM
    }
}

/** Applies the stored language to the process. Call in Application.onCreate. */
fun applyStoredAppLanguage(context: Context, settings: AppSettings) {
    applyAppLanguage(context, settings.storedLanguageBlocking())
}

fun applyAppLanguage(context: Context, language: AppSettings.AppLanguage) {
    val manager = context.getSystemService(LocaleManager::class.java) ?: return
    manager.applicationLocales = if (language.tag == null) {
        LocaleList()
    } else {
        LocaleList.forLanguageTags(language.tag)
    }
}
