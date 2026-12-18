package com.sameerasw.essentials.island.remote

import com.google.gson.Gson
import com.sameerasw.island.sdk.BriefCardPayload
import com.sameerasw.island.sdk.DecodedPayload
import com.sameerasw.island.sdk.IslandAction
import com.sameerasw.island.sdk.IslandActionType
import com.sameerasw.island.sdk.IslandCardShape
import com.sameerasw.island.sdk.IslandCellPayload
import com.sameerasw.island.sdk.IslandInteractionsPayload
import com.sameerasw.island.sdk.IslandItemPayload
import com.sameerasw.island.sdk.IslandPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefCardCompatibilityTest {
    @Test
    fun legacyCardPayloadKeepsWideTemplateDefaults() {
        val payload = Gson().fromJson(
            """{"schema":1,"items":[],"briefCards":[{"key":"legacy","title":"Legacy card"}]}""",
            IslandPayload::class.java,
        )
        val card = PayloadValidator.sanitize(DecodedPayload(payload, emptyMap())).payload.briefCards.single()
        assertEquals(IslandCardShape.WIDE, card.shape)
        assertFalse(card.drawsContent)
        assertNull(card.onTap)
    }

    @Test
    fun newBriefCardAndForkItemActionsSurviveTheSamePayload() {
        val timeout = IslandAction(IslandActionType.COLLAPSE)
        val dismiss = IslandAction(IslandActionType.OPEN_APP)
        val tap = IslandAction(IslandActionType.CALLBACK, "card-tap")
        val item = IslandItemPayload(
            key = "tasker",
            compact = listOf(IslandCellPayload(key = "text", text = "Test")),
            expandedTimeoutMs = 5_000L,
            onExpandedTimeout = timeout,
            interactions = IslandInteractionsPayload(onDismiss = dismiss),
        )
        val square = BriefCardPayload(
            key = "square",
            title = "Remote card",
            shape = IslandCardShape.SQUARE,
            drawsContent = true,
            onTap = tap,
        )
        val unknownShape = BriefCardPayload(key = "unknown", shape = "unknown")
        val original = IslandPayload(items = listOf(item), briefCards = listOf(square, unknownShape))
        val decoded = Gson().fromJson(Gson().toJson(original), IslandPayload::class.java)
        val clean = PayloadValidator.sanitize(DecodedPayload(decoded, emptyMap())).payload

        assertEquals(5_000L, clean.items.single().expandedTimeoutMs)
        assertEquals(timeout, clean.items.single().onExpandedTimeout)
        assertEquals(dismiss, clean.items.single().interactions.onDismiss)
        assertEquals(IslandCardShape.SQUARE, clean.briefCards.first().shape)
        assertTrue(clean.briefCards.first().drawsContent)
        assertEquals(tap, clean.briefCards.first().onTap)
        assertEquals(IslandCardShape.WIDE, clean.briefCards.last().shape)
    }
}
