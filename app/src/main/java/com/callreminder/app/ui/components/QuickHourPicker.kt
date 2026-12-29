package com.callreminder.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callreminder.app.util.TimeFormatter
import kotlin.math.roundToInt

private val QuickHourRow1 = listOf(1, 2, 3, 4)
private val QuickHourRow2 = listOf(6, 8, 12, 24)

@Composable
fun QuickHourPicker(
    modifier: Modifier = Modifier,
    showSliderConfirmButton: Boolean = true,
    onSelectHours: (Int) -> Unit
) {
    var sliderValue by remember { mutableFloatStateOf(2f) }
    val selectedHours = sliderValue.roundToInt().coerceIn(1, 24)
    val previewMillis = System.currentTimeMillis() + selectedHours * 3_600_000L

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickHourRow1.forEach { hours ->
                OneTapHourTile(
                    hours = hours,
                    selected = selectedHours == hours,
                    onClick = { onSelectHours(hours) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickHourRow2.forEach { hours ->
                OneTapHourTile(
                    hours = hours,
                    selected = selectedHours == hours,
                    onClick = { onSelectHours(hours) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Custom: $selectedHours ${if (selectedHours == 1) "hour" else "hours"}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = TimeFormatter.formatDateTime(previewMillis),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }

        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            valueRange = 1f..24f,
            steps = 22,
            modifier = Modifier.fillMaxWidth()
        )

        if (showSliderConfirmButton) {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = { onSelectHours(selectedHours) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text(
                    text = "Remind in $selectedHours ${if (selectedHours == 1) "hour" else "hours"}",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OneTapHourTile(
    hours: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${hours}h",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
fun CompactHourChipsRow(
    selectedHours: Int?,
    onSelectHours: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickHourRow1.forEach { h ->
                OneTapHourTile(
                    hours = h,
                    selected = selectedHours == h,
                    onClick = { onSelectHours(h) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickHourRow2.forEach { h ->
                OneTapHourTile(
                    hours = h,
                    selected = selectedHours == h,
                    onClick = { onSelectHours(h) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
