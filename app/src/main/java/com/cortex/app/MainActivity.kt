package com.cortex.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONObject
import java.util.UUID

class MainActivity : ComponentActivity() {

    companion object {
        /** true -> стартовый цветок показывается при каждом запуске (для тестов). Перед релизом вернуть false. */
        const val RESET_FIRST_VISIT = false
        const val BASE_URL = "https://cortex.local/"
        private const val BG = "#0F0E0D"
    }

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var settingsStore: SettingsStore
    private lateinit var llm: LlmClient
    private lateinit var bridge: NativeBridge
    private lateinit var speech: SpeechController

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingPermission: PermissionRequest? = null
    private var audioCallback: ((Boolean) -> Unit)? = null
    private var settingsShownOnce = false
    private var settingsDialogOpen = false

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            filePathCallback?.onReceiveValue(uris)
            filePathCallback = null
        }

    private val webPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val req = pendingPermission
            pendingPermission = null
            if (req != null) grantAllowed(req)
        }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val cb = audioCallback
            audioCallback = null
            cb?.invoke(granted)
        }

    fun withAudioPermission(cb: (Boolean) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            cb(true)
        } else {
            audioCallback = cb
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun androidPermsFor(req: PermissionRequest): List<String> {
        val list = ArrayList<String>()
        for (r in req.resources) {
            if (r == PermissionRequest.RESOURCE_VIDEO_CAPTURE) list.add(Manifest.permission.CAMERA)
            if (r == PermissionRequest.RESOURCE_AUDIO_CAPTURE) list.add(Manifest.permission.RECORD_AUDIO)
        }
        return list
    }

    private fun grantAllowed(req: PermissionRequest) {
        val allowed = ArrayList<String>()
        for (r in req.resources) {
            val need = when (r) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                else -> null
            }
            if (need != null && ContextCompat.checkSelfPermission(this, need) == PackageManager.PERMISSION_GRANTED) {
                allowed.add(r)
            }
        }
        if (allowed.isEmpty()) req.deny() else req.grant(allowed.toTypedArray())
    }

    private fun readAsset(name: String): String =
        assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    fun showSettings() {
        if (settingsDialogOpen || isFinishing) return
        settingsDialogOpen = true
        SettingsDialog.show(this, settingsStore, llm, {}, { settingsDialogOpen = false })
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        settingsStore = SettingsStore(this)
        llm = LlmClient(this)
        val store = ChatStore(this)
        val router = ChatRouter(store, settingsStore, llm)

        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable) WebView.setWebContentsDebuggingEnabled(true) // chrome://inspect

        // Safe area + клавиатура: отступы считаем нативно, WebView всегда внутри «безопасной» области
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.statusBarColor = Color.parseColor(BG)
        window.navigationBarColor = Color.parseColor(BG)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor(BG))
        webView = WebView(this)
        webView.setBackgroundColor(Color.parseColor(BG))
        webView.overScrollMode = View.OVER_SCROLL_NEVER
        root.addView(webView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            textZoom = 100
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
        }

        val token = UUID.randomUUID().toString()
        bridge = NativeBridge(this, webView, token, router)
        speech = SpeechController(this) { type, text -> bridge.emitSpeech(type, text) }
        bridge.speech = speech
        webView.addJavascriptInterface(bridge, "CortexNative")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val host = uri.host ?: ""
                if (host == "cortex.local") return false
                val scheme = uri.scheme ?: ""
                if (scheme == "http" || scheme == "https" || scheme == "mailto" || scheme == "tel") {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (ignored: Exception) {
                    }
                }
                return true
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                // процесс рендера убит системой (память): пересоздаём экран вместо падения приложения
                if (!isFinishing) runOnUiThread { recreate() }
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (!settingsShownOnce && !settingsStore.load().configured) {
                    settingsShownOnce = true
                    showSettings()
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    val need = androidPermsFor(request).filter {
                        ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (need.isEmpty()) {
                        grantAllowed(request)
                    } else {
                        pendingPermission?.deny()
                        pendingPermission = request
                        webPermissionLauncher.launch(need.toTypedArray())
                    }
                }
            }

            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                    fileChooserLauncher.launch(params.createIntent())
                    true
                } catch (e: Exception) {
                    filePathCallback = null
                    callback.onReceiveValue(null)
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        webView.loadDataWithBaseURL(BASE_URL, buildHtml(token), "text/html", "UTF-8", null)
    }

    private fun buildHtml(token: String): String {
        var html = readAsset("index.html")
        val inject = StringBuilder()
        if (RESET_FIRST_VISIT) {
            inject.append("<script>try{localStorage.removeItem('cortex_first_visit_done_v1')}catch(e){}</script>")
        }
        inject.append("<script>window.__CX_TOKEN=").append(JSONObject.quote(token)).append(";</script>")
        inject.append("<script>").append(readAsset("cortex_bridge.js")).append("</script>")
        html = html.replaceFirst("<head>", "<head>" + inject)
        return html
    }

    override fun onPause() {
        speech.abort()
        super.onPause()
    }

    override fun onDestroy() {
        speech.release()
        bridge.destroy()
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        webView.stopLoading()
        root.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }
}
