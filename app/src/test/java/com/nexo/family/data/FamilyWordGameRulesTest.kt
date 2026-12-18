package com.nexo.family.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyWordGameRulesTest {
    @Test
    fun normalizesRussianWords() {
        assertEquals("КОШКА", FamilyWordGameRules.normalize(" кошка! "))
    }

    @Test
    fun validatesWordChainAndRejectsDuplicates() {
        assertTrue(FamilyWordGameRules.isValidChainMove("ток", 'Т', emptySet()))
        assertFalse(FamilyWordGameRules.isValidChainMove("кот", 'Т', emptySet()))
        assertFalse(FamilyWordGameRules.isValidChainMove("ток", 'Т', setOf("ТОК")))
    }

    @Test
    fun skipsSoftAndHardSignsWhenFindingNextLetter() {
        assertEquals('Р', FamilyWordGameRules.effectiveLastLetter("КОМАРЫ"))
        assertEquals('Ж', FamilyWordGameRules.effectiveLastLetter("НОЖЬ"))
    }
}
