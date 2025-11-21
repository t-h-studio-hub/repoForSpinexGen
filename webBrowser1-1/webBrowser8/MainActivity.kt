package com.spinex.spinexgen

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.os.Message
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardItem
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.AdView
import com.android.billingclient.api.*
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class MainActivity : AppCompatActivity() {
    private lateinit var webView1: WebView
    private lateinit var webView2: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val FILE_CHOOSER_REQUEST_CODE = 1

    private var rewardedAd: RewardedAd? = null
    private var adsRemoved = false
    private lateinit var billingClient: BillingClient

    private var rewardHandler: Handler? = null
    private var rewardRunnable: Runnable? = null
    private lateinit var adPopup: View
    private lateinit var btnWatchAd: Button
    private lateinit var btnClosePopup: Button


    private fun isAdsRemoved(): Boolean {
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        return prefs.getBoolean("ads_removed", false)
    }

    private fun setAdsRemoved(value: Boolean) {
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        prefs.edit().putBoolean("ads_removed", value).apply()
    }

    private fun loadBannerAd() {
        val adView = findViewById<AdView>(R.id.adView)
        val adRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)
    }

    private fun loadRewardedAd() {
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(this, "ca-app-pub-2383276066941985/1554395837", adRequest,//ca-app-pub-3940256099942544/5224354917
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    rewardedAd = null
                }
            })
    }

    private fun startRewardedAdTimer() {
        rewardHandler = Handler()
        rewardRunnable = object : Runnable {
            override fun run() {
                if (!adsRemoved) {
                    // Show popup instead of showing ad directly
                    adPopup.visibility = View.VISIBLE
                }
                rewardHandler?.postDelayed(this, 360000) // show popup every 6min
            }
        }
        rewardHandler?.postDelayed(rewardRunnable!!, 360000)
    }


    private fun disableAllAds() {
        // Stop banner ad
        val adView = findViewById<AdView>(R.id.adView)
        adView.visibility = View.GONE

        // Stop rewarded ad timer
        rewardHandler?.removeCallbacks(rewardRunnable!!)
        rewardHandler = null
        rewardRunnable = null

        // Clear rewarded ad
        rewardedAd = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val progressBar: ProgressBar = findViewById(R.id.progressBar)
        val removeAdsBtn: Button = findViewById(R.id.btnRemoveAds)
        val loadingScreen: View = findViewById(R.id.loadingScreen)
        val loadingImagesPager: ViewPager2 = findViewById(R.id.loadingImagesPager)

        webView1 = findViewById(R.id.webView1)
        webView2 = findViewById(R.id.webView2)

        adsRemoved = isAdsRemoved()
        if (adsRemoved) {
            disableAllAds()
            removeAdsBtn.visibility = View.GONE
        }

        // Initialize Ads
        MobileAds.initialize(this) {}
        if (!adsRemoved) loadBannerAd()
        if (!adsRemoved) loadRewardedAd()
        //if (!adsRemoved) startRewardedAdTimer() // comment this line when build

        // Billing
        billingClient = BillingClient.newBuilder(this)
            .enablePendingPurchases()
            .setListener { billingResult, purchases ->
                purchases?.forEach {
                    if (it.products.contains("remove_ads")) {
                        setAdsRemoved(true)
                        adsRemoved = true
                        disableAllAds()
                        removeAdsBtn.visibility = View.GONE
                        adPopup.visibility = View.GONE
                        Toast.makeText(this, "Ads removed!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .build()

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    billingClient.queryPurchasesAsync(
                        QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
                    ) { _, purchases ->
                        purchases.forEach {
                            if (it.products.contains("remove_ads")) {
                                setAdsRemoved(true)
                                adsRemoved = true
                            }
                        }
                    }
                }
            }
            override fun onBillingServiceDisconnected() {}
        })

        fun startRemoveAdsPurchase() {
            billingClient.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder()
                    .setProductList(
                        listOf(
                            QueryProductDetailsParams.Product.newBuilder()
                                .setProductId("remove_ads")
                                .setProductType(BillingClient.ProductType.INAPP)
                                .build()
                        )
                    )
                    .build()
            ) { result, detailsList ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK && detailsList.isNotEmpty()) {
                    val productDetails = detailsList[0]
                    val flowParams = BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(
                            listOf(
                                BillingFlowParams.ProductDetailsParams.newBuilder()
                                    .setProductDetails(productDetails)
                                    .build()
                            )
                        )
                        .build()
                    billingClient.launchBillingFlow(this, flowParams)
                } else {
                    Toast.makeText(this, "Unable to load product", Toast.LENGTH_SHORT).show()
                }
            }
        }


        removeAdsBtn.setOnClickListener {
            startRemoveAdsPurchase()
        }

        // WebViews setup
        listOf(webView1, webView2).forEach { webView ->
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.setSupportMultipleWindows(true)
        }
        webView2.settings.allowFileAccess = true
        webView2.settings.allowContentAccess = true
        webView2.settings.javaScriptCanOpenWindowsAutomatically = true

        // Loading screen with sliding images
        webView1.visibility = View.GONE
        webView2.visibility = View.GONE
        loadingScreen.visibility = View.VISIBLE

        val imageList = listOf(R.drawable.enhance, R.drawable.prompt, R.drawable.swap, R.drawable.vary, R.drawable.consist) // your images
        loadingImagesPager.adapter = LoadingImagesAdapter(imageList)

        val imageHandler = Handler()
        val imageRunnable = object : Runnable {
            var index = 0
            override fun run() {
                index = (index + 1) % imageList.size
                loadingImagesPager.currentItem = index
                imageHandler.postDelayed(this, 3000)
            }
        }
        imageHandler.post(imageRunnable)

        // Progress bar animation
        val updateInterval = 50L
        val totalDuration = 20000L
        val steps = (totalDuration / updateInterval).toInt()
        var progress = 0
        val handler = Handler()
        val runnable = object : Runnable {
            override fun run() {
                progress++
                progressBar.progress = (progress * 100 / steps)
                if (progress < steps) handler.postDelayed(this, updateInterval)
            }
        }
        handler.post(runnable)

         fun hideLoadingScreen() {
            val loadingScreen: View = findViewById(R.id.loadingScreen)
            loadingScreen.visibility = View.GONE
            webView1.visibility = View.VISIBLE
        }


        fun switchTo(webView: WebView) {
            webView1.visibility = if (webView == webView1) View.VISIBLE else View.GONE
            webView2.visibility = if (webView == webView2) View.VISIBLE else View.GONE
        }

        // WebView clients
        webView1.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                webView1.postDelayed({
                    webView1.evaluateJavascript(
                        """
            (function() {
                var signInLink = document.querySelector('a[aria-label="Sign in"]');
                if (signInLink) {
                    signInLink.click();
                    true;  // return value indicates success
                } else {
                    false; // no button found
                }
            })();
            """.trimIndent()
                    ) { result ->
                        // result is "true" if the click happened, "false" otherwise
                        if (result == "true") {
                            hideLoadingScreen()
                        } else {
                            // fallback: hide after 3-5 seconds if the button is not found
                            webView1.postDelayed({ hideLoadingScreen() }, 5000)
                        }
                    }
                }, 1000)
            }

        }

        webView1.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                val tempWebView = WebView(this@MainActivity)
                tempWebView.settings.javaScriptEnabled = true
                tempWebView.settings.domStorageEnabled = true
                tempWebView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        url?.let {
                            webView2.loadUrl(it)
                            switchTo(webView2)
                            // Start rewarded timer only when user enters WebView2
                            if (!adsRemoved) {
                                startRewardedAdTimer()
                            }
                        }
                    }
                }
                val transport = resultMsg?.obj as WebView.WebViewTransport
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        webView2.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: FileChooserParams): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                val intent = fileChooserParams.createIntent()
                return try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST_CODE)
                    true
                } catch (e: ActivityNotFoundException) {
                    this@MainActivity.filePathCallback = null
                    Toast.makeText(this@MainActivity, "File chooser not supported", Toast.LENGTH_LONG).show()
                    false
                }
            }
        }

        webView2.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url))
            request.setMimeType(mimeType)
            request.addRequestHeader("User-Agent", userAgent)
            request.setDescription("Downloading file...")
            request.setTitle(fileName)
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, fileName)
            val dm = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(applicationContext, "Downloading file...", Toast.LENGTH_LONG).show()
        }

        if (savedInstanceState != null) {
            webView1.restoreState(savedInstanceState)
        } else {
            val jsonUrl = "https://raw.githubusercontent.com/t-h-studio-hub/web-config/refs/heads/main/config.json"
            val requestQueue = Volley.newRequestQueue(this)
            val jsonRequest = JsonObjectRequest(
                jsonUrl, null,
                { response ->
                    val webpageUrl = response.getString("url")
                    webView1.loadUrl(webpageUrl)
                },
                { error -> Toast.makeText(this, "Error loading config", Toast.LENGTH_SHORT).show() }
            )
            requestQueue.add(jsonRequest)
        }
        adPopup = findViewById(R.id.adPopup)
        btnWatchAd = findViewById(R.id.btnWatchAd)
        btnClosePopup = findViewById(R.id.btnClosePopup)

        btnClosePopup.setOnClickListener {
            startRemoveAdsPurchase()
        }

        btnWatchAd.setOnClickListener {
            if (rewardedAd != null) {
                rewardedAd?.show(this) { rewardItem ->
                    Toast.makeText(this, "Thanks!", Toast.LENGTH_SHORT).show()
                    adPopup.visibility = View.GONE
                    loadRewardedAd()
                }
            } else {
                Toast.makeText(this, "Ad not ready, try again in a moment.", Toast.LENGTH_SHORT).show()
                loadRewardedAd()
            }
        }

    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        super.onActivityResult(requestCode, resultCode, intent)
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            val results = WebChromeClient.FileChooserParams.parseResult(resultCode, intent)
            filePathCallback?.onReceiveValue(results)
            filePathCallback = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView1.saveState(outState)
    }
}

// Adapter for sliding images in the loading screen
class LoadingImagesAdapter(private val images: List<Int>) : RecyclerView.Adapter<LoadingImagesAdapter.ViewHolder>() {

    inner class ViewHolder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val imageView = ImageView(parent.context)
        imageView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        imageView.scaleType = ImageView.ScaleType.CENTER_CROP
        return ViewHolder(imageView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.imageView.setImageResource(images[position])
    }

    override fun getItemCount(): Int = images.size
}
