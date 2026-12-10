package com.cortex.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.webkit.ConsoleMessage
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : ComponentActivity() {
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingPermissionRequest: PermissionRequest? = null
    private var cameraPhotoUri: Uri? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val cb = filePathCallback
            filePathCallback = null
            if (cb == null) return@registerForActivityResult

            if (result.resultCode != Activity.RESULT_OK) {
                cb.onReceiveValue(null)
                return@registerForActivityResult
            }

            val uris = mutableListOf<Uri>()
            val clipData = result.data?.clipData
            if (clipData != null) {
                for (i in 0 until clipData.itemCount) {
                    clipData.getItemAt(i).uri?.let { uris.add(it) }
                }
            }
            result.data?.data?.let { uris.add(it) }
            if (uris.isEmpty() && cameraPhotoUri != null) {
                uris.add(cameraPhotoUri!!)
            }
            cameraPhotoUri = null
            cb.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }

    private val runtimePermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val req = pendingPermissionRequest
            pendingPermissionRequest = null
            if (req != null) {
                val granted = req.resources.filter { res ->
                    when (res) {
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                        else -> true
                    }
                }.toTypedArray()
                if (granted.isEmpty()) req.deny() else req.grant(granted)
            }
        }

    private fun createTempPhotoUri(): Uri? {
        return try {
            val dir = File(cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            val webView = remember {
                WebView(context).apply {
                    setBackgroundColor(0xFF0F0E0D.toInt())
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.cacheMode = WebSettings.LOAD_DEFAULT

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
                            if (uri.host == "a1346218.xsph.ru") {
                                return false
                            }
                            return try {
                                startActivity(Intent(Intent.ACTION_VIEW, uri))
                                true
                            } catch (_: Exception) {
                                false
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            return true
                        }

                        override fun onPermissionRequest(request: PermissionRequest?) {
                            if (request == null) return
                            val neededPermissions = mutableListOf<String>()
                            for (res in request.resources) {
                                if (res == PermissionRequest.RESOURCE_AUDIO_CAPTURE &&
                                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) !=
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    neededPermissions.add(Manifest.permission.RECORD_AUDIO)
                                }
                                if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE &&
                                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) !=
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    neededPermissions.add(Manifest.permission.CAMERA)
                                }
                            }
                            if (neededPermissions.isEmpty()) {
                                request.grant(request.resources)
                            } else {
                                pendingPermissionRequest = request
                                runtimePermissionsLauncher.launch(neededPermissions.toTypedArray())
                            }
                        }

                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?
                        ): Boolean {
                            this@MainActivity.filePathCallback?.onReceiveValue(null)
                            this@MainActivity.filePathCallback = filePathCallback

                            val intents = mutableListOf<Intent>()
                            val photoUri = createTempPhotoUri()
                            if (photoUri != null) {
                                cameraPhotoUri = photoUri
                                val camIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                    putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                                }
                                intents.add(camIntent)
                            }

                            val pickIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = fileChooserParams?.acceptTypes?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "*/*"
                                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            }

                            val chooser = Intent.createChooser(pickIntent, "Выберите файл или фото").apply {
                                if (intents.isNotEmpty()) {
                                    putExtra(Intent.EXTRA_INITIAL_INTENTS, intents.toTypedArray())
                                }
                            }

                            return try {
                                fileChooserLauncher.launch(chooser)
                                true
                            } catch (_: Exception) {
                                this@MainActivity.filePathCallback = null
                                false
                            }
                        }
                    }

                    loadUrl("file:///android_asset/index.html")
                }
            }

            DisposableEffect(webView) {
                onDispose {
                    webView.stopLoading()
                    webView.destroy()
                }
            }

            AndroidView(
                factory = { webView },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F0E0D))
            )
        }
    }
}
