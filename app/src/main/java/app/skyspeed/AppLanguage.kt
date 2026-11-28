package app.skyspeed

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

internal enum class AppLanguage(val tag: String, val shortName: String, val displayName: String) {
    ENGLISH("en-US", "EN", "English"),
    SPANISH("es-AR", "ES", "Español"),
    PORTUGUESE("pt-BR", "PT", "Português");

    val locale: Locale = Locale.forLanguageTag(tag)

    fun resources(context: Context, configuration: Configuration = context.resources.configuration): Resources {
        val localized = Configuration(configuration)
        localized.setLocale(locale)
        return context.createConfigurationContext(localized).resources
    }

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: ENGLISH
    }
}
