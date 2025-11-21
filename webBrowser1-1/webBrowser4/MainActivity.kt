package com.example.webbrowser1

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.webkit.*
import android.os.Message
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var webView1: WebView
    private lateinit var webView2: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val FILE_CHOOSER_REQUEST_CODE = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        // Prevent screenshots & screen recording
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        //prevent screen from going dark
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val progressBar: ProgressBar = findViewById(R.id.progressBar)

        webView1 = findViewById(R.id.webView1)
        webView2 = findViewById(R.id.webView2)

        // Enable JavaScript and DOM storage
        listOf(webView1, webView2).forEach { webView ->
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.setSupportMultipleWindows(true)
        }
        webView2.settings.allowFileAccess = true
        webView2.settings.allowContentAccess = true
        webView2.settings.javaScriptCanOpenWindowsAutomatically = true

        val loadingScreen: View = findViewById(R.id.loadingScreen)
        webView1.visibility = View.GONE
        webView2.visibility = View.GONE
        loadingScreen.visibility = View.VISIBLE

        // Start loading the Colab URL immediately
        // Restore state if available
        if (savedInstanceState != null) {
            webView1.restoreState(savedInstanceState)
        } else {
            // Fresh load if no saved state
            val colabUrl = "https://colab.research.google.com/github/ehristoforu/DeFooocus/blob/main/DeFooocus_colab.ipynb?authuser=1"
            webView1.loadUrl(colabUrl)
        }

        //progress Bar
        val updateInterval = 50L  // 50ms
        val totalDuration = 1000L // 5 seconds
        val steps = (totalDuration / updateInterval).toInt()
        var progress = 0

        val handler = android.os.Handler()
        val runnable = object : Runnable {
            override fun run() {
                progress++
                progressBar.progress = (progress * 100 / steps)
                if (progress < steps) {
                    handler.postDelayed(this, updateInterval)
                }
            }
        }
        handler.post(runnable)
// Show the WebView after 5 seconds
        handler.postDelayed({
            loadingScreen.visibility = View.GONE
            webView1.visibility = View.VISIBLE
        }, totalDuration)


        // Show only webView1 initially
        webView1.visibility = View.VISIBLE
        webView2.visibility = View.GONE

        // Switch view helper
        fun switchTo(webView: WebView) {
            webView1.visibility = if (webView == webView1) View.VISIBLE else View.GONE
            webView2.visibility = if (webView == webView2) View.VISIBLE else View.GONE
        }

        // Handle direct link taps
        webView1.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)

                // Try clicking the "Sign in" link after page loads
                webView1.postDelayed({
                    webView1.evaluateJavascript(
                        """
                (function() {
                    var signInLink = document.querySelector('a[aria-label="Sign in"]');
                    if (signInLink) {
                        signInLink.click();
                    }
                })();
                """.trimIndent()
                    ) { result -> /* optional: log or debug */ }
                }, 1000) // delay to ensure DOM is ready
            }




            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url.toString()
                if (url.contains("gradio") || url.contains("huggingface") || url.endsWith(".app")) {
                    webView2.loadUrl(url)
                    webView1.visibility = View.GONE
                    webView2.visibility = View.VISIBLE
                    return true
                }
                return false
            }
        }


        // Handle JavaScript window.open() links
        webView1.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val tempWebView = WebView(this@MainActivity)
                tempWebView.settings.javaScriptEnabled = true
                tempWebView.settings.domStorageEnabled = true

                tempWebView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        url?.let {
                            webView2.loadUrl(it)
                            switchTo(webView2)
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
            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val intent: Intent = fileChooserParams.createIntent()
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
        webView2.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url))
            request.setMimeType(mimeType)
            request.addRequestHeader("User-Agent", userAgent)
            request.setDescription("Downloading file...")
            request.setTitle(fileName)
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

            // Scoped storage – safe for Android 10+ and Play Store
            request.setDestinationInExternalFilesDir(
                this,
                Environment.DIRECTORY_DOWNLOADS,
                fileName
            )

            val dm = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)

            Toast.makeText(applicationContext, "Downloading file...", Toast.LENGTH_LONG).show()
        }

    }override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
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
