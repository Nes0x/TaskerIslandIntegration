package pl.nes0x.taskerislandintegration.app

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.activity.ComponentActivity
import pl.nes0x.taskerislandintegration.design.LanguageUtils

/** Framework app locales on 13+, private activity override on Android 11 and 12. */
abstract class LocalizedActivity : ComponentActivity() {
    private var applied: String? = null

    private fun savedTag(context: Context): String? =
        context.getSharedPreferences("appearance", MODE_PRIVATE).getString("locale", null)

    override fun attachBaseContext(newBase: Context) {
        applied = if (Build.VERSION.SDK_INT < 33) savedTag(newBase) else null
        val tag = applied
        super.attachBaseContext(if (tag == null) newBase else newBase.createConfigurationContext(
            Configuration(newBase.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) },
        ))
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT < 33 && savedTag(this) != applied) recreate()
    }

    internal fun setLanguage(tag: String) {
        val supported = LanguageUtils.resolveSupportedLanguageTag(tag)
        if (Build.VERSION.SDK_INT >= 33) {
            getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(supported)
        } else if (applied != supported) {
            getSharedPreferences("appearance", MODE_PRIVATE).edit().putString("locale", supported).apply()
            recreate()
        }
    }
}
