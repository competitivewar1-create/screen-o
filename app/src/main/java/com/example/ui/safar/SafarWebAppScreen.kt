package com.example.ui.safar

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ssc.SscQuestionBankRepository
import com.example.data.ssc.SscSyncedProgressStore
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val ASSET_URL = "file:///android_asset/${SscQuestionBankRepository.ASSET_FILE_NAME}"

/**
 * Hosts the bundled Mera Safar / SSC HTML Web App inside the Android app with full
 * bidirectional localStorage <-> Room <-> Firestore sync so ALL old and new progress
 * stays identical between Native Compose, Web App, and hosted GitHub Pages.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SafarWebAppScreen(
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onProgressUpdated: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progressStore = remember(context) { SscSyncedProgressStore(context.applicationContext) }
    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hydratedForLoad by remember { mutableStateOf(false) }

    fun injectLocalStorage(view: WebView) {
        scope.launch {
            val rawJson = progressStore.loadRawStorageJson()
            val quoted = JSONObject.quote(rawJson)
            val js = """
                (function() {
                    try {
                        var data = JSON.parse($quoted);
                        var changed = false;
                        Object.keys(data || {}).forEach(function(k) {
                            if (k.indexOf('p1_') !== 0 && k.indexOf('r_') !== 0) return;
                            var nextVal = (typeof data[k] === 'string') ? data[k] : JSON.stringify(data[k]);
                            var curVal = localStorage.getItem(k);
                            if (curVal !== nextVal) {
                                localStorage.setItem(k, nextVal);
                                changed = true;
                            }
                        });
                        if (!window.__msHooked) {
                            window.__msHooked = true;
                            var timer = null;
                            var flush = function() {
                                try {
                                    var out = {};
                                    for (var i = 0; i < localStorage.length; i++) {
                                        var k = localStorage.key(i);
                                        if (k && (k.indexOf('p1_') === 0 || k.indexOf('r_') === 0)) {
                                            out[k] = localStorage.getItem(k);
                                        }
                                    }
                                    if (window.AtelierBridge && window.AtelierBridge.saveLocalStorage) {
                                        window.AtelierBridge.saveLocalStorage(JSON.stringify(out));
                                    }
                                } catch (e) {}
                            };
                            var origSet = localStorage.setItem.bind(localStorage);
                            localStorage.setItem = function(k, v) {
                                origSet(k, v);
                                if (k && (k.indexOf('p1_') === 0 || k.indexOf('r_') === 0)) {
                                    clearTimeout(timer);
                                    timer = setTimeout(flush, 450);
                                }
                            };
                            var origRem = localStorage.removeItem.bind(localStorage);
                            localStorage.removeItem = function(k) {
                                origRem(k);
                                if (k && (k.indexOf('p1_') === 0 || k.indexOf('r_') === 0)) {
                                    clearTimeout(timer);
                                    timer = setTimeout(flush, 450);
                                }
                            };
                        }
                        if (changed && !sessionStorage.getItem('__ms_hydrated_once')) {
                            sessionStorage.setItem('__ms_hydrated_once', '1');
                            location.reload();
                        }
                    } catch (e) {}
                })();
            """.trimIndent()
            view.evaluateJavascript(js, null)
        }
    }

    LaunchedEffect(isSyncing) {
        if (!isSyncing) {
            webViewRef?.let { injectLocalStorage(it) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.evaluateJavascript(
                    """
                    (function(){
                      try {
                        var out = {};
                        for (var i = 0; i < localStorage.length; i++) {
                          var k = localStorage.key(i);
                          if (k && (k.indexOf('p1_') === 0 || k.indexOf('r_') === 0)) out[k] = localStorage.getItem(k);
                        }
                        if (window.AtelierBridge && window.AtelierBridge.saveLocalStorage) {
                          window.AtelierBridge.saveLocalStorage(JSON.stringify(out));
                        }
                      } catch(e){}
                    })();
                    """.trimIndent(),
                    null,
                )
                wv.destroy()
            }
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = "Mera Safar Web App",
            onBack = onBack,
            trailing = {
                SafarToolPill(
                    label = if (isSyncing) "⏳ Sync…" else "☁ Sync",
                    highlight = !isSyncing,
                    onClick = onSyncNow,
                    tag = "safar_webapp_sync_btn",
                )
            },
        )
        if (isLoading) {
            LinearProgressIndicator(
                color = SafarColors.Gold,
                trackColor = SafarColors.SegTrack,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(0xFF1C0B3A.toInt())
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = true
                            allowContentAccess = false
                            databaseEnabled = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        val bridge = object {
                            @JavascriptInterface
                            fun saveLocalStorage(json: String) {
                                scope.launch {
                                    progressStore.mergeRawStorageJson(json)
                                    onProgressUpdated()
                                }
                            }
                        }
                        addJavascriptInterface(bridge, "AtelierBridge")
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                if (scheme == "file" || scheme == "about" || scheme == "data") {
                                    return false
                                }
                                if (scheme == "http" || scheme == "https") {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                    return true
                                }
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isLoading = false
                                if (view != null && url?.startsWith("file:///android_asset/") == true) {
                                    if (!hydratedForLoad) {
                                        hydratedForLoad = true
                                    }
                                    injectLocalStorage(view)
                                }
                            }
                        }
                        webViewRef = this
                        loadUrl(ASSET_URL)
                    }
                },
            )
        }
    }
}
