package by.azarkevich.minibustaxi.chertyazh

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Обёртка над Firebase Analytics.
 *
 * Firebase подключается, только если в сборке есть google-services.json
 * (его кладёт Firebase Console). Без файла [init] оставляет аналитику
 * выключенной, и все вызовы молча ничего не делают — приложение и тесты
 * работают и без Firebase.
 *
 * На устройствах без Google Play services события тоже просто не уходят:
 * Firebase инициализируется, но отправлять данные ему нечем.
 */
object Analytics {

    private const val TAG = "Analytics"
    private const val MAX_VALUE_LENGTH = 100

    private var firebase: FirebaseAnalytics? = null

    /** Вызывается один раз из [ChertyazhApp.onCreate]. */
    fun init(context: Context) {
        firebase = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) null
            else FirebaseAnalytics.getInstance(context)
        }.onFailure {
            Log.w(TAG, "Firebase недоступен, аналитика выключена", it)
        }.getOrNull()
    }

    /** Просмотр экрана: home, stop, settings, about. */
    fun screen(name: String) {
        val params = Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, name)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, "Compose")
        }
        log(FirebaseAnalytics.Event.SCREEN_VIEW, params)
    }

    fun event(name: String, vararg params: Pair<String, Any>) {
        val bundle = Bundle()
        for ((key, value) in params) {
            when (value) {
                is String -> bundle.putString(key, value.take(MAX_VALUE_LENGTH))
                is Int -> bundle.putInt(key, value)
                is Long -> bundle.putLong(key, value)
                is Boolean -> bundle.putBoolean(key, value)
                else -> bundle.putString(key, value.toString().take(MAX_VALUE_LENGTH))
            }
        }
        log(name, bundle)
    }

    private fun log(name: String, params: Bundle) {
        val analytics = firebase ?: return
        runCatching { analytics.logEvent(name, params) }
    }
}
