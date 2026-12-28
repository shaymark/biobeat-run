package com.biobeat.run.platform

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.biobeat.run.domain.isAllowedStretchNavigation

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun StretchWebView(
    url: String,
    reloadToken: Int,
    backgroundColorArgb: Int,
    modifier: Modifier,
    onLoadingChange: (Boolean) -> Unit,
    onError: () -> Unit,
) {
    val holder = remember { StretchWebViewHolder() }
    holder.onLoadingChange = onLoadingChange
    holder.onError = onError

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(backgroundColorArgb)
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                if (Build.VERSION.SDK_INT >= 26) {
                    settings.safeBrowsingEnabled = true
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val target = request.url?.toString().orEmpty()
                        if (isAllowedStretchNavigation(target)) return false
                        if (target.isNotBlank()) openUrl(target)
                        return true
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        holder.onLoadingChange(true)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        holder.onLoadingChange(false)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame) {
                            holder.onLoadingChange(false)
                            holder.onError()
                        }
                    }
                }
                holder.webView = this
                holder.loadedUrl = url
                holder.loadedToken = reloadToken
                loadUrl(url)
            }
        },
        update = { webView ->
            webView.setBackgroundColor(backgroundColorArgb)
            if (holder.loadedUrl != url || holder.loadedToken != reloadToken) {
                holder.loadedUrl = url
                holder.loadedToken = reloadToken
                webView.loadUrl(url)
            }
        },
    )

    DisposableEffect(Unit) {
        onDispose {
            holder.webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            holder.webView = null
        }
    }
}

private class StretchWebViewHolder {
    var webView: WebView? = null
    var loadedUrl: String? = null
    var loadedToken: Int = Int.MIN_VALUE
    var onLoadingChange: (Boolean) -> Unit = {}
    var onError: () -> Unit = {}
}
