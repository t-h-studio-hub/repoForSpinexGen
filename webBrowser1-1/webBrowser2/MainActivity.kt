package com.example.webbrowser1

import android.os.Bundle
import android.view.View
import android.webkit.*
import android.os.Message
import androidx.appcompat.app.AppCompatActivity
import com.example.webbrowser1.R

class MainActivity : AppCompatActivity() {

    private lateinit var webView1: WebView
    private lateinit var webView2: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView1 = findViewById(R.id.webView1)
        webView2 = findViewById(R.id.webView2)

        // Enable JavaScript and DOM storage
        listOf(webView1, webView2).forEach { webView ->
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.setSupportMultipleWindows(true)
        }

        // Load the Colab notebook
        val colabUrl = "https://colab.research.google.com/github/ehristoforu/DeFooocus/blob/main/DeFooocus_colab.ipynb?authuser=1"
        webView1.loadUrl(colabUrl)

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
    }
}
