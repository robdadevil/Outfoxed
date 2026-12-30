package com.example

import com.example.game.ui.screens.loadingStepIndexForProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class SplashLoadingProgressTest {

    @Test
    fun loadingStepIndexAdvancesMonotonicallyAcrossProgressRange() {
        assertEquals(0, loadingStepIndexForProgress(0.0f))
        assertEquals(0, loadingStepIndexForProgress(0.14f))
        assertEquals(1, loadingStepIndexForProgress(0.25f))
        assertEquals(2, loadingStepIndexForProgress(0.45f))
        assertEquals(3, loadingStepIndexForProgress(0.70f))
        assertEquals(4, loadingStepIndexForProgress(0.90f))
        assertEquals(4, loadingStepIndexForProgress(0.98f))
        assertEquals(5, loadingStepIndexForProgress(1.0f))
    }

    @Test
    fun loadingStepIndexClampsExtremesSafely() {
        assertEquals(0, loadingStepIndexForProgress(-0.2f))
        assertEquals(5, loadingStepIndexForProgress(1.5f))
    }
}
