package com.ruptr.app.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.theme.RuptrColor

@Composable
fun StreakResetScreen(onStartAgain: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "STREAK RESET\nTO 0",
            color = RuptrColor.Fail,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .padding(top = 20.dp)
                .height(2.dp)
                .fillMaxWidth(0.12f)
                .background(RuptrColor.Dim),
        )
        Text(
            text = "That's the data. Now let it go.\nWinning starts in the next\n2 minutes, not before.",
            modifier = Modifier.padding(top = 24.dp),
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        RuptrPrimaryButton(text = "START AGAIN →", onClick = onStartAgain)
    }
}
