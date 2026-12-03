package com.harrycodess.pills.ads

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.harrycodess.pills.BuildConfig

private const val TAG = "BannerAd"

/**
 * Manual requests are rare on purpose. After the first ad loads, the SDK refreshes the banner on
 * the interval set in the AdMob console; extra requests on top of that only add unfilled
 * requests and lower the match rate.
 *
 * The old code retried every 10-60 s for as long as AdMob had no ad (an endless loop of
 * unfilled requests) and destroyed and re-requested the banner every time the user opened
 * the add/edit screen.
 */
private const val MIN_GAP_MS = 30_000L

/** Waits before the manual retries after a failed request; after these, only the SDK's own refresh. */
private val RETRY_DELAYS_MS = longArrayOf(60_000L, 180_000L)

/** Shared by every banner instance so a recreated banner (rotation) doesn't request right away. */
private object BannerThrottle {
    var lastRequestAt = 0L
    var failedRetries = 0
}

/**
 * Anchored adaptive banner. Takes no space until the ads SDK is ready.
 *
 * Keep it composed across screens so the AdView isn't recreated (each new AdView is a new
 * request). Pass [visible] = false to hide it: it collapses and is paused, so it makes no
 * requests and no refreshes while hidden.
 */
@Composable
fun BannerAd(visible: Boolean, modifier: Modifier = Modifier) {
    val ready by Ads.ready.collectAsStateWithLifecycle()
    if (!ready) return
    val isVisible by rememberUpdatedState(visible)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val widthDp = maxWidth.value.toInt()
        val adSize = remember(widthDp) {
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
        }
        val handler = remember { Handler(Looper.getMainLooper()) }
        val adView = remember(adSize) {
            AdView(context).apply {
                setAdSize(adSize)
                adUnitId = BuildConfig.ADMOB_BANNER_ID
            }
        }

        val controller = remember(adView) { BannerController() }

        DisposableEffect(adView, lifecycleOwner) {
            var pending: Runnable? = null
            var hasLoadedOnce = false

            fun active() = isVisible && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

            /** Paused while in the background or hidden: the SDK then makes no refresh requests. */
            fun syncPaused() {
                val shouldRun = active()
                if (shouldRun == controller.running) return
                controller.running = shouldRun
                if (shouldRun) adView.resume() else adView.pause()
            }

            fun load() {
                // Never request in the background or while hidden; wait until it's on screen again.
                if (!active()) {
                    controller.loadWhenActive = true
                    return
                }
                BannerThrottle.lastRequestAt = SystemClock.elapsedRealtime()
                adView.loadAd(AdRequest.Builder().build())
            }

            fun loadAfter(delayMs: Long) {
                pending?.let(handler::removeCallbacks)
                pending = Runnable { load() }.also { handler.postDelayed(it, delayMs) }
            }

            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    hasLoadedOnce = true
                    BannerThrottle.failedRetries = 0
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Banner failed: code=${error.code} ${error.message}")
                    // Wrong IDs can't be fixed by retrying, and once an ad has loaded the SDK's own
                    // refresh keeps trying, so a manual retry would double the requests.
                    if (error.code == AdRequest.ERROR_CODE_INVALID_REQUEST || hasLoadedOnce) return
                    val retry = BannerThrottle.failedRetries
                    if (retry >= RETRY_DELAYS_MS.size) return
                    BannerThrottle.failedRetries = retry + 1
                    loadAfter(RETRY_DELAYS_MS[retry])
                }
            }

            // First request for this banner: respect the gap since the previous one.
            val sinceLast = SystemClock.elapsedRealtime() - BannerThrottle.lastRequestAt
            loadAfter((MIN_GAP_MS - sinceLast).coerceAtLeast(0L))

            controller.onActiveChanged = {
                syncPaused()
                if (active() && controller.loadWhenActive) {
                    controller.loadWhenActive = false
                    load()
                }
            }

            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_PAUSE) {
                    controller.onActiveChanged()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)

            onDispose {
                controller.onActiveChanged = {}
                pending?.let(handler::removeCallbacks)
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        LaunchedEffect(visible, controller) { controller.onActiveChanged() }

        key(adView) {
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth().height(if (visible) adSize.height.dp else 0.dp),
            )
        }
    }
}

private class BannerController {
    /** True while the AdView is resumed. A new AdView starts out running. */
    var running = true
    var loadWhenActive = false
    var onActiveChanged: () -> Unit = {}
}
