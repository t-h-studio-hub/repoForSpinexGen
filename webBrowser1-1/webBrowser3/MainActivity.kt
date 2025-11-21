package com.example.webbrowser1

import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.webkit.*
import android.os.Message
import android.util.Log
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import com.example.webbrowser1.R
import java.util.logging.Handler

class MainActivity : AppCompatActivity() {

    private lateinit var webView1: WebView
    private lateinit var webView2: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val progressBar: ProgressBar = findViewById(R.id.progressBar)

        webView1 = findViewById(R.id.webView1)
        webView2 = findViewById(R.id.webView2)

        // Enable JavaScript and DOM storage
        listOf(webView1, webView2).forEach { webView ->
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.setSupportMultipleWindows(true)
        }

        val loadingScreen: View = findViewById(R.id.loadingScreen)
        webView1.visibility = View.GONE
        webView2.visibility = View.GONE
        loadingScreen.visibility = View.VISIBLE

// Start loading the Colab URL immediately
        val colabUrl = "https://colab.research.google.com/github/ehristoforu/DeFooocus/blob/main/DeFooocus_colab.ipynb?authuser=1"
        webView1.loadUrl(colabUrl)

    //progress Bar
        val updateInterval = 50L  // 50ms
        val totalDuration = 5000L // 5 seconds
        val steps = (totalDuration / updateInterval).toInt()
        var progress = 0

        val handler = android.os.Handler()
        val runnable = object : Runnable {
            override fun run() {
                progress++
                progressBar.progress = (progress * 100 / steps)
                if (progress < steps) {
                    android.os.Handler().postDelayed(this, updateInterval)
                }
            }
        }
        handler.post(runnable)
// Show the WebView after 5 seconds
        android.os.Handler().postDelayed({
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
                url?.let {
                    when {
                        it.contains("accounts.google.com") -> {
                            // Now on Google's sign-in page
                            Log.d("WebView", "Redirected to sign-in page")
                        }
                        it.contains("colab.research.google.com") && it.contains("authuser") -> {
                            webView1.evaluateJavascript(
                                """
    (function() {
        try {
            // Find the <colab-run-button> custom element
            const runButtonWrapper = document.querySelector('colab-run-button');
            if (!runButtonWrapper) return "colab-run-button not found";

            // Access its shadow root
            const shadow = runButtonWrapper.shadowRoot;
            if (!shadow) return "No shadow root found";

            // Find the button inside the shadow DOM
            const runButton = shadow.querySelector('button[aria-label="Run cell"]');
            if (!runButton) return "Run button not found in shadow DOM";

            // Click the button
            runButton.click();
            return "Run button clicked!";
        } catch (e) {
            return "Error: " + e.message;
        }
    })();
    """.trimIndent()
                            ) { result ->
                                Log.d("WebView", "JS Result: $result")
                            }

                        }

                        else -> {Log.d("WebView", "else")}
                    }
                }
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
    }
}
