package com.harrycodess.pills.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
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
    private val consentRequested = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Called from MainActivity.onCreate; the consent check runs once per app launch, not on every rotation. */
    fun gatherConsentAndInitialize(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        // Consent from an earlier session lets ads start without waiting for the update.
        if (consent.canRequestAds()) initialize(activity)
        if (!consentRequested.compareAndSet(false, true)) return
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
            withContext(Dispatchers.Main) { _ready.value = true }
            // No interstitial preload here: it is loaded when the user opens the add/edit screen,
            // the only place it can be shown. Loading on every launch made requests that were
            // never shown and expired.
        }
    }
}

/**
 * One interstitial, shown after saving a medication and at most once every [MIN_GAP_MS].
 *
 * Requests are kept to what can actually be shown: one load when the edit screen opens, never
 * while one is loading or ready, a cool-down after a failed load, and a fresh load only once a
 * loaded ad is close to expiring.
 */
object Interstitials {
    private const val TAG = "Interstitials"
    private const val MIN_GAP_MS = 3 * 60_000L
    private const val FAILURE_COOLDOWN_MS = 5 * 60_000L
    /** Google keeps a loaded interstitial for about an hour; refresh a little before that. */
    private const val AD_TTL_MS = 55 * 60_000L

    private var ad: InterstitialAd? = null
    private var loadedAt = 0L
    private var loading = false
    private var lastFailedAt = 0L
    private var lastShownAt = 0L

    private fun now() = SystemClock.elapsedRealtime()

    private fun hasFreshAd() = ad != null && now() - loadedAt < AD_TTL_MS

    /** Loads an ad if none is ready. Call when the user reaches a screen where one may be shown. */
    fun preload(context: Context) {
        if (!Ads.ready.value || loading || hasFreshAd()) return
        if (lastFailedAt != 0L && now() - lastFailedAt < FAILURE_COOLDOWN_MS) return
        ad = null
        loading = true
        InterstitialAd.load(
            context.applicationContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    ad = loaded
                    loadedAt = now()
                    loading = false
                    lastFailedAt = 0L
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial failed: code=${error.code} ${error.message}")
                    loading = false
                    lastFailedAt = now()
                }
            },
        )
    }

    /**
     * Shows the ad if one is ready and the gap has passed, then calls [onDone] either way.
     * Never starts a load itself: the next load happens the next time the edit screen opens.
     */
    fun showIfReady(activity: Activity, onDone: () -> Unit = {}) {
        val current = ad
        val now = now()
        if (current == null || !hasFreshAd() || (lastShownAt != 0L && now - lastShownAt < MIN_GAP_MS)) {
            onDone()
            return
        }
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = onDone()

            override fun onAdFailedToShowFullScreenContent(error: AdError) = onDone()
        }
        ad = null
        lastShownAt = now
        current.show(activity)
    }
}
