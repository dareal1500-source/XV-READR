package com.example.xvcinematiq

import com.example.xvcinematiq.domain.*
import org.junit.Assert.*
import org.junit.Test

class WritersTest {
    private val draft = """
        INT. NORTHSIDE BARBERSHOP - NIGHT
        Rain on the window. Marcus sweeps hair off the floor.
        MARCUS: We open at six, rain or shine.
        (quietly)
        TEE: Then I'll be here at five.
        MUSIC: Playa
        CUT TO:
        EXT. BRICKTOWN STREET - DAY
        Tee walks fast, phone to his ear.
    """.trimIndent()

    @Test fun stagesInOrder() {
        assertEquals(listOf("Inspiration", "Story Writer", "Screenplay Builder", "Marketing, Collab & Promo", "Development & Distribution"),
            WriterStage.values().map { it.label })
    }

    @Test fun buildSplitsEveryElement() {
        val els = ScreenplayBuilder.build(draft)
        val types = els.map { it.type }
        assertEquals(2, types.count { it == ElementType.SCENE_HEADING })
        assertEquals(2, types.count { it == ElementType.CHARACTER })
        assertEquals(2, types.count { it == ElementType.DIALOGUE })
        assertEquals(1, types.count { it == ElementType.PARENTHETICAL })
        assertEquals(1, types.count { it == ElementType.MUSIC_CUE })
        assertEquals(1, types.count { it == ElementType.TRANSITION })
        assertEquals(2, types.count { it == ElementType.ACTION })
        assertEquals(els.map { it.id }.distinct().size, els.size)
        assertEquals(2, els.last().scene)
    }

    @Test fun breakdownCountsPartsAndLocations() {
        val b = ScreenplayBuilder.breakdown(ScreenplayBuilder.build(draft))
        assertEquals(2, b.scenes)
        assertEquals(listOf("NORTHSIDE BARBERSHOP", "BRICKTOWN STREET"), b.locations)
        assertEquals(mapOf("MARCUS" to 1, "TEE" to 1), b.speakingParts)
        assertEquals(listOf("Playa"), b.musicCues)
    }

    @Test fun editMoveDeleteKeepOthersIntact() {
        val els = ScreenplayBuilder.build(draft)
        val dlg = els.first { it.type == ElementType.DIALOGUE }
        val edited = ScreenplayBuilder.edit(els, dlg.id, "We open at seven.")
        assertEquals("We open at seven.", edited.first { it.id == dlg.id }.text)
        assertEquals(els.size, edited.size)
        val moved = ScreenplayBuilder.move(els, els[1].id, -1)
        assertEquals(els[1].id, moved[0].id)
        assertEquals(els, ScreenplayBuilder.move(els, els[0].id, -1))
        assertEquals(els.size - 1, ScreenplayBuilder.delete(els, dlg.id).size)
    }

    @Test fun fountainHasHeadingsAndDialogue() {
        val f = ScreenplayBuilder.toFountain("Rain or Shine", ScreenplayBuilder.build(draft))
        assertTrue(f.startsWith("Title: Rain or Shine"))
        assertTrue(f.contains("INT. NORTHSIDE BARBERSHOP - NIGHT"))
        assertTrue(f.contains("MARCUS\nWe open at six, rain or shine."))
        assertTrue(f.contains("[[MUSIC: Playa]]"))
    }

    @Test fun characterDevelopmentPercent() {
        assertEquals(0, StoryCharacter("Tee").developmentPercent)
        assertEquals(50, StoryCharacter("Tee", role = "lead", want = "own a shop", need = "trust").developmentPercent)
        assertEquals(100, StoryCharacter("Tee", "a", "b", "c", "d", "e", "f").developmentPercent)
    }

    @Test fun marketingKitUsesStory() {
        val p = WritersProject(title = "Rain or Shine", inspiration = "A barber fights to keep his shop open. The block has his back.",
            characters = listOf(StoryCharacter("Marcus")), elements = ScreenplayBuilder.build(draft), genre = "drama")
        val k = WritersMarketing.kit(p)
        assertEquals("Marcus. A barber fights to keep his shop open.", k.tagline)
        assertTrue(k.announcementPost.startsWith("Rain or Shine:"))
        assertTrue(k.collabTargets.any { it.contains("drama") })
        assertTrue(k.collabTargets.any { it.contains("music cue") })
        assertEquals(5, k.promoSchedule.size)
    }

    @Test fun saveAndLoadRoundTrip() {
        val p = WritersProject("T", "I", draft, listOf(StoryCharacter("Marcus", role = "lead")), ScreenplayBuilder.build(draft), "drama")
        assertEquals(p, WritersStore.fromJson(WritersStore.toJson(p)))
        assertEquals(WritersProject(), WritersStore.fromJson(""))
    }

    @Test fun automationPayloadListsOnlyAutomatableSteps() {
        val json = org.json.JSONObject(WritersDistribution.automationPayload(WritersProject(title = "T", elements = ScreenplayBuilder.build(draft))))
        assertEquals("writers_suite_release", json.getString("kind"))
        assertEquals(WritersDistribution.PIPELINE.count { it.automatable }, json.getJSONArray("steps").length())
    }
}
