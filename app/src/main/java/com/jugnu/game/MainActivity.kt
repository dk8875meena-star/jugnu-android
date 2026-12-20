package com.jugnu.game

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var rewardedAd: RewardedAd? = null
    private var isLoadingAd = false

    // Google's official TEST rewarded ad unit. Replace with your live unit only after testing.
    private val rewardedTestAdUnitId = "ca-app-pub-3940256099942544/5224354917"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = false
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return url == null || !url.startsWith("file:///android_asset/")
            }
        }
        webView.addJavascriptInterface(AdBridge(), "Android")
        setContentView(webView)

        MobileAds.initialize(this) {
            loadRewardedAd()
        }
        webView.loadUrl("file:///android_asset/index.html")
    }

    private fun loadRewardedAd() {
        if (isLoadingAd || rewardedAd != null) return
        isLoadingAd = true
        RewardedAd.load(
            this,
            rewardedTestAdUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isLoadingAd = false
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingAd = false
                    rewardedAd = null
                }
            }
        )
    }

    private inner class AdBridge {
        @JavascriptInterface
        fun showRewardedAd() {
            runOnUiThread {
                val ad = rewardedAd
                if (ad == null) {
                    callJs("window.onAdFailed('Ad abhi ready nahi hai. Internet check karke dobara koshish karo.')")
                    loadRewardedAd()
                    return@runOnUiThread
                }
                rewardedAd = null
                var earned = false
                ad.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        if (!earned) callJs("window.onAdClosedWithoutReward()")
                        loadRewardedAd()
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        callJs("window.onAdFailed('Ad dikhane mein dikkat aayi. Dobara koshish karo.')")
                        loadRewardedAd()
                    }
                }
                ad.show(this@MainActivity) {
                    earned = true
                    callJs("window.onAdRewarded()")
                }
            }
        }
    }

    private fun callJs(script: String) {
        runOnUiThread { if (::webView.isInitialized) webView.evaluateJavascript(script, null) }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized) {
            webView.evaluateJavascript("if(window.G && !G.over){ /* game remains active */ }", null)
        }
        super.onBackPressed()
    }
}
