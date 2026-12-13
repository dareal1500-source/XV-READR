package com.example.xvcinematiq

import com.example.xvcinematiq.domain.*
import org.junit.Assert.*
import org.junit.Test

class SuitesTest {
    private fun input(
        w: VideoWorkflow = VideoWorkflow.SHORT_FORM, title: String = "Speed vs Bolt", hook: Boolean = true, cta: Boolean = true,
        product: Boolean = true, merch: Boolean = true, ai: Boolean = false, aiLabel: Boolean = false,
        others: Boolean = false, credit: Boolean = false, platforms: Set<Platform> = setOf(Platform.TIKTOK, Platform.YOUTUBE),
    ) = MonetizeInput(w, title, hook, cta, product, merch, ai, aiLabel, others, credit, platforms)

    @Test fun suiteHasAllRequestedWorkflows() {
        val labels = VideoWorkflow.values().map { it.label }
        listOf("Short Form", "Long Form", "Music Video", "Use This Sound", "Make a Series", "Make a Movie", "AI Edit & Post Pro")
            .forEach { assertTrue(it, it in labels) }
        VideoWorkflow.values().forEach { assertTrue(it.successGoal.isNotBlank()); assertTrue(it.steps.size >= 3) }
    }

    @Test fun movieNeedsPaidTier() {
        assertFalse(VideoWorkflow.MAKE_A_MOVIE.availableFor(LicenseTier.LITE_FREE))
        assertTrue(VideoWorkflow.MAKE_A_MOVIE.availableFor(LicenseTier.CREATOR_SUPREME_500))
        assertTrue(VideoWorkflow.SHORT_FORM.availableFor(LicenseTier.LITE_FREE))
    }

    @Test fun completePieceIsReadyWithHighScore() {
        val r = MonetizeMax.review(input())
        assertTrue(r.readyToDeploy)
        assertEquals(90, r.score)
        assertTrue(r.revenue.isNotEmpty() && r.partnerships.isNotEmpty())
        assertTrue(Horizon.values().all { h -> (r.revenue + r.partnerships).any { it.horizon == h } })
    }

    @Test fun missingCtaBlocksDeploy() {
        val r = MonetizeMax.review(input(cta = false))
        assertFalse(r.readyToDeploy)
        assertTrue(r.score <= 59)
    }

    @Test fun aiWithoutLabelBlocks() {
        assertFalse(MonetizeMax.review(input(ai = true, aiLabel = false)).readyToDeploy)
        assertTrue(MonetizeMax.review(input(ai = true, aiLabel = true)).readyToDeploy)
    }

    @Test fun othersFootageNeedsCredit() {
        assertFalse(MonetizeMax.review(input(others = true, credit = false)).readyToDeploy)
        assertTrue(MonetizeMax.review(input(others = true, credit = true)).readyToDeploy)
    }

    @Test fun blankTitleAndNoPlatformsBlock() {
        val r = MonetizeMax.review(input(title = " ", platforms = emptySet()))
        assertEquals(2, r.blockers.size)
    }

    @Test fun dropshipAcademyIsHonest() {
        assertTrue(DropshipAcademy.SCRIPT.contains("nothing is guaranteed"))
        assertEquals(6, DropshipAcademy.LESSONS.size)
        assertEquals("7li2FesTkwg1glJviKzT", DropshipAcademy.INSTRUCTOR_VOICE_ID)
    }
}
