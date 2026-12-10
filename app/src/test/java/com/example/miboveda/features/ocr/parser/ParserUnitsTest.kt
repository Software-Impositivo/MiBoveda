package com.example.miboveda.features.ocr.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoneyTest {

    @Test
    fun formatosColombianos() {
        assertEquals(2_790_000L, Money.parseToCents("27,900"))
        assertEquals(2_955_900L, Money.parseToCents("29.559,00"))
        assertEquals(5_492_921L, Money.parseToCents("$ 54.929,21"))
        assertEquals(1_987_823L, Money.parseToCents("19878.23"))
        assertEquals(10_000_000L, Money.parseToCents("100,000"))
        assertEquals(7_300L, Money.parseToCents("73"))
        assertEquals(100_000_000L, Money.parseToCents("1.000.000"))
        assertNull(Money.parseToCents("1.6.1.4.39"))
        assertNull(Money.parseToCents("abc"))
    }

    @Test
    fun descartaCodigosFechasYPorcentajes() {
        val found = Money.findAll("1 1 UN 8,500 7700304498253 GALLETA 8,500 A 19% 2026/10/16 14:01:25 NIT900276962")
        assertEquals(listOf(100L, 100L, 850_000L, 850_000L), found.map { it.cents })
    }

    @Test
    fun formatoParaMostrar() {
        assertEquals("27.899,99", Money.format(2_789_999))
        assertEquals("27.900", Money.format(2_790_000))
    }
}

class NitTest {

    @Test
    fun digitoDeVerificacion() {
        assertTrue(Nit.isValid("900276962", "1"))
        assertTrue(Nit.isValid("899999063", "3"))
        assertTrue(Nit.isValid("860005074", "8"))
        assertTrue(Nit.isValid("900034424", "0"))
        assertTrue(Nit.isValid("860028580", "2"))
        assertFalse(Nit.isValid("900276962", "2"))
    }

    @Test
    fun separaDvPegado() {
        assertEquals("900236520" to "7", Nit.splitGluedDv("9002365207"))
        assertNull(Nit.splitGluedDv("9002365208"))
    }
}

class DianQrParserTest {

    @Test
    fun formatoClaveValor() {
        val qr = DianQrParser.parse(InvoiceFixtures.D1_TARJETA_QR)!!
        assertEquals("G4P6216713", qr.number)
        assertEquals(LocalDate.of(2026, 11, 22), qr.issueDate)
        assertEquals("900276962", qr.issuerNit)
        assertEquals(2_297_000L, qr.totalCents)
        assertEquals(301_877L, qr.ivaCents)
        assertEquals(96, qr.cufe!!.length)
    }

    @Test
    fun formatoDosPuntosYValTolFac() {
        val qr = DianQrParser.parse(
            "NumFac: CTG2 FecFac: 2020-06-16 HorFac: 00:00:00-05:00 NitFac: 900390126 " +
                "DocAdq: 901041710 ValFac: 1003.00 ValIva: 190.57 ValOtroIm: 0.00 ValTolFac: 1193.57",
        )!!
        assertEquals("CTG2", qr.number)
        assertEquals(119_357L, qr.totalCents)
    }

    @Test
    fun soloUrl() {
        val qr = DianQrParser.parse(InvoiceFixtures.OXXO_QR)!!
        assertNull(qr.number)
        assertEquals(96, qr.cufe!!.length)
    }

    @Test
    fun qrAjeno() {
        assertNull(DianQrParser.parse("https://www.oxxo.com/promo"))
    }
}

class DocumentExtractorTest {

    @Test
    fun separaPrefijo() {
        assertEquals("G4P7" to "172855", DocumentExtractor.splitPrefix("G4P7172855", "G4P7"))
        assertEquals("FEOD" to "151695", DocumentExtractor.splitPrefix("FEOD151695"))
        assertEquals("27BR" to "619475", DocumentExtractor.splitPrefix("27BR 619475"))
        assertEquals("" to "73910", DocumentExtractor.splitPrefix("73910"))
    }
}
