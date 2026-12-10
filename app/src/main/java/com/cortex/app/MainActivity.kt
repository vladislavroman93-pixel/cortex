package com.cortex.app

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ConsoleMessage
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val cb = filePathCallback
            filePathCallback = null
            if (cb == null) return@registerForActivityResult
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            cb.onReceiveValue(uris)
        }

    private val mediaPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    private var pendingPermissionRequest: PermissionRequest? = null

    private val runtimePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val req = pendingPermissionRequest
            pendingPermissionRequest = null
            if (req != null) {
                val granted = grants.values.any { it }
                if (granted) {
                    req.grant(req.resources)
                } else {
                    req.deny()
                }
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        mediaPermissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.RECORD_AUDIO
            )
        )

        webView = WebView(this).apply {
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
                    if (scheme == "http" || scheme == "https") {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: Exception) {}
                        return true
                    }
                    return false
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    return true
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val needed = mutableListOf<String>()
                    for (res in request.resources) {
                        if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) {
                            needed.add(android.Manifest.permission.CAMERA)
                        }
                        if (res == PermissionRequest.RESOURCE_AUDIO_CAPTURE) {
                            needed.add(android.Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    if (needed.isEmpty()) {
                        request.grant(request.resources)
                        return
                    }
                    pendingPermissionRequest = request
                    runtimePermissionLauncher.launch(needed.distinct().toTypedArray())
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = filePathCallback
                    val intent = try {
                        fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                    } catch (_: Exception) {
                        Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                    }
                    return try {
                        fileChooserLauncher.launch(intent)
                        true
                    } catch (_: Exception) {
                        this@MainActivity.filePathCallback = null
                        false
                    }
                }
            }

            loadDataWithBaseURL(
                "https://cortex.local/",
                CORTEX_HTML,
                "text/html",
                "UTF-8",
                null
            )
        }

        setContentView(webView)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private val CORTEX_HTML = """
<!doctype html>
<html lang="ru">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover" />
  <meta name="theme-color" content="#0f0e0d" />
  <title>Cortex</title>
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:ital,wght@0,500;0,600;1,500&family=JetBrains+Mono:wght@400;500&family=Manrope:wght@400;500;600;700&display=swap" />
  <style>
    :root {
      --bg: #0f0e0d;
      --bg-elev: #171513;
      --bg-hover: #1e1b18;
      --bg-active: #27221e;
      --bg-input: #161412;
      --bg-user: #201b17;
      --line: rgba(240, 235, 225, 0.08);
      --line-strong: rgba(240, 235, 225, 0.14);
      --text: #f0ebe1;
      --text-2: #bdb4a7;
      --text-3: #7d756a;
      --text-4: #524c44;
      --accent: #cf6143;
      --accent-warm: #e07658;
      --accent-soft: rgba(207, 97, 67, 0.14);
      --danger: #e05e5e;
      --ok: #5eb383;
      --warn: #d6a24a;
      --r-sm: 8px;
      --r-md: 12px;
      --r-lg: 16px;
      --ease-out: cubic-bezier(0.22, 1, 0.36, 1);
      --ease-spring: cubic-bezier(0.32, 1.18, 0.56, 1);
      --ease-smooth: cubic-bezier(0.4, 0, 0.2, 1);
      --font-serif: "Cormorant Garamond", Georgia, serif;
      --font-sans: "Manrope", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
      --font-mono: "JetBrains Mono", ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
      color-scheme: dark;
    }

    *, *::before, *::after {
      box-sizing: border-box;
      -webkit-tap-highlight-color: transparent;
    }

    html, body {
      margin: 0;
      padding: 0;
      height: 100%;
      width: 100%;
      background: var(--bg);
      color: var(--text);
      font-family: var(--font-sans);
      font-size: 15px;
      line-height: 1.62;
      letter-spacing: -0.009em;
      font-feature-settings: "cv02", "cv03", "cv04", "cv11";
      -webkit-font-smoothing: antialiased;
      -moz-osx-font-smoothing: grayscale;
      overflow: hidden;
    }

    body.voice-selecting-lock {
      user-select: none;
      -webkit-user-select: none;
    }

    button, input, textarea {
      font-family: inherit;
    }

    :focus-visible {
      outline: 2px solid rgba(207, 97, 67, 0.65);
      outline-offset: 2px;
    }

    ::selection {
      background: rgba(207, 97, 67, 0.24);
      color: var(--text);
    }

    .app {
      display: flex;
      height: var(--app-height, 100dvh);
      width: 100%;
      position: relative;
      overflow: hidden;
      background:
        radial-gradient(900px 520px at 78% -8%, rgba(207, 97, 67, 0.055), transparent 65%),
        radial-gradient(640px 420px at 14% 105%, rgba(214, 162, 74, 0.03), transparent 70%),
        var(--bg);
    }

    /* ─── SIDEBAR ───────────────────────────────────────────── */
    .sidebar {
      width: 274px;
      background: rgba(15, 14, 13, 0.94);
      backdrop-filter: blur(14px);
      -webkit-backdrop-filter: blur(14px);
      border-right: 1px solid var(--line);
      display: flex;
      flex-direction: column;
      padding: calc(16px + env(safe-area-inset-top)) 12px calc(12px + env(safe-area-inset-bottom));
      z-index: 40;
      transition: transform 0.34s var(--ease-out), opacity 0.24s var(--ease-smooth);
      flex-shrink: 0;
    }

    .sidebar-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 0 6px 14px;
    }

    .brand {
      display: flex;
      align-items: center;
      gap: 9px;
      font-family: var(--font-serif);
      font-size: 22px;
      font-weight: 600;
      letter-spacing: 0.015em;
      color: var(--text);
    }

    .brand-dot {
      width: 7px;
      height: 7px;
      border-radius: 50%;
      background: var(--accent);
      box-shadow: 0 0 12px rgba(207, 97, 67, 0.65);
      animation: brandBreath 4.2s var(--ease-smooth) infinite;
    }

    @keyframes brandBreath {
      0%, 100% { transform: scale(1); opacity: 0.9; }
      50% { transform: scale(1.22); opacity: 1; }
    }

    .new-chat {
      display: flex;
      align-items: center;
      gap: 10px;
      width: 100%;
      padding: 8.5px 11px;
      border-radius: var(--r-sm);
      border: 1px solid transparent;
      background: transparent;
      color: var(--text-2);
      font-size: 13.5px;
      font-weight: 500;
      letter-spacing: -0.005em;
      cursor: pointer;
      text-align: left;
      transition: background 0.18s var(--ease-out), color 0.18s var(--ease-out), border-color 0.18s var(--ease-out), transform 0.16s var(--ease-out);
      margin-bottom: 8px;
    }

    .new-chat:hover {
      background: var(--bg-hover);
      border-color: var(--line);
      color: var(--text);
    }
    .new-chat:active { transform: scale(0.985); }
    .new-chat .plus {
      font-size: 15px;
      color: var(--text-3);
      transition: transform 0.24s var(--ease-spring), color 0.18s var(--ease-out);
    }
    .new-chat:hover .plus { color: var(--accent); transform: rotate(90deg); }

    .chat-search-wrap {
      position: relative;
      margin-bottom: 4px;
    }

    .chat-search {
      width: 100%;
      padding: 7.5px 11px;
      border-radius: var(--r-sm);
      border: 1px solid var(--line);
      background: var(--bg-elev);
      color: var(--text);
      font-size: 12.5px;
      letter-spacing: -0.005em;
      outline: none;
      transition: border-color 0.2s var(--ease-out), background 0.2s var(--ease-out), box-shadow 0.2s var(--ease-out);
    }

    .chat-search:focus {
      border-color: rgba(207, 97, 67, 0.42);
      background: var(--bg-hover);
      box-shadow: 0 0 0 3px rgba(207, 97, 67, 0.08);
    }
    .chat-search::placeholder { color: var(--text-4); }

    .sidebar-label {
      padding: 12px 10px 6px;
      font-size: 10.5px;
      font-weight: 600;
      color: var(--text-4);
      letter-spacing: 0.08em;
      text-transform: uppercase;
    }

    .chat-list {
      flex: 1;
      overflow-y: auto;
      display: flex;
      flex-direction: column;
      gap: 2px;
      scrollbar-width: thin;
      scrollbar-color: var(--line) transparent;
    }

    .chat-list::-webkit-scrollbar { width: 5px; }
    .chat-list::-webkit-scrollbar-thumb { background: var(--line-strong); border-radius: 3px; }

    .chat-row {
      display: flex;
      align-items: center;
      gap: 2px;
      border-radius: var(--r-sm);
      transition: background 0.16s var(--ease-out), transform 0.16s var(--ease-out);
    }

    .chat-row:hover { background: var(--bg-hover); }
    .chat-row.active {
      background: var(--bg-active);
      box-shadow: inset 2px 0 0 var(--accent);
    }

    .chat-item {
      flex: 1;
      min-width: 0;
      border: 0;
      background: transparent;
      color: var(--text-2);
      padding: 7.5px 10px;
      text-align: left;
      font-size: 13px;
      font-weight: 450;
      line-height: 1.42;
      letter-spacing: -0.005em;
      cursor: pointer;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      border-radius: var(--r-sm);
      transition: color 0.16s var(--ease-out);
    }

    .chat-row.active .chat-item { color: var(--text); font-weight: 500; }

    .chat-act {
      opacity: 0;
      width: 24px;
      height: 24px;
      border: 0;
      background: transparent;
      color: var(--text-3);
      cursor: pointer;
      display: grid;
      place-items: center;
      font-size: 11px;
      border-radius: var(--r-sm);
      flex-shrink: 0;
      transition: opacity 0.16s var(--ease-out), color 0.16s var(--ease-out), background 0.16s var(--ease-out), transform 0.14s var(--ease-out);
    }

    .chat-row:hover .chat-act,
    .chat-row.active .chat-act { opacity: 0.72; }
    .chat-act:hover { opacity: 1 !important; color: var(--text); background: var(--bg-elev); }
    .chat-act:active { transform: scale(0.9); }
    .chat-del { margin-right: 4px; }
    .chat-del:hover { color: var(--danger); background: rgba(224, 94, 94, 0.1); }

    .sidebar-foot {
      padding: 10px 10px 4px;
      border-top: 1px solid var(--line);
      margin-top: 8px;
      font-size: 11.5px;
      font-weight: 500;
      color: var(--text-4);
      display: flex;
      align-items: center;
      gap: 7px;
    }

    .sidebar-foot .dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: var(--ok);
      box-shadow: 0 0 8px rgba(94, 179, 131, 0.35);
      transition: background 0.25s var(--ease-smooth);
    }
    .sidebar-foot .dot.busy { background: var(--warn); animation: blink 1.4s var(--ease-smooth) infinite; }
    .sidebar-foot .dot.err { background: var(--danger); }

    @keyframes blink {
      0%, 100% { opacity: 0.35; transform: scale(0.92); }
      50% { opacity: 1; transform: scale(1.08); }
    }

    /* ─── MAIN & TOPBAR ─────────────────────────────────────── */
    .main {
      flex: 1;
      display: flex;
      flex-direction: column;
      min-width: 0;
      height: 100%;
      position: relative;
    }

    .topbar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      padding: calc(10px + env(safe-area-inset-top)) 20px 10px;
      border-bottom: 1px solid var(--line);
      flex-shrink: 0;
      background: rgba(15, 14, 13, 0.82);
      backdrop-filter: blur(12px);
      -webkit-backdrop-filter: blur(12px);
      z-index: 5;
    }

    .topbar-left {
      display: flex;
      align-items: center;
      gap: 10px;
      min-width: 0;
      flex: 1;
    }

    .topbar-right {
      display: flex;
      align-items: center;
      gap: 8px;
      flex-shrink: 0;
    }

    .top-action-btn {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 5.5px 10.5px;
      border-radius: var(--r-sm);
      border: 1px solid var(--line);
      background: var(--bg-elev);
      color: var(--text-3);
      font-size: 11.5px;
      font-weight: 500;
      cursor: pointer;
      transition: border-color 0.2s var(--ease-out), color 0.2s var(--ease-out), background 0.2s var(--ease-out), transform 0.16s var(--ease-spring);
      white-space: nowrap;
    }

    .top-action-btn svg {
      width: 13.5px;
      height: 13.5px;
      flex-shrink: 0;
      transition: transform 0.34s var(--ease-spring), color 0.2s var(--ease-out);
    }

    .top-action-btn:hover {
      border-color: var(--line-strong);
      color: var(--text);
      background: var(--bg-hover);
      transform: translateY(-0.5px);
    }

    #sysPromptBtn:hover svg {
      transform: rotate(45deg);
      color: var(--accent);
    }

    #exportMdBtn:hover svg {
      transform: translateY(1.5px);
      color: var(--text);
    }

    .top-action-btn:active {
      transform: scale(0.95);
    }

    .top-action-btn.has-sys {
      color: var(--accent-warm);
      border-color: rgba(207, 97, 67, 0.36);
      background: var(--accent-soft);
    }

    .icon-btn {
      width: 30px;
      height: 30px;
      border: 0;
      background: transparent;
      color: var(--text-3);
      font-size: 15px;
      display: grid;
      place-items: center;
      cursor: pointer;
      border-radius: var(--r-sm);
      flex-shrink: 0;
      transition: background 0.16s var(--ease-out), color 0.16s var(--ease-out), transform 0.14s var(--ease-out);
    }

    .icon-btn:hover { background: var(--bg-hover); color: var(--text); }
    .icon-btn:active { transform: scale(0.92); }

    .chat-title {
      font-size: 13.5px;
      font-weight: 600;
      color: var(--text);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      letter-spacing: -0.012em;
    }

    .status {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 4px 8.5px;
      border-radius: 999px;
      background: rgba(255, 255, 255, 0.02);
      border: 1px solid var(--line);
      font-size: 11px;
      font-weight: 500;
      color: var(--text-3);
      flex-shrink: 0;
      font-variant-numeric: tabular-nums;
      transition: border-color 0.22s var(--ease-out), color 0.22s var(--ease-out), background 0.22s var(--ease-out);
    }

    .status-dot {
      width: 5.5px;
      height: 5.5px;
      border-radius: 50%;
      background: var(--ok);
      transition: background 0.25s var(--ease-smooth), transform 0.25s var(--ease-spring);
    }

    .status.busy {
      border-color: rgba(214, 162, 74, 0.28);
      color: var(--text-2);
    }
    .status.busy .status-dot { background: var(--warn); animation: blink 1.4s var(--ease-smooth) infinite; }
    .status.error {
      border-color: rgba(224, 94, 94, 0.3);
      color: #f09c9c;
    }
    .status.error .status-dot { background: var(--danger); }

    /* ─── STREAM & INTRO ────────────────────────────────────── */
    .stream {
      flex: 1;
      overflow-y: auto;
      padding: 0 20px;
      display: flex;
      flex-direction: column;
      scrollbar-width: thin;
      scrollbar-color: var(--line-strong) transparent;
      position: relative;
      scroll-behavior: smooth;
    }

    .stream::-webkit-scrollbar { width: 6px; }
    .stream::-webkit-scrollbar-thumb { background: var(--line-strong); border-radius: 4px; }

    .flower-stage {
      margin: auto;
      width: min(280px, 68vw);
      aspect-ratio: 1 / 1;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      position: relative;
      opacity: 1;
      transform: translateY(0) scale(1);
      transition: transform 1.15s var(--ease-out), opacity 0.42s var(--ease-smooth);
      pointer-events: none;
      user-select: none;
      will-change: transform, opacity;
      padding-bottom: 80px;
    }

    .flower-stage.settled { transform: translateY(-22px) scale(0.94); }
    .flower-stage.dismissed {
      opacity: 0;
      transform: translateY(-48px) scale(0.9);
      transition: opacity 0.42s var(--ease-smooth), transform 0.56s var(--ease-out);
    }
    .flower-stage.hidden { display: none; }
    .flower-stage svg { display: block; width: 100%; height: 100%; overflow: visible; flex-shrink: 0; }

    .intro-greeting {
      position: absolute;
      top: calc(100% - 92px);
      left: 50%;
      transform: translate(-50%, 10px);
      opacity: 0;
      display: flex;
      flex-direction: column;
      align-items: center;
      width: max-content;
      max-width: 92vw;
      pointer-events: none;
      text-align: center;
      transition: opacity 0.85s var(--ease-out) 0.14s, transform 0.95s var(--ease-out) 0.14s;
    }

    .flower-stage.settled .intro-greeting { opacity: 1; transform: translate(-50%, 0); }
    .flower-stage.dismissed .intro-greeting {
      opacity: 0;
      transform: translate(-50%, -8px);
      transition: opacity 0.28s var(--ease-smooth), transform 0.36s var(--ease-out);
    }

    .intro-greeting .line1 {
      font-family: var(--font-serif);
      font-weight: 500;
      font-size: clamp(25px, 6.2vw, 34px);
      line-height: 1.06;
      letter-spacing: -0.01em;
      color: var(--text);
      opacity: 0;
      transform: translateY(6px);
      transition: opacity 0.7s var(--ease-out) 0.18s, transform 0.8s var(--ease-out) 0.18s;
    }

    .intro-greeting .line2 {
      font-family: var(--font-serif);
      font-style: italic;
      font-weight: 500;
      font-size: clamp(25px, 6.2vw, 34px);
      line-height: 1.06;
      letter-spacing: -0.01em;
      color: var(--accent-warm);
      opacity: 0;
      transform: translateY(6px);
      transition: opacity 0.7s var(--ease-out) 0.32s, transform 0.8s var(--ease-out) 0.32s;
    }

    .flower-stage.settled .intro-greeting .line1,
    .flower-stage.settled .intro-greeting .line2 {
      opacity: 1;
      transform: translateY(0);
    }

    /* ─── TURNS & CONTENT ───────────────────────────────────── */
    .turns {
      display: flex;
      flex-direction: column;
      gap: 26px;
      padding: 30px 0 28px;
      max-width: 720px;
      width: 100%;
      margin: 0 auto;
    }

    .turn {
      display: flex;
      flex-direction: column;
      gap: 6px;
      animation: turnAppear 0.42s var(--ease-out) both;
    }
    .turn.user { align-items: flex-end; transform-origin: right bottom; }
    .turn.assistant { align-items: flex-start; transform-origin: left top; }

    @keyframes turnAppear {
      0% { opacity: 0; transform: translateY(12px); }
      100% { opacity: 1; transform: translateY(0); }
    }

    .user-box {
      max-width: 82%;
      display: flex;
      flex-direction: column;
      align-items: flex-end;
      gap: 6px;
    }

    .user-text {
      width: 100%;
      padding: 11px 15px;
      border-radius: 16px 16px 5px 16px;
      background: linear-gradient(180deg, rgba(35, 30, 25, 0.96), rgba(29, 24, 20, 0.96));
      color: var(--text);
      font-size: 14.5px;
      font-weight: 450;
      line-height: 1.58;
      letter-spacing: -0.008em;
      white-space: pre-wrap;
      word-break: break-word;
      border: 1px solid var(--line-strong);
      box-shadow: 0 6px 22px rgba(0, 0, 0, 0.26), inset 0 1px 0 rgba(255, 255, 255, 0.04);
      transition: border-color 0.2s var(--ease-out), box-shadow 0.2s var(--ease-out);
    }

    .user-text:hover {
      border-color: rgba(240, 235, 225, 0.2);
    }

    .user-atts { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; }
    .user-att-img {
      width: 72px;
      height: 72px;
      object-fit: cover;
      border-radius: var(--r-sm);
      border: 1px solid var(--line-strong);
      transition: transform 0.22s var(--ease-out);
    }
    .user-att-img:hover { transform: scale(1.03); }

    .user-att-file {
      padding: 4px 8px;
      border-radius: var(--r-sm);
      background: var(--bg-elev);
      border: 1px solid var(--line);
      font-size: 11.5px;
      color: var(--text-2);
      font-family: var(--font-mono);
    }

    .think-box {
      width: 100%;
      margin-bottom: 12px;
      border: 1px solid var(--line);
      border-radius: var(--r-md);
      background: rgba(23, 21, 19, 0.72);
      overflow: hidden;
      transition: border-color 0.2s var(--ease-out), background 0.2s var(--ease-out);
    }

    .think-box:hover {
      border-color: var(--line-strong);
      background: var(--bg-elev);
    }

    .think-box summary {
      list-style: none;
      cursor: pointer;
      padding: 8.5px 12px;
      font-size: 12px;
      font-weight: 500;
      color: var(--text-3);
      display: flex;
      align-items: center;
      gap: 7px;
      user-select: none;
      transition: color 0.16s var(--ease-out);
    }

    .think-box summary:hover { color: var(--text-2); }
    .think-box summary::-webkit-details-marker { display: none; }
    .think-box summary::before {
      content: "▸";
      font-size: 10px;
      color: var(--accent);
      transition: transform 0.26s var(--ease-spring);
    }
    .think-box[open] summary::before { transform: rotate(90deg); }

    .think-body {
      padding: 10px 13px 12px;
      border-top: 1px solid var(--line);
      font-size: 12.5px;
      line-height: 1.64;
      color: var(--text-3);
      white-space: pre-wrap;
      word-break: break-word;
      animation: fadeSlideIn 0.26s var(--ease-out);
    }

    @keyframes fadeSlideIn {
      from { opacity: 0; transform: translateY(-3px); }
      to { opacity: 1; transform: translateY(0); }
    }

    .sources-row { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px; }

    .source-chip {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      padding: 4.5px 9.5px;
      border-radius: var(--r-sm);
      background: var(--bg-elev);
      border: 1px solid var(--line);
      color: var(--text-2);
      font-size: 11.5px;
      font-weight: 500;
      text-decoration: none;
      max-width: 240px;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      transition: border-color 0.18s var(--ease-out), color 0.18s var(--ease-out), transform 0.16s var(--ease-out);
    }

    .source-chip:hover {
      border-color: rgba(207, 97, 67, 0.45);
      color: var(--text);
      transform: translateY(-1px);
    }

    .assistant-text {
      width: 100%;
      color: var(--text);
      font-size: 15px;
      font-weight: 400;
      line-height: 1.72;
      word-break: break-word;
      letter-spacing: -0.009em;
    }

    .assistant-text.streaming::after {
      content: "";
      display: inline-block;
      width: 2px;
      height: 16px;
      margin-left: 3px;
      vertical-align: -3px;
      border-radius: 2px;
      background: var(--accent-warm);
      box-shadow: 0 0 8px rgba(207, 97, 67, 0.45);
      animation: caretSoft 1.05s var(--ease-smooth) infinite;
    }

    @keyframes caretSoft {
      0%, 100% { opacity: 0.92; }
      50% { opacity: 0.15; }
    }

    .assistant-text > :first-child { margin-top: 0; }
    .assistant-text > :last-child { margin-bottom: 0; }
    .assistant-text p { margin: 0 0 12px; }
    .assistant-text strong { font-weight: 600; color: #f8f4ec; }
    .assistant-text h1, .assistant-text h2, .assistant-text h3 {
      margin: 22px 0 9px;
      font-weight: 600;
      line-height: 1.32;
      letter-spacing: -0.018em;
      color: #f8f4ec;
    }
    .assistant-text h1 { font-size: 19.5px; }
    .assistant-text h2 { font-size: 16.5px; }
    .assistant-text h3 { font-size: 15px; color: var(--text-2); }
    .assistant-text ul, .assistant-text ol { margin: 6px 0 13px; padding-left: 22px; }
    .assistant-text li { margin-bottom: 6px; padding-left: 2px; }
    .assistant-text li::marker { color: var(--accent); font-weight: 600; }
    .assistant-text blockquote {
      margin: 14px 0;
      padding: 7px 0 7px 15px;
      border-left: 2px solid rgba(207, 97, 67, 0.72);
      color: var(--text-2);
      font-style: italic;
      background: linear-gradient(90deg, rgba(207, 97, 67, 0.05), transparent);
      border-radius: 0 var(--r-sm) var(--r-sm) 0;
    }
    .assistant-text a {
      color: var(--accent-warm);
      text-decoration: underline;
      text-underline-offset: 2.5px;
      text-decoration-thickness: 1px;
      transition: color 0.15s var(--ease-out);
    }
    .assistant-text a:hover { color: #f2967c; }
    .assistant-text code.inline {
      font-family: var(--font-mono);
      font-size: 0.84em;
      background: var(--bg-elev);
      border: 1px solid var(--line);
      padding: 1.5px 6px;
      border-radius: 5px;
      color: #f2dfd4;
    }

    .math-inline {
      font-family: var(--font-mono);
      font-size: 0.86em;
      color: #f2dfd4;
      background: rgba(207, 97, 67, 0.1);
      border: 1px solid rgba(207, 97, 67, 0.22);
      padding: 1px 6px;
      border-radius: 5px;
    }
    .math-block {
      margin: 12px 0;
      padding: 11px 14px;
      border-radius: var(--r-md);
      background: var(--bg-elev);
      border: 1px solid var(--line);
      font-family: var(--font-mono);
      font-size: 12.5px;
      color: #f2dfd4;
      overflow-x: auto;
      white-space: pre-wrap;
    }

    .table-wrap {
      margin: 14px 0;
      border: 1px solid var(--line);
      border-radius: var(--r-md);
      overflow-x: auto;
      background: var(--bg-elev);
    }

    .assistant-text table { width: 100%; border-collapse: collapse; font-size: 13.5px; line-height: 1.5; }
    .assistant-text th, .assistant-text td {
      padding: 9px 13px;
      text-align: left;
      border-bottom: 1px solid var(--line);
    }
    .assistant-text th {
      font-weight: 600;
      color: var(--text);
      background: var(--bg-active);
      border-bottom-color: var(--line-strong);
      white-space: nowrap;
    }
    .assistant-text td { color: var(--text-2); }
    .assistant-text tbody tr:last-child td { border-bottom: 0; }
    .assistant-text tbody tr { transition: background 0.14s var(--ease-out); }
    .assistant-text tbody tr:hover td { background: rgba(255, 255, 255, 0.02); }

    .code-block {
      margin: 14px 0;
      border: 1px solid var(--line-strong);
      border-radius: var(--r-md);
      background: #0b0a09;
      overflow: hidden;
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.28);
      transition: border-color 0.2s var(--ease-out), box-shadow 0.2s var(--ease-out);
    }

    .code-block:hover {
      border-color: rgba(240, 235, 225, 0.2);
      box-shadow: 0 10px 28px rgba(0, 0, 0, 0.34);
    }

    .code-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      padding: 7.5px 10px 7.5px 12px;
      background: var(--bg-elev);
      border-bottom: 1px solid var(--line);
      font-size: 11.5px;
      color: var(--text-3);
      font-family: var(--font-mono);
    }

    .code-meta {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      min-width: 0;
      overflow: hidden;
    }

    .code-name {
      color: var(--text-2);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .code-lines {
      color: var(--text-4);
      font-size: 10.5px;
      flex-shrink: 0;
    }

    .code-btns { display: inline-flex; align-items: center; gap: 5px; flex-shrink: 0; }
    .code-head button {
      border: 1px solid var(--line);
      background: rgba(255, 255, 255, 0.02);
      color: var(--text-2);
      font-size: 11px;
      font-weight: 500;
      cursor: pointer;
      padding: 4px 8.5px;
      border-radius: 6px;
      transition: color 0.16s var(--ease-out), background 0.16s var(--ease-out), border-color 0.16s var(--ease-out), transform 0.14s var(--ease-spring);
      font-family: var(--font-sans);
      line-height: 1.2;
    }
    .code-head button:hover {
      color: var(--text);
      background: var(--bg-hover);
      border-color: var(--line-strong);
      transform: translateY(-0.5px);
    }
    .code-head button:active {
      transform: scale(0.94);
    }
    .code-head button.copy-btn.copied {
      color: #fff;
      background: var(--accent);
      border-color: var(--accent);
      box-shadow: 0 2px 10px rgba(207, 97, 67, 0.35);
    }

    .code-block pre {
      margin: 0;
      padding: 12.5px 14px;
      overflow-x: auto;
      font-family: var(--font-mono);
      font-size: 12.5px;
      line-height: 1.64;
      color: var(--text);
      scrollbar-width: thin;
      scrollbar-color: var(--line-strong) transparent;
    }

    .turn-meta {
      display: flex;
      align-items: center;
      gap: 10px;
      font-size: 11px;
      font-weight: 500;
      color: var(--text-4);
      padding: 2px 2px 0;
      min-height: 24px;
    }

    .turn-meta .acts {
      display: inline-flex;
      align-items: center;
      gap: 2px;
      opacity: 0.68;
      transition: opacity 0.2s var(--ease-out);
    }

    .turn:hover .turn-meta .acts,
    .turn:focus-within .turn-meta .acts,
    .turn.has-feedback .turn-meta .acts { opacity: 1; }
    @media (hover: none) { .turn-meta .acts { opacity: 1; } }

    .turn-meta button {
      border: 0;
      background: transparent;
      color: var(--text-4);
      font-size: 11px;
      font-weight: 500;
      padding: 2.5px 6px;
      cursor: pointer;
      border-radius: var(--r-sm);
      transition: color 0.16s var(--ease-out), background 0.16s var(--ease-out), transform 0.14s var(--ease-spring);
    }
    .turn-meta button:hover { color: var(--text-2); background: var(--bg-hover); }
    .turn-meta button:active { transform: scale(0.94); }

    .turn-meta button.icon-act {
      width: 24px;
      height: 24px;
      padding: 0;
      display: inline-grid;
      place-items: center;
      color: var(--text-3);
    }

    .turn-meta button.icon-act svg {
      width: 13.5px;
      height: 13.5px;
      flex-shrink: 0;
      transition: transform 0.22s var(--ease-spring);
    }

    .turn-meta button.icon-act:hover {
      color: var(--text);
      background: var(--bg-hover);
    }

    .turn-meta button.icon-act:hover svg {
      transform: scale(1.1);
    }

    .turn-meta button.icon-act:active svg {
      transform: scale(0.88);
    }

    .turn-meta button.icon-act.active-like {
      color: var(--accent-warm);
      background: var(--accent-soft);
    }

    .turn-meta button.icon-act.active-dislike {
      color: var(--danger);
      background: rgba(224, 94, 94, 0.12);
    }

    /* ─── CORTEX THINKING BLOSSOM ANIMATION ───────────────────── */
    .thinking {
      display: inline-flex;
      align-items: center;
      gap: 11px;
      padding: 6.5px 13px 6.5px 7px;
      border-radius: 999px;
      background: linear-gradient(135deg, rgba(207, 97, 67, 0.1), rgba(23, 21, 19, 0.82));
      border: 1px solid rgba(207, 97, 67, 0.24);
      box-shadow: 0 6px 20px rgba(0, 0, 0, 0.26), inset 0 1px 0 rgba(255, 255, 255, 0.04);
      color: var(--text-2);
      font-size: 13px;
      font-weight: 500;
      letter-spacing: -0.006em;
      animation: thinkPillIn 0.34s var(--ease-out) both;
    }

    @keyframes thinkPillIn {
      from { opacity: 0; transform: translateY(5px); }
      to { opacity: 1; transform: translateY(0); }
    }

    .think-blossom {
      position: relative;
      width: 25px;
      height: 25px;
      display: grid;
      place-items: center;
      flex-shrink: 0;
    }

    .think-blossom svg {
      width: 25px;
      height: 25px;
      overflow: visible;
      filter: drop-shadow(0 0 7px rgba(207, 97, 67, 0.28));
    }

    .think-rotor {
      transform-origin: 50px 50px;
      animation: blossomSpin 7.2s linear infinite;
    }

    .think-petal {
      transform-box: fill-box;
      transform-origin: 50% 100%;
      animation: petalBreathe 2.2s var(--ease-smooth) infinite;
    }

    .think-petal:nth-child(2) { animation-delay: -0.27s; }
    .think-petal:nth-child(3) { animation-delay: -0.55s; }
    .think-petal:nth-child(4) { animation-delay: -0.82s; }
    .think-petal:nth-child(5) { animation-delay: -1.1s; }
    .think-petal:nth-child(6) { animation-delay: -1.37s; }
    .think-petal:nth-child(7) { animation-delay: -1.65s; }
    .think-petal:nth-child(8) { animation-delay: -1.92s; }

    .think-core {
      transform-origin: 50px 50px;
      animation: coreHeartbeat 2.2s var(--ease-smooth) infinite;
    }

    .think-wave {
      transform-origin: 50px 50px;
      animation: waveRipple 2.4s var(--ease-out) infinite;
    }

    @keyframes blossomSpin {
      to { transform: rotate(360deg); }
    }

    @keyframes petalBreathe {
      0%, 100% { transform: scale(0.88); opacity: 0.76; }
      50% { transform: scale(1.04); opacity: 1; }
    }

    @keyframes coreHeartbeat {
      0%, 100% { transform: scale(0.92); }
      50% { transform: scale(1.1); }
    }

    @keyframes waveRipple {
      0% { transform: scale(0.65); opacity: 0.55; }
      100% { transform: scale(1.4); opacity: 0; }
    }

    .think-label-wrap {
      display: inline-flex;
      align-items: center;
      gap: 2px;
      color: var(--text-2);
    }

    .think-phase {
      color: var(--text-2);
      transition: opacity 0.25s var(--ease-smooth);
    }

    .think-ellipsis span {
      opacity: 0.25;
      color: var(--accent-warm);
      animation: thinkDot 1.5s var(--ease-smooth) infinite;
    }
    .think-ellipsis span:nth-child(2) { animation-delay: 0.25s; }
    .think-ellipsis span:nth-child(3) { animation-delay: 0.5s; }

    @keyframes thinkDot {
      0%, 80%, 100% { opacity: 0.22; transform: translateY(0); }
      40% { opacity: 1; transform: translateY(-1.2px); }
    }

    .err { color: var(--danger); font-weight: 500; }

    .scroll-btn {
      position: fixed;
      right: 20px;
      bottom: 136px;
      width: 34px;
      height: 34px;
      border-radius: 50%;
      border: 1px solid var(--line-strong);
      background: rgba(23, 21, 19, 0.92);
      backdrop-filter: blur(10px);
      -webkit-backdrop-filter: blur(10px);
      color: var(--text-2);
      display: none;
      place-items: center;
      cursor: pointer;
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.44);
      z-index: 15;
      transition: background 0.18s var(--ease-out), color 0.18s var(--ease-out), border-color 0.18s var(--ease-out), transform 0.24s var(--ease-spring), box-shadow 0.2s var(--ease-out), opacity 0.2s var(--ease-out);
    }

    .scroll-btn svg {
      width: 15px;
      height: 15px;
      transition: transform 0.24s var(--ease-spring), color 0.18s var(--ease-out);
    }

    .scroll-btn:hover {
      background: var(--bg-hover);
      border-color: rgba(207, 97, 67, 0.45);
      color: var(--text);
      transform: translateY(-2px);
      box-shadow: 0 10px 26px rgba(0, 0, 0, 0.52);
    }

    .scroll-btn:hover svg {
      transform: translateY(2px);
      color: var(--accent-warm);
    }

    .scroll-btn:active {
      transform: translateY(0) scale(0.94);
    }

    .scroll-btn.show { display: grid; animation: fadeSlideIn 0.22s var(--ease-out); }

    /* ─── COMPOSER & HOLD-TO-TALK VOICE ANIMATION ───────────── */
    .composer-wrap {
      padding: 4px 20px calc(16px + env(safe-area-inset-bottom));
      flex-shrink: 0;
      background: linear-gradient(180deg, rgba(15, 14, 13, 0), var(--bg) 28%);
    }

    .composer-inner {
      max-width: 720px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 8px;
      position: relative;
    }

    .voice-hud {
      display: none;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      padding: 8.5px 12px;
      border-radius: var(--r-md);
      background: rgba(207, 97, 67, 0.1);
      border: 1px solid rgba(207, 97, 67, 0.34);
      color: var(--text);
      font-size: 12.5px;
      animation: voiceHudIn 0.24s var(--ease-out) both;
    }

    .voice-hud.show { display: flex; }

    @keyframes voiceHudIn {
      from { opacity: 0; transform: translateY(6px); }
      to { opacity: 1; transform: translateY(0); }
    }

    .voice-hud-left {
      display: inline-flex;
      align-items: center;
      gap: 9px;
      min-width: 0;
      flex: 1;
    }

    .voice-bars {
      display: inline-flex;
      align-items: center;
      gap: 2.5px;
      height: 16px;
      flex-shrink: 0;
    }

    .voice-bars span {
      width: 3px;
      height: 6px;
      border-radius: 2px;
      background: var(--accent-warm);
      animation: voiceBar 0.85s var(--ease-smooth) infinite;
    }

    .voice-bars span:nth-child(2) { animation-delay: 0.14s; }
    .voice-bars span:nth-child(3) { animation-delay: 0.28s; }
    .voice-bars span:nth-child(4) { animation-delay: 0.42s; }

    @keyframes voiceBar {
      0%, 100% { height: 5px; opacity: 0.55; }
      50% { height: 15px; opacity: 1; }
    }

    .voice-hud-label {
      color: #f3b8a6;
      font-weight: 600;
      white-space: nowrap;
    }

    .voice-hud-preview {
      color: var(--text-2);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      font-style: italic;
    }

    .voice-hud-hint {
      color: var(--text-3);
      font-size: 11px;
      font-weight: 500;
      white-space: nowrap;
      flex-shrink: 0;
    }

    .tools {
      display: flex;
      align-items: center;
      gap: 5px;
      flex-wrap: wrap;
      padding: 0 2px;
      min-height: 26px;
    }

    .tool {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 5px 10.5px 5px 8.5px;
      border: 1px solid transparent;
      border-radius: var(--r-sm);
      background: transparent;
      color: var(--text-3);
      font-size: 12px;
      font-weight: 500;
      cursor: pointer;
      transition: background 0.18s var(--ease-out), color 0.18s var(--ease-out), border-color 0.18s var(--ease-out), transform 0.16s var(--ease-spring);
      user-select: none;
      white-space: nowrap;
    }

    .tool svg { width: 14px; height: 14px; flex-shrink: 0; transition: transform 0.24s var(--ease-spring); }
    .tool:hover { color: var(--text-2); background: var(--bg-hover); }
    .tool:active { transform: scale(0.96); }
    .tool.on {
      color: var(--accent-warm);
      background: var(--accent-soft);
      border-color: rgba(207, 97, 67, 0.28);
    }
    .tool.on svg { transform: scale(1.06); }
    .tool.on .label { font-weight: 600; }
    .tool.on:hover { background: rgba(207, 97, 67, 0.18); color: #f0896b; }

    .att-strip {
      display: none;
      flex-wrap: wrap;
      gap: 8px;
      padding: 8px 10px;
      border-radius: var(--r-md);
      background: var(--bg-elev);
      border: 1px solid var(--line);
      animation: fadeSlideIn 0.2s var(--ease-out);
    }

    .att-strip.show { display: flex; }

    .att-pill {
      position: relative;
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 4px 8px;
      border-radius: var(--r-sm);
      background: var(--bg-active);
      border: 1px solid var(--line-strong);
      font-size: 12px;
      color: var(--text-2);
      max-width: 240px;
      transition: border-color 0.16s var(--ease-out), transform 0.16s var(--ease-out);
    }

    .att-pill:hover { border-color: rgba(240, 235, 225, 0.22); }
    .att-pill img { width: 28px; height: 28px; object-fit: cover; border-radius: 4px; }
    .att-pill span { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .att-meta { color: var(--text-4); font-size: 10.5px; font-family: var(--font-mono); flex-shrink: 0; }

    .att-rm {
      border: 0;
      background: transparent;
      color: var(--text-3);
      cursor: pointer;
      font-size: 12px;
      line-height: 1;
      padding: 0 2px;
      transition: color 0.14s var(--ease-out), transform 0.14s var(--ease-out);
    }
    .att-rm:hover { color: var(--danger); transform: scale(1.12); }

    .add-menu {
      display: none;
      position: absolute;
      left: 0;
      bottom: 56px;
      min-width: 208px;
      padding: 6px;
      border-radius: var(--r-md);
      background: var(--bg-elev);
      border: 1px solid var(--line-strong);
      box-shadow: 0 14px 34px rgba(0, 0, 0, 0.52);
      z-index: 25;
      flex-direction: column;
      gap: 2px;
      transform-origin: bottom left;
      animation: menuPop 0.22s var(--ease-spring) both;
    }

    @keyframes menuPop {
      from { opacity: 0; transform: translateY(6px) scale(0.97); }
      to { opacity: 1; transform: translateY(0) scale(1); }
    }

    .add-menu.open { display: flex; }

    .add-opt {
      display: flex;
      align-items: center;
      gap: 10px;
      width: 100%;
      border: 0;
      background: transparent;
      color: var(--text);
      padding: 9px 11px;
      border-radius: var(--r-sm);
      font-size: 13px;
      font-weight: 500;
      text-align: left;
      cursor: pointer;
      transition: background 0.15s var(--ease-out), transform 0.14s var(--ease-out);
    }

    .add-opt:hover { background: var(--bg-hover); }
    .add-opt:active { transform: scale(0.98); }
    .add-opt svg { width: 15px; height: 15px; color: var(--accent-warm); flex-shrink: 0; }

    .composer {
      position: relative;
      display: flex;
      align-items: flex-end;
      gap: 8px;
      padding: 8.5px 10px 8.5px 9px;
      border-radius: var(--r-lg);
      background: linear-gradient(180deg, rgba(26, 23, 20, 0.94), rgba(21, 19, 17, 0.96));
      border: 1px solid var(--line-strong);
      box-shadow: 0 6px 24px rgba(0, 0, 0, 0.28), inset 0 1px 0 rgba(255, 255, 255, 0.035);
      overflow: hidden;
      transition: border-color 0.24s var(--ease-out), box-shadow 0.28s var(--ease-out), background 0.24s var(--ease-out);
    }

    .composer:focus-within {
      border-color: rgba(207, 97, 67, 0.42);
      background: linear-gradient(180deg, rgba(30, 26, 23, 0.96), rgba(24, 21, 19, 0.98));
      box-shadow: 0 10px 30px rgba(0, 0, 0, 0.38), 0 0 0 3px rgba(207, 97, 67, 0.08);
    }

    .composer.typing {
      border-color: rgba(207, 97, 67, 0.56);
    }

    .composer.voice-active {
      border-color: rgba(207, 97, 67, 0.7);
      background: linear-gradient(180deg, rgba(35, 26, 23, 0.96), rgba(26, 20, 18, 0.98));
      box-shadow: 0 10px 32px rgba(0, 0, 0, 0.42), 0 0 0 3px rgba(207, 97, 67, 0.14);
    }

    .plus-btn, .mic-btn {
      width: 31px;
      height: 31px;
      border: 0;
      border-radius: 50%;
      background: transparent;
      color: var(--text-3);
      font-size: 18px;
      line-height: 1;
      display: grid;
      place-items: center;
      cursor: pointer;
      flex-shrink: 0;
      transition: background 0.18s var(--ease-out), color 0.18s var(--ease-out), transform 0.24s var(--ease-spring), box-shadow 0.22s var(--ease-out);
    }

    .plus-btn { background: rgba(255, 255, 255, 0.04); color: var(--text-2); }
    .plus-btn:hover { background: var(--bg-active); color: var(--text); }
    .plus-btn:active { transform: scale(0.92); }
    .plus-btn.open {
      background: var(--accent-soft);
      color: var(--accent-warm);
      transform: rotate(45deg);
    }

    .mic-btn {
      position: relative;
      touch-action: none;
      user-select: none;
      -webkit-user-select: none;
      -webkit-touch-callout: none;
    }
    .mic-btn svg { width: 15px; height: 15px; flex-shrink: 0; transition: transform 0.2s var(--ease-spring); }
    .mic-btn:hover { background: rgba(255, 255, 255, 0.04); color: var(--text-2); }
    .mic-btn:active { transform: scale(0.93); }

    .mic-btn.listening {
      background: var(--accent);
      color: #fff;
      transform: scale(1.06);
      box-shadow: 0 0 0 4px rgba(207, 97, 67, 0.22);
    }

    .mic-btn.listening svg {
      transform: scale(1.06);
    }

    #prompt {
      flex: 1;
      border: 0;
      outline: 0;
      background: transparent;
      color: var(--text);
      font-family: var(--font-sans);
      font-size: 14.5px;
      font-weight: 450;
      line-height: 1.54;
      max-height: 140px;
      padding: 5px 0;
      resize: none;
      letter-spacing: -0.009em;
    }

    #prompt:focus-visible { outline: none; }
    #prompt::placeholder { color: var(--text-4); }

    .send-btn {
      width: 31px;
      height: 31px;
      border: 0;
      border-radius: 50%;
      background: var(--accent);
      color: #fff;
      font-size: 13px;
      font-weight: 700;
      display: grid;
      place-items: center;
      cursor: pointer;
      flex-shrink: 0;
      transition: opacity 0.18s var(--ease-out), transform 0.22s var(--ease-spring), box-shadow 0.22s var(--ease-out), background 0.18s var(--ease-out);
    }

    .send-btn:not(:disabled):not(.stop) {
      box-shadow: 0 2px 12px rgba(207, 97, 67, 0.34);
    }

    .composer.typing .send-btn:not(:disabled):not(.stop) {
      transform: scale(1.04);
      box-shadow: 0 3px 16px rgba(207, 97, 67, 0.46);
    }

    .send-btn:hover:not(:disabled) {
      background: var(--accent-warm);
      transform: translateY(-0.5px);
    }
    .send-btn:active:not(:disabled) { transform: scale(0.92); }
    .send-btn:disabled { opacity: 0.2; cursor: default; box-shadow: none; }
    .send-btn.stop { background: var(--text-2); color: var(--bg); font-size: 11px; border-radius: var(--r-sm); }

    .backdrop {
      display: none;
      position: fixed;
      inset: 0;
      background: rgba(0, 0, 0, 0.58);
      backdrop-filter: blur(3px);
      -webkit-backdrop-filter: blur(3px);
      z-index: 30;
      animation: fadeOnly 0.22s var(--ease-smooth);
    }
    .backdrop.show { display: block; }

    @keyframes fadeOnly {
      from { opacity: 0; }
      to { opacity: 1; }
    }

    /* ─── MODALS ────────────────────────────────────────────── */
    .modal-backdrop {
      display: none;
      position: fixed;
      inset: 0;
      background: rgba(0, 0, 0, 0.74);
      backdrop-filter: blur(6px);
      -webkit-backdrop-filter: blur(6px);
      z-index: 60;
      padding: 16px;
      align-items: center;
      justify-content: center;
      animation: fadeOnly 0.2s var(--ease-smooth);
    }
    .modal-backdrop.show { display: flex; }

    .modal-card {
      width: min(860px, 100%);
      height: min(82dvh, 720px);
      background: var(--bg-elev);
      border: 1px solid var(--line-strong);
      border-radius: var(--r-lg);
      box-shadow: 0 24px 64px rgba(0, 0, 0, 0.6);
      display: flex;
      flex-direction: column;
      overflow: hidden;
      animation: modalCardIn 0.28s var(--ease-out) both;
    }

    .sys-card {
      width: min(540px, 100%);
      background: var(--bg-elev);
      border: 1px solid var(--line-strong);
      border-radius: var(--r-lg);
      box-shadow: 0 24px 64px rgba(0, 0, 0, 0.6);
      display: flex;
      flex-direction: column;
      overflow: hidden;
      animation: modalCardIn 0.28s var(--ease-out) both;
    }

    @keyframes modalCardIn {
      from { opacity: 0; transform: translateY(10px) scale(0.98); }
      to { opacity: 1; transform: translateY(0) scale(1); }
    }

    .sys-body {
      padding: 14px;
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    .sys-textarea {
      width: 100%;
      min-height: 150px;
      max-height: 50dvh;
      resize: vertical;
      padding: 11px 13px;
      border-radius: var(--r-md);
      border: 1px solid var(--line-strong);
      background: var(--bg);
      color: var(--text);
      font-size: 13.5px;
      line-height: 1.58;
      outline: none;
      transition: border-color 0.2s var(--ease-out), box-shadow 0.2s var(--ease-out);
    }

    .sys-textarea:focus {
      border-color: rgba(207, 97, 67, 0.55);
      box-shadow: 0 0 0 3px rgba(207, 97, 67, 0.1);
    }

    .sys-foot {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      padding: 10px 14px;
      border-top: 1px solid var(--line);
    }

    .camera-card {
      width: min(520px, 100%);
      max-height: 90dvh;
      background: var(--bg-elev);
      border: 1px solid var(--line-strong);
      border-radius: var(--r-lg);
      box-shadow: 0 24px 64px rgba(0, 0, 0, 0.6);
      display: flex;
      flex-direction: column;
      overflow: hidden;
      animation: modalCardIn 0.28s var(--ease-out) both;
    }

    .modal-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 10.5px 14px;
      border-bottom: 1px solid var(--line);
      font-size: 13px;
      font-weight: 600;
      color: var(--text);
    }

    .modal-frame { flex: 1; width: 100%; border: 0; background: #fff; }

    .camera-stage {
      position: relative;
      background: #080706;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      min-height: 240px;
      max-height: 62dvh;
      overflow: hidden;
      padding: 12px;
      text-align: center;
    }

    .camera-stage video {
      width: 100%;
      max-height: 56dvh;
      object-fit: cover;
      display: block;
      border-radius: var(--r-sm);
    }
    .camera-stage video.hidden { display: none; }

    .camera-err {
      display: none;
      flex-direction: column;
      align-items: center;
      gap: 10px;
      font-size: 13px;
      color: var(--text-2);
      line-height: 1.5;
      max-width: 360px;
    }
    .camera-err.show { display: flex; }

    .camera-foot {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      padding: 12px 14px;
      border-top: 1px solid var(--line);
    }

    .cam-btn {
      padding: 8px 14px;
      border-radius: var(--r-sm);
      border: 1px solid var(--line-strong);
      background: var(--bg-hover);
      color: var(--text);
      font-size: 13px;
      font-weight: 500;
      cursor: pointer;
      transition: background 0.16s var(--ease-out), border-color 0.16s var(--ease-out), transform 0.14s var(--ease-spring);
    }
    .cam-btn:hover { background: var(--bg-active); border-color: rgba(240, 235, 225, 0.22); }
    .cam-btn:active { transform: scale(0.96); }
    .cam-btn:disabled { opacity: 0.35; cursor: default; }
    .cam-btn.primary {
      background: var(--accent);
      border-color: var(--accent);
      color: #fff;
      font-weight: 600;
    }
    .cam-btn.primary:hover:not(:disabled) { background: var(--accent-warm); border-color: var(--accent-warm); }

    @media (prefers-reduced-motion: reduce) {
      *, *::before, *::after {
        animation-duration: 0.01ms !important;
        animation-iteration-count: 1 !important;
        transition-duration: 0.01ms !important;
        scroll-behavior: auto !important;
      }
    }

    @media (max-width: 820px) {
      .sidebar {
        position: fixed;
        top: 0;
        bottom: 0;
        left: 0;
        transform: translateX(-100%);
      }
      .sidebar.open { transform: translateX(0); box-shadow: 16px 0 48px rgba(0, 0, 0, 0.55); }
      .topbar { padding-left: 14px; padding-right: 14px; }
      .top-action-label { display: none; }
      .stream { padding: 0 14px; }
      .composer-wrap { padding: 4px 14px calc(12px + env(safe-area-inset-bottom)); }
      .tool { padding: 5px 9px 5px 7px; font-size: 11.5px; }
      .tool svg { width: 13px; height: 13px; }
      .voice-hud-hint { display: none; }
    }

    @media (min-width: 821px) {
      #menuBtn, #closeSidebarBtn { display: none; }
      .backdrop { display: none !important; }
    }
  </style>
</head>
<body>
  <div class="app">
    <div id="backdrop" class="backdrop"></div>

    <aside id="sidebar" class="sidebar">
      <div class="sidebar-head">
        <div class="brand"><span class="brand-dot"></span><span>cortex</span></div>
        <button id="closeSidebarBtn" class="icon-btn" type="button" title="Закрыть">✕</button>
      </div>
      <button id="newChatBtn" class="new-chat" type="button"><span class="plus">＋</span><span>Новый чат</span></button>
      <div class="chat-search-wrap">
        <input id="chatSearch" class="chat-search" type="search" placeholder="Поиск по чатам…" aria-label="Поиск по чатам" />
      </div>
      <div class="sidebar-label">История</div>
      <div id="chatList" class="chat-list"></div>
      <div class="sidebar-foot">
        <span class="dot" id="footDot"></span>
        <span id="footStatus">Готов к работе</span>
      </div>
    </aside>

    <main class="main">
      <header class="topbar">
        <div class="topbar-left">
          <button id="menuBtn" class="icon-btn" type="button" aria-label="Меню">☰</button>
          <div id="chatTitle" class="chat-title">cortex</div>
        </div>
        <div class="topbar-right">
          <button id="sysPromptBtn" class="top-action-btn" type="button" title="Системная инструкция для чата">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z"/>
              <circle cx="12" cy="12" r="3"/>
            </svg>
            <span class="top-action-label">Инструкция</span>
          </button>
          <button id="exportMdBtn" class="top-action-btn" type="button" title="Скачать чат в Markdown">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M12 3v12"/>
              <path d="m7 10 5 5 5-5"/>
              <path d="M5 20h14"/>
            </svg>
            <span class="top-action-label">.md</span>
          </button>
          <div id="status" class="status"><span class="status-dot"></span><span id="statusText">готов</span></div>
        </div>
      </header>

      <section id="stream" class="stream" aria-live="polite">
        <div id="flowerStage" class="flower-stage" aria-hidden="true">
          <svg viewBox="0 0 400 400" role="img" aria-label="Cortex">
            <defs>
              <radialGradient id="glow">
                <stop offset="0" stop-color="#e0643a" stop-opacity="0.46" />
                <stop offset="0.55" stop-color="#cf6143" stop-opacity="0.16" />
                <stop offset="1" stop-color="#cf6143" stop-opacity="0" />
              </radialGradient>
              <path id="petal" d="M0,-8 C30,-40 34,-100 0,-135 C-34,-100 -30,-40 0,-8 Z" />
            </defs>
            <g id="flower">
              <circle id="glowc" r="190" fill="url(#glow)" opacity="0" />
              <g id="halo"></g>
              <g id="petals"></g>
              <g id="inner"></g>
              <circle id="ring" r="22" fill="none" stroke="#ece6db" stroke-width="1.5" opacity="0" />
              <circle id="dot" r="10" fill="#ece6db" />
            </g>
            <text id="word" x="200" y="318" text-anchor="middle"
                  font-family="Cormorant Garamond, Georgia, serif"
                  font-weight="600" font-size="52" letter-spacing="12" fill="#ece6db"></text>
          </svg>
          <div id="introGreeting" class="intro-greeting">
            <span class="line1">Чем могу помочь</span>
            <span class="line2">сегодня?</span>
          </div>
        </div>
      </section>

      <button id="scrollBtn" class="scroll-btn" type="button" title="Вниз" aria-label="Прокрутить вниз">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M12 5v14"/>
          <path d="m6 13 6 6 6-6"/>
        </svg>
      </button>

      <div class="composer-wrap">
        <div class="composer-inner">
          <div id="voiceHud" class="voice-hud" role="status" aria-live="polite">
            <div class="voice-hud-left">
              <div class="voice-bars" aria-hidden="true">
                <span></span><span></span><span></span><span></span>
              </div>
              <span class="voice-hud-label">Запись голоса</span>
              <span id="voicePreview" class="voice-hud-preview">Говорите…</span>
            </div>
            <span class="voice-hud-hint">Отпустите для отправки</span>
          </div>

          <div id="attStrip" class="att-strip" aria-label="Вложения"></div>

          <div id="addMenu" class="add-menu" role="menu" aria-label="Добавить вложение">
            <button id="pickPhotoBtn" class="add-opt" type="button" role="menuitem">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <rect width="18" height="18" x="3" y="3" rx="2" ry="2"/>
                <circle cx="9" cy="9" r="2"/>
                <path d="m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21"/>
              </svg>
              <span>Фото</span>
            </button>
            <button id="pickCameraBtn" class="add-opt" type="button" role="menuitem">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3Z"/>
                <circle cx="12" cy="13" r="3"/>
              </svg>
              <span>Открыть камеру</span>
            </button>
            <button id="pickFilesBtn" class="add-opt" type="button" role="menuitem">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/>
                <path d="M14 2v4a2 2 0 0 0 2 2h4"/>
              </svg>
              <span>Файлы</span>
            </button>
          </div>

          <input id="photoInput" type="file" accept="image/*" multiple hidden />
          <input id="cameraFallbackInput" type="file" accept="image/*" capture hidden />
          <input id="filesInput" type="file" accept="*/*" multiple hidden />

          <div class="tools" role="toolbar" aria-label="Инструменты">
            <button id="toolReasoning" class="tool" type="button" aria-pressed="false" title="Рассуждение — модель будет думать пошагово">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M12 4.5a3.5 3.5 0 0 0-3.5 3.5c0 .5.1 1 .3 1.4A3.5 3.5 0 0 0 6 12.6c0 .9.4 1.8 1 2.4A3 3 0 0 0 6 17.3 3 3 0 0 0 9 20.3a3 3 0 0 0 3-3V4.5Z"/>
                <path d="M12 4.5A3.5 3.5 0 0 1 15.5 8c0 .5-.1 1-.3 1.4A3.5 3.5 0 0 1 18 12.6c0 .9-.4 1.8-1 2.4A3 3 0 0 1 18 17.3a3 3 0 0 1-3 3 3 3 0 0 1-3-3V4.5Z"/>
              </svg>
              <span class="label">Рассуждение</span>
            </button>
            <button id="toolSearch" class="tool" type="button" aria-pressed="false" title="Поиск — искать в интернете">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <circle cx="10.5" cy="10.5" r="6.5"/>
                <path d="m20 20-4.8-4.8"/>
              </svg>
              <span class="label">Поиск</span>
            </button>
          </div>

          <form id="composerForm" class="composer">
            <button id="plusBtn" class="plus-btn" type="button" aria-expanded="false" aria-controls="addMenu" title="Добавить фото, камеру или файл">+</button>
            <textarea id="prompt" rows="1" placeholder="Спросите cortex…"></textarea>
            <button id="micBtn" class="mic-btn" type="button" title="Удерживайте для голосового ввода, отпустите для отправки" aria-label="Удерживайте для голосового ввода">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <rect width="6" height="11" x="9" y="3" rx="3"/>
                <path d="M19 10v1a7 7 0 0 1-14 0v-1"/>
                <line x1="12" x2="12" y1="18" y2="21"/>
                <line x1="8" x2="16" y1="21" y2="21"/>
              </svg>
            </button>
            <button id="sendBtn" class="send-btn" type="submit" title="Отправить" disabled>↑</button>
          </form>
        </div>
      </div>
    </main>
  </div>

  <div id="sysModal" class="modal-backdrop" role="dialog" aria-modal="true" aria-label="Системная инструкция">
    <div class="sys-card">
      <div class="modal-head">
        <span>Системная инструкция чата</span>
        <button id="closeSysBtn" class="icon-btn" type="button" title="Закрыть">✕</button>
      </div>
      <div class="sys-body">
        <textarea id="sysTextarea" class="sys-textarea" placeholder="Например: Отвечай кратко и по делу. Если привожу код, используй современный стандарт без лишних комментариев."></textarea>
      </div>
      <div class="sys-foot">
        <button id="clearSysBtn" class="cam-btn" type="button">Очистить</button>
        <button id="saveSysBtn" class="cam-btn primary" type="button">Сохранить</button>
      </div>
    </div>
  </div>

  <div id="cameraModal" class="modal-backdrop" role="dialog" aria-modal="true" aria-label="Камера">
    <div class="camera-card">
      <div class="modal-head">
        <span>Камера</span>
        <button id="closeCameraBtn" class="icon-btn" type="button" title="Закрыть">✕</button>
      </div>
      <div class="camera-stage">
        <video id="cameraVideo" autoplay playsinline muted></video>
        <div id="cameraErr" class="camera-err">
          <div id="cameraErrText">Камера недоступна.</div>
          <button id="cameraManualPickBtn" class="cam-btn" type="button">Выбрать фото / снимок</button>
        </div>
      </div>
      <div class="camera-foot">
        <button id="switchCamBtn" class="cam-btn" type="button">Развернуть</button>
        <button id="snapBtn" class="cam-btn primary" type="button" disabled>Снять</button>
      </div>
    </div>
  </div>

  <div id="previewModal" class="modal-backdrop" role="dialog" aria-modal="true" aria-label="Предпросмотр HTML">
    <div class="modal-card">
      <div class="modal-head">
        <span>Предпросмотр HTML</span>
        <button id="closePreviewBtn" class="icon-btn" type="button" title="Закрыть">✕</button>
      </div>
      <iframe id="previewFrame" class="modal-frame" sandbox="allow-scripts"></iframe>
    </div>
  </div>

  <script>
    /* ─── Intro Animation (Only on First Visit) ────────────── */
    (function () {
      "use strict";
      const FIRST_VISIT_KEY = "cortex_first_visit_done_v1";
      const NS = "http://www.w3.org/2000/svg";
      const T = 6.5;
      const ANG = [0, 135, 270, 45, 180, 315, 90, 225];
      const START = [0.7, 1.4, 1.65, 1.9, 2.25, 2.5, 2.95, 3.15];
      const DUR = 0.55;
      const LETTERS = "cortex".split("");

      const clamp = (x) => Math.max(0, Math.min(1, x));
      const out = (p) => 1 - Math.pow(1 - p, 3);
      const back = (p) => { const c = 1.4; return 1 + (c + 1) * Math.pow(p - 1, 3) + c * Math.pow(p - 1, 2); };
      const inOut = (p) => (p < 0.5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2);

      const petalsGroup = document.getElementById("petals");
      const innerGroup = document.getElementById("inner");
      const haloGroup = document.getElementById("halo");
      const petals = [];
      const inner = [];
      const halos = [];

      function mk(tag, attrs, parent) {
        const el = document.createElementNS(NS, tag);
        for (const k in attrs) el.setAttribute(k, attrs[k]);
        parent.appendChild(el);
        return el;
      }

      ANG.forEach(() => {
        petals.push(mk("use", { href: "#petal", fill: "#cf6143", "fill-opacity": "0.95", stroke: "#7a3420", "stroke-width": "1" }, petalsGroup));
        halos.push(mk("use", { href: "#petal", fill: "none", stroke: "#3b2018", "stroke-width": "1.6" }, haloGroup));
        inner.push(mk("use", { href: "#petal", fill: "#8a3b24", "fill-opacity": "0.5", stroke: "#6f2e1b", "stroke-width": "1.2" }, innerGroup));
      });

      const word = document.getElementById("word");
      const spans = LETTERS.map((ch) => {
        const s = mk("tspan", { "fill-opacity": "0" }, word);
        s.textContent = ch;
        return s;
      });

      const flower = document.getElementById("flower");
      const dot = document.getElementById("dot");
      const ring = document.getElementById("ring");
      const glow = document.getElementById("glowc");
      const stage = document.getElementById("flowerStage");

      function hasSeenFirstVisit() {
        try {
          return localStorage.getItem(FIRST_VISIT_KEY) === "1";
        } catch (_) {
          return false;
        }
      }

      function markFirstVisitSeen() {
        try {
          localStorage.setItem(FIRST_VISIT_KEY, "1");
        } catch (_) {}
      }

      function hideImmediately() {
        stage.classList.remove("settled", "dismissed");
        stage.classList.add("hidden");
      }

      function render(t) {
        dot.setAttribute("r", (10 * out(clamp(t / 0.45))).toFixed(2));
        const rp = out(clamp((t - 0.15) / 0.52));
        const rf = 1 - clamp((t - 3.75) / 0.45);
        ring.setAttribute("r", (10 + 12 * rp).toFixed(2));
        ring.setAttribute("opacity", (0.5 * rp * rf).toFixed(3));

        ANG.forEach((angle, i) => {
          const p = clamp((t - START[i]) / DUR);
          const s = Math.max(back(p), 0.0001);
          const rot = angle - 28 * (1 - out(p));
          petals[i].setAttribute("transform", "rotate(" + rot.toFixed(2) + ") scale(" + s.toFixed(4) + ")");
          petals[i].setAttribute("opacity", clamp(p * 4).toFixed(3));

          const q = clamp((t - START[i] - 0.11) / DUR);
          const s2 = Math.max(out(q) * 0.58, 0.0001);
          inner[i].setAttribute("transform", "rotate(" + (angle + 22.5) + ") scale(" + s2.toFixed(4) + ")");
          inner[i].setAttribute("opacity", clamp(q * 3).toFixed(3));
        });

        const f = clamp((t - 3.7) / 0.52);
        const pulse = 1 + 0.05 * Math.sin(Math.PI * f);
        const ho = Math.sin(Math.PI * f) * 0.85;
        halos.forEach((h, i) => {
          h.setAttribute("transform", "rotate(" + ANG[i] + ") scale(1.06)");
          h.setAttribute("opacity", ho.toFixed(3));
        });

        const u = inOut(clamp((t - 4.2) / 0.82));
        flower.setAttribute("transform", "translate(200 " + (200 - 52 * u).toFixed(2) + ") scale(" + ((1 - 0.4 * u) * pulse).toFixed(4) + ")");
        spans.forEach((s, i) => {
          s.setAttribute("fill-opacity", out(clamp((t - 4.45 - i * 0.1) / 0.38)).toFixed(3));
        });

        const g = inOut(clamp((t - 5.2) / 1.0));
        glow.setAttribute("opacity", (g * (0.85 + 0.15 * Math.sin(t * 2.6))).toFixed(3));
      }

      const reduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      const alreadyVisited = hasSeenFirstVisit();

      let animToken = 0;
      let now = 0;
      let last = 0;
      let active = !alreadyVisited && !reduced;
      let settled = false;
      let dismissTimer = null;

      function settle(token) {
        if (token !== animToken || settled) return;
        settled = true;
        markFirstVisitSeen();
        requestAnimationFrame(() => {
          if (token !== animToken) return;
          requestAnimationFrame(() => {
            if (token === animToken) stage.classList.add("settled");
          });
        });
      }

      if (alreadyVisited) {
        hideImmediately();
      } else if (reduced) {
        render(T);
        markFirstVisitSeen();
        stage.classList.add("settled");
        settled = true;
      } else {
        render(0);
      }

      function tick(token, ts) {
        if (token !== animToken || !active) return;
        if (!stage.classList.contains("hidden")) {
          const dt = last ? Math.min((ts - last) / 1000, 0.1) : 0;
          now += dt;
          if (now >= T) {
            now = T;
            render(T);
            active = false;
            settle(token);
            return;
          }
          render(now);
        }
        last = ts;
        requestAnimationFrame((nextTs) => tick(token, nextTs));
      }

      window.CortexFlower = {
        reset() {
          markFirstVisitSeen();
          animToken += 1;
          if (dismissTimer) {
            clearTimeout(dismissTimer);
            dismissTimer = null;
          }
          active = false;
          settled = false;
          hideImmediately();
        },
        dismiss() {
          markFirstVisitSeen();
          if (stage.classList.contains("hidden") || stage.classList.contains("dismissed")) return;
          stage.classList.add("dismissed");
          if (dismissTimer) clearTimeout(dismissTimer);
          dismissTimer = setTimeout(() => {
            dismissTimer = null;
            if (stage.classList.contains("dismissed")) stage.classList.add("hidden");
          }, 560);
        }
      };

      if (active) {
        const initialToken = animToken;
        requestAnimationFrame((ts) => tick(initialToken, ts));
      }
    })();

    /* ─── Cortex Client (Release) ───────────────────────────── */
    (function () {
      "use strict";

      const isHttpProtocol = /^https?:$/i.test(window.location.protocol);
      const API = isHttpProtocol ? window.location.origin : "";
      const STORAGE_KEYS = {
        activeChat: "cortex_active_chat_id",
        tools: "cortex_tools",
        draft: "cortex_draft",
        cache: "cortex_history_cache",
        sysPrompts: "cortex_sys_prompts"
      };
      const MAX_FILE_BYTES = 12 * 1024 * 1024;
      const MAX_IMAGE_SIDE = 1600;
      const REQUEST_TIMEOUT_MS = 60000;

      const state = {
        chatId: localStorage.getItem(STORAGE_KEYS.activeChat) || null,
        chats: [],
        historyCache: {},
        sysPrompts: {},
        searchQuery: "",
        sending: false,
        abort: null,
        turnsWrap: null,
        attachments: [],
        menuOpen: false,
        facingMode: "environment",
        mediaStream: null,
        cameraSessionToken: 0,
        recognition: null,
        holdPressed: false,
        listening: false,
        holdSendOnRelease: false,
        voiceFinalText: "",
        voiceInterimText: "",
        voiceBaseText: "",
        voiceReleaseTimer: null,
        voiceLastHeardText: "",
        typingTimer: null,
        lastFocusedBeforeModal: null,
        tools: { reasoning: false, search: false }
      };

      function safeParseJson(raw, fallback) {
        if (!raw) return fallback;
        try {
          const parsed = JSON.parse(raw);
          return parsed !== null && typeof parsed === "object" ? parsed : fallback;
        } catch (_) {
          return fallback;
        }
      }

      const savedTools = safeParseJson(localStorage.getItem(STORAGE_KEYS.tools), {});
      state.tools.reasoning = Boolean(savedTools.reasoning);
      state.tools.search = Boolean(savedTools.search);
      state.historyCache = safeParseJson(localStorage.getItem(STORAGE_KEYS.cache), {});
      state.sysPrompts = safeParseJson(localStorage.getItem(STORAGE_KEYS.sysPrompts), {});

      const $ = (id) => document.getElementById(id);
      const el = {
        sidebar: $("sidebar"),
        backdrop: $("backdrop"),
        menuBtn: $("menuBtn"),
        closeSidebarBtn: $("closeSidebarBtn"),
        newChatBtn: $("newChatBtn"),
        chatSearch: $("chatSearch"),
        chatList: $("chatList"),
        chatTitle: $("chatTitle"),
        sysPromptBtn: $("sysPromptBtn"),
        exportMdBtn: $("exportMdBtn"),
        status: $("status"),
        statusText: $("statusText"),
        footDot: $("footDot"),
        footStatus: $("footStatus"),
        stream: $("stream"),
        flowerStage: $("flowerStage"),
        scrollBtn: $("scrollBtn"),
        form: $("composerForm"),
        voiceHud: $("voiceHud"),
        voicePreview: $("voicePreview"),
        plusBtn: $("plusBtn"),
        addMenu: $("addMenu"),
        pickPhotoBtn: $("pickPhotoBtn"),
        pickCameraBtn: $("pickCameraBtn"),
        pickFilesBtn: $("pickFilesBtn"),
        photoInput: $("photoInput"),
        cameraFallbackInput: $("cameraFallbackInput"),
        filesInput: $("filesInput"),
        input: $("prompt"),
        micBtn: $("micBtn"),
        sendBtn: $("sendBtn"),
        toolReasoning: $("toolReasoning"),
        toolSearch: $("toolSearch"),
        attStrip: $("attStrip"),
        sysModal: $("sysModal"),
        closeSysBtn: $("closeSysBtn"),
        sysTextarea: $("sysTextarea"),
        clearSysBtn: $("clearSysBtn"),
        saveSysBtn: $("saveSysBtn"),
        cameraModal: $("cameraModal"),
        cameraVideo: $("cameraVideo"),
        cameraErr: $("cameraErr"),
        cameraErrText: $("cameraErrText"),
        cameraManualPickBtn: $("cameraManualPickBtn"),
        closeCameraBtn: $("closeCameraBtn"),
        switchCamBtn: $("switchCamBtn"),
        snapBtn: $("snapBtn"),
        previewModal: $("previewModal"),
        previewFrame: $("previewFrame"),
        closePreviewBtn: $("closePreviewBtn")
      };

      /* ─── Storage & Context Helpers ─────────────────────────── */
      function compactAttachmentsForCache(atts) {
        if (!Array.isArray(atts) || !atts.length) return [];
        return atts.map((a) => ({
          name: a.name || "file",
          type: a.type || "application/octet-stream",
          size: a.size || 0
        }));
      }

      function compactCacheObject(cacheObj) {
        const out = {};
        Object.keys(cacheObj).forEach((k) => {
          const arr = Array.isArray(cacheObj[k]) ? cacheObj[k] : [];
          out[k] = arr.slice(-40).map((m) => ({
            role: m.role,
            content: String(m.content || "").slice(0, 12000),
            reasoning: m.reasoning ? String(m.reasoning).slice(0, 6000) : "",
            sources: Array.isArray(m.sources) ? m.sources.slice(0, 8) : [],
            attachments: compactAttachmentsForCache(m.attachments)
          }));
        });
        return out;
      }

      function saveCache() {
        const serialized = JSON.stringify(state.historyCache);
        try {
          localStorage.setItem(STORAGE_KEYS.cache, serialized);
        } catch (_) {
          state.historyCache = compactCacheObject(state.historyCache);
          try {
            localStorage.setItem(STORAGE_KEYS.cache, JSON.stringify(state.historyCache));
          } catch (_) {
            const keys = Object.keys(state.historyCache);
            if (keys.length > 5) {
              keys.slice(0, keys.length - 5).forEach((k) => delete state.historyCache[k]);
              try { localStorage.setItem(STORAGE_KEYS.cache, JSON.stringify(state.historyCache)); } catch (_) {}
            }
          }
        }
      }

      function saveSysPrompts() {
        try { localStorage.setItem(STORAGE_KEYS.sysPrompts, JSON.stringify(state.sysPrompts)); } catch (_) {}
      }

      function sysKeyForCurrentChat() {
        return state.chatId ? String(state.chatId) : "__draft__";
      }

      function getCurrentSysPrompt() {
        return state.sysPrompts[sysKeyForCurrentChat()] || "";
      }

      function syncSysBtnState() {
        el.sysPromptBtn.classList.toggle("has-sys", Boolean(getCurrentSysPrompt()));
      }

      function setCurrentSysPrompt(val) {
        const k = sysKeyForCurrentChat();
        const trimmed = String(val || "").trim();
        if (trimmed) state.sysPrompts[k] = trimmed;
        else delete state.sysPrompts[k];
        saveSysPrompts();
        syncSysBtnState();
      }

      function appendCachedMsg(chatId, msg) {
        if (!chatId) return;
        const key = String(chatId);
        if (!Array.isArray(state.historyCache[key])) state.historyCache[key] = [];
        state.historyCache[key].push({
          role: msg.role,
          content: msg.content,
          reasoning: msg.reasoning || "",
          sources: Array.isArray(msg.sources) ? msg.sources : [],
          attachments: compactAttachmentsForCache(msg.attachments)
        });
        saveCache();
      }

      function setCachedMessages(chatId, msgs) {
        if (!chatId) return;
        state.historyCache[String(chatId)] = (Array.isArray(msgs) ? msgs : []).map((m) => ({
          role: m.role,
          content: m.content ?? m.text ?? m.message ?? "",
          reasoning: m.reasoning || "",
          sources: Array.isArray(m.sources) ? m.sources : (Array.isArray(m.citations) ? m.citations : []),
          attachments: compactAttachmentsForCache(m.attachments)
        }));
        saveCache();
      }

      function migrateChatData(prevKey, nextKey) {
        if (!nextKey || prevKey === nextKey) return;
        let changed = false;
        if (prevKey && Array.isArray(state.historyCache[prevKey])) {
          const existingNext = Array.isArray(state.historyCache[nextKey]) ? state.historyCache[nextKey] : [];
          state.historyCache[nextKey] = state.historyCache[prevKey].concat(existingNext);
          delete state.historyCache[prevKey];
          changed = true;
        }
        if (changed) saveCache();

        if (prevKey && state.sysPrompts[prevKey] && !state.sysPrompts[nextKey]) {
          state.sysPrompts[nextKey] = state.sysPrompts[prevKey];
          delete state.sysPrompts[prevKey];
          saveSysPrompts();
        }
        syncSysBtnState();
      }

      function syncHeight() {
        const h = window.visualViewport ? window.visualViewport.height : window.innerHeight;
        document.documentElement.style.setProperty("--app-height", h + "px");
      }

      function setChatId(id) {
        const prevKey = state.chatId ? String(state.chatId) : "__draft__";
        const nextId = id ? String(id) : null;
        state.chatId = nextId;
        if (nextId) {
          try { localStorage.setItem(STORAGE_KEYS.activeChat, nextId); } catch (_) {}
          migrateChatData(prevKey, nextId);
        } else {
          try { localStorage.removeItem(STORAGE_KEYS.activeChat); } catch (_) {}
          syncSysBtnState();
        }
      }

      function getChatId(item) {
        return item && typeof item === "object" ? (item.id ?? item.chat_id ?? null) : item;
      }

      function getChatTitle(item) {
        const id = getChatId(item);
        if (item && typeof item === "object" && (item.title || item.name)) return String(item.title || item.name);
        return id ? ("чат " + String(id).slice(0, 6)) : "cortex";
      }

      function isDefaultTitleText(titleText) {
        const t = String(titleText || "").trim();
        return !t || t === "cortex" || /^чат [a-zA-Z0-9_-]{1,8}$/.test(t);
      }

      function registerChat(id, promptText) {
        if (!id) return;
        const nextKey = String(id);
        const alreadyActive = String(state.chatId) === nextKey;
        setChatId(nextKey);
        const exists = state.chats.some((c) => String(getChatId(c)) === nextKey);
        if (!exists) {
          const base = (promptText || "").trim();
          const short = base ? (base.length > 34 ? base.slice(0, 34) + "…" : base) : ("чат " + nextKey.slice(0, 6));
          state.chats.unshift({ id: nextKey, title: short });
          if (!alreadyActive || isDefaultTitleText(el.chatTitle.textContent)) {
            el.chatTitle.textContent = short;
          }
        }
        renderChatList();
      }

      function setStatus(mode, label) {
        el.status.className = "status" + (mode ? " " + mode : "");
        el.statusText.textContent = label;
        el.footDot.className = "dot" + (mode === "busy" ? " busy" : mode === "error" ? " err" : "");
        el.footStatus.textContent =
          mode === "busy" ? "Думает…" :
          mode === "error" ? "Ошибка сети/сервера" :
          mode === "stopped" ? "Остановлено" :
          "Готов к работе";
      }

      function setDrawer(open) {
        el.sidebar.classList.toggle("open", Boolean(open));
        el.backdrop.classList.toggle("show", Boolean(open));
      }

      function setAddMenu(open) {
        state.menuOpen = Boolean(open);
        el.addMenu.classList.toggle("open", state.menuOpen);
        el.plusBtn.classList.toggle("open", state.menuOpen);
        el.plusBtn.setAttribute("aria-expanded", String(state.menuOpen));
      }

      function dismissFlower() {
        if (el.input.value.trim().length > 0 || state.attachments.length > 0 || state.listening) {
          window.CortexFlower.dismiss();
        }
      }

      function triggerTypingPulse() {
        if (!el.input.value.trim()) {
          el.form.classList.remove("typing");
          return;
        }
        el.form.classList.add("typing");
        if (state.typingTimer) clearTimeout(state.typingTimer);
        state.typingTimer = setTimeout(() => {
          state.typingTimer = null;
          el.form.classList.remove("typing");
        }, 550);
      }

      function syncSend() {
        if (state.sending) {
          el.sendBtn.disabled = false;
          el.sendBtn.classList.add("stop");
          el.sendBtn.type = "button";
          el.sendBtn.textContent = "■";
          el.sendBtn.title = "Остановить";
        } else {
          const hasContent = Boolean(el.input.value.trim() || state.attachments.length > 0);
          el.sendBtn.disabled = !hasContent;
          el.sendBtn.classList.remove("stop");
          el.sendBtn.type = "submit";
          el.sendBtn.textContent = "↑";
          el.sendBtn.title = "Отправить";
        }
      }

      function resizeInput() {
        el.input.style.height = "auto";
        el.input.style.height = Math.min(el.input.scrollHeight, 140) + "px";
        try { localStorage.setItem(STORAGE_KEYS.draft, el.input.value); } catch (_) {}
        dismissFlower();
        syncSend();
      }

      function openModal(modalEl) {
        state.lastFocusedBeforeModal = document.activeElement instanceof HTMLElement ? document.activeElement : null;
        modalEl.classList.add("show");
      }

      function closeModal(modalEl, afterClose) {
        modalEl.classList.remove("show");
        if (typeof afterClose === "function") afterClose();
        if (state.lastFocusedBeforeModal && document.body.contains(state.lastFocusedBeforeModal)) {
          state.lastFocusedBeforeModal.focus();
        }
        state.lastFocusedBeforeModal = null;
      }

      function setErrorText(container, msg) {
        container.innerHTML = "";
        const span = document.createElement("span");
        span.className = "err";
        span.textContent = msg;
        container.appendChild(span);
      }

      /* ─── Formatting, Math & Markdown Renderer ──────────────── */
      function esc(s) {
        return String(s ?? "")
          .replace(/&/g, "&amp;")
          .replace(/</g, "&lt;")
          .replace(/>/g, "&gt;")
          .replace(/"/g, "&quot;");
      }

      function sanitizeUrl(rawUrl) {
        const clean = String(rawUrl || "").trim().replace(/&amp;/g, "&");
        if (!clean) return null;
        if (/^(?:https?:\/\/|mailto:)/i.test(clean)) return clean;
        if (/^(?:\/|\.{1,2}\/|[a-zA-Z0-9._-][a-zA-Z0-9._/-]*)/.test(clean) && !/^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(clean)) {
          return clean;
        }
        return null;
      }

      function inlineFormat(text) {
        const tokens = [];
        const stash = (html) => {
          const id = " T" + tokens.length + " ";
          tokens.push(html);
          return id;
        };

        let work = String(text ?? "");
        work = work.replace(/`([^`
]+)`/g, (_, code) => stash('<code class="inline">' + esc(code) + "</code>"));
        work = work.replace(/\$([^$
]{1,120})\$/g, (_, expr) => stash('<span class="math-inline">' + esc(expr.trim()) + "</span>"));

        let outStr = esc(work);
        outStr = outStr.replace(/\*\*([^\s*](?:[^*]*[^\s*])?)\*\*/g, "<strong>$1</strong>");
        outStr = outStr.replace(/~~([^\s~](?:[^~]*[^\s~])?)~~/g, "<del>$1</del>");
        outStr = outStr.replace(/\*([^\s*
](?:[^*
]*[^\s*
])?)\*/g, "<em>$1</em>");
        outStr = outStr.replace(/\[([^\]]+)\]\(([^)]+)\)/g, (_, label, href) => {
          const safe = sanitizeUrl(href);
          if (!safe) return label;
          return '<a href="' + esc(safe) + '" target="_blank" rel="noopener noreferrer">' + label + "</a>";
        });

        return outStr.replace(/ T(\d+) /g, (_, idx) => tokens[Number(idx)] || "");
      }

      function splitThinkTags(rawText, explicitReasoning) {
        const text = String(rawText || "");
        const extracted = [];
        const cleaned = text.replace(/<think>([\s\S]*?)<\/think>/gi, (_, inner) => {
          if (inner.trim()) extracted.push(inner.trim());
          return "";
        }).trim();
        const combined = [explicitReasoning ? String(explicitReasoning).trim() : "", ...extracted]
          .filter(Boolean)
          .join("

");
        return { reasoning: combined, answer: combined ? cleaned : text };
      }

      function extForLang(lang) {
        const map = {
          html: "html", htm: "html", css: "css", js: "js", javascript: "js",
          ts: "ts", typescript: "ts", py: "py", python: "py", json: "json",
          md: "md", markdown: "md", sh: "sh", bash: "sh", sql: "sql",
          xml: "xml", yaml: "yaml", yml: "yml"
        };
        return map[String(lang || "").toLowerCase()] || "txt";
      }

      function extractCodeMeta(code, lang) {
        const lines = String(code || "").split("
");
        let fileName = "snippet." + extForLang(lang);
        if (lines.length) {
          const m = lines[0].match(/^(?:\/\/|#|<!--|--|\/\*)\s*(?:file(?:name)?|path)\s*:\s*([^\s*]+)(?:\s*-->|\s*\*\/)?$/i);
          if (m && m[1]) fileName = m[1].trim();
        }
        return { fileName, lineCount: lines.length };
      }

      function downloadTextFile(content, mimeType, fileName) {
        const blob = new Blob([content], { type: mimeType || "text/plain;charset=utf-8" });
        const url = URL.createObjectURL(blob);
        try {
          const a = document.createElement("a");
          a.href = url;
          a.download = fileName;
          document.body.appendChild(a);
          a.click();
          a.remove();
        } finally {
          setTimeout(() => URL.revokeObjectURL(url), 1000);
        }
      }

      function downloadCode(code, lang, fileName) {
        downloadTextFile(code, "text/plain;charset=utf-8", fileName || ("snippet." + extForLang(lang)));
      }

      async function copyTextToClipboard(text) {
        const val = String(text ?? "");
        if (navigator.clipboard && typeof navigator.clipboard.writeText === "function") {
          try {
            await navigator.clipboard.writeText(val);
            return true;
          } catch (_) {}
        }
        try {
          const ta = document.createElement("textarea");
          ta.value = val;
          ta.setAttribute("readonly", "");
          ta.style.position = "fixed";
          ta.style.top = "-9999px";
          ta.style.left = "-9999px";
          document.body.appendChild(ta);
          ta.focus();
          ta.select();
          ta.setSelectionRange(0, val.length);
          const ok = document.execCommand("copy");
          ta.remove();
          return Boolean(ok);
        } catch (_) {
          return false;
        }
      }

      function openHtmlPreview(htmlCode) {
        const hardened = String(htmlCode || "").replace(/<meta[^>]*http-equiv=["']?refresh["']?[^>]*>/gi, "");
        el.previewFrame.setAttribute("sandbox", "allow-scripts");
        el.previewFrame.srcdoc = hardened;
        openModal(el.previewModal);
      }

      function closePreviewModal() {
        closeModal(el.previewModal, () => {
          el.previewFrame.srcdoc = "";
        });
      }

      function splitTableRow(line) {
        let s = line.trim();
        if (s.startsWith("|")) s = s.slice(1);
        if (s.endsWith("|") && !s.endsWith("\|")) s = s.slice(0, -1);
        const cells = [];
        let cur = "";
        for (let i = 0; i < s.length; i++) {
          if (s[i] === "\" && s[i + 1] === "|") {
            cur += "|";
            i++;
          } else if (s[i] === "|") {
            cells.push(cur.trim());
            cur = "";
          } else {
            cur += s[i];
          }
        }
        cells.push(cur.trim());
        return cells;
      }

      function parseTable(lines) {
        if (lines.length < 2 || !lines[0].includes("|") || !lines[1].includes("|")) return null;
        const sepCells = splitTableRow(lines[1]);
        if (!sepCells.length || !sepCells.every((c) => /^:?-{3,}:?$/.test(c))) return null;

        const aligns = sepCells.map((c) => {
          if (c.startsWith(":") && c.endsWith(":")) return "center";
          if (c.endsWith(":")) return "right";
          return "left";
        });
        const headers = splitTableRow(lines[0]);
        const rows = lines.slice(2).map(splitTableRow);

        const wrap = document.createElement("div");
        wrap.className = "table-wrap";
        const table = document.createElement("table");
        const thead = document.createElement("thead");
        const headTr = document.createElement("tr");

        headers.forEach((hText, idx) => {
          const th = document.createElement("th");
          if (aligns[idx] && aligns[idx] !== "left") th.style.textAlign = aligns[idx];
          th.innerHTML = inlineFormat(hText);
          headTr.appendChild(th);
        });
        thead.appendChild(headTr);
        table.appendChild(thead);

        if (rows.length) {
          const tbody = document.createElement("tbody");
          rows.forEach((rCells) => {
            const tr = document.createElement("tr");
            headers.forEach((_, idx) => {
              const td = document.createElement("td");
              if (aligns[idx] && aligns[idx] !== "left") td.style.textAlign = aligns[idx];
              td.innerHTML = inlineFormat(rCells[idx] ?? "");
              tr.appendChild(td);
            });
            tbody.appendChild(tr);
          });
          table.appendChild(tbody);
        }
        wrap.appendChild(table);
        return wrap;
      }

      function renderSources(container, sources) {
        const existing = container.querySelector(".sources-row");
        if (existing) existing.remove();
        if (!Array.isArray(sources) || !sources.length) return;

        const row = document.createElement("div");
        row.className = "sources-row";
        sources.forEach((src, i) => {
          const rawUrl = typeof src === "string" ? src : (src.url || src.link || src.href || "");
          const safe = sanitizeUrl(rawUrl);
          if (!safe) return;
          const label = (typeof src === "object" && (src.title || src.name)) || safe;
          const a = document.createElement("a");
          a.className = "source-chip";
          a.href = safe;
          a.target = "_blank";
          a.rel = "noopener noreferrer";
          a.title = label + " — " + safe;
          a.textContent = "[" + (i + 1) + "] " + label;
          row.appendChild(a);
        });
        if (row.children.length) container.appendChild(row);
      }

      function appendCodeCard(container, code, lang) {
        const cleanCode = String(code || "").replace(/
$/, "");
        const meta = extractCodeMeta(cleanCode, lang);
        const wrap = document.createElement("div");
        wrap.className = "code-block";

        const head = document.createElement("div");
        head.className = "code-head";

        const cMeta = document.createElement("div");
        cMeta.className = "code-meta";
        const lbl = document.createElement("span");
        lbl.textContent = lang || "code";
        const fname = document.createElement("span");
        fname.className = "code-name";
        fname.textContent = meta.fileName;
        const lcnt = document.createElement("span");
        lcnt.className = "code-lines";
        lcnt.textContent = meta.lineCount + " стр.";
        cMeta.appendChild(lbl);
        cMeta.appendChild(fname);
        cMeta.appendChild(lcnt);

        const cBtns = document.createElement("div");
        cBtns.className = "code-btns";

        if (/^html?$/i.test(lang)) {
          const prevBtn = document.createElement("button");
          prevBtn.type = "button";
          prevBtn.textContent = "preview";
          prevBtn.addEventListener("click", () => openHtmlPreview(cleanCode));
          cBtns.appendChild(prevBtn);
        }

        const saveBtn = document.createElement("button");
        saveBtn.type = "button";
        saveBtn.textContent = "save";
        saveBtn.addEventListener("click", () => downloadCode(cleanCode, lang, meta.fileName));

        const copyBtn = document.createElement("button");
        copyBtn.type = "button";
        copyBtn.className = "copy-btn";
        copyBtn.textContent = "copy";
        copyBtn.addEventListener("click", async () => {
          const ok = await copyTextToClipboard(cleanCode);
          if (ok) {
            copyBtn.textContent = "copied";
            copyBtn.classList.add("copied");
            if (navigator.vibrate) navigator.vibrate(8);
            setTimeout(() => {
              copyBtn.textContent = "copy";
              copyBtn.classList.remove("copied");
            }, 1400);
          } else {
            copyBtn.textContent = "err";
            setTimeout(() => { copyBtn.textContent = "copy"; }, 1400);
          }
        });

        cBtns.appendChild(saveBtn);
        cBtns.appendChild(copyBtn);
        head.appendChild(cMeta);
        head.appendChild(cBtns);

        const pre = document.createElement("pre");
        const c = document.createElement("code");
        c.textContent = cleanCode;
        pre.appendChild(c);

        wrap.appendChild(head);
        wrap.appendChild(pre);
        container.appendChild(wrap);
      }

      function renderProse(container, prose) {
        if (!prose || !prose.trim()) return;
        const mathSplit = prose.trim().split(/(\$\$[\s\S]+?\$\$)/g);
        mathSplit.forEach((chunk) => {
          const trimmedChunk = chunk.trim();
          if (!trimmedChunk) return;

          if (trimmedChunk.startsWith("$$") && trimmedChunk.endsWith("$$") && trimmedChunk.length > 4) {
            const mb = document.createElement("div");
            mb.className = "math-block";
            mb.textContent = trimmedChunk.slice(2, -2).trim();
            container.appendChild(mb);
            return;
          }

          trimmedChunk.split(/
{2,}/).forEach((block) => {
            const lines = block.split("
").map((l) => l.trim()).filter(Boolean);
            if (!lines.length) return;

            const tbl = parseTable(lines);
            if (tbl) { container.appendChild(tbl); return; }

            const h = lines[0].match(/^(#{1,3})\s+(.*)$/);
            if (lines.length === 1 && h) {
              const hEl = document.createElement("h" + h[1].length);
              hEl.innerHTML = inlineFormat(h[2]);
              container.appendChild(hEl);
              return;
            }

            if (lines.every((l) => /^>\s?/.test(l))) {
              const bq = document.createElement("blockquote");
              bq.innerHTML = lines.map((l) => inlineFormat(l.replace(/^>\s?/, ""))).join("<br>");
              container.appendChild(bq);
              return;
            }

            if (lines.every((l) => /^[-*•]\s+/.test(l))) {
              const ul = document.createElement("ul");
              lines.forEach((l) => {
                const li = document.createElement("li");
                li.innerHTML = inlineFormat(l.replace(/^[-*•]\s+/, ""));
                ul.appendChild(li);
              });
              container.appendChild(ul);
              return;
            }

            if (lines.every((l) => /^\d+\.\s+/.test(l))) {
              const ol = document.createElement("ol");
              lines.forEach((l) => {
                const li = document.createElement("li");
                li.innerHTML = inlineFormat(l.replace(/^\d+\.\s+/, ""));
                ol.appendChild(li);
              });
              container.appendChild(ol);
              return;
            }

            const p = document.createElement("p");
            p.innerHTML = inlineFormat(block).replace(/
/g, "<br>");
            container.appendChild(p);
          });
        });
      }

      function renderMd(container, raw, opts) {
        opts = opts || {};
        container.innerHTML = "";

        const parsed = splitThinkTags(raw, opts.reasoning);
        if (parsed.reasoning) {
          const det = document.createElement("details");
          det.className = "think-box";
          const sum = document.createElement("summary");
          sum.textContent = "Ход рассуждений";
          const tBody = document.createElement("div");
          tBody.className = "think-body";
          tBody.textContent = parsed.reasoning;
          det.appendChild(sum);
          det.appendChild(tBody);
          container.appendChild(det);
        }

        const sourceText = parsed.answer;
        const fenceRegex = /```([a-zA-Z0-9_-]*)
?([\s\S]*?)```/g;
        let lastIdx = 0;
        let match;

        while ((match = fenceRegex.exec(sourceText)) !== null) {
          renderProse(container, sourceText.slice(lastIdx, match.index));
          appendCodeCard(container, match[2], (match[1] || "code").trim());
          lastIdx = fenceRegex.lastIndex;
        }

        const tail = sourceText.slice(lastIdx);
        const openFenceMatch = tail.match(/```([a-zA-Z0-9_-]*)
?([\s\S]*)$/);
        if (openFenceMatch) {
          renderProse(container, tail.slice(0, openFenceMatch.index));
          appendCodeCard(container, openFenceMatch[2], (openFenceMatch[1] || "code").trim());
        } else {
          renderProse(container, tail);
        }

        if (Array.isArray(opts.sources) && opts.sources.length) {
          renderSources(container, opts.sources);
        }
      }

      /* ─── Scroll, Turns & Thinking Blossom ──────────────────── */
      function createActionIcon(type) {
        const ns = "http://www.w3.org/2000/svg";
        const svg = document.createElementNS(ns, "svg");
        svg.setAttribute("viewBox", "0 0 24 24");
        svg.setAttribute("fill", "none");
        svg.setAttribute("stroke", "currentColor");
        svg.setAttribute("stroke-width", "1.8");
        svg.setAttribute("stroke-linecap", "round");
        svg.setAttribute("stroke-linejoin", "round");
        svg.setAttribute("aria-hidden", "true");

        function add(tag, attrs) {
          const node = document.createElementNS(ns, tag);
          for (const k in attrs) node.setAttribute(k, attrs[k]);
          svg.appendChild(node);
        }

        if (type === "like") {
          add("path", { d: "M7 10v12" });
          add("path", { d: "M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z" });
        } else if (type === "dislike") {
          add("path", { d: "M17 14V2" });
          add("path", { d: "M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z" });
        } else if (type === "repeat") {
          add("path", { d: "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8" });
          add("path", { d: "M21 3v5h-5" });
          add("path", { d: "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16" });
          add("path", { d: "M8 16H3v5" });
        }
        return svg;
      }

      function createThinkingNode(phases) {
        const list = Array.isArray(phases) && phases.length
          ? phases
          : ["Думает", "Анализирует запрос", "Собирает ответ"];

        const wrap = document.createElement("span");
        wrap.className = "thinking";

        const blossom = document.createElement("span");
        blossom.className = "think-blossom";
        blossom.setAttribute("aria-hidden", "true");

        const ns = "http://www.w3.org/2000/svg";
        const svg = document.createElementNS(ns, "svg");
        svg.setAttribute("viewBox", "0 0 100 100");

        const wave = document.createElementNS(ns, "circle");
        wave.setAttribute("class", "think-wave");
        wave.setAttribute("cx", "50");
        wave.setAttribute("cy", "50");
        wave.setAttribute("r", "26");
        wave.setAttribute("fill", "none");
        wave.setAttribute("stroke", "#cf6143");
        wave.setAttribute("stroke-width", "2.2");
        svg.appendChild(wave);

        const rotor = document.createElementNS(ns, "g");
        rotor.setAttribute("class", "think-rotor");

        const angles = [0, 45, 90, 135, 180, 225, 270, 315];
        angles.forEach((deg, idx) => {
          const petal = document.createElementNS(ns, "path");
          petal.setAttribute("class", "think-petal");
          petal.setAttribute("d", "M50,43 C58,31 59,14 50,7 C41,14 42,31 50,43 Z");
          petal.setAttribute("fill", idx % 2 === 0 ? "#cf6143" : "#9c432b");
          petal.setAttribute("fill-opacity", idx % 2 === 0 ? "0.94" : "0.72");
          petal.setAttribute("transform", "rotate(" + deg + " 50 50)");
          rotor.appendChild(petal);
        });
        svg.appendChild(rotor);

        const core = document.createElementNS(ns, "circle");
        core.setAttribute("class", "think-core");
        core.setAttribute("cx", "50");
        core.setAttribute("cy", "50");
        core.setAttribute("r", "8.5");
        core.setAttribute("fill", "#f0ebe1");
        svg.appendChild(core);

        blossom.appendChild(svg);

        const labelWrap = document.createElement("span");
        labelWrap.className = "think-label-wrap";

        const phaseText = document.createElement("span");
        phaseText.className = "think-phase";
        phaseText.textContent = list[0];

        const dots = document.createElement("span");
        dots.className = "think-ellipsis";
        dots.setAttribute("aria-hidden", "true");
        dots.innerHTML = "<span>.</span><span>.</span><span>.</span>";

        labelWrap.appendChild(phaseText);
        labelWrap.appendChild(dots);

        wrap.appendChild(blossom);
        wrap.appendChild(labelWrap);

        let stopped = false;
        let phaseIdx = 0;
        const cycleTimer = list.length > 1
          ? setInterval(() => {
              if (stopped || !wrap.isConnected) {
                clearInterval(cycleTimer);
                return;
              }
              phaseIdx = (phaseIdx + 1) % list.length;
              phaseText.textContent = list[phaseIdx];
            }, 2100)
          : null;

        return {
          element: wrap,
          stop() {
            stopped = true;
            if (cycleTimer) clearInterval(cycleTimer);
          }
        };
      }

      function updateScrollBtn() {
        const d = el.stream.scrollHeight - el.stream.scrollTop - el.stream.clientHeight;
        el.scrollBtn.classList.toggle("show", d > 160);
      }

      function scrollBottom(force) {
        if (force || el.stream.scrollHeight - el.stream.scrollTop - el.stream.clientHeight < 240) {
          el.stream.scrollTop = el.stream.scrollHeight;
        }
        updateScrollBtn();
      }

      function nowTime() {
        return new Date().toLocaleTimeString("ru-RU", { hour: "2-digit", minute: "2-digit" });
      }

      function ensureTurnsWrap() {
        if (state.turnsWrap && document.body.contains(state.turnsWrap)) return state.turnsWrap;
        const w = document.createElement("div");
        w.className = "turns";
        el.stream.appendChild(w);
        state.turnsWrap = w;
        return w;
      }

      function removeLastAssistantIfAny() {
        if (!state.turnsWrap) return;
        const turns = state.turnsWrap.querySelectorAll(".turn.assistant");
        const last = turns[turns.length - 1];
        if (last) last.remove();
      }

      function regenerateLastAssistant() {
        if (state.sending || !state.turnsWrap) return;
        const userTurns = state.turnsWrap.querySelectorAll(".turn.user");
        const lastUser = userTurns[userTurns.length - 1];
        if (!lastUser) return;

        const promptText = lastUser.dataset.prompt || "";
        const atts = safeParseJson(lastUser.dataset.attachments, []);
        if (!promptText && (!Array.isArray(atts) || !atts.length)) return;

        removeLastAssistantIfAny();
        if (state.chatId && Array.isArray(state.historyCache[String(state.chatId)])) {
          const hist = state.historyCache[String(state.chatId)];
          if (hist.length && hist[hist.length - 1].role === "assistant") {
            hist.pop();
            saveCache();
          }
        }
        sendMessage(promptText, { skipUser: true, attachments: Array.isArray(atts) ? atts : [] });
      }

      function addTurn(role, text, opts) {
        opts = opts || {};
        window.CortexFlower.dismiss();
        const wrap = ensureTurnsWrap();
        const turn = document.createElement("div");
        turn.className = "turn " + role;

        let thinkController = null;

        if (role === "user") {
          turn.dataset.prompt = text || "";
          turn.dataset.attachments = JSON.stringify(compactAttachmentsForCache(opts.attachments));

          const box = document.createElement("div");
          box.className = "user-box";
          if (Array.isArray(opts.attachments) && opts.attachments.length) {
            const atts = document.createElement("div");
            atts.className = "user-atts";
            opts.attachments.forEach((att) => {
              if (att.dataUrl && String(att.type || "").startsWith("image/")) {
                const img = document.createElement("img");
                img.className = "user-att-img";
                img.src = att.dataUrl;
                img.alt = att.name || "image";
                atts.appendChild(img);
              } else {
                const chip = document.createElement("div");
                chip.className = "user-att-file";
                chip.textContent = att.name || "file";
                atts.appendChild(chip);
              }
            });
            box.appendChild(atts);
          }
          if (text) {
            const u = document.createElement("div");
            u.className = "user-text";
            u.textContent = text;
            box.appendChild(u);
          }
          turn.appendChild(box);
        } else {
          const body = document.createElement("div");
          body.className = "assistant-text" + (opts.streaming ? " streaming" : "");
          if (opts.thinking) {
            thinkController = createThinkingNode(opts.phases);
            body.appendChild(thinkController.element);
          } else if (opts.error) {
            setErrorText(body, text);
          } else {
            renderMd(body, text, opts);
          }
          turn.appendChild(body);
        }

        const meta = document.createElement("div");
        meta.className = "turn-meta";
        const who = document.createElement("span");
        who.textContent = (role === "user" ? "вы" : "cortex") + " · " + nowTime();
        meta.appendChild(who);

        if (role === "user") {
          const acts = document.createElement("div");
          acts.className = "acts";
          const editBtn = document.createElement("button");
          editBtn.type = "button";
          editBtn.textContent = "изменить";
          editBtn.addEventListener("click", () => {
            if (state.sending) return;
            el.input.value = turn.dataset.prompt || "";
            const savedAtts = safeParseJson(turn.dataset.attachments, []);
            if (Array.isArray(savedAtts) && savedAtts.length) {
              state.attachments = savedAtts.slice();
              renderAttStrip();
            }
            resizeInput();
            el.input.focus();
            removeLastAssistantIfAny();
            const key = state.chatId ? String(state.chatId) : "__draft__";
            if (Array.isArray(state.historyCache[key]) && state.historyCache[key].length) {
              state.historyCache[key].pop();
              saveCache();
            }
            turn.remove();
          });
          acts.appendChild(editBtn);
          meta.appendChild(acts);
        }

        let actsAdded = false;
        function enableActions(retryable) {
          if (role !== "assistant" || actsAdded) return;
          actsAdded = true;
          const acts = document.createElement("div");
          acts.className = "acts";

          const copy = document.createElement("button");
          copy.type = "button";
          copy.textContent = "копировать";
          copy.addEventListener("click", async () => {
            const ok = await copyTextToClipboard(turn.dataset.raw || "");
            if (ok) {
              copy.textContent = "скопировано";
              setTimeout(() => { copy.textContent = "копировать"; }, 1400);
            }
          });
          acts.appendChild(copy);

          let rating = null;
          const likeBtn = document.createElement("button");
          likeBtn.type = "button";
          likeBtn.className = "icon-act";
          likeBtn.title = "Хороший ответ";
          likeBtn.setAttribute("aria-label", "Хороший ответ");
          likeBtn.setAttribute("aria-pressed", "false");
          likeBtn.appendChild(createActionIcon("like"));

          const dislikeBtn = document.createElement("button");
          dislikeBtn.type = "button";
          dislikeBtn.className = "icon-act";
          dislikeBtn.title = "Плохой ответ";
          dislikeBtn.setAttribute("aria-label", "Плохой ответ");
          dislikeBtn.setAttribute("aria-pressed", "false");
          dislikeBtn.appendChild(createActionIcon("dislike"));

          function applyRating(nextRating) {
            rating = rating === nextRating ? null : nextRating;
            likeBtn.classList.toggle("active-like", rating === "like");
            dislikeBtn.classList.toggle("active-dislike", rating === "dislike");
            likeBtn.setAttribute("aria-pressed", String(rating === "like"));
            dislikeBtn.setAttribute("aria-pressed", String(rating === "dislike"));
            turn.classList.toggle("has-feedback", Boolean(rating));
            if (navigator.vibrate) navigator.vibrate(8);
          }

          likeBtn.addEventListener("click", () => applyRating("like"));
          dislikeBtn.addEventListener("click", () => applyRating("dislike"));

          const regen = document.createElement("button");
          regen.type = "button";
          regen.className = "icon-act";
          regen.title = retryable ? "Повторить" : "Повторить ответ";
          regen.setAttribute("aria-label", retryable ? "Повторить" : "Повторить ответ");
          regen.appendChild(createActionIcon("repeat"));
          regen.addEventListener("click", regenerateLastAssistant);

          acts.appendChild(likeBtn);
          acts.appendChild(dislikeBtn);
          acts.appendChild(regen);
          meta.appendChild(acts);
        }

        if (role === "assistant" && !opts.thinking) {
          enableActions(Boolean(opts.retryable));
        }

        turn.dataset.raw = text || "";
        turn.appendChild(meta);
        wrap.appendChild(turn);
        scrollBottom(true);

        return {
          setContent(next, isErr, extra) {
            if (thinkController) {
              thinkController.stop();
              thinkController = null;
            }
            turn.dataset.raw = next || "";
            const body = turn.querySelector(".assistant-text");
            if (!body) return;
            body.classList.add("streaming");
            if (isErr) {
              body.classList.remove("streaming");
              setErrorText(body, next);
            } else {
              renderMd(body, next, extra);
            }
            scrollBottom(false);
          },
          finish() {
            if (thinkController) {
              thinkController.stop();
              thinkController = null;
            }
            const body = turn.querySelector(".assistant-text");
            if (body) body.classList.remove("streaming");
            enableActions(Boolean(opts.retryable));
          }
        };
      }

      function exportChatMarkdown() {
        const title = el.chatTitle.textContent || "cortex";
        const lines = ["# " + title, ""];
        const sys = getCurrentSysPrompt();
        if (sys) lines.push("> **Системная инструкция:** " + sys.replace(/
+/g, " "), "");

        const turnEls = state.turnsWrap ? Array.from(state.turnsWrap.querySelectorAll(".turn")) : [];
        if (!turnEls.length) return;

        turnEls.forEach((t) => {
          const isUser = t.classList.contains("user");
          const speaker = isUser ? "## Вы" : "## Cortex";
          const content = isUser ? (t.dataset.prompt || "") : (t.dataset.raw || "");
          lines.push(speaker, "", content, "");
        });

        const safeFile = title.replace(/[^a-zA-Zа-яА-Я0-9_-]+/g, "_").slice(0, 32) || "chat";
        downloadTextFile(lines.join("
"), "text/markdown;charset=utf-8", safeFile + ".md");
      }
      window.CortexExportMarkdown = exportChatMarkdown;

      /* ─── Chats History & Search ────────────────────────────── */
      async function renameChat(id, currentTitle) {
        const nextTitle = prompt("Новое название чата:", currentTitle);
        if (nextTitle === null) return;
        const trimmed = nextTitle.trim();
        if (!trimmed) return;

        state.chats = state.chats.map((c) => {
          const cid = getChatId(c);
          if (String(cid) === String(id)) {
            return typeof c === "object" ? Object.assign({}, c, { title: trimmed }) : { id: cid, title: trimmed };
          }
          return c;
        });
        if (String(state.chatId) === String(id)) el.chatTitle.textContent = trimmed;
        renderChatList();

        if (!API) return;
        try {
          await fetch(API + "/chats/" + encodeURIComponent(id), {
            method: "PATCH",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ title: trimmed })
          });
        } catch (_) {}
      }

      function renderChatList() {
        el.chatList.innerHTML = "";
        const q = (state.searchQuery || "").trim().toLowerCase();
        const filtered = q
          ? state.chats.filter((c) => getChatTitle(c).toLowerCase().includes(q))
          : state.chats;

        if (!filtered.length) {
          const empty = document.createElement("div");
          empty.style.cssText = "padding:8px 10px;font-size:12px;color:var(--text-4);";
          empty.textContent = q ? "Ничего не найдено" : "Пока пусто";
          el.chatList.appendChild(empty);
          return;
        }

        filtered.forEach((item) => {
          const id = getChatId(item);
          if (!id) return;
          const title = getChatTitle(item);
          const row = document.createElement("div");
          row.className = "chat-row" + (String(id) === String(state.chatId) ? " active" : "");

          const btn = document.createElement("button");
          btn.type = "button";
          btn.className = "chat-item";
          btn.textContent = title;
          btn.title = title;
          btn.addEventListener("click", () => selectChat(id, title));

          const ren = document.createElement("button");
          ren.type = "button";
          ren.className = "chat-act";
          ren.textContent = "✎";
          ren.title = "Переименовать";
          ren.addEventListener("click", (e) => { e.stopPropagation(); renameChat(id, title); });

          const del = document.createElement("button");
          del.type = "button";
          del.className = "chat-act chat-del";
          del.textContent = "✕";
          del.title = "Удалить";
          del.addEventListener("click", (e) => { e.stopPropagation(); deleteChat(id); });

          row.appendChild(btn);
          row.appendChild(ren);
          row.appendChild(del);
          el.chatList.appendChild(row);
        });
      }

      async function deleteChat(id) {
        if (API) {
          try {
            await fetch(API + "/chats/" + encodeURIComponent(id), { method: "DELETE" });
          } catch (_) {}
        }
        state.chats = state.chats.filter((c) => String(getChatId(c)) !== String(id));
        delete state.historyCache[String(id)];
        delete state.sysPrompts[String(id)];
        saveCache();
        saveSysPrompts();
        if (String(state.chatId) === String(id)) startNew();
        else renderChatList();
      }

      function renderMessagesList(msgs) {
        msgs.forEach((m) => {
          const role = (m.role === "assistant" || m.sender === "assistant") ? "assistant" : "user";
          addTurn(role, m.content ?? m.text ?? m.message ?? "", {
            attachments: m.attachments,
            reasoning: m.reasoning,
            sources: m.sources || m.citations
          });
        });
      }

      async function loadChats(autoSelect) {
        if (API) {
          try {
            const res = await fetch(API + "/chats");
            if (res.ok) {
              const data = await res.json();
              const fetched = Array.isArray(data) ? data : (data.chats || []);
              if (fetched.length) state.chats = fetched;
            }
          } catch (_) {}
        }

        if (!state.chats.length && Object.keys(state.historyCache).length) {
          state.chats = Object.keys(state.historyCache)
            .filter((k) => k !== "__draft__")
            .map((id) => {
              const firstUser = (state.historyCache[id] || []).find((m) => m.role === "user");
              const rawTitle = (firstUser && firstUser.content) || ("чат " + id.slice(0, 6));
              return { id, title: rawTitle.length > 34 ? rawTitle.slice(0, 34) + "…" : rawTitle };
            });
        }
        renderChatList();

        if (autoSelect && state.chatId) {
          const f = state.chats.find((c) => String(getChatId(c)) === String(state.chatId));
          if (f) await selectChat(state.chatId, getChatTitle(f));
        }
      }

      async function selectChat(id, title) {
        if (state.sending) stopGen();
        setChatId(id);
        el.chatTitle.textContent = title;
        setDrawer(false);
        renderChatList();

        el.stream.innerHTML = "";
        state.turnsWrap = null;
        el.stream.appendChild(el.flowerStage);
        window.CortexFlower.reset();

        if (API) {
          try {
            const res = await fetch(API + "/chats/" + encodeURIComponent(id));
            if (res.ok) {
              const data = await res.json();
              const msgs = Array.isArray(data) ? data : (data.messages || data.history || []);
              setCachedMessages(id, msgs);
              renderMessagesList(msgs);
              return;
            }
          } catch (_) {}
        }

        const cached = state.historyCache[String(id)];
        if (Array.isArray(cached) && cached.length) renderMessagesList(cached);
      }

      function startNew() {
        if (state.sending) stopGen();
        setChatId(null);
        el.chatTitle.textContent = "cortex";
        el.stream.innerHTML = "";
        state.turnsWrap = null;
        el.stream.appendChild(el.flowerStage);
        window.CortexFlower.reset();
        setDrawer(false);
        renderChatList();
        setStatus("", "готов");
        el.input.focus();
      }

      function stopGen() {
        if (state.abort) state.abort.abort();
      }

      /* ─── Image Compression, Files & Camera ─────────────────── */
      function formatSize(bytes) {
        if (!Number.isFinite(bytes) || bytes <= 0) return "";
        if (bytes < 1024) return bytes + " Б";
        if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + " КБ";
        return (bytes / (1024 * 1024)).toFixed(1) + " МБ";
      }

      function compressImageFile(file) {
        return new Promise((resolve) => {
          const reader = new FileReader();
          reader.onerror = () => resolve({ dataUrl: null, size: file.size });
          reader.onload = () => {
            const rawUrl = String(reader.result || "");
            if (!rawUrl || /^image\/svg/i.test(file.type)) {
              resolve({ dataUrl: rawUrl || null, size: file.size });
              return;
            }
            const img = new Image();
            img.onerror = () => resolve({ dataUrl: rawUrl, size: file.size });
            img.onload = () => {
              let w = img.naturalWidth || img.width;
              let h = img.naturalHeight || img.height;
              if (!w || !h) {
                resolve({ dataUrl: rawUrl, size: file.size });
                return;
              }
              const maxSide = Math.max(w, h);
              if (maxSide > MAX_IMAGE_SIDE) {
                const ratio = MAX_IMAGE_SIDE / maxSide;
                w = Math.round(w * ratio);
                h = Math.round(h * ratio);
              }
              const canvas = document.createElement("canvas");
              canvas.width = w;
              canvas.height = h;
              const ctx = canvas.getContext("2d");
              ctx.drawImage(img, 0, 0, w, h);
              const compressed = canvas.toDataURL("image/jpeg", 0.82);
              const approxBytes = Math.round((compressed.length - 22) * 0.75);
              resolve({ dataUrl: compressed, size: approxBytes > 0 ? approxBytes : file.size });
            };
            img.src = rawUrl;
          };
          reader.readAsDataURL(file);
        });
      }

      function isProbablyTextFile(file) {
        if (/^(?:text\/|application\/(?:json|xml|javascript|typescript|x-sh|yaml|x-yaml|sql))/i.test(file.type)) {
          return true;
        }
        return /\.(?:txt|md|markdown|json|csv|tsv|xml|html|htm|css|scss|less|js|mjs|cjs|ts|tsx|jsx|py|rb|go|rs|java|c|cpp|h|hpp|cs|php|sh|bash|ps1|yaml|yml|toml|ini|cfg|sql|log|svg)$/i.test(file.name);
      }

      function renderAttStrip() {
        el.attStrip.innerHTML = "";
        if (!state.attachments.length) {
          el.attStrip.classList.remove("show");
          return;
        }
        el.attStrip.classList.add("show");
        state.attachments.forEach((att, idx) => {
          const pill = document.createElement("div");
          pill.className = "att-pill";
          if (att.dataUrl && String(att.type || "").startsWith("image/")) {
            const img = document.createElement("img");
            img.src = att.dataUrl;
            img.alt = att.name;
            pill.appendChild(img);
          }
          const span = document.createElement("span");
          span.textContent = att.name;
          const sz = document.createElement("span");
          sz.className = "att-meta";
          sz.textContent = formatSize(att.size);
          const rm = document.createElement("button");
          rm.type = "button";
          rm.className = "att-rm";
          rm.textContent = "✕";
          rm.addEventListener("click", () => {
            state.attachments.splice(idx, 1);
            renderAttStrip();
            dismissFlower();
            syncSend();
          });
          pill.appendChild(span);
          if (sz.textContent) pill.appendChild(sz);
          pill.appendChild(rm);
          el.attStrip.appendChild(pill);
        });
      }

      function stopCameraStream() {
        state.cameraSessionToken += 1;
        if (state.mediaStream) {
          state.mediaStream.getTracks().forEach((t) => t.stop());
          state.mediaStream = null;
        }
        el.cameraVideo.srcObject = null;
      }

      function closeCameraModal() {
        closeModal(el.cameraModal, stopCameraStream);
      }

      function showCameraError(msg) {
        stopCameraStream();
        el.cameraVideo.classList.add("hidden");
        el.snapBtn.disabled = true;
        el.cameraErrText.textContent = msg;
        el.cameraErr.classList.add("show");
      }

      async function startCameraStream(facing) {
        stopCameraStream();
        const sessionToken = state.cameraSessionToken;
        el.cameraErr.classList.remove("show");
        el.cameraVideo.classList.remove("hidden");
        el.snapBtn.disabled = true;

        const isLocalHost = location.hostname === "localhost" || location.hostname === "127.0.0.1";
        if (!window.isSecureContext && !isLocalHost) {
          showCameraError("Доступ к камере в браузере работает только по HTTPS или localhost (сейчас: " + location.protocol + "//).");
          return;
        }

        if (!navigator.mediaDevices || typeof navigator.mediaDevices.getUserMedia !== "function") {
          showCameraError("Этот браузер или WebView не поддерживает getUserMedia для работы с камерой.");
          return;
        }

        const constraintsList = [
          { audio: false, video: { facingMode: { ideal: facing || state.facingMode } } },
          { audio: false, video: true }
        ];

        let stream = null;
        let lastErr = null;
        for (const c of constraintsList) {
          if (sessionToken !== state.cameraSessionToken) return;
          try {
            stream = await navigator.mediaDevices.getUserMedia(c);
            if (stream) break;
          } catch (err) {
            lastErr = err;
          }
        }

        if (sessionToken !== state.cameraSessionToken || !el.cameraModal.classList.contains("show")) {
          if (stream) stream.getTracks().forEach((t) => t.stop());
          return;
        }

        if (!stream) {
          const reason = lastErr && (lastErr.name || lastErr.message)
            ? " (" + (lastErr.name || lastErr.message) + ")"
            : "";
          showCameraError("Не удалось открыть камеру" + reason + ". Проверьте разрешение камеры в настройках браузера.");
          return;
        }

        state.mediaStream = stream;
        el.cameraVideo.srcObject = stream;
        await el.cameraVideo.play().catch(() => {});
        if (sessionToken === state.cameraSessionToken && el.cameraModal.classList.contains("show")) {
          el.snapBtn.disabled = false;
        }
      }

      async function openCamera() {
        openModal(el.cameraModal);
        await startCameraStream(state.facingMode);
      }

      function capturePhoto() {
        const video = el.cameraVideo;
        if (!video.videoWidth || !video.videoHeight) return;
        let w = video.videoWidth;
        let h = video.videoHeight;
        const maxSide = Math.max(w, h);
        if (maxSide > MAX_IMAGE_SIDE) {
          const ratio = MAX_IMAGE_SIDE / maxSide;
          w = Math.round(w * ratio);
          h = Math.round(h * ratio);
        }
        const canvas = document.createElement("canvas");
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext("2d");
        ctx.drawImage(video, 0, 0, w, h);
        const dataUrl = canvas.toDataURL("image/jpeg", 0.82);
        const approxBytes = Math.round((dataUrl.length - 22) * 0.75);
        state.attachments.push({
          name: "camera-" + Date.now() + ".jpg",
          type: "image/jpeg",
          size: approxBytes > 0 ? approxBytes : 0,
          dataUrl,
          textContent: null
        });
        closeCameraModal();
        renderAttStrip();
        dismissFlower();
        syncSend();
      }

      async function handleFiles(fileList) {
        const files = Array.from(fileList || []);
        for (const f of files) {
          if (f.size > MAX_FILE_BYTES) continue;
          const isImg = /^image\//i.test(f.type) || /\.(png|jpe?g|gif|webp|bmp|heic|heif|svg)$/i.test(f.name);
          const item = {
            name: f.name,
            type: f.type || (isImg ? "image/jpeg" : "application/octet-stream"),
            size: f.size || 0,
            dataUrl: null,
            textContent: null
          };

          if (isImg) {
            const compressed = await compressImageFile(f);
            item.dataUrl = compressed.dataUrl;
            item.size = compressed.size;
          } else if (isProbablyTextFile(f)) {
            item.textContent = await f.text().catch(() => "");
          } else {
            item.dataUrl = await new Promise((resolve) => {
              const r = new FileReader();
              r.onload = () => resolve(String(r.result || ""));
              r.onerror = () => resolve(null);
              r.readAsDataURL(f);
            });
          }
          state.attachments.push(item);
        }
        el.photoInput.value = "";
        el.cameraFallbackInput.value = "";
        el.filesInput.value = "";
        renderAttStrip();
        dismissFlower();
        syncSend();
      }

      /* ─── Hold-to-Talk Voice Input ──────────────────────────── */
      function setVoiceVisualState(active, previewText) {
        document.body.classList.toggle("voice-selecting-lock", Boolean(active));
        el.micBtn.classList.toggle("listening", Boolean(active));
        el.form.classList.toggle("voice-active", Boolean(active));
        el.voiceHud.classList.toggle("show", Boolean(active));
        if (active) {
          el.voicePreview.textContent = previewText && previewText.trim()
            ? previewText.trim()
            : "Говорите…";
          dismissFlower();
        } else {
          el.voicePreview.textContent = "Говорите…";
        }
      }

      function composeVoiceInputValue() {
        const spoken = [
          state.voiceFinalText.trim(),
          state.voiceInterimText.trim()
        ].filter(Boolean).join(" ").trim() || state.voiceLastHeardText.trim();
        if (!spoken) return state.voiceBaseText;
        return state.voiceBaseText ? (state.voiceBaseText.trim() + " " + spoken) : spoken;
      }

      function clearVoiceTimers() {
        if (state.voiceReleaseTimer) {
          clearTimeout(state.voiceReleaseTimer);
          state.voiceReleaseTimer = null;
        }
      }

      function resetVoiceBuffer() {
        state.voiceFinalText = "";
        state.voiceInterimText = "";
        state.voiceLastHeardText = "";
        state.voiceBaseText = "";
      }

      function finalizeVoiceAndSendIfNeeded() {
        clearVoiceTimers();
        const shouldSend = state.holdSendOnRelease;
        state.holdSendOnRelease = false;
        state.holdPressed = false;
        state.listening = false;
        setVoiceVisualState(false);

        const finalPrompt = composeVoiceInputValue().trim();
        resetVoiceBuffer();

        if (finalPrompt) {
          el.input.value = finalPrompt;
        }
        resizeInput();

        if (!state.sending) setStatus("", "готов");

        if (shouldSend && !state.sending && (finalPrompt || state.attachments.length > 0)) {
          sendMessage(finalPrompt);
        }
      }

      function startHoldVoice() {
        if (state.sending || state.holdPressed || state.listening) return;
        const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
        if (!SpeechRec) {
          setStatus("error", "голос не поддержан");
          setVoiceVisualState(true, "Распознавание речи недоступно в браузере");
          setTimeout(() => {
            if (!state.listening) setVoiceVisualState(false);
          }, 1800);
          return;
        }

        setAddMenu(false);
        clearVoiceTimers();

        state.holdPressed = true;
        state.voiceBaseText = el.input.value.trim();
        state.voiceFinalText = "";
        state.voiceInterimText = "";
        state.voiceLastHeardText = "";
        state.holdSendOnRelease = false;
        state.listening = true;

        setVoiceVisualState(true, "Говорите…");
        setStatus("busy", "запись голоса…");
        if (navigator.vibrate) navigator.vibrate(12);

        const rec = new SpeechRec();
        rec.lang = "ru-RU";
        rec.continuous = true;
        rec.interimResults = true;
        rec.maxAlternatives = 1;

        rec.onresult = (ev) => {
          let finalPart = "";
          let interimPart = "";
          for (let i = 0; i < ev.results.length; i++) {
            const resItem = ev.results[i];
            const txt = resItem && resItem[0] ? String(resItem[0].transcript || "").trim() : "";
            if (!txt) continue;
            if (resItem.isFinal) finalPart += txt + " ";
            else interimPart += txt + " ";
          }
          state.voiceFinalText = finalPart.trim();
          state.voiceInterimText = interimPart.trim();
          const combined = [state.voiceFinalText, state.voiceInterimText].filter(Boolean).join(" ").trim();
          if (combined) state.voiceLastHeardText = combined;

          setVoiceVisualState(state.listening || state.holdSendOnRelease, combined || "Говорите…");

          const fullText = composeVoiceInputValue();
          if (fullText) {
            el.input.value = fullText;
            resizeInput();
            triggerTypingPulse();
          }

          if (state.holdSendOnRelease && combined) {
            clearVoiceTimers();
            state.voiceReleaseTimer = setTimeout(() => {
              finalizeVoiceAndSendIfNeeded();
            }, 140);
          }
        };

        rec.onerror = (ev) => {
          const errCode = ev && ev.error ? String(ev.error) : "";
          if (errCode === "no-speech" && state.holdSendOnRelease) {
            finalizeVoiceAndSendIfNeeded();
            return;
          }
          if (state.holdSendOnRelease) {
            finalizeVoiceAndSendIfNeeded();
          } else {
            clearVoiceTimers();
            state.holdPressed = false;
            state.listening = false;
            resetVoiceBuffer();
            setVoiceVisualState(false);
            setStatus("error", "ошибка голоса");
          }
        };

        rec.onend = () => {
          if (state.recognition === rec) state.recognition = null;
          if (state.holdSendOnRelease) {
            finalizeVoiceAndSendIfNeeded();
          } else if (state.holdPressed && state.listening && !state.sending) {
            try {
              rec.start();
              state.recognition = rec;
              return;
            } catch (_) {}
            state.holdPressed = false;
            state.listening = false;
            resetVoiceBuffer();
            setVoiceVisualState(false);
            setStatus("", "готов");
          } else {
            state.holdPressed = false;
            state.listening = false;
            setVoiceVisualState(false);
            if (!state.sending) setStatus("", "готов");
          }
        };

        state.recognition = rec;
        try {
          rec.start();
        } catch (_) {
          state.holdPressed = false;
          state.listening = false;
          state.recognition = null;
          resetVoiceBuffer();
          setVoiceVisualState(false);
          setStatus("error", "ошибка голоса");
        }
      }

      function releaseHoldVoice() {
        if (!state.holdPressed && !state.listening && !state.recognition) return;
        state.holdPressed = false;
        state.holdSendOnRelease = true;
        const currentSpoken = composeVoiceInputValue().trim();
        setVoiceVisualState(true, currentSpoken || "Распознаём и отправляем…");
        if (navigator.vibrate) navigator.vibrate(8);

        if (state.recognition) {
          try { state.recognition.stop(); } catch (_) {}
          clearVoiceTimers();
          state.voiceReleaseTimer = setTimeout(() => {
            finalizeVoiceAndSendIfNeeded();
          }, 420);
        } else {
          finalizeVoiceAndSendIfNeeded();
        }
      }

      /* ─── Local Fallback & Streaming Send ───────────────────── */
      function getThinkingPhases() {
        if (state.tools.search && state.tools.reasoning) {
          return ["Ищет источники", "Размышляет", "Собирает ответ"];
        }
        if (state.tools.search) {
          return ["Ищет в сети", "Сверяет факты", "Готовит ответ"];
        }
        if (state.tools.reasoning) {
          return ["Рассуждает", "Выстраивает логику", "Формулирует ответ"];
        }
        return ["Думает", "Связывает идеи", "Пишет ответ"];
      }

      function buildLocalFallbackReply(text, atts, sysPrompt) {
        const clean = (text || "").trim();
        const attNote = atts && atts.length
          ? "

*Приложено файлов:* " + atts.map((a) => a.name).join(", ")
          : "";
        const sysNote = sysPrompt
          ? "

> Активна системная инструкция: " + sysPrompt.replace(/
+/g, " ")
          : "";

        if (!clean && atts && atts.length) {
          return "Получил вложения (" + atts.map((a) => a.name).join(", ") + "). Сервер `/chat` сейчас недоступен, поэтому работаю в локальном режиме — напиши, что нужно сделать с файлами." + sysNote;
        }

        const lower = clean.toLowerCase();
        if (lower.includes("привет") || lower.includes("кто ты") || lower.includes("что умеешь")) {
          return "Привет! Я **Cortex** — сейчас работаю в локальном резервном режиме (бэкенд `/chat` не подключён или не отвечает). Поддерживаю историю чатов, системные инструкции, предпросмотр HTML-кода, камеру и экспорт в `.md`." + sysNote;
        }

        return "Сервер `/chat` не ответил — переключился на локальный ответ.

Вы написали: **" + clean + "**." + attNote + sysNote;
      }

      async function streamLocalReply(assistant, fullText, reasoningText, signal) {
        const words = fullText.split(/(\s+)/);
        let acc = "";
        for (let i = 0; i < words.length; i++) {
          if (signal.aborted) {
            const err = new Error("Aborted");
            err.name = "AbortError";
            throw err;
          }
          acc += words[i];
          assistant.setContent(acc, false, { reasoning: reasoningText });
          if (words[i].trim()) {
            await new Promise((r) => setTimeout(r, 16));
          }
        }
      }

      async function sendMessage(raw, opts) {
        opts = opts || {};
        setAddMenu(false);
        el.form.classList.remove("typing");
        if (state.typingTimer) {
          clearTimeout(state.typingTimer);
          state.typingTimer = null;
        }

        const text = (raw || "").trim();
        const atts = opts.attachments ? opts.attachments.slice() : state.attachments.slice();
        if ((!text && !atts.length) || state.sending) return;

        window.CortexFlower.dismiss();
        state.sending = true;

        const controller = new AbortController();
        state.abort = controller;
        let timedOut = false;
        const timerId = setTimeout(() => {
          timedOut = true;
          controller.abort();
        }, REQUEST_TIMEOUT_MS);

        syncSend();
        setStatus("busy", "думает…");

        const targetKey = state.chatId ? String(state.chatId) : "__draft__";
        if (!opts.skipUser) {
          addTurn("user", text, { attachments: atts });
          appendCachedMsg(targetKey, { role: "user", content: text, attachments: atts });
        }

        if (!opts.attachments) {
          el.input.value = "";
          state.attachments = [];
          renderAttStrip();
          resizeInput();
        }

        const assistant = addTurn("assistant", "", {
          thinking: true,
          phases: getThinkingPhases(),
          retryable: true,
          streaming: true
        });
        let reply = "";
        let reasoning = "";
        let sources = [];
        let resolvedChatId = state.chatId ? String(state.chatId) : null;
        const sysPrompt = getCurrentSysPrompt();

        async function runLocalMode() {
          if (!resolvedChatId) {
            resolvedChatId = "local-" + Date.now().toString(36);
            registerChat(resolvedChatId, text || (atts[0] && atts[0].name) || "локальный чат");
          }
          reasoning = state.tools.reasoning
            ? "Локальный режим: анализирую запрос «" + (text || "вложение") + "» и формирую ответ."
            : "";
          const fallbackText = buildLocalFallbackReply(text, atts, sysPrompt);
          await streamLocalReply(assistant, fallbackText, reasoning, controller.signal);
          reply = fallbackText;
        }

        try {
          if (!API) {
            await runLocalMode();
          } else {
            const payload = {
              message: text,
              reasoning: Boolean(state.tools.reasoning),
              search: Boolean(state.tools.search)
            };
            if (sysPrompt) payload.system_prompt = sysPrompt;
            if (atts.length) payload.attachments = atts;
            if (state.chatId) payload.chat_id = state.chatId;

            const res = await fetch(API + "/chat", {
              method: "POST",
              headers: { "Content-Type": "application/json" },
              body: JSON.stringify(payload),
              signal: controller.signal
            });

            if ([404, 502, 503, 504].includes(res.status)) {
              await runLocalMode();
            } else {
              const ct = res.headers.get("content-type") || "";
              if (ct.includes("text/event-stream") && res.body) {
                const reader = res.body.getReader();
                const dec = new TextDecoder();
                let buf = "";
                while (true) {
                  const { value, done } = await reader.read();
                  if (done) break;
                  buf += dec.decode(value, { stream: true });
                  const blocks = buf.split(/
?

?
/);
                  buf = blocks.pop() || "";
                  for (const block of blocks) {
                    const dataLines = block
                      .split(/
?
/)
                      .map((l) => l.trim())
                      .filter((l) => l.startsWith("data:"))
                      .map((l) => l.slice(5).trim());
                    if (!dataLines.length) continue;
                    const p = dataLines.join("
").trim();
                    if (!p || p === "[DONE]") continue;
                    try {
                      const j = JSON.parse(p);
                      if (j.chat_id) {
                        resolvedChatId = String(j.chat_id);
                        registerChat(resolvedChatId, text);
                      }
                      if (j.reasoning_delta || j.reasoning) reasoning += (j.reasoning_delta || j.reasoning);
                      if (Array.isArray(j.sources)) sources = j.sources;
                      else if (Array.isArray(j.citations)) sources = j.citations;
                      reply += (j.delta ?? j.reply ?? j.token ?? "");
                    } catch (_) {
                      reply += p;
                    }
                    assistant.setContent(reply, false, { reasoning, sources });
                  }
                }
              } else {
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.detail || data.error || ("HTTP " + res.status));
                if (data.chat_id) {
                  resolvedChatId = String(data.chat_id);
                  registerChat(resolvedChatId, text);
                }
                reasoning = data.reasoning || data.thought || "";
                sources = Array.isArray(data.sources) ? data.sources : (Array.isArray(data.citations) ? data.citations : []);
                reply = data.reply ?? data.response ?? data.message ?? "Пустой ответ.";
                assistant.setContent(reply, false, { reasoning, sources });
              }
            }
          }

          const finalCacheKey = resolvedChatId || (state.chatId ? String(state.chatId) : "__draft__");
          appendCachedMsg(finalCacheKey, { role: "assistant", content: reply, reasoning, sources });
          setStatus("", "готов");
        } catch (e) {
          if (e && e.name === "AbortError") {
            if (timedOut) {
              assistant.setContent("Превышено время ожидания ответа сервера (60 сек).", true);
              setStatus("error", "таймаут");
            } else {
              if (!reply) assistant.setContent("Генерация остановлена.");
              setStatus("stopped", "остановлено");
            }
          } else {
            try {
              await runLocalMode();
              const finalCacheKey = resolvedChatId || (state.chatId ? String(state.chatId) : "__draft__");
              appendCachedMsg(finalCacheKey, { role: "assistant", content: reply, reasoning, sources });
              setStatus("", "локально");
            } catch (_) {
              const msg = e && e.message ? e.message : "неизвестная ошибка";
              assistant.setContent("Не удалось получить ответ (" + msg + ").", true);
              setStatus("error", "ошибка");
            }
          }
        } finally {
          clearTimeout(timerId);
          assistant.finish();
          state.sending = false;
          state.abort = null;
          syncSend();
          updateScrollBtn();
        }
      }

      /* ─── Tools & Events ────────────────────────────────────── */
      function syncToolBtns() {
        el.toolReasoning.classList.toggle("on", state.tools.reasoning);
        el.toolReasoning.setAttribute("aria-pressed", String(state.tools.reasoning));
        el.toolSearch.classList.toggle("on", state.tools.search);
        el.toolSearch.setAttribute("aria-pressed", String(state.tools.search));
      }

      function saveTools() {
        try { localStorage.setItem(STORAGE_KEYS.tools, JSON.stringify(state.tools)); } catch (_) {}
      }

      function toggleTool(name) {
        state.tools[name] = !state.tools[name];
        syncToolBtns();
        saveTools();
        if (navigator.vibrate) navigator.vibrate(8);
      }

      function openSysModal() {
        el.sysTextarea.value = getCurrentSysPrompt();
        openModal(el.sysModal);
        el.sysTextarea.focus();
      }

      function closeSysModal() {
        closeModal(el.sysModal);
      }
      window.CortexOpenSysModal = openSysModal;

      function cleanupAllResources() {
        clearVoiceTimers();
        if (state.typingTimer) {
          clearTimeout(state.typingTimer);
          state.typingTimer = null;
        }
        if (state.recognition) {
          try { state.recognition.abort(); } catch (_) {}
          state.recognition = null;
        }
        state.holdPressed = false;
        state.listening = false;
        state.holdSendOnRelease = false;
        resetVoiceBuffer();
        setVoiceVisualState(false);
        stopCameraStream();
        if (state.abort) {
          state.abort.abort();
          state.abort = null;
        }
      }

      el.sysPromptBtn.addEventListener("click", openSysModal);
      el.exportMdBtn.addEventListener("click", exportChatMarkdown);
      el.closeSysBtn.addEventListener("click", closeSysModal);
      el.sysModal.addEventListener("click", (e) => { if (e.target === el.sysModal) closeSysModal(); });
      el.clearSysBtn.addEventListener("click", () => {
        el.sysTextarea.value = "";
        setCurrentSysPrompt("");
        closeSysModal();
      });
      el.saveSysBtn.addEventListener("click", () => {
        setCurrentSysPrompt(el.sysTextarea.value);
        closeSysModal();
      });

      el.chatSearch.addEventListener("input", (e) => {
        state.searchQuery = e.target.value || "";
        renderChatList();
      });

      /* Hold-to-talk pointer/touch/mouse/keyboard bindings */
      el.micBtn.addEventListener("pointerdown", (e) => {
        if (e.button !== undefined && e.button !== 0) return;
        e.preventDefault();
        try { el.micBtn.setPointerCapture(e.pointerId); } catch (_) {}
        startHoldVoice();
      });
      el.micBtn.addEventListener("pointerup", (e) => {
        e.preventDefault();
        releaseHoldVoice();
      });
      el.micBtn.addEventListener("pointercancel", () => {
        releaseHoldVoice();
      });
      el.micBtn.addEventListener("contextmenu", (e) => e.preventDefault());
      el.micBtn.addEventListener("keydown", (e) => {
        if (e.key === " " || e.key === "Enter") {
          e.preventDefault();
          if (!e.repeat) startHoldVoice();
        }
      });
      el.micBtn.addEventListener("keyup", (e) => {
        if (e.key === " " || e.key === "Enter") {
          e.preventDefault();
          releaseHoldVoice();
        }
      });
      window.addEventListener("blur", () => {
        if (state.holdPressed || state.listening) releaseHoldVoice();
      });

      el.toolReasoning.addEventListener("click", () => toggleTool("reasoning"));
      el.toolSearch.addEventListener("click", () => toggleTool("search"));

      el.plusBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        setAddMenu(!state.menuOpen);
      });

      el.pickPhotoBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        setAddMenu(false);
        el.photoInput.value = "";
        el.photoInput.click();
      });

      el.pickCameraBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        setAddMenu(false);
        openCamera();
      });

      el.pickFilesBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        setAddMenu(false);
        el.filesInput.value = "";
        el.filesInput.click();
      });

      document.addEventListener("click", (e) => {
        if (state.menuOpen && !el.addMenu.contains(e.target) && e.target !== el.plusBtn) {
          setAddMenu(false);
        }
      });

      document.addEventListener("keydown", (e) => {
        if (e.key !== "Escape") return;
        if (el.cameraModal.classList.contains("show")) closeCameraModal();
        else if (el.sysModal.classList.contains("show")) closeSysModal();
        else if (el.previewModal.classList.contains("show")) closePreviewModal();
        else if (state.menuOpen) setAddMenu(false);
        else if (el.sidebar.classList.contains("open")) setDrawer(false);
      });

      el.closeCameraBtn.addEventListener("click", closeCameraModal);
      el.cameraModal.addEventListener("click", (e) => { if (e.target === el.cameraModal) closeCameraModal(); });
      el.switchCamBtn.addEventListener("click", async () => {
        state.facingMode = state.facingMode === "environment" ? "user" : "environment";
        await startCameraStream(state.facingMode);
      });
      el.snapBtn.addEventListener("click", capturePhoto);
      el.cameraManualPickBtn.addEventListener("click", () => {
        closeCameraModal();
        el.cameraFallbackInput.value = "";
        el.cameraFallbackInput.click();
      });

      el.photoInput.addEventListener("change", (e) => handleFiles(e.target.files));
      el.cameraFallbackInput.addEventListener("change", (e) => handleFiles(e.target.files));
      el.filesInput.addEventListener("change", (e) => handleFiles(e.target.files));

      el.closePreviewBtn.addEventListener("click", closePreviewModal);
      el.previewModal.addEventListener("click", (e) => { if (e.target === el.previewModal) closePreviewModal(); });

      window.addEventListener("pagehide", cleanupAllResources);
      window.addEventListener("beforeunload", cleanupAllResources);

      let touchStartX = 0;
      let touchStartY = 0;
      document.addEventListener("touchstart", (e) => {
        if (!e.touches || !e.touches.length) return;
        touchStartX = e.touches[0].clientX;
        touchStartY = e.touches[0].clientY;
      }, { passive: true });

      document.addEventListener("touchend", (e) => {
        if (!e.changedTouches || !e.changedTouches.length || window.innerWidth > 820) return;
        const dx = e.changedTouches[0].clientX - touchStartX;
        const dy = Math.abs(e.changedTouches[0].clientY - touchStartY);
        if (dy > 65) return;
        if (!el.sidebar.classList.contains("open") && touchStartX < 28 && dx > 65) setDrawer(true);
        else if (el.sidebar.classList.contains("open") && dx < -65) setDrawer(false);
      }, { passive: true });

      try {
        const savedDraft = localStorage.getItem(STORAGE_KEYS.draft);
        if (savedDraft) el.input.value = savedDraft;
      } catch (_) {}

      syncToolBtns();
      syncSysBtnState();
      syncHeight();
      resizeInput();

      if (window.visualViewport) {
        window.visualViewport.addEventListener("resize", () => {
          syncHeight();
          scrollBottom(false);
        });
      }
      window.addEventListener("resize", syncHeight);

      el.menuBtn.addEventListener("click", () => setDrawer(true));
      el.closeSidebarBtn.addEventListener("click", () => setDrawer(false));
      el.backdrop.addEventListener("click", () => setDrawer(false));
      el.newChatBtn.addEventListener("click", startNew);
      el.input.addEventListener("input", () => {
        resizeInput();
        triggerTypingPulse();
      });
      el.input.addEventListener("blur", () => {
        el.form.classList.remove("typing");
      });
      el.stream.addEventListener("scroll", updateScrollBtn);
      el.scrollBtn.addEventListener("click", () => scrollBottom(true));
      el.input.addEventListener("keydown", (e) => {
        if (e.key === "Enter" && !e.shiftKey) {
          e.preventDefault();
          sendMessage(el.input.value);
        }
      });
      el.sendBtn.addEventListener("click", () => { if (state.sending) stopGen(); });
      el.form.addEventListener("submit", (e) => {
        e.preventDefault();
        if (!state.sending) sendMessage(el.input.value);
      });

      loadChats(true);
    })();
  </script>
</body>
</html>

""".trimIndent()
    }
}
