package com.unciv.ui.screens.mainmenuscreen

import com.badlogic.gdx.Gdx
import com.unciv.UncivGame
import com.unciv.models.metadata.GameSettings
import com.unciv.models.metadata.LocaleCode
import com.unciv.models.translations.TranslationFileReader
import com.unciv.models.translations.getPlaceholderText
import com.unciv.models.translations.tr
import com.unciv.testing.BaseTestRunner
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(BaseTestRunner::class)
class HomeMenuLocalizationTest {
    private val keys = listOf("Resume", "Start new game", "Quickstart", "Load game", "Endless survival",
        "Multiplayer", "Civilopedia", "Map editor", "Mods", "Options", "Turn [113]")

    @Test fun homeCopyCoversEverySupportedLanguage() {
        for (language in LocaleCode.getSupportedLanguages()) {
            val file = Gdx.files.internal("jsons/translations/$language.properties")
            val entries = TranslationFileReader.read(file)
            val byKey = entries.entries.associateBy { it.key.getPlaceholderText() }
            val counts = file.readString("UTF-8").lineSequence()
                .filter { !it.startsWith('#') && it.contains(" = ") }
                .map { it.substringBefore(" = ").getPlaceholderText() }.groupingBy { it }.eachCount()
            UncivGame.Current = UncivGame().apply { settings = GameSettings().apply { this.language = language } }
            UncivGame.Current.translations.createTranslations(language, entries, noDiacritics = true)
            for (key in keys) {
                val entry = byKey[key.getPlaceholderText()]
                assertNotNull("$language missing $key", entry)
                assertFalse("$language blank $key", entry!!.value.isBlank())
                assertEquals("$language duplicate $key", 1, counts[key.getPlaceholderText()])
                assertFalse("$language unresolved $key", key.tr(hideIcons = true).any { it in "[]{}" })
            }
            val turn = "Turn [113]".tr(hideIcons = true).filter { Character.isDigit(it) }
                .map { Character.digit(it, 10) }.joinToString("")
            assertEquals("$language lost autosave turn", "113", turn)
        }
    }
}
