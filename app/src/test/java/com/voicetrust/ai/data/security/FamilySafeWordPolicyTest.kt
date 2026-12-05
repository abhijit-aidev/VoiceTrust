package com.voicetrust.ai.data.security

import com.voicetrust.ai.data.local.FamilySafeWordMetadata
import com.voicetrust.ai.data.local.FamilySafeWordValidator
import com.voicetrust.ai.data.local.SafetyGuidanceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilySafeWordPolicyTest {

    @Test
    fun validator_rejectsBlankTooShortTooLongAndControlChars() {
        assertNotNull(FamilySafeWordValidator.validate("   "))
        assertNotNull(FamilySafeWordValidator.validate("ab"))
        assertNotNull(FamilySafeWordValidator.validate("a".repeat(65)))
        assertNotNull(FamilySafeWordValidator.validate("blue\nteapot"))
    }

    @Test
    fun validator_acceptsMemorableFamilyPhrases() {
        assertNull(FamilySafeWordValidator.validate("Blue teapot Sunday"))
        assertNull(FamilySafeWordValidator.validate("  Oak-42  "))
    }

    @Test
    fun metadata_masksPhraseAndNeverContainsPlaintext() {
        val meta = FamilySafeWordMetadata(
            isEnabled = true,
            characterLength = 12,
            updatedAtEpochMs = 1_700_000_000_000L,
            protectionSummary = "Android Keystore (AES-256-GCM)"
        )
        assertTrue(meta.maskedPreview.all { it == '\u2022' })
        assertEquals(12, meta.maskedPreview.length)
        assertFalse(meta.toString().contains("Blue teapot"))
    }

    @Test
    fun safetyCatalog_includesAllSixScenariosAndFiveEmergencySteps() {
        assertEquals(6, SafetyGuidanceCatalog.scamScenarios.size)
        assertEquals(5, SafetyGuidanceCatalog.emergencyChecklist.size)
        SafetyGuidanceCatalog.scamScenarios.forEach { scenario ->
            assertTrue("Missing warning signs for ${scenario.id}", scenario.warningSigns.isNotEmpty())
            assertTrue("Missing whatToDo for ${scenario.id}", scenario.whatToDo.isNotEmpty())
            assertTrue("Missing whatNeverToDo for ${scenario.id}", scenario.whatNeverToDo.isNotEmpty())
        }
        assertTrue(SafetyGuidanceCatalog.CORE_SAFETY_DISCLAIMER.contains("only one signal"))
        assertTrue(SafetyGuidanceCatalog.SAFE_WORD_SECURITY_CLARIFICATION.contains("not cryptographic"))
    }
}
