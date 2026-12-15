package com.longtake.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.longtake.data.VideoTag

@Composable
private fun VideoTag.color(): Color {
    val dark = LocalIsDark.current
    return when (this) {
        VideoTag.ESSAY -> if (dark) Color(0xFF8AB8EA) else Color(0xFF2B659E)
        VideoTag.DOCUMENTARY -> if (dark) Color(0xFFBFA2EC) else Color(0xFF6D48A8)
        VideoTag.STORY -> if (dark) Color(0xFFF09DBE) else Color(0xFFA93A68)
    }
}

@Composable
fun TagLabel(tag: VideoTag) {
    val color = tag.color()
    Text(
        tag.label, style = MaterialTheme.typography.labelSmall, color = color,
        modifier = Modifier.background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Pick one tag; tapping the picked one clears it. */
@Composable
fun TagPicker(selected: VideoTag?, onSelect: (VideoTag?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VideoTag.entries.forEach { tag ->
            val color = tag.color()
            FilterChip(
                selected = tag == selected,
                onClick = { onSelect(if (tag == selected) null else tag) },
                label = { Text(tag.label) },
                colors = FilterChipDefaults.filterChipColors(
                    labelColor = color, selectedLabelColor = color, selectedContainerColor = color.copy(alpha = 0.24f),
                ),
            )
        }
    }
}
