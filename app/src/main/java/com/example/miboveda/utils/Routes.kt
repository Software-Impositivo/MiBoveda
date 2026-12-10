package com.example.miboveda.utils

import com.example.miboveda.R
import kotlinx.serialization.Serializable

// Pantallas de primer nivel (sin argumentos).
@Serializable object Home
@Serializable object Receipts
@Serializable object Scan
@Serializable object Reports
@Serializable object Profile

// Pantallas con argumentos.
@Serializable data class ReceiptReview(val path: String)
@Serializable data class ReceiptEdit(val id: Long)

// Pantallas secundarias sin argumentos.
@Serializable object CategoryEditor

data class TopLevelRoute<T : Any>(
    val name: Int,
    val route: T,
    val icon: Int,
)

val topLevelRoutes = listOf(
    TopLevelRoute(R.string.nav_home, Home, R.drawable.ic_home),
    TopLevelRoute(R.string.nav_receipts, Receipts, R.drawable.ic_receipt),
    TopLevelRoute(R.string.nav_scan, Scan, R.drawable.ic_camera),
    TopLevelRoute(R.string.nav_reports, Reports, R.drawable.ic_bar_chart),
    TopLevelRoute(R.string.nav_profile, Profile, R.drawable.ic_person),
)
