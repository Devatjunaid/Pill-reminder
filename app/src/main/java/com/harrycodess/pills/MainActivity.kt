package com.harrycodess.pills

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.harrycodess.pills.ads.Ads
import com.harrycodess.pills.ui.PillsRoot
import com.harrycodess.pills.ui.theme.PillsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PillsTheme {
                PillsRoot()
            }
        }
        Ads.gatherConsentAndInitialize(this)
    }
}
