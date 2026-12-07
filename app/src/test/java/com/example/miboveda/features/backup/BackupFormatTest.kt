package com.example.miboveda.features.backup

import com.example.miboveda.features.export.XlsxWriter
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import com.example.miboveda.features.sheets.SheetLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class BackupFormatTest {

    private val factura = FacturaEntity(
        id = 7,
        ownerEmail = "ana@gmail.com",
        establecimiento = "Éxito <Calle 80> & Cía",
        nit = "890900608-9",
        fecha = 1_790_000_000_000,
        numeroFactura = "FE482719",
        subtotalCents = 1_000_000,
        ivaCents = 190_000,
        totalCents = 1_190_000,
        categoria = "ALIMENTACION",
        estadoSincronizacion = SyncStatus.SINCRONIZADA.name,
        imagenLocalPath = "/data/x.jpg",
        driveFileId = "abc123",
        createdAt = 1_790_000_123_456,
        cufe = "f".repeat(96),
    )

    @Test
    fun `columnas de la hoja`() {
        assertEquals("A", SheetLayout.columnLetter(1))
        assertEquals("Z", SheetLayout.columnLetter(26))
        assertEquals("AA", SheetLayout.columnLetter(27))
        assertEquals("AA", SheetLayout.LAST_COLUMN)
        assertEquals(SheetLayout.HEADERS.size, SheetLayout.row(factura, "2026-12-06 10:00").size)
        assertEquals(2026, SheetLayout.yearFromName("Mi Bóveda 2026"))
        assertNull(SheetLayout.yearFromName("Mi Bóveda 2026 (copia)"))
    }

    @Test
    fun `el respaldo de la fila reconstruye la factura`() {
        val json = SheetLayout.row(factura, "x").last() as String
        val backup = BackupJson.decodeFromString(FacturaBackup.serializer(), json)
        assertEquals("MB-1790000123456", factura.rowKey)

        val mismaCuenta = backup.toEntity("ana@gmail.com", "/nueva/ruta.jpg")
        assertEquals(factura.copy(id = 0, imagenLocalPath = "/nueva/ruta.jpg", hojaSincronizada = false), mismaCuenta)

        // De otra cuenta: la foto no es suya en Drive, hay que volver a subirla.
        val otraCuenta = backup.toEntity("otro@gmail.com", "/p.jpg")
        assertNull(otraCuenta.driveFileId)
        assertEquals(SyncStatus.PENDIENTE_SUBIR.name, otraCuenta.estadoSincronizacion)
    }

    @Test
    fun `el excel es un zip valido con resumen y doce meses`() {
        val out = ByteArrayOutputStream()
        XlsxWriter.write(
            out,
            listOf(
                XlsxWriter.Sheet(SheetLayout.SUMMARY_TAB, SheetLayout.summaryRows("1048576"), formulas = true),
            ) + SheetLayout.MONTH_TABS.map { tab ->
                XlsxWriter.Sheet(tab, listOf<List<Any>>(SheetLayout.HEADERS, SheetLayout.row(factura, "x")))
            },
        )
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                entries[e.name] = zip.readBytes().toString(Charsets.UTF_8)
                e = zip.nextEntry
            }
        }
        assertTrue("[Content_Types].xml" in entries)
        assertTrue("xl/worksheets/sheet13.xml" in entries)
        // Texto escapado y fórmulas del resumen.
        assertTrue(entries.getValue("xl/worksheets/sheet2.xml").contains("Éxito &lt;Calle 80&gt; &amp; Cía"))
        assertTrue(entries.getValue("xl/worksheets/sheet1.xml").contains("<f>SUM('01 - Enero'!U2:U1048576)</f>"))
    }
}
