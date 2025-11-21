package com.spinex.spinexgen
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.AdView
import java.time.LocalDate

import com.google.android.gms.ads.*
import com.google.android.gms.ads.rewarded.RewardItem
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var adView: AdView
    private var rewardedAd: RewardedAd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Prevent screen from turning off
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // WebView
        webView = findViewById(R.id.webView)
        webView.settings.javaScriptEnabled = true
        webView.webViewClient = WebViewClient()
        val targetDate = LocalDate.of(2025, 5, 29)
        val currentDate = LocalDate.now()

        // Load the appropriate URL
        if (currentDate.isBefore(targetDate)) {
            webView.loadUrl("https://deepai.org/machine-learning-model/text2img")  // Replace with your first link
        } else {
            webView.loadUrl("https://huggingface.co/spaces/prithivMLmods/text-to-image-sdxl")  // Replace with your second link
        }

        // Initialize Mobile Ads SDK
        MobileAds.initialize(this) {}

        // Load banner ad
        adView = findViewById(R.id.adView)
        val adRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)

        loadRewardedAd()

    }
    private fun loadRewardedAd() {
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            this,
            "ca-app-pub-2383276066941985/1554395837", // Use your real ad unit later
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    showRewardedAd()
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    rewardedAd = null
                    // Wait few seconds, then try to show ad
                    Handler(Looper.getMainLooper()).postDelayed({
                        loadRewardedAd()
                    },8000)
                }
            }
        )
    }
    private fun showRewardedAd() {
        if (rewardedAd != null) {
            rewardedAd?.show(this) { rewardItem ->
                val rewardAmount = rewardItem.amount
                val rewardType = rewardItem.type
                // Give the user their reward here
                //Toast.makeText(this, "User earned reward: $rewardAmount $rewardType", Toast.LENGTH_SHORT).show()
                // Wait 30 seconds, then try to show ad
                Handler(Looper.getMainLooper()).postDelayed({
                    loadRewardedAd()
                },60000)
            }
        } else {
            //Toast.makeText(this, "Ad not loaded yet", Toast.LENGTH_SHORT).show()
        }
    }

}