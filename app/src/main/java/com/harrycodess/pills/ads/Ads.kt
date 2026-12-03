package com.harrycodess.pills.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.harrycodess.pills.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdMob setup. Asks for consent first where the law requires it (EEA/UK, via Google's
 * consent form), then starts the SDK. Ads are only requested once [ready] is true.
 */
object Ads {
    private val started = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    fun gatherConsentAndInitialize(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (consent.canRequestAds()) initialize(activity)
                }
            },
            { if (consent.canRequestAds()) initialize(activity) },
        )
        // Consent from an earlier session lets ads start without waiting for the update.
        if (consent.canRequestAds()) initialize(activity)
    }

    fun privacyOptionsRequired(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) =
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }

    private fun initialize(activity: Activity) {
        if (!started.compareAndSet(false, true)) return
        val appContext = activity.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(appContext) {}
            withContext(Dispatchers.Main) {
                _ready.value = true
                Interstitials.preload(appContext)
            }
        }
    }
}

/** One preloaded interstitial, shown at natural breaks and at most once every two minutes. */
object Interstitials {
    private const val MIN_GAP_MS = 2 * 60_000L

    private var ad: InterstitialAd? = null
    private var loading = false
    private var lastShownAt = 0L

    fun preload(context: Context) {
        if (!Ads.ready.value || ad != null || loading) return
        loading = true
        InterstitialAd.load(
            context.applicationContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    ad = loaded
                    loading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                }
            },
        )
    }

    /** Shows the ad if one is ready and the gap has passed, then calls [onDone] either way. */
    fun showIfReady(activity: Activity, onDone: () -> Unit = {}) {
        val current = ad
        val now = SystemClock.elapsedRealtime()
        if (current == null || (lastShownAt != 0L && now - lastShownAt < MIN_GAP_MS)) {
            preload(activity)
            onDone()
            return
        }
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preload(activity)
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                preload(activity)
                onDone()
            }
        }
        ad = null
        lastShownAt = now
        current.show(activity)
    }
}
