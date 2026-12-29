package com.callreminder.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val AvatarPalette = listOf(
    Color(0xFF1D4ED8), // Blue
    Color(0xFF0F766E), // Teal
    Color(0xFF7C3AED), // Violet
    Color(0xFFBE185D), // Pink
    Color(0xFFC2410C), // Orange
    Color(0xFF047857), // Emerald
    Color(0xFF4338CA), // Indigo
    Color(0xFFB45309)  // Amber
)

@Composable
fun ContactAvatar(
    initials: String,
    seedKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    fontSize: TextUnit = 16.sp
) {
    val bgColor = remember(seedKey) {
        AvatarPalette[abs(seedKey.hashCode()) % AvatarPalette.size]
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifBlank { "?" },
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    }
}
