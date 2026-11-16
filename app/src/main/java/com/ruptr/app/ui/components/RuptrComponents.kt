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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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

val RuptrCardShape = RoundedCornerShape(22.dp)

/** Buttons are full pills: the softest shape for the thing a thumb reaches for under stress. */
private val RuptrButtonShape = RoundedCornerShape(50)

private val KEEP_UPPERCASE = setOf("RUPTR", "DNS", "VPN", "PM", "AM", "OK")
private val WORD = Regex("[A-Za-z]+")

/**
 * Shouted labels raise the temperature of a screen that exists to lower it. Text written in all
 * capitals is shown in sentence case; anything already mixed-case is left exactly as written.
 */
fun String.calmCase(): String {
    if (any(Char::isLowerCase) || none(Char::isUpperCase)) return this
    val lowered = WORD.replace(this) { match ->
        if (match.value in KEEP_UPPERCASE) match.value else match.value.lowercase()
    }
    val first = lowered.indexOfFirst(Char::isLetter)
    return if (first < 0) lowered else lowered.replaceRange(first, first + 1, lowered[first].uppercase())
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.calmCase(),
        modifier = modifier,
        color = RuptrColor.MutedText,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
fun FireRule(modifier: Modifier = Modifier, width: Dp = 40.dp) {
    Box(
        modifier = modifier
            .width(width)
            .height(3.dp)
            .background(RuptrColor.Fire, RoundedCornerShape(50)),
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
        shape = RuptrButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = RuptrColor.PrimaryButton,
            contentColor = RuptrColor.OnPrimaryButton,
            disabledContainerColor = RuptrColor.Raised,
            disabledContentColor = RuptrColor.MutedText,
        ),
    ) {
        Text(
            text = text.calmCase(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The one warm button in the app. It is reserved for "I feel an urge", so the color that marks
 * earned progress is also the color of asking for help.
 */
@Composable
fun RuptrUrgeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
        shape = RuptrButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = RuptrColor.Sun,
            contentColor = RuptrColor.OnSun,
        ),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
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
            .clip(RuptrButtonShape)
            .clickable(onClick = onClick),
        color = RuptrColor.Raised,
        contentColor = RuptrColor.PrimaryText,
        shape = RuptrButtonShape,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text.calmCase(),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Cards separate from the page by tone alone; no outline, so a screen of them stays quiet. */
@Composable
fun RuptrCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val clickModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier.clip(RuptrCardShape).clickable(onClick = onClick)
    }
    Surface(
        modifier = modifier.then(clickModifier),
        color = RuptrColor.Surface,
        contentColor = RuptrColor.PrimaryText,
        shape = RuptrCardShape,
    ) {
        content()
    }
}

@Composable
fun ProtectionChip(letter: String, isActive: Boolean) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .background(if (isActive) RuptrColor.Win else RuptrColor.Raised, CircleShape)
            .then(if (isActive) Modifier else Modifier.border(1.5.dp, RuptrColor.Warning, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            color = if (isActive) RuptrColor.OnAccent else RuptrColor.Warning,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
fun StatusDot(isActive: Boolean, inactiveColor: Color? = null) {
    val color = if (isActive) RuptrColor.Win else inactiveColor ?: RuptrColor.Fail
    Box(
        modifier = Modifier
            .size(10.dp)
            .background(color, CircleShape),
    )
}
