package com.hardysaint.webclaw.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hardysaint.webclaw.R
import com.hardysaint.webclaw.ui.theme.ClawCyan
import com.hardysaint.webclaw.ui.theme.ClawIndigo

@Composable
fun WebClawBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_webclaw_mark),
            contentDescription = "WebClaw logo",
            modifier = Modifier.size(size * 0.92f)
        )
    }
}

@Composable
fun WebClawWordmark(
    modifier: Modifier = Modifier,
    iconSize: Dp = 30.dp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        WebClawBrandMark(size = iconSize)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)) {
                    append("Web")
                }
                withStyle(
                    SpanStyle(
                        brush = Brush.horizontalGradient(listOf(ClawCyan, ClawIndigo)),
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append("Claw")
                }
            },
            fontSize = 20.sp,
            letterSpacing = (-0.4).sp
        )
    }
}
