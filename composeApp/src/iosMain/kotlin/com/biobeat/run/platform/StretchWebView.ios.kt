package com.biobeat.run.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.biobeat.run.domain.isAllowedStretchNavigation
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLRequest
import platform.UIKit.UIColor
import platform.WebKit.WKAudiovisualMediaTypeNone
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
@Composable
actual fun StretchWebView(
    url: String,
    reloadToken: Int,
    backgroundColorArgb: Int,
    modifier: Modifier,
    onLoadingChange: (Boolean) -> Unit,
    onError: () -> Unit,
) {
    val holder = remember { StretchIosWebViewHolder() }
    holder.onLoadingChange = onLoadingChange
    holder.onError = onError
    val navigationDelegate = remember { StretchNavigationDelegate(holder) }

    UIKitView(
        modifier = modifier,
        factory = {
            val configuration = WKWebViewConfiguration().apply {
                allowsInlineMediaPlayback = true
                mediaTypesRequiringUserActionForPlayback = WKAudiovisualMediaTypeNone
            }
            WKWebView(
                frame = CGRectZero.readValue(),
                configuration = configuration,
            ).apply {
                holder.webView = this
                this.navigationDelegate = navigationDelegate
                opaque = false
                backgroundColor = backgroundColorArgb.toUiColor()
                scrollView.backgroundColor = backgroundColorArgb.toUiColor()
                holder.loadedUrl = url
                holder.loadedToken = reloadToken
                loadStretchUrl(url)
            }
        },
        update = { webView ->
            webView.backgroundColor = backgroundColorArgb.toUiColor()
            webView.scrollView.backgroundColor = backgroundColorArgb.toUiColor()
            if (holder.loadedUrl != url || holder.loadedToken != reloadToken) {
                holder.loadedUrl = url
                holder.loadedToken = reloadToken
                webView.loadStretchUrl(url)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.navigationDelegate = null
            holder.webView = null
        },
        properties = UIKitInteropProperties(
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
        ),
    )
}

private class StretchIosWebViewHolder {
    var webView: WKWebView? = null
    var loadedUrl: String? = null
    var loadedToken: Int = Int.MIN_VALUE
    var onLoadingChange: (Boolean) -> Unit = {}
    var onError: () -> Unit = {}
}

@OptIn(ExperimentalForeignApi::class)
@Suppress("CONFLICTING_OVERLOADS")
private class StretchNavigationDelegate(
    private val holder: StretchIosWebViewHolder,
) : NSObject(), WKNavigationDelegateProtocol {
    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didStartProvisionalNavigation: WKNavigation?) {
        holder.onLoadingChange(true)
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        holder.onLoadingChange(false)
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFailNavigation: WKNavigation?, withError: NSError) {
        if (withError.code == NSURLErrorCancelled) return
        holder.onLoadingChange(false)
        holder.onError()
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFailProvisionalNavigation: WKNavigation?, withError: NSError) {
        if (withError.code == NSURLErrorCancelled) return
        holder.onLoadingChange(false)
        holder.onError()
    }

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val target = decidePolicyForNavigationAction.request.URL?.absoluteString
        if (target.isNullOrBlank() || isAllowedStretchNavigation(target) || target.startsWith("about:")) {
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
        } else {
            openUrl(target)
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun WKWebView.loadStretchUrl(url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    loadRequest(NSURLRequest.requestWithURL(nsUrl))
}

private fun Int.toUiColor(): UIColor {
    val alpha = ((this ushr 24) and 0xFF) / 255.0
    val red = ((this ushr 16) and 0xFF) / 255.0
    val green = ((this ushr 8) and 0xFF) / 255.0
    val blue = (this and 0xFF) / 255.0
    return UIColor.colorWithRed(red, green = green, blue = blue, alpha = alpha)
}
