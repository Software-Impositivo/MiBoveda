package com.example.miboveda.features.receipts.presentation

import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.Categoria
import java.time.Instant
import java.time.ZoneId

/** Total gastado en centavos. */
fun List<FacturaEntity>.totalCents(): Long = sumOf { it.totalCents }

/** Total de IVA en centavos. */
fun List<FacturaEntity>.totalIvaCents(): Long = sumOf { it.ivaCents }

/** Suma de gastos por categoría (solo las que tienen gasto). */
fun List<FacturaEntity>.expenseByCategory(): Map<Categoria, Long> =
    groupBy { it.categoria.toCategoria() }
        .mapValues { (_, list) -> list.sumOf { it.totalCents } }
        .filterValues { it > 0 }

/** Gasto por mes (1-12) para un año dado. */
fun List<FacturaEntity>.expenseByMonth(year: Int): Map<Int, Long> {
    val zone = ZoneId.systemDefault()
    return filter { Instant.ofEpochMilli(it.fecha).atZone(zone).year == year }
        .groupBy { Instant.ofEpochMilli(it.fecha).atZone(zone).monthValue }
        .mapValues { (_, list) -> list.sumOf { it.totalCents } }
}

private fun String.toCategoria(): Categoria =
    Categoria.entries.firstOrNull { it.name == this } ?: Categoria.OTROS
