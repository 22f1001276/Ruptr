package com.ruptr.app.ui.monetization

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds

object AdManager {
    fun initialize(context: Context) {
        MobileAds.initialize(context)
    }
}

@Composable
fun RuptrBannerAd(modifier: Modifier = Modifier) {
    // Note: This uses a test ad unit ID.
    // Replace with a real unit ID in production!
    val testAdUnitId = "ca-app-pub-3940256099942544/6300978111"
    
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = testAdUnitId
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}
