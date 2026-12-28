package com.purecompressor.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun resolveDefault_picksSupportedSystemLanguageAndFallsBackToEnglish() {
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.resolveDefault("ru"))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.resolveDefault("ru-RU"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveDefault("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveDefault("tl")) // Tagalog -> English
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveDefault("fr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveDefault("uk")) // pending stub -> English
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveDefault(null))
    }

    @Test
    fun fromSavedTagOrDefault_respectsExplicitUserChoice() {
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromSavedTagOrDefault("de", "ru"))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromSavedTagOrDefault("", "ru"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromSavedTagOrDefault(null, "tl"))
    }
}
