package ru.troika.diary

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogicTest {
    @Test fun countsFives() {
        assertEquals(0, fivesNeeded(listOf(5, 5), 4.5))
        assertEquals(5, fivesNeeded(listOf(5, 4, 3, 4, 4), 4.5))
        assertEquals(1, fivesNeeded(emptyList(), 4.5))
    }

    @Test fun quarterUsesOwnThresholds() {
        assertEquals(5, quarterMark(4.6, 4.6f, 3.6f, 2.6f))
        assertEquals(4, quarterMark(4.55, 4.6f, 3.6f, 2.6f))
        assertEquals(2, quarterMark(2.0, 4.5f, 3.5f, 2.5f))
        assertEquals(0, fivesNeeded(listOf(5, 5, 5, 4, 4), 4.6f.toDouble()))
    }

    @Test fun comparesVersions() {
        assertTrue(isNewer("v1.0.1", "1.0.0"))
        assertTrue(isNewer("1.10.0", "1.9.9"))
        assertFalse(isNewer("1.0.0", "1.0.0"))
        assertFalse(isNewer("0.9.0", "1.0.0"))
    }

    @Test fun settingsSurviveExportAndImport() {
        val s = Settings(ui = Ui.MD3, radius = 8f, need5 = 4.6f, glass = false, hidden = setOf(Block.TODAY), blocks = Block.entries.reversed()).apply(Preset.CINEMA)
        assertEquals(s, Settings.fromJson(JSONObject(s.toJson().toString())))
    }

    @Test fun importIgnoresBrokenValues() {
        val s = Settings.fromJson(JSONObject().put("app", Settings.APP_ID).put("radius", 999).put("ui", "???").put("updateRepo", "../x?y"))
        assertEquals(40f, s.radius)
        assertEquals(Ui.NOTHING, s.ui)
        assertEquals(Settings().updateRepo, s.updateRepo)
    }

    @Test(expected = IllegalArgumentException::class) fun importRejectsForeignFile() {
        Settings.fromJson(JSONObject("{}"))
    }

    @Test fun sundayHasNoLessons() {
        assertTrue(DemoRepository.lessons(LocalDate.of(2026, 12, 27)).isEmpty())
    }
}
