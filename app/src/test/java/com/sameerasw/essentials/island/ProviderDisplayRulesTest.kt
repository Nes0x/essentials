package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.model.*
import org.junit.Assert.*
import org.junit.Test

class ProviderDisplayRulesTest {
    private val tasker = "pl.nes0x.taskerislandintergration"
    private val target = RuleTarget(ScreenMode.ALWAYS, PROVIDER_RULE_GROUP, tasker)
    private val item = ProviderRuleItem("Battery|Ł", setOf(ProviderSurface.PILL, ProviderSurface.EXPANDED))

    @Test fun exactIdIsScopedAndRanksAboveThePackageAndKindRules() {
        val general = DisplayRule(target, Presentation.HIDDEN)
        val pill = DisplayRule(target.copy(providerSurface = ProviderSurface.PILL), Presentation.COMPACT)
        val exact = DisplayRule(target.copy(providerItemId = item.id), Presentation.EXPANDED, name = "Bateria | Ładowanie")
        val rules = listOf(general, pill, exact)
        assertEquals(rules, DisplayRule.read(rules.joinToString("\n") { it.encode() }))
        val policy = IslandDisplayPolicy(rules)
        fun resolve(source: String, candidate: ProviderRuleItem, group: String = PROVIDER_RULE_GROUP) =
            policy.resolve(group, source, null, false, false, providerItem = candidate)
        assertEquals(Presentation.EXPANDED, resolve(tasker, item))
        assertEquals(Presentation.COMPACT, resolve(tasker, item.copy(id = item.id.lowercase())))
        assertEquals(Presentation.HIDDEN, resolve(tasker, item.copy(id = "other", surfaces = setOf(ProviderSurface.LINE))))
        assertEquals(Presentation.NORMAL, resolve("other.app", item))
        assertEquals(Presentation.NORMAL, resolve(tasker, item, NOTIFICATION_RULE_GROUP))
    }

    @Test fun rejectsMalformedTargetsRatherThanMatchingEveryItem() {
        val exact = DisplayRule(target.copy(providerItemId = item.id), Presentation.HIDDEN).encode()
        assertTrue(DisplayRule.read(exact.replace(tasker, "")).isEmpty())
        assertTrue(DisplayRule.read(exact.replace(tasker, "other.app,$tasker")).isEmpty())
        assertTrue(DisplayRule.read(exact.replace(PROVIDER_RULE_GROUP, NOTIFICATION_RULE_GROUP)).isEmpty())
        assertTrue(DisplayRule.read(exact + "|KIND:UNKNOWN").isEmpty())
        assertTrue(DisplayRule.read(exact + "|ID:_w").isEmpty())
        assertEquals("ALWAYS|notifications|||LINE", DisplayRule.read("ALWAYS|notifications|||LINE").single().encode())
    }

    @Test fun explicitlyTargetedArrivalsRespectSupportedSurfacesAndVisibility() {
        val general = DisplayRule(target, Presentation.EXPANDED)
        val exact = general.copy(target = target.copy(providerItemId = item.id))
        val policy = IslandDisplayPolicy(listOf(general, exact))
        fun arrival(candidate: ProviderRuleItem, fullscreen: Boolean = false) =
            policy.providerArrival(tasker, null, false, fullscreen, IslandHiding(fullscreen = true), candidate)
        assertEquals(Presentation.EXPANDED, arrival(item))
        assertNull(arrival(item.copy(id = "other")))
        assertNull(arrival(item.copy(surfaces = setOf(ProviderSurface.PILL))))
        assertNull(arrival(item, fullscreen = true))
        assertTrue(newProviderItemKeys(null, setOf("a")).isEmpty())
        assertEquals(setOf("b"), newProviderItemKeys(setOf("a"), setOf("a", "b")))
        assertTrue(newProviderItemKeys(setOf("a"), setOf("a")).isEmpty())
    }

    @Test fun briefVisibilityDoesNotReuseGenericLegacyRulesOrAutoOpenPages() {
        val old = DisplayRule(target, Presentation.HIDDEN)
        val newer = old.copy(target = target.copy(providerSurface = ProviderSurface.BRIEF))
        val show = DisplayRule(target.copy(providerItemId = "weather"), Presentation.NORMAL)
        assertTrue(IslandDisplayPolicy(listOf(old)).showsProviderBriefCard(tasker, null, false, false, "weather"))
        val policy = IslandDisplayPolicy(listOf(old, newer, show))
        assertTrue(policy.showsProviderBriefCard(tasker, null, false, false, "weather"))
        assertFalse(policy.showsProviderBriefCard(tasker, null, false, false, "other"))
        assertTrue(policy.showsProviderBriefCard("other.app", null, false, false, "other"))
    }
}
