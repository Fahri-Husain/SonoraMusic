package com.fahrii.musicapp.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun rememberSleepRemainingMin(endAt: Long): Int {
    val nowMs by produceState(System.currentTimeMillis(), endAt) {
        while (true) {
            value = System.currentTimeMillis()
            delay(15_000)
        }
    }
    return if (endAt > nowMs) ((endAt - nowMs + 59_999L) / 60_000L).toInt() else 0
}

@Composable
fun SleepTimerDialog(remainingMin: Int, onSet: (Int) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current

    fun choose(minutes: Int, message: String) {
        onSet(minutes)
        onDismiss()
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Timer tidur") },
        text = {
            Column {
                Text(
                    text = "Musik berhenti otomatis setelah waktu yang dipilih.",
                    fontSize = 13.sp,
                    color = Sonora.TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    Text(
                        text = "$minutes menit",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { choose(minutes, "Musik berhenti dalam $minutes menit") }
                            .padding(horizontal = 4.dp, vertical = 12.dp)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            Row {
                if (remainingMin > 0) {
                    TextButton(onClick = { choose(0, "Timer tidur dimatikan") }) { Text("Matikan timer") }
                }
                TextButton(onClick = onDismiss) { Text("Tutup") }
            }
        }
    )
}
