package com.example.miboveda.features.receipts.presentation

import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.CategoriaStore
import java.time.Instant
import java.time.ZoneId

/** Total gastado en centavos. */
fun List<FacturaEntity>.totalCents(): Long = sumOf { it.totalCents }

/** Total de IVA en centavos. */
fun List<FacturaEntity>.totalIvaCents(): Long = sumOf { it.ivaCents }

/** Suma de gastos por categoría (solo las que tienen gasto). Clave = etiqueta. */
fun List<FacturaEntity>.expenseByCategory(): Map<String, Long> =
    groupBy { CategoriaStore.labelFor(it.categoria) }
        .mapValues { (_, list) -> list.sumOf { it.totalCents } }
        .filterValues { it > 0 }

/** Gasto por mes (1-12) para un año dado. */
fun List<FacturaEntity>.expenseByMonth(year: Int): Map<Int, Long> {
    val zone = ZoneId.systemDefault()
    return filter { Instant.ofEpochMilli(it.fecha).atZone(zone).year == year }
        .groupBy { Instant.ofEpochMilli(it.fecha).atZone(zone).monthValue }
        .mapValues { (_, list) -> list.sumOf { it.totalCents } }
}

/** Gasto por semana del mes (1-5) para un año y mes dados. */
fun List<FacturaEntity>.expenseByWeekOfMonth(year: Int, month: Int): Map<Int, Long> {
    val zone = ZoneId.systemDefault()
    return filter {
        val d = Instant.ofEpochMilli(it.fecha).atZone(zone).toLocalDate()
        d.year == year && d.monthValue == month
    }.groupBy {
        val d = Instant.ofEpochMilli(it.fecha).atZone(zone).toLocalDate()
        (d.dayOfMonth - 1) / 7 + 1
    }.mapValues { (_, list) -> list.sumOf { it.totalCents } }
}

/** Total de gastos de un mes y año concretos. */
fun List<FacturaEntity>.totalForMonth(year: Int, month: Int): Long {
    val zone = ZoneId.systemDefault()
    return filter {
        val d = Instant.ofEpochMilli(it.fecha).atZone(zone).toLocalDate()
        d.year == year && d.monthValue == month
    }.sumOf { it.totalCents }
}

/** Gasto por categoría dentro de un mes y año concretos. Clave = etiqueta. */
fun List<FacturaEntity>.expenseByCategoryForMonth(year: Int, month: Int): Map<String, Long> {
    val zone = ZoneId.systemDefault()
    return filter {
        val d = Instant.ofEpochMilli(it.fecha).atZone(zone).toLocalDate()
        d.year == year && d.monthValue == month
    }.groupBy { CategoriaStore.labelFor(it.categoria) }
        .mapValues { (_, list) -> list.sumOf { it.totalCents } }
        .filterValues { it > 0 }
}
