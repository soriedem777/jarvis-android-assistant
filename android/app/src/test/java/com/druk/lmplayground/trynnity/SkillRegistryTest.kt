package com.druk.lmplayground.trynnity

import org.junit.Assert.*
import org.junit.Test

class SkillRegistryTest {
    @Test fun skillsRequireEnabledStateAndAllPermissions() {
        val registry = SkillRegistry(listOf(
            TrynnitySkill("calendar.read", "Agenda", "Consulta", setOf("READ_CALENDAR"), enabledByDefault = true),
            TrynnitySkill("notes", "Notas", "Organiza", enabledByDefault = true),
        ))
        assertEquals(listOf("notes"), registry.available(emptySet()).map { it.id })
        assertEquals(setOf("READ_CALENDAR"), registry.missingPermissions("calendar.read", emptySet()))
        assertEquals(listOf("calendar.read", "notes"), registry.available(setOf("READ_CALENDAR")).map { it.id })
    }

    @Test fun disabledSkillIsUnavailable() {
        val registry = SkillRegistry(listOf(TrynnitySkill("web.search", "Pesquisa", "Busca", enabledByDefault = true)))
        registry.setEnabled("web.search", false)
        assertTrue(registry.available(emptySet()).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateSkillIdsAreRejected() {
        SkillRegistry(listOf(
            TrynnitySkill("calendar.read", "Agenda", "A"),
            TrynnitySkill("calendar.read", "Agenda 2", "B"),
        ))
    }
}
