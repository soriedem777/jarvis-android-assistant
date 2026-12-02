package com.stark.jarvis.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

class ActionRiskClassifierCompatibilityTest {
    @Test fun cardTermIsFinancialRisk() {
        assertEquals(ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE, ActionRiskClassifier.classify("Confirmar uso do cartão"))
    }

    @Test fun explicitCallIsCommunicationRisk() {
        assertEquals(ActionRiskLevel.COMMUNICATION, ActionRiskClassifier.classify("Ligar para contato"))
    }

    @Test fun knownBankPackageRaisesRiskOnlyForUnlabeledControl() {
        assertEquals(
            ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE,
            ActionRiskClassifier.classify("Tocar em controle sem rótulo", "", emptyList(), "com.example.nubank")
        )
        assertEquals(
            ActionRiskLevel.READ_ONLY,
            ActionRiskClassifier.classify("Abrir histórico", "Histórico", emptyList(), "com.example.nubank")
        )
    }

    @Test fun openingMessagingAppIsNotTreatedAsSending() {
        assertEquals(ActionRiskLevel.READ_ONLY, ActionRiskClassifier.classify("Abrir aplicativo", "WhatsApp"))
    }
}
