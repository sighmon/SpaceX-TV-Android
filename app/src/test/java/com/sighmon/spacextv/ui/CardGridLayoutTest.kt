package com.sighmon.spacextv.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardGridLayoutTest {
    @Test fun phoneLaunchUsesTwoMatchingCardColumns() {
        for (width in listOf(332, 360, 390, 412)) {
            val content = width.dp - 32.dp
            val layout = CardGridLayout(content, 1f)
            assertFalse(layout.stackLaunch)
            assertEquals(content, layout.cardWidth * 2 + layout.spacing)
        }
    }

    @Test fun narrowPhonesAndLargeTextKeepLaunchDetailsAboveTimer() {
        assertTrue(CardGridLayout(288.dp, 1f).stackLaunch)
        assertTrue(CardGridLayout(328.dp, 1.2f).stackLaunch)
        assertTrue(CardGridLayout(380.dp, 1.5f).stackLaunch)
    }
}
