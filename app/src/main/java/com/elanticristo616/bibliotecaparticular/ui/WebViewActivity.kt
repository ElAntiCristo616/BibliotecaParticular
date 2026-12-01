package com.elanticristo616.bibliotecaparticular.ui

import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.elanticristo616.bibliotecaparticular.R

class WebViewActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_webview)
        findViewById<TextView>(R.id.webTitle).text =
            intent.getStringExtra("title") ?: "Biblioteca Particular"
        val web = findViewById<WebView>(R.id.webView)
        web.settings.javaScriptEnabled = true
        web.webViewClient = WebViewClient()
        web.loadUrl(intent.getStringExtra("url") ?: "https://standardebooks.org")
    }
}
