package com.hindianimestuff.app

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.view.MotionEvent
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import android.webkit.WebResourceError
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private val FILE_PATH = Regex(".*\\.(mkv|mp4|m4v|avi|webm|mov|zip|rar|7z|apk)$", RegexOption.IGNORE_CASE)

/** Hands a real file to Android's DownloadManager (notification + Downloads/HindiAnimestuff). */
fun downloadFromWeb(ctx: Context, url: String, userAgent: String?, referer: String?, disposition: String?, mime: String?) {
    try {
        val name = URLUtil.guessFileName(url, disposition, mime)
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "HindiAnimestuff/$name")
            .setAllowedOverMetered(true)
        if (!mime.isNullOrBlank()) req.setMimeType(mime)
        val cookie = CookieManager.getInstance().getCookie(url)
        if (!cookie.isNullOrBlank()) req.addRequestHeader("Cookie", cookie)
        if (!userAgent.isNullOrBlank()) req.addRequestHeader("User-Agent", userAgent)
        if (!referer.isNullOrBlank()) req.addRequestHeader("Referer", referer)
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
        Toast.makeText(ctx, "Download started — see notifications", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(ctx, "Couldn't start the download", Toast.LENGTH_SHORT).show()
    }
}

/** Opens a non-web link (tg://, market://, intent:...) in the app that handles it. Returns false if nothing can. */
private fun openExternal(ctx: Context, intent: Intent): Boolean = try {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(intent); true
} catch (e: Exception) { false }

/**
 * ONE place that decides what happens to every link the page tries to open (normal taps,
 * target=_blank and window.open popups alike):
 *  - http(s) page            -> stays inside the app
 *  - link to a real file     -> DownloadManager
 *  - telegram / intent: / tg: / market: -> the matching app (intent: falls back to its https fallback url)
 *  - javascript: / about: / blob: / data: -> left to the WebView itself
 */
private fun routeLink(ctx: Context, view: WebView, url: String): Boolean {
    val uri = Uri.parse(url)
    val scheme = (uri.scheme ?: "").lowercase()
    when (scheme) {
        "http", "https" -> {
            if (isTelegramLink(url)) {
                if (!openExternal(ctx, Intent(Intent.ACTION_VIEW, uri))) view.loadUrl(url)
                return true
            }
            if (FILE_PATH.matches(uri.path ?: "")) {
                downloadFromWeb(ctx, url, view.settings.userAgentString, view.url, null, null)
                return true
            }
            view.loadUrl(url)
            return true
        }
        "javascript", "about", "blob", "data", "file" -> return false
        "intent" -> {
            try {
                val i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                i.addCategory(Intent.CATEGORY_BROWSABLE)
                i.setComponent(null)
                if (openExternal(ctx, i)) return true
                val fb = i.getStringExtra("browser_fallback_url")
                if (!fb.isNullOrBlank()) { view.loadUrl(fb); return true }
            } catch (e: Exception) { /* fall through */ }
            return true
        }
        else -> {
            // tg://, market://, whatsapp:// ... - silently ignore if no app can take it
            openExternal(ctx, Intent(Intent.ACTION_VIEW, uri))
            return true
        }
    }
}

