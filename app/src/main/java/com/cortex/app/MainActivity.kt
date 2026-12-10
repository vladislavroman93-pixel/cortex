package com.cortex.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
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
    private var pendingFileParams: WebChromeClient.FileChooserParams? = null
    private var pendingPermission: PermissionRequest? = null
    private var audioCallback: ((Boolean) -> Unit)? = null
    private var settingsShownOnce = false
    private var settingsDialogOpen = false

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            filePathCallback?.onReceiveValue(uris)
            filePathCallback = null
            pendingFileParams = null
        }

    private val filePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val params = pendingFileParams
            val cb = filePathCallback
            pendingFileParams = null
            if (cb == null || params == null) return@registerForActivityResult
            launchFileChooserIntent(params, cb)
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
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            cb(true)
        } else {
            audioCallback = cb
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun hasPermission(perm: String): Boolean =
        ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED

    private fun requiredFilePermissions(params: WebChromeClient.FileChooserParams): List<String> {
        val out = ArrayList<String>()
        val acceptTypes = params.acceptTypes.map { it.lowercase() }
        val wantsImages = acceptTypes.any { it.startsWith("image/") || it in listOf(".png", ".jpg", ".jpeg", ".webp", ".gif") }
        val wantsVideo = acceptTypes.any { it.startsWith("video/") || it in listOf(".mp4", ".mov", ".mkv", ".webm") }

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                if (wantsImages && isDeclaredInManifest(Manifest.permission.READ_MEDIA_IMAGES)) {
                    out.add(Manifest.permission.READ_MEDIA_IMAGES)
                }
                if (wantsVideo && isDeclaredInManifest(Manifest.permission.READ_MEDIA_VIDEO)) {
                    out.add(Manifest.permission.READ_MEDIA_VIDEO)
                }
            }
            Build.VERSION.SDK_INT == Build.VERSION_CODES.TIRAMISU -> {
                if (wantsImages && isDeclaredInManifest(Manifest.permission.READ_MEDIA_IMAGES)) {
                    out.add(Manifest.permission.READ_MEDIA_IMAGES)
                }
                if (wantsVideo && isDeclaredInManifest(Manifest.permission.READ_MEDIA_VIDEO)) {
                    out.add(Manifest.permission.READ_MEDIA_VIDEO)
                }
                if (!wantsImages && !wantsVideo && isDeclaredInManifest(Manifest.permission.READ_MEDIA_IMAGES)) {
                    out.add(Manifest.permission.READ_MEDIA_IMAGES)
                }
            }
            else -> {
                if (isDeclaredInManifest(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    out.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }
        }
        return out.distinct()
    }

    private fun isDeclaredInManifest(perm: String): Boolean {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
            info.requestedPermissions?.contains(perm) == true
        } catch (ignored: Exception) {
            false
        }
    }

    private fun launchFileChooserIntent(params: WebChromeClient.FileChooserParams, callback: ValueCallback<Array<Uri>>) {
        try {
            fileChooserLauncher.launch(params.createIntent())
        } catch (e: Exception) {
            filePathCallback = null
            callback.onReceiveValue(null)
        }
    }

    private fun androidPermsFor(req: PermissionRequest): List<String> {
        val list = ArrayList<String>()
        for (r in req.resources) {
            if (r == PermissionRequest.RESOURCE_VIDEO_CAPTURE && isDeclaredInManifest(Manifest.permission.CAMERA)) {
                list.add(Manifest.permission.CAMERA)
            }
            if (r == PermissionRequest.RESOURCE_AUDIO_CAPTURE && isDeclaredInManifest(Manifest.permission.RECORD_AUDIO)) {
                list.add(Manifest.permission.RECORD_AUDIO)
            }
        }
        return list.distinct()
    }

    private fun grantAllowed(req: PermissionRequest) {
        val allowed = ArrayList<String>()
        for (r in req.resources) {
            val need = when (r) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                else -> null
            }
            if (need != null && hasPermission(need)) {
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
        if (debuggable) WebView.setWebContentsDebuggingEnabled(true)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        @Suppress("DEPRECATION")
        if (android.os.Build.VERSION.SDK_INT < 35) {
            window.statusBarColor = Color.parseColor(BG)
            window.navigationBarColor = Color.parseColor(BG)
        }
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
            @Suppress("DEPRECATION")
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
                    val need = androidPermsFor(request).filter { !hasPermission(it) }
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
                pendingFileParams = params

                val missing = requiredFilePermissions(params).filter { !hasPermission(it) }
                return if (missing.isEmpty()) {
                    pendingFileParams = null
                    launchFileChooserIntent(params, callback)
                    true
                } else {
                    filePermissionLauncher.launch(missing.toTypedArray())
                    true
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
        pendingFileParams = null
        pendingPermission?.deny()
        pendingPermission = null
        webView.stopLoading()
        root.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }
}
