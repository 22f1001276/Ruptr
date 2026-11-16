package com.ruptr.app.ui.blockmode

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ruptr.app.MainActivity
import com.ruptr.app.services.BlockModePreferences
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import com.ruptr.app.ui.theme.RuptrTheme

/** Accessibility launches this calm barrier whenever Block Mode sees an unapproved app. */
class BlockModeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = returnHome()
        })
        setContent {
            RuptrTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(RuptrColor.Void)
                        .padding(horizontal = 24.dp, vertical = 44.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        SectionLabel("Block mode")
                        Text(
                            text = "Stay with\nyour chosen tools.",
                            modifier = Modifier.padding(top = 14.dp),
                            color = RuptrColor.PrimaryText,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Text(
                            text = "This app is outside your allow list. Block Mode is protecting the decision you made while calm.",
                            modifier = Modifier.padding(top = 16.dp),
                            color = RuptrColor.MutedText,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Column {
                        RuptrPrimaryButton(
                            text = "Return home",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = ::returnHome,
                        )
                        Spacer(Modifier.height(12.dp))
                        RuptrSecondaryButton(
                            text = "Open RUPTR",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                startActivity(Intent(this@BlockModeActivity, MainActivity::class.java))
                                finish()
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Do not leave a stale barrier visible after the user ends Block Mode from RUPTR.
        if (!BlockModePreferences.isEnabled(this)) returnHome()
    }

    private fun returnHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, BlockModeActivity::class.java)
            // The barrier must never become the launcher task for RUPTR. A separate, no-history
            // task disappears as soon as the user returns home or opens RUPTR from the drawer.
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_NO_HISTORY,
            )
    }
}
