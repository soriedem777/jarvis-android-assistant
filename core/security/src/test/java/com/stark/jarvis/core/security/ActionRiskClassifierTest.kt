package com.stark.jarvis.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

class ActionRiskClassifierTest {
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
}
