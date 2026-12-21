package com.sameerasw.essentials.island

import androidx.compose.ui.unit.IntSize
import com.sameerasw.essentials.island.ui.islandCollapsedSurfaceSize
import com.sameerasw.essentials.island.ui.islandExpandedContentGrowGate
import com.sameerasw.essentials.island.ui.islandExpandedContentCollapseAlpha
import com.sameerasw.essentials.island.ui.islandSurfaceGrowth
import org.junit.Assert.assertEquals
import org.junit.Test

class IslandSurfaceMotionTest {
    @Test fun collapseScrubsTheMeasuredSurfaceToItsActualCompactSize() {
        val expanded = IntSize(280, 180)
        val compact = IntSize(72, 36)
        val minimum = IntSize(36, 36)

        assertEquals(expanded, islandCollapsedSurfaceSize(expanded, compact, 0f, minimum))
        assertEquals(IntSize(176, 108), islandCollapsedSurfaceSize(expanded, compact, 0.5f, minimum))
        assertEquals(compact, islandCollapsedSurfaceSize(expanded, compact, 1f, minimum))
        assertEquals(minimum, islandCollapsedSurfaceSize(expanded, IntSize.Zero, 1f, minimum))
    }

    @Test fun contentFollowsTheSlowerMeasuredAxisAndFadesBeforeCompactHandover() {
        val compact = IntSize(72, 36)
        val expanded = IntSize(280, 180)
        val live = IntSize(176, 72)
        val growing = islandSurfaceGrowth(compact, expanded, live)
        assertEquals(0.25f, growing, 0.0001f)
        assertEquals(0f, islandExpandedContentGrowGate(growing), 0.0001f)
        assertEquals(1f, islandExpandedContentGrowGate(1f), 0.0001f)
        assertEquals(1f, islandExpandedContentCollapseAlpha(0f), 0.0001f)
        assertEquals(0f, islandExpandedContentCollapseAlpha(0.625f), 0.0001f)
    }
}
