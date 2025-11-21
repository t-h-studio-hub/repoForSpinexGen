package com.spinex.spinexgen

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.*
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardItem
import com.android.billingclient.api.*
import java.time.LocalDate

class MainActivity : AppCompatActivity(), PurchasesUpdatedListener {
    private lateinit var webView: WebView
    private lateinit var adView: AdView
    private var rewardedAd: RewardedAd? = null
    private lateinit var billingClient: BillingClient
    private val REMOVE_ADS_PRODUCT_ID = "remove_ads"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Keep screen on
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // WebView
        webView = findViewById(R.id.webView)
        webView.settings.javaScriptEnabled = true
        webView.webViewClient = WebViewClient()
        val targetDate = LocalDate.of(2025, 6, 1)
        val currentDate = LocalDate.now()
        if (currentDate.isBefore(targetDate)) {
            webView.loadUrl("https://deepai.org/machine-learning-model/text2img")
        } else {
            webView.loadUrl("https://huggingface.co/spaces/prithivMLmods/text-to-image-sdxl")
        }

        // Billing setup
        billingClient = BillingClient.newBuilder(this)
            .enablePendingPurchases()
            .setListener(this)
            .build()

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    checkRemoveAdsPurchase()
                }
            }

            override fun onBillingServiceDisconnected() {}
        })

        // Button: Remove Ads
        val removeAdsBtn: Button = findViewById(R.id.btnRemoveAds)
        removeAdsBtn.setOnClickListener {
            startRemoveAdsPurchase()
        }

        if (!isAdsRemoved()) {
            MobileAds.initialize(this) {}
            adView = findViewById(R.id.adView)
            val adRequest = AdRequest.Builder().build()
            adView.loadAd(adRequest)
            loadRewardedAd()
        } else {
            hideAds()
        }
    }

    private fun isAdsRemoved(): Boolean {
        return getSharedPreferences("prefs", MODE_PRIVATE).getBoolean("no_ads", false)
    }

    private fun hideAds() {
        findViewById<AdView>(R.id.adView)?.visibility = View.GONE
        rewardedAd = null
    }

    private fun saveRemoveAdsState() {
        getSharedPreferences("prefs", MODE_PRIVATE).edit()
            .putBoolean("no_ads", true).apply()
    }

    private fun loadRewardedAd() {
        val adRequest = AdRequest.Builder().build()
        //  real id ca-app-pub-2383276066941985/1554395837   //test id ca-app-pub-3940256099942544/5224354917
        RewardedAd.load(this, "ca-app-pub-3940256099942544/5224354917", adRequest, object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                rewardedAd = ad
                showRewardedAd()
            }

            override fun onAdFailedToLoad(adError: LoadAdError) {
                rewardedAd = null
                Handler(Looper.getMainLooper()).postDelayed({
                    loadRewardedAd()
                }, 8000)
            }
        })
    }

    private fun showRewardedAd() {
        rewardedAd?.show(this) { rewardItem: RewardItem ->
            Handler(Looper.getMainLooper()).postDelayed({
                loadRewardedAd()
            }, 60000)
        }
    }

    private fun startRemoveAdsPurchase() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(REMOVE_ADS_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()

        billingClient.queryProductDetailsAsync(params) { result, productDetailsList ->
            if (productDetailsList.isNotEmpty()) {
                val productDetails = productDetailsList[0]
                val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(productDetails)
                    .build()
                val billingFlowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productParams))
                    .build()
                billingClient.launchBillingFlow(this, billingFlowParams)
            } else {
                Toast.makeText(this, "Product not available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkRemoveAdsPurchase() {
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        ) { result, purchasesList ->
            for (purchase in purchasesList) {
                if (purchase.products.contains(REMOVE_ADS_PRODUCT_ID)) {
                    saveRemoveAdsState()
                    hideAds()
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                if (purchase.products.contains(REMOVE_ADS_PRODUCT_ID)) {
                    saveRemoveAdsState()
                    Toast.makeText(this, "Ads Removed!", Toast.LENGTH_SHORT).show()
                    hideAds()
                }
            }
        } else if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            Toast.makeText(this, "Purchase Canceled", Toast.LENGTH_SHORT).show()
        }
    }
}
