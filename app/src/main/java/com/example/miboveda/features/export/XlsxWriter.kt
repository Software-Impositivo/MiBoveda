package com.example.miboveda.features.export

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Escritor mínimo de archivos Excel (.xlsx) sin librerías externas: un .xlsx es un ZIP con
 * archivos XML. Soporta texto, números (con separador de miles y 2 decimales), fórmulas,
 * encabezado en negrita y la primera fila fija.
 */
object XlsxWriter {

    /**
     * Una pestaña. Con [formulas] = true, los textos que empiezan con "=" se escriben como fórmulas.
     * Las columnas de [moneyColumns] (índices desde 0) se muestran con formato "#,##0.00".
     */
    class Sheet(
        val name: String,
        val rows: List<List<Any>>,
        val formulas: Boolean = false,
        val moneyColumns: Set<Int> = emptySet(),
    )

    private const val MONEY_STYLE = """ s="2""""

    /** Excel no acepta celdas de texto más largas que esto. */
    private const val MAX_CELL_CHARS = 32_767

    fun write(out: OutputStream, sheets: List<Sheet>) {
        // ZipOutputStream sin cerrar [out]: quien llama decide (p. ej. si va dentro de otro ZIP).
        val zip = ZipOutputStream(out)
        zip.entry("[Content_Types].xml", contentTypes(sheets.size))
        zip.entry("_rels/.rels", ROOT_RELS)
        zip.entry("xl/workbook.xml", workbook(sheets))
        zip.entry("xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
        zip.entry("xl/styles.xml", STYLES)
        sheets.forEachIndexed { i, sheet -> zip.entry("xl/worksheets/sheet${i + 1}.xml", worksheet(sheet)) }
        zip.finish()
    }

    private fun ZipOutputStream.entry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun contentTypes(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..count) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private const val ROOT_RELS =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            "</Relationships>"

    private fun workbook(sheets: List<Sheet>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { i, sheet ->
            append("""<sheet name="${escape(sheet.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
        }
        append("</sheets>")
        // Recalcula las fórmulas (Resumen) al abrir el archivo.
        append("""<calcPr calcId="191029" fullCalcOnLoad="1"/>""")
        append("</workbook>")
    }

    private fun workbookRels(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${count + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    // Estilos: 0 = normal, 1 = negrita (encabezado), 2 = número "#,##0.00".
    private const val STYLES =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="3">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>""" +
            """<xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """</cellXfs></styleSheet>"""

    private fun worksheet(sheet: Sheet) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("<sheetData>")
        sheet.rows.forEachIndexed { r, row ->
            val rowNumber = r + 1
            append("""<row r="$rowNumber">""")
            row.forEachIndexed { c, value ->
                val ref = columnLetter(c + 1) + rowNumber
                append(cell(ref, value, header = r == 0, formulas = sheet.formulas, money = c in sheet.moneyColumns))
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun cell(ref: String, value: Any, header: Boolean, formulas: Boolean, money: Boolean): String = when {
        value is Number -> {
            val number = value.toDouble().let { if (it.isFinite()) it.toBigDecimal().toPlainString() else "0" }
            """<c r="$ref"${if (money) MONEY_STYLE else ""}><v>$number</v></c>"""
        }
        formulas && value is String && value.startsWith("=") ->
            """<c r="$ref"${if (money) MONEY_STYLE else ""}><f>${escape(value.substring(1))}</f></c>"""
        else -> {
            val text = value.toString().let { if (it.length > MAX_CELL_CHARS) "" else it }
            val style = if (header) """ s="1"""" else ""
            """<c r="$ref" t="inlineStr"$style><is><t xml:space="preserve">${escape(text)}</t></is></c>"""
        }
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append('A' + rem)
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    /** Escapa XML y quita caracteres de control que XML no permite. */
    private fun escape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when {
                ch == '&' -> append("&amp;")
                ch == '<' -> append("&lt;")
                ch == '>' -> append("&gt;")
                ch == '"' -> append("&quot;")
                ch < ' ' && ch != '\t' && ch != '\n' && ch != '\r' -> Unit
                else -> append(ch)
            }
        }
    }
}
