package com.example.miboveda

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.miboveda.features.login.data.DataStoreSessionRepository
import com.example.miboveda.features.login.data.GoogleAuthRepository
import com.example.miboveda.features.login.data.GoogleDriveAuthorizationRepository
import com.example.miboveda.features.login.presentation.LoginRoute
import com.example.miboveda.features.login.presentation.LoginViewModel
import com.example.miboveda.features.receipts.data.FacturaRepository
import com.example.miboveda.features.receipts.data.local.AppDatabase
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import com.example.miboveda.features.sheets.SheetDeletionQueue
import com.example.miboveda.ui.theme.MiBovedaTheme

class MainActivity : ComponentActivity() {

    private val loginViewModelFactory = viewModelFactory {
        initializer {
            LoginViewModel(
                authRepository = GoogleAuthRepository(BuildConfig.GOOGLE_WEB_CLIENT_ID),
                sessionRepository = DataStoreSessionRepository(applicationContext),
                driveRepository = GoogleDriveAuthorizationRepository(),
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CategoriaStore.init(applicationContext)
        setContent {
            MiBovedaTheme {
                val facturaRepository = remember {
                    FacturaRepository(
                        AppDatabase.get(applicationContext).facturaDao(),
                        SheetDeletionQueue(applicationContext),
                    )
                }
                LoginRoute(
                    viewModel = viewModel<LoginViewModel>(factory = loginViewModelFactory),
                    facturaRepository = facturaRepository,
                )
            }
        }
    }
}