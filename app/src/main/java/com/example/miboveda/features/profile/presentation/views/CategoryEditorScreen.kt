package com.example.miboveda.features.profile.presentation.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.miBovedaFieldColors
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white

/** Pantalla para renombrar las categorías existentes y agregar nuevas. */
@Composable
fun CategoryEditorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    data class Row(val id: String, val label: String, val isNew: Boolean)

    val rows = remember {
        mutableStateListOf<Row>().apply {
            CategoriaStore.todas().forEach { add(Row(it.id, it.label, isNew = false)) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = cardTitle,
                )
            }
            Text(
                text = "Editar categorías",
                style = MaterialTheme.typography.titleLarge,
                color = cardTitle,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Cambia el nombre de tus categorías o agrega una nueva.",
                style = MaterialTheme.typography.bodyMedium,
                color = smallText,
            )

            Spacer(Modifier.height(4.dp))

            rows.forEachIndexed { index, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = row.label,
                        onValueChange = { rows[index] = row.copy(label = it) },
                        label = { Text(if (row.isNew) "Nueva categoría" else "Categoría") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = miBovedaFieldColors(),
                    )
                    if (row.isNew) {
                        IconButton(onClick = { rows.removeAt(index) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Quitar",
                                tint = smallText,
                            )
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    rows.add(Row(id = "", label = "", isNew = true))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = bigScanButton)
                Spacer(Modifier.size(8.dp))
                Text("Agregar categoría", color = bigScanButton)
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    rows.forEach { row ->
                        if (row.isNew) {
                            if (row.label.isNotBlank()) CategoriaStore.add(context, row.label)
                        } else {
                            CategoriaStore.rename(context, row.id, row.label)
                        }
                    }
                    onBack()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = bigScanButton,
                    contentColor = white,
                ),
            ) {
                Text(
                    text = "Guardar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
