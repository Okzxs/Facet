package com.facet.music.core.ui.theme

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThemeProfileStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext

    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun load(theme: ThemeFamily): ThemeProfile? =
        prefs.getString(KEY_PREFIX + theme.key, null)?.let(ThemeProfile::parse)

    fun save(theme: ThemeFamily, profile: ThemeProfile) {
        prefs.edit()
            .putString(KEY_PREFIX + theme.key, profile.toJson())
            .apply()
    }

    fun clear(theme: ThemeFamily) {
        prefs.edit().remove(KEY_PREFIX + theme.key).apply()
    }

    private companion object {
        const val PREFS_NAME = "facet_theme_profiles"
        const val KEY_PREFIX = "theme_v2:"
    }
}