/**
 * In-app browser for download pages (filesdl / gdflix / fastxyz / hubcloud ...) and for the
 * How-to-Download / Report / DMCA pages. A page only becomes a download when the server answers
 * with a real file (DownloadListener) or the link itself ends in a file extension.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun WebScreen(url: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var progress by remember { mutableStateOf(0) }
    var pageTitle by remember { mutableStateOf(title) }
    var canGoBack by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var loadError by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) { web?.goBack() }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        TopRow(pageTitle.ifBlank { "HindiAnimestuff" }, onBack) {
            // escape hatch: if a page misbehaves inside the app, open the same page in the phone's browser
            Text(
                "Browser", color = C.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable { openExternal(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(web?.url ?: url))) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
        if (loadError) {
            Row(
                Modifier.fillMaxWidth().background(C.AccentSoft).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("This page couldn't load.", color = C.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(
                    "Retry", color = C.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { loadError = false; web?.reload() }.padding(8.dp)
                )
            }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = C.Accent, trackColor = C.Surface2
            )
        } else {
            androidx.compose.foundation.layout.Spacer(Modifier.height(2.dp))
        }
        AndroidView(
            // weight(1f): take exactly the space under the top bar. fillMaxSize() made the WebView as tall as the
            // whole screen, so its bottom part (and anything centred in it) ended up hidden behind the screen edge.
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { c ->
                val wv = WebView(c)
                val st = wv.settings
                st.javaScriptEnabled = true
                st.domStorageEnabled = true
                st.useWideViewPort = true
                st.loadWithOverviewMode = true
                st.setSupportZoom(true)
                st.builtInZoomControls = true
                st.displayZoomControls = false
                st.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                // look like a normal mobile Chrome: many download / captcha pages refuse a "; wv" WebView
                st.userAgentString = st.userAgentString.replace("; wv", "")
                // buttons that call window.open() / target=_blank must work (handled in onCreateWindow below)
                st.setSupportMultipleWindows(true)
                st.javaScriptCanOpenWindowsAutomatically = true
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

                var lastTouch = 0L
                wv.setOnTouchListener { _, ev ->
                    if (ev.action == MotionEvent.ACTION_DOWN || ev.action == MotionEvent.ACTION_UP) lastTouch = System.currentTimeMillis()
                    false
                }

                wv.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val s = request.url.toString()
                        val scheme = (request.url.scheme ?: "").lowercase()
                        // plain page-to-page navigation inside the app: let the WebView do it (keeps history, cookies, referer)
                        if ((scheme == "http" || scheme == "https") && !isTelegramLink(s) &&
                            !FILE_PATH.matches(request.url.path ?: "")
                        ) return false
                        return routeLink(c, view, s)
                    }

                    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                        loadError = false
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) loadError = true
                    }

                    override fun onPageCommitVisible(view: WebView, url: String?) {
                        view.scrollTo(0, 0)          // a new page always starts at its top (fixes "page cut off")
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        canGoBack = view.canGoBack()
                        // some pages (filesdl / gdflix) scroll themselves while loading; start from the very top
                        view.postDelayed({ view.scrollTo(0, 0); view.evaluateJavascript("window.scrollTo(0,0)", null) }, 250)
                    }
                }
                wv.webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                    override fun onReceivedTitle(view: WebView, t: String?) {
                        if (!t.isNullOrBlank() && !t.startsWith("http")) pageTitle = t
                    }

                    // window.open / target=_blank: open the target in THIS view instead of a hidden window.
                    // Popups with no recent touch (ads) are dropped.
                    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                        if (!isUserGesture && System.currentTimeMillis() - lastTouch > 4000) return false
                        val temp = WebView(c)
                        var handled = false
                        fun take(target: String?) {
                            if (handled || target.isNullOrBlank() || target == "about:blank") return
                            handled = true
                            routeLink(c, view, target)
                            temp.stopLoading()
                            temp.post { temp.destroy() }
                        }
                        temp.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                                take(r.url.toString()); return true
                            }
                            override fun onPageStarted(v: WebView, u: String?, f: android.graphics.Bitmap?) { take(u) }
                        }
                        val transport = resultMsg.obj as WebView.WebViewTransport
                        transport.webView = temp
                        resultMsg.sendToTarget()
                        return true
                    }
                }
                wv.setDownloadListener(DownloadListener { dlUrl, userAgent, disposition, mime, _ ->
                    downloadFromWeb(c, dlUrl, userAgent, wv.url, disposition, mime)
                })
                wv.loadUrl(url)
                web = wv
                wv
            },
            onRelease = { it.stopLoading(); it.destroy() }
        )
    }
}
