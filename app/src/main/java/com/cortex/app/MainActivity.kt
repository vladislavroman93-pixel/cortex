package com.cortex.app

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.viewinterop.AndroidView

class MainActivity : ComponentActivity() {

    private fun showFallback(view: WebView?, title: String, detail: String) {
        val safeTitle = title.replace("<", "&lt;").replace(">", "&gt;")
        val safeDetail = detail.replace("<", "&lt;").replace(">", "&gt;")
        val html = """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                body { margin:0; padding:24px; background:#0f0e0d; color:#f0ebe1; font-family:sans-serif; }
                .box { border:1px solid #2e2a27; background:#171513; border-radius:12px; padding:16px; }
                h3 { margin:0 0 10px 0; color:#e07a5f; }
                pre { white-space:pre-wrap; word-break:break-word; color:#d8d0c5; font-size:13px; }
                button { margin-top:14px; padding:10px 16px; border:0; border-radius:8px; background:#cf6143; color:#fff; font-weight:600; }
              </style>
            </head>
            <body>
              <div class="box">
                <h3>$safeTitle</h3>
                <pre>$safeDetail</pre>
                <button onclick="location.reload()">Перезагрузить</button>
              </div>
            </body>
            </html>
        """.trimIndent()
        view?.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ComposeColor(0xFF0F0E0D)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(Color.parseColor("#0F0E0D"))

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowFileAccess = true
                            allowContentAccess = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            cacheMode = WebSettings.LOAD_NO_CACHE
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase() ?: ""
                                if (scheme == "file" || scheme == "about" || scheme == "data" || scheme == "blob") {
                                    return false
                                }
                                if (scheme == "http" || scheme == "https") {
                                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    return true
                                }
                                return false
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    showFallback(
                                        view,
                                        "Ошибка загрузки index.html",
                                        "Код: ${error?.errorCode}\nПричина: ${error?.description}"
                                    )
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                    showFallback(
                                        this@apply,
                                        "Ошибка JavaScript в интерфейсе",
                                        "${consoleMessage.message()}\nСтрока: ${consoleMessage.lineNumber()} (${consoleMessage.sourceId()})"
                                    )
                                }
                                return true
                            }
                        }

                        loadUrl("file:///android_asset/index.html")
                    }
                }
            )
        }
    }
}
