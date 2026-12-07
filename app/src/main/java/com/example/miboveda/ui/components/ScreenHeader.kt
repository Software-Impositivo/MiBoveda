package com.example.miboveda.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText

/** Encabezado común de las pantallas principales: título + descripción corta. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(top = 16.dp, bottom = 12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = cardTitle,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = smallText,
        )
    }
}
