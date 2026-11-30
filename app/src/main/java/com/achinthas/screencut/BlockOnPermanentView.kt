package com.achinthas.screencut

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BlockOnPermanentView(selectedApps: List<InstalledApp> ){

    val firstApp = selectedApps.firstOrNull()
    val descriptionText = when (selectedApps.size) {
        0 -> "Select at least one app to block permanently."
        1 -> "${firstApp?.name} will be permanently blocked and cannot be opened."
        else -> "${firstApp?.name} and + ${selectedApps.size - 1} more will be permanently blocked and cannot be opened."
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),

        ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Block Permanent",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 26.sp
            )
            Text(
                text = descriptionText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 22.sp
            )
        }
    }
}