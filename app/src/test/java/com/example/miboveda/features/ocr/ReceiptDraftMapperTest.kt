package com.example.miboveda.features.ocr

import com.example.miboveda.features.ocr.parser.InvoiceFixtures
import com.example.miboveda.features.ocr.parser.InvoiceParser
import com.example.miboveda.features.ocr.parser.RowBuilder
import com.example.miboveda.features.receipts.domain.model.Categoria
import com.example.miboveda.features.receipts.domain.model.DeductionStatus
import com.example.miboveda.features.receipts.domain.model.PaymentMethod
import com.example.miboveda.utils.parsePesosToCents
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReceiptDraftMapperTest {

    private val parser = InvoiceParser(today = { LocalDate.of(2026, 12, 4) })

    @Test
    fun borradorDesdeD1() {
        val draft = parser.parse(
            RowBuilder.fromPlainText(InvoiceFixtures.D1_EFECTIVO),
            listOf(InvoiceFixtures.D1_EFECTIVO_QR),
        ).toDraft()
        assertEquals("900276962-1", draft.nit)
        assertEquals("27.899,99", draft.total)
        assertEquals(2_789_999L, parsePesosToCents(draft.total))
        assertEquals("2026-10-16", draft.fecha)
        assertEquals(Categoria.ALIMENTACION.name, draft.categoria)
        assertEquals(DeductionStatus.NO_CUMPLE, draft.evaluateDeduction().status)
    }

    @Test
    fun deduccionCambiaAlEditar() {
        val draft = parser.parse(
            RowBuilder.fromPlainText(InvoiceFixtures.D1_TARJETA),
            listOf(InvoiceFixtures.D1_TARJETA_QR),
        ).toDraft().copy(
            compradorNombre = "PERSONA DE PRUEBA",
            compradorDocumento = "1010101010",
            medioPago = PaymentMethod.TARJETA,
        )
        assertEquals(DeductionStatus.CUMPLE, draft.evaluateDeduction().status)
    }

    @Test
    fun categoriaSugeridaPorVendedor() {
        val draft = parser.parse(RowBuilder.fromPlainText(InvoiceFixtures.UNAL_EQUIVALENTE)).toDraft()
        assertEquals(Categoria.EDUCACION.name, draft.categoria)
    }
}
