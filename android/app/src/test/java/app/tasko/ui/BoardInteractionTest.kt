package app.tasko.ui

import androidx.compose.ui.graphics.Color
import app.tasko.data.Project
import org.junit.Assert.*
import org.junit.Test

class BoardInteractionTest {
    @Test fun rootTabsDelegateToAndroid() {
        assertEquals(BoardBack.SYSTEM, boardBack(false, false, false))
        assertEquals(BoardBack.PROJECT, boardBack(true, false, false))
        assertEquals(BoardBack.ARCHIVED, boardBack(false, false, true))
        assertEquals(BoardBack.COMPLETED, boardBack(false, true, false))
    }

    @Test fun asymmetricEdgesAndButtonNavigation() {
        assertTrue(systemEdge(12f, 400, 16, 24))
        assertTrue(systemEdge(377f, 400, 16, 24))
        assertFalse(systemEdge(30f, 400, 16, 24))
        assertFalse(systemEdge(0f, 400, 0, 0))
    }

    @Test fun daySwipeHasDirectionAndSlop() {
        assertEquals(1, dayStep(-80f, 0f, 56f, 8f))
        assertEquals(-1, dayStep(20f, 1200f, 56f, 8f))
        assertEquals(0, dayStep(4f, 1500f, 56f, 8f))
        assertEquals(0, dayStep(20f, -1200f, 56f, 8f))
    }

    @Test fun smallProjectSymbolsStayVisible() {
        val orange = Color(0xFFBA542B)
        assertEquals(orange, projectInk(orange, Color.White))
        for (surface in listOf(Color.White, Color(0xFF1A1C21), Color(0xFFE9EAEC))) {
            for (fill in listOf(Color.White, Color.Black, Color.Yellow, Color.Blue, orange, surface)) {
                assertFalse(needsOutline(projectInk(fill, surface), surface, 4.5f))
            }
        }
    }

    @Test fun readableProjectColours() {
        val p = Project("p", "Studio", color = "#FFAE13")
        assertEquals(Color(0xFFFFAE13), p.controlColor(Color.Blue))
        assertEquals(Color.Blue, p.copy(color = "invalid").controlColor(Color.Blue))
        assertEquals(Color.Blue, null.controlColor(Color.Blue))
        assertEquals(Color.Black, contrastInk(Color.Yellow))
        assertEquals(Color.White, contrastInk(Color.Blue))
        assertTrue(needsOutline(Color.White, Color.White))
        assertTrue(needsOutline(Color.Black, Color.DarkGray))
        assertFalse(needsOutline(Color.White, Color.Black))
    }
}
