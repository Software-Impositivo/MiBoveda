package com.example.miboveda.features.home.presentation.states

import androidx.compose.runtime.Immutable
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.presentation.expenseByMonth
import com.example.miboveda.features.receipts.presentation.totalCents
import com.example.miboveda.features.receipts.presentation.totalIvaCents
import com.example.miboveda.utils.centsToPesos
import com.example.miboveda.utils.formatPesos
import java.time.Instant
import java.time.Year
import java.time.ZoneId

/** Valor en 0f..1f relativo a la altura del gráfico (gasto del mes). */
@Immutable
data class MonthBar(val label: String, val expense: Float)

@Immutable
data class HomeUiState(
    val userName: String,
    val year: String,
    val totalSpent: String,
    val growth: String,
    val receiptCount: String,
    val vat: String,
    val months: List<MonthBar>,
)

/** Estado vacío: se usa mientras la app no tenga facturas guardadas. */
fun emptyHomeUiState(userName: String): HomeUiState = HomeUiState(
    userName = userName,
    year = Year.now().toString(),
    totalSpent = "$ 0",
    growth = "",
    receiptCount = "0",
    vat = "$ 0",
    months = listOf(
        MonthBar("Ene", 0f),
        MonthBar("Feb", 0f),
        MonthBar("Mar", 0f),
        MonthBar("Abr", 0f),
        MonthBar("May", 0f),
        MonthBar("Jun", 0f),
    ),
)

/** Construye el estado del Home a partir de las facturas guardadas del usuario. */
fun buildHomeUiState(userName: String, facturas: List<FacturaEntity>): HomeUiState {
    val year = Year.now().value
    // La tarjeta dice "Gastos digitalizados · <año>": todos los totales son solo de este año.
    val zone = ZoneId.systemDefault()
    val thisYear = facturas.filter { Instant.ofEpochMilli(it.fecha).atZone(zone).year == year }
    if (thisYear.isEmpty()) return emptyHomeUiState(userName)

    val totalCents = thisYear.totalCents()
    val ivaCents = thisYear.totalIvaCents()
    val byMonth = thisYear.expenseByMonth(year)
    val maxMonthly = byMonth.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L

    val months = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
        .mapIndexed { index, label ->
            val expense = byMonth[index + 1] ?: 0L
            MonthBar(label, expense.toFloat() / maxMonthly.toFloat())
        }

    return HomeUiState(
        userName = userName,
        year = year.toString(),
        totalSpent = formatPesos(centsToPesos(totalCents)),
        growth = "",
        receiptCount = thisYear.size.toString(),
        vat = formatPesos(centsToPesos(ivaCents)),
        months = months,
    )
}

internal val SampleHomeState = HomeUiState(
    userName = "Camila",
    year = "2026",
    totalSpent = "$ 4.286.900",
    growth = "+8%",
    receiptCount = "37",
    vat = "$ 482.310",
    months = listOf(
        MonthBar("Ene", 0.77f),
        MonthBar("Feb", 0.70f),
        MonthBar("Mar", 0.90f),
        MonthBar("Abr", 0.61f),
        MonthBar("May", 0.74f),
        MonthBar("Jun", 0.83f),
    ),
)
