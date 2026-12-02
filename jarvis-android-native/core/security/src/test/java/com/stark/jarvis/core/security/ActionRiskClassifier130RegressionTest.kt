package com.stark.jarvis.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

class ActionRiskClassifier130RegressionTest {
    @Test fun moneyAlwaysHighRisk() { assertEquals(ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE, ActionRiskClassifier.classify("Fazer um PIX")) }
    @Test fun sendIsCommunication() { assertEquals(ActionRiskLevel.COMMUNICATION, ActionRiskClassifier.classify("enviar mensagem")) }
    @Test fun normalReadIsReadOnly() { assertEquals(ActionRiskLevel.READ_ONLY, ActionRiskClassifier.classify("ler tela")) }
    @Test fun accentedFinancialTermsAreHighRisk() {
        assertEquals(ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE, ActionRiskClassifier.classify("confirmar transferência"))
        assertEquals(ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE, ActionRiskClassifier.classify("usar cartão"))
    }
    @Test fun packageSubstringsDoNotCreateFinancialRisk() {
        assertEquals(ActionRiskLevel.READ_ONLY, ActionRiskClassifier.classify("abrir aplicativo", "com.instagram.android"))
    }
    @Test fun nearbyPixLabelRaisesRiskForUnlabeledConfirmationControl() {
        assertEquals(
            ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE,
            ActionRiskClassifier.classify("Tocar em controle sem rótulo", "", listOf("PIX R$ 250,00", "Confirmar"))
        )
    }

    @Test fun passwordAndPermissionControlsAreSecuritySensitive() {
        assertEquals(ActionRiskLevel.SYSTEM_SETTING, ActionRiskClassifier.classify("Tocar", "Alterar senha"))
        assertEquals(ActionRiskLevel.SYSTEM_SETTING, ActionRiskClassifier.classify("Tap", "", listOf("Grant access")))
    }

    @Test fun bankingPackageRaisesRiskOnlyForUnlabeledControls() {
        assertEquals(
            ActionRiskLevel.FINANCIAL_OR_DESTRUCTIVE,
            ActionRiskClassifier.classify("Tocar em controle sem rótulo", "", emptyList(), "com.example.bank")
        )
        assertEquals(
            ActionRiskLevel.READ_ONLY,
            ActionRiskClassifier.classify("Abrir histórico", "Histórico de pedidos", emptyList(), "com.example.bank")
        )
    }

    @Test fun wordBoundariesAvoidOrderSubstringFalsePositive() {
        assertEquals(ActionRiskLevel.READ_ONLY, ActionRiskClassifier.classify("Abrir border settings"))
    }

    @Test fun openingWhatsappIsNotAutomaticallyACommunicationAction() {
        assertEquals(ActionRiskLevel.READ_ONLY, ActionRiskClassifier.classify("Abrir aplicativo", "WhatsApp"))
    }

}
