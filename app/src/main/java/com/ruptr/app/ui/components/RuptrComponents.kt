package com.ruptr.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ruptr.app.ui.theme.RuptrColor

val RuptrCardShape = RoundedCornerShape(18.dp)

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = RuptrColor.MutedText,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
fun FireRule(modifier: Modifier = Modifier, width: Dp = 40.dp) {
    Box(
        modifier = modifier
            .width(width)
            .height(2.dp)
            .background(RuptrColor.Fire),
    )
}

@Composable
fun RuptrPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 56.dp,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = RuptrColor.PrimaryButton,
            contentColor = RuptrColor.OnPrimaryButton,
            disabledContainerColor = RuptrColor.Dim,
            disabledContentColor = RuptrColor.MutedText,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun RuptrSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        color = RuptrColor.Raised,
        contentColor = RuptrColor.PrimaryText,
        border = BorderStroke(1.dp, RuptrColor.Dim),
        shape = RoundedCornerShape(16.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun RuptrCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val clickModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Surface(
        modifier = modifier.then(clickModifier),
        color = RuptrColor.Surface,
        contentColor = RuptrColor.PrimaryText,
        shape = RuptrCardShape,
        border = BorderStroke(1.dp, RuptrColor.Dim),
    ) {
        content()
    }
}

@Composable
fun ProtectionChip(letter: String, isActive: Boolean) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .defaultMinSize(minWidth = 24.dp)
            .background(if (isActive) RuptrColor.Win else RuptrColor.Fail, RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
fun StatusDot(isActive: Boolean, inactiveColor: Color? = null) {
    val color = if (isActive) RuptrColor.Win else inactiveColor ?: RuptrColor.Fail
    Box(
        modifier = Modifier
            .height(8.dp)
            .defaultMinSize(minWidth = 8.dp)
            .background(color, RoundedCornerShape(50)),
    )
}
