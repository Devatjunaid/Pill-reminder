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
import androidx.compose.runtime.remember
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

/** Minimum gap between any two banner requests, and the first wait after a failure. */
private const val MIN_GAP_MS = 10_000L

/** Longest wait between retries when AdMob keeps returning no ad. */
private const val MAX_RETRY_MS = 60_000L

/**
 * Shared by every banner instance, so leaving a tab screen and coming back
 * doesn't fire a fresh request each time.
 */
private object BannerThrottle {
    var lastRequestAt = 0L
    var lastFailed = false
    var retryDelay = MIN_GAP_MS
}

/** Anchored adaptive banner. Takes no space until the ads SDK is ready. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val ready by Ads.ready.collectAsStateWithLifecycle()
    if (!ready) return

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

        DisposableEffect(adView, lifecycleOwner) {
            var pendingRetry: Runnable? = null
            var loadWhenResumed = false

            fun load() {
                // Never request while the app is in the background; wait until it's visible again.
                if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    loadWhenResumed = true
                    return
                }
                BannerThrottle.lastRequestAt = SystemClock.elapsedRealtime()
                adView.loadAd(AdRequest.Builder().build())
            }

            fun loadAfter(delayMs: Long) {
                pendingRetry?.let(handler::removeCallbacks)
                pendingRetry = Runnable { load() }.also { handler.postDelayed(it, delayMs) }
            }

            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    BannerThrottle.lastFailed = false
                    BannerThrottle.retryDelay = MIN_GAP_MS
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Banner failed: code=${error.code} ${error.message}")
                    BannerThrottle.lastFailed = true
                    // Code 1 means wrong or mismatched IDs: retrying can't fix it.
                    if (error.code == AdRequest.ERROR_CODE_INVALID_REQUEST) return
                    loadAfter(BannerThrottle.retryDelay)
                    // 10 s, 20 s, 40 s, then every 60 s while AdMob has no ad to give.
                    BannerThrottle.retryDelay = (BannerThrottle.retryDelay * 2).coerceAtMost(MAX_RETRY_MS)
                }
            }

            // First request for this banner: respect the gap since the previous request.
            val sinceLast = SystemClock.elapsedRealtime() - BannerThrottle.lastRequestAt
            val gap = if (BannerThrottle.lastFailed) BannerThrottle.retryDelay else MIN_GAP_MS
            loadAfter((gap - sinceLast).coerceAtLeast(0L))

            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        adView.resume()
                        if (loadWhenResumed) {
                            loadWhenResumed = false
                            load()
                        }
                    }
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)

            onDispose {
                pendingRetry?.let(handler::removeCallbacks)
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        key(adView) {
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth().height(adSize.height.dp),
            )
        }
    }
}