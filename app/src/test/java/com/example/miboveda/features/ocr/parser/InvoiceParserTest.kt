package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.DeductionStatus
import com.example.miboveda.features.receipts.domain.model.DocumentType
import com.example.miboveda.features.receipts.domain.model.InvoiceField
import com.example.miboveda.features.receipts.domain.model.PaymentForm
import com.example.miboveda.features.receipts.domain.model.PaymentMethod
import com.example.miboveda.features.receipts.domain.model.TaxKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InvoiceParserTest {

    private val parser = InvoiceParser(today = { LocalDate.of(2026, 12, 4) })

    private fun parse(text: String, vararg qr: String) =
        parser.parse(RowBuilder.fromPlainText(text), qr.toList())

    @Test
    fun d1Efectivo_conQr() {
        val r = parse(InvoiceFixtures.D1_EFECTIVO, InvoiceFixtures.D1_EFECTIVO_QR)
        assertEquals(DocumentType.FACTURA_ELECTRONICA, r.documentType)
        assertEquals("D1 SAS", r.issuerName)
        assertEquals("900276962", r.issuerNit)
        assertEquals("1", r.issuerDv)
        assertEquals("G4P7", r.prefix)
        assertEquals("172855", r.number)
        assertEquals(LocalDate.of(2026, 10, 16), r.issueDate)
        assertEquals("14:01:25", r.issueTime)
        assertEquals("2026-10-16 14:01:28", r.validationDateTime)
        assertEquals(2_789_999L, r.totalCents)
        assertEquals(2_601_050L, r.subtotalCents)
        assertEquals(181_649L, r.ivaCents)
        assertEquals(7_300L, r.bagTaxCents)
        assertEquals(PaymentForm.CONTADO, r.paymentForm)
        assertEquals(PaymentMethod.EFECTIVO, r.paymentMethod)
        assertTrue(r.isFinalConsumer)
        assertEquals("2222222222", r.buyerId)
        assertEquals(96, r.cufe.length)
        assertTrue(r.cufeComplete)
        assertTrue(r.taxQualities.contains("Gran contribuyente"))
        assertTrue(r.taxQualities.contains("Agente retenedor de IVA"))
        assertEquals(7, r.items.size)
        assertEquals(2_790_000L, r.items.sumOf { it.totalCents })
        assertEquals(DeductionStatus.NO_CUMPLE, r.deduction.status)
        assertTrue(r.warnings.toString(), r.warnings.isEmpty())
    }

    @Test
    fun d1Efectivo_soloTexto_avisaCufeIncompleto() {
        val r = parse(InvoiceFixtures.D1_EFECTIVO)
        assertEquals(2_790_000L, r.totalCents)
        assertEquals(181_600L, r.ivaCents)
        assertEquals(2_601_100L, r.subtotalCents) // suma de bases: excluido + exento + gravado
        assertFalse(r.cufeComplete)
        assertTrue(InvoiceField.CUFE in r.lowConfidence)
        assertTrue(r.warnings.any { it.contains("CUFE") })
        assertEquals(3, r.taxLines.count { it.kind != TaxKind.BOLSAS })
    }

    @Test
    fun unal_documentoEquivalente() {
        val r = parse(InvoiceFixtures.UNAL_EQUIVALENTE)
        assertEquals(DocumentType.DOCUMENTO_EQUIVALENTE, r.documentType)
        assertEquals("Universidad Nacional De Colombia", r.issuerName)
        assertEquals("899999063", r.issuerNit)
        assertEquals("3", r.issuerDv)
        assertEquals("73910", r.number)
        assertEquals(LocalDate.of(2026, 10, 16), r.issueDate)
        assertEquals("10:14", r.issueTime)
        assertEquals("PERSONA DE PRUEBA", r.buyerName)
        assertEquals("1010101010", r.buyerId)
        assertFalse(r.isFinalConsumer)
        assertEquals(3_000_000L, r.totalCents)
        assertEquals(3_000_000L, r.subtotalCents)
        assertEquals(PaymentMethod.EFECTIVO, r.paymentMethod)
        assertTrue(r.taxQualities.contains("No responsable de IVA"))
        assertFalse(InvoiceField.IVA in r.lowConfidence)
        assertEquals(1, r.items.size)
        assertEquals(DeductionStatus.NO_CUMPLE, r.deduction.status)
    }

    @Test
    fun d1Papel_noEsElectronica() {
        val r = parse(InvoiceFixtures.D1_PAPEL_TARJETA)
        assertEquals(DocumentType.FACTURA_PAPEL, r.documentType)
        assertEquals("13ET", r.prefix)
        assertEquals("61831", r.number)
        assertEquals(1_615_000L, r.totalCents)
        assertEquals(257_800L, r.ivaCents)
        assertEquals(1_357_200L, r.subtotalCents)
        assertEquals(PaymentMethod.TARJETA, r.paymentMethod)
        assertEquals("", r.cufe)
        assertEquals(2, r.items.size)
        assertEquals(DeductionStatus.NO_CUMPLE, r.deduction.status)
        assertTrue(r.warnings.any { it.contains("papel") })
    }

    @Test
    fun oxxo_nitSinEtiquetaYQrSoloUrl() {
        val r = parse(InvoiceFixtures.OXXO_TARJETA, InvoiceFixtures.OXXO_QR)
        assertEquals(DocumentType.FACTURA_ELECTRONICA, r.documentType)
        assertEquals("CADENA COMERCIAL OXXO COLOMBIA S.A.S", r.issuerName)
        assertEquals("900236520", r.issuerNit)
        assertEquals("7", r.issuerDv)
        assertEquals("27BR", r.prefix)
        assertEquals("619475", r.number)
        assertEquals("Consumidor final", r.buyerName)
        assertEquals(LocalDate.of(2026, 11, 11), r.issueDate)
        assertEquals("20:42", r.issueTime)
        assertEquals(1_985_000L, r.totalCents)
        assertEquals(317_000L, r.ivaCents)
        assertEquals(1_668_000L, r.subtotalCents)
        assertEquals(PaymentMethod.TARJETA, r.paymentMethod)
        assertTrue(r.isFinalConsumer)
        assertTrue(r.cufe.startsWith("a862abed") && r.cufe.contains("ae150ee0816"))
        assertEquals(3, r.items.size)
        assertTrue(r.softwareInfo.contains("DISPAPELES"))
        assertTrue(r.warnings.toString(), r.warnings.isEmpty())
    }

    @Test
    fun d1Tarjeta_conQr() {
        val r = parse(InvoiceFixtures.D1_TARJETA, InvoiceFixtures.D1_TARJETA_QR)
        assertEquals("G4P6", r.prefix)
        assertEquals("216713", r.number)
        assertEquals(2_297_000L, r.totalCents)
        assertEquals(1_987_823L, r.subtotalCents)
        assertEquals(301_877L, r.ivaCents)
        assertEquals(PaymentMethod.TARJETA, r.paymentMethod)
        assertTrue(r.cufeComplete)
        assertEquals(6, r.items.size)
        // Pagada con tarjeta pero a nombre de "consumidor final": no sirve para el 1 %.
        assertEquals(DeductionStatus.NO_CUMPLE, r.deduction.status)
        assertEquals(1, r.deduction.reasons.size)
    }

    @Test
    fun cartaElectronica_compradorSinEtiqueta() {
        val r = parse(InvoiceFixtures.CARTA_ELECTRONICA_ID)
        assertEquals("ELECTRONICA I+D S.A.S.", r.issuerName)
        assertEquals("900034424", r.issuerNit)
        assertEquals("0", r.issuerDv)
        assertEquals("PERSONA DE PRUEBA", r.buyerName)
        assertEquals("1010101010", r.buyerId)
        assertTrue(InvoiceField.COMPRADOR in r.lowConfidence)
        assertEquals("FEOD", r.prefix)
        assertEquals("151695", r.number)
        assertEquals(LocalDate.of(2026, 11, 25), r.issueDate)
        assertEquals(5_492_921L, r.totalCents)
        assertEquals(4_615_900L, r.subtotalCents)
        assertEquals(877_021L, r.ivaCents)
        assertEquals(PaymentForm.CONTADO, r.paymentForm)
        assertEquals(PaymentMethod.NO_DEFINIDO, r.paymentMethod)
        assertEquals(2, r.items.size)
        assertEquals(DeductionStatus.REVISAR, r.deduction.status)
    }

    @Test
    fun d1Tarjeta_soloTextoConRuidoDeOcr() {
        val noisy = InvoiceFixtures.D1_TARJETA
            .replace("NIT900276962-1", "NIT9OO276962-1")
            .replace("TOTAL 22,970", "T0TAL 22.970")
        val r = parse(noisy)
        assertEquals("900276962", r.issuerNit)
        assertEquals(2_297_000L, r.totalCents)
        assertEquals(301_900L, r.ivaCents)
        assertEquals(1_987_800L, r.subtotalCents)
        assertFalse(r.cufeComplete)
        assertTrue(r.warnings.any { it.contains("CUFE") })
    }

    @Test
    fun rowBuilder_uneEtiquetaYValorEnLaMismaFila() {
        val rows = RowBuilder.build(
            listOf(
                OcrLine("TOTAL", left = 10, top = 100, right = 90, bottom = 130),
                OcrLine("27,900", left = 600, top = 104, right = 700, bottom = 134),
                OcrLine("CAMBIO", left = 10, top = 150, right = 110, bottom = 180),
            ),
        )
        assertEquals(listOf("TOTAL 27,900", "CAMBIO"), rows.map { it.original })
    }

    @Test
    fun rowBuilder_corrigeFotoInclinada() {
        // Fila inclinada 3°: el valor de la derecha queda ~30 px más abajo.
        val rows = RowBuilder.build(
            listOf(
                OcrLine("TOTAL", left = 10, top = 100, right = 90, bottom = 130, angleDegrees = 3f),
                OcrLine("27,900", left = 600, top = 131, right = 700, bottom = 161, angleDegrees = 3f),
                OcrLine("CAMBIO", left = 10, top = 150, right = 110, bottom = 180, angleDegrees = 3f),
            ),
        )
        assertEquals("TOTAL 27,900", rows.first().original)
    }
}
