package com.example.miboveda.features.ocr

import com.example.miboveda.features.ocr.parser.CufeExtractor
import com.example.miboveda.features.ocr.parser.DeductionEvaluator
import com.example.miboveda.features.ocr.parser.DeductionResult
import com.example.miboveda.features.ocr.parser.Money
import com.example.miboveda.features.ocr.parser.Nit
import com.example.miboveda.features.ocr.parser.ParsedInvoice
import com.example.miboveda.features.ocr.parser.normalizeForMatch
import com.example.miboveda.features.receipts.domain.model.Categoria
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft

/** Convierte el resultado del parser en el borrador editable de la pantalla de revisión. */
fun ParsedInvoice.toDraft(): ReceiptDraft = ReceiptDraft(
    tipoDocumento = documentType,
    establecimiento = issuerName,
    nit = Nit.format(issuerNit, issuerDv),
    calidadTributaria = taxQualities.joinToString(", "),
    prefijo = prefix,
    numeroFactura = number,
    fecha = issueDate?.toString().orEmpty(),
    hora = issueTime,
    fechaValidacion = validationDateTime,
    compradorNombre = buyerName,
    compradorDocumento = buyerId,
    formaPago = paymentForm,
    plazoDias = creditDays?.toString().orEmpty(),
    medioPago = paymentMethod,
    subtotal = subtotalCents.asAmount(),
    iva = ivaCents.asAmount(),
    inc = incCents.asAmount(),
    impuestoBolsas = bagTaxCents.asAmount(),
    otrosImpuestos = otherTaxesCents.asAmount(),
    total = totalCents.asAmount(),
    cufe = cufe,
    urlDian = dianUrl,
    resolucion = resolution,
    software = softwareInfo,
    impuestos = taxLines,
    items = items,
    advertencias = warnings,
    camposRevisar = lowConfidence,
    categoria = CategorySuggester.suggest(issuerName, items.map { it.description }).name,
)

/** Vuelve a evaluar el 1 % con los datos que el usuario dejó tras editar. */
fun ReceiptDraft.evaluateDeduction(): DeductionResult = DeductionEvaluator.evaluate(
    type = tipoDocumento,
    hasCufe = cufe.length == CufeExtractor.LENGTH,
    isFinalConsumer = isFinalConsumer(),
    buyerId = compradorDocumento,
    method = medioPago,
)

fun ReceiptDraft.isFinalConsumer(): Boolean =
    compradorNombre.normalizeForMatch().contains("CONSUMIDOR FINAL") ||
        compradorDocumento.matches(Regex("""^2{9,}$"""))

private fun Long?.asAmount(): String = this?.let(Money::format).orEmpty()

/** Sugerencia de categoría por palabras clave del vendedor y los ítems. El usuario la puede cambiar. */
object CategorySuggester {

    private val RULES = listOf(
        Regex("""DROGUERIA|FARMACI|ODONTO|CLINICA|HOSPITAL|LABORATORIO|OPTICA|\bIPS\b|\bEPS\b|MEDIC""") to Categoria.SALUD,
        Regex("""UNIVERSIDAD|COLEGIO|ESCUELA|INSTITUTO|LIBRERIA|PAPELERIA""") to Categoria.EDUCACION,
        Regex("""\bD1\b|OXXO|EXITO|CARULLA|OLIMPICA|\bARA\b|JUMBO|MAKRO|SURTIMAX|MERCA|PANADERIA|RESTAURANTE|SUPERMERCADO""") to Categoria.ALIMENTACION,
        Regex("""TERPEL|PRIMAX|BIOMAX|ESTACION DE SERVICIO|PEAJE|PARQUEADERO|TRANSMILENIO|UBER|CABIFY|DIDI""") to Categoria.TRANSPORTE,
        Regex("""ENEL|CODENSA|ACUEDUCTO|VANTI|GAS NATURAL|EPM|CLARO|MOVISTAR|\bTIGO\b|\bETB\b""") to Categoria.SERVICIOS,
        Regex("""CINE|TEATRO|BOLETA|CINEMA""") to Categoria.OCIO,
    )

    fun suggest(issuerName: String, descriptions: List<String>): Categoria {
        val text = (listOf(issuerName) + descriptions).joinToString(" ").normalizeForMatch()
        return RULES.firstOrNull { (regex, _) -> regex.containsMatchIn(text) }?.second ?: Categoria.OTROS
    }
}
