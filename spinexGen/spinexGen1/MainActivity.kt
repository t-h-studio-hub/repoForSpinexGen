package com.spinex.spinexgen

import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)

        // Enable JavaScript (if needed)
        webView.settings.javaScriptEnabled = true

        // Make links open inside the WebView
        webView.webViewClient = WebViewClient()

        // Load your desired URL
        webView.loadUrl("https://huggingface.co/spaces/prithivMLmods/text-to-image-sdxl")
    }
}
