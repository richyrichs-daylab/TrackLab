package com.example.audiomix.ui

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Platzhalter, bis die echten Grafiken (PNG) eingebaut sind. */
@Composable
fun PlaceholderButton(label: String, size: Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0xFFE8607A),
            fontSize = (size.value * 0.6f).sp,
            fontWeight = FontWeight.Black
        )
    }
}

/** Platzhalter für Textbuttons wie "ex." und "100 bpm". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PillButton(text: String, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Immer einzeilig: passt der Text nicht, wird er kleiner
        var size by remember(text) { mutableStateOf(18f) }
        Text(
            text = text,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && size > 10f) size -= 1f },
            color = Color(0xFFE8607A),
            fontSize = size.sp,
            fontWeight = FontWeight.Black
        )
    }
}
