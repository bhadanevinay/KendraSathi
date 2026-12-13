package `in`.kendrasathi.app.core.localization

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import java.util.Locale

fun localizedContext(base:Context):Context {
    val language=base.getSharedPreferences("locale",0).getString("language","mr")?:"mr"
    val configuration=Configuration(base.resources.configuration)
    configuration.setLocale(Locale.forLanguageTag(language))
    return base.createConfigurationContext(configuration)
}
fun contextLanguage(context:Context):String {
    val configuration=context.resources.configuration
    return if(Build.VERSION.SDK_INT>=24)configuration.locales[0].language else @Suppress("DEPRECATION") configuration.locale.language
}
