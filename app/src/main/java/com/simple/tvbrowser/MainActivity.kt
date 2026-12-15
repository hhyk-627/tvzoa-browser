package com.simple.tvbrowser

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var webView: WebView? = null
    private lateinit var webViewContainer: FrameLayout
    private lateinit var mainContainer: LinearLayout
    private lateinit var fullscreenContainer: FrameLayout
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val defaultUrl = "https://tvzoa04.live/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webViewContainer = findViewById(R.id.webViewContainer)
        mainContainer = findViewById(R.id.mainContainer)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)

        setupBottomBar()
        setupBackNavigation()

        try {
            val wv = WebView(this)
            webView = wv
            webViewContainer.addView(
                wv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            setupWebView(wv)
            wv.loadUrl(getSavedUrl())
        } catch (e: Exception) {
            showErrorOnScreen("브라우저 초기화 오류:\n${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun showErrorOnScreen(message: String) {
        val tv = TextView(this).apply {
            text = message
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }
        webViewContainer.removeAllViews()
        webViewContainer.addView(tv)
    }

    private fun getSavedUrl(): String {
        val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
        return prefs.getString("home_url", defaultUrl) ?: defaultUrl
    }

    private fun saveUrl(url: String) {
        val formatted = if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "https://$url"
        }
        getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("home_url", formatted)
            .apply()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(wv: WebView) {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                // 영상 플레이어 내부 iframe 호출은 정상 허용
                if (request?.isForMainFrame == false) {
                    return false
                }

                val targetUri = request?.url ?: return false
                val targetHost = targetUri.host?.lowercase() ?: return true
                val homeHost = Uri.parse(getSavedUrl()).host?.lowercase() ?: ""

                if (targetHost == homeHost || targetHost.endsWith(".$homeHost")) {
                    return false
                }

                Toast.makeText(this@MainActivity, "외부 광고 이동 차단됨", Toast.LENGTH_SHORT).show()
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                injectAdBlocker(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectAdBlocker(view)
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                mainContainer.visibility = View.GONE
                fullscreenContainer.visibility = View.VISIBLE
                fullscreenContainer.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }
        }
    }

    private fun exitFullscreen() {
        if (customView == null) return
        fullscreenContainer.removeView(customView)
        fullscreenContainer.visibility = View.GONE
        mainContainer.visibility = View.VISIBLE
        customViewCallback?.onCustomViewHidden()
        customView = null
        customViewCallback = null
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun injectAdBlocker(view: WebView?) {
        val js = """
            (function() {
                window.open = function() { return null; };

                var styleId = 'simple-tv-adblock-style';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.innerHTML = `
                        a[target="_blank"],
                        a[href*="urlmoum"],
                        [class*="banner"],
                        [id*="banner"],
                        [class*="ad-box"],
                        [class*="ad_box"],
                        [id*="ad-box"],
                        [id*="ad_box"],
                        .popup,
                        .modal-backdrop,
                        img[src*="banner"],
                        img[src*="/ad/"],
                        img[src*="/ads/"] {
                            display: none !important;
                            height: 0 !important;
                            overflow: hidden !important;
                        }
                    `;
                    (document.head || document.documentElement).appendChild(style);
                }

                var currentHost = location.hostname;
                var links = document.querySelectorAll('a[href]');
                links.forEach(function(a) {
                    try {
                        var url = new URL(a.href, location.origin);
                        if (url.hostname && url.hostname !== currentHost && !url.hostname.endsWith('.' + currentHost)) {
                            a.style.setProperty('display', 'none', 'important');
                        }
                    } catch (e) {}
                });
            })();
        """.trimIndent()

        view?.evaluateJavascript(js, null)
    }

    private fun setupBottomBar() {
        findViewById<Button>(R.id.btnBack).setOnClickListener {
            if (webView?.canGoBack() == true) {
                webView?.goBack()
            }
        }

        findViewById<Button>(R.id.btnHome).setOnClickListener {
            webView?.loadUrl(getSavedUrl())
        }

        findViewById<Button>(R.id.btnRefresh).setOnClickListener {
            webView?.reload()
        }

        findViewById<Button>(R.id.btnUrl).setOnClickListener {
            showUrlDialog()
        }
    }

    private fun showUrlDialog() {
        val input = EditText(this).apply {
            setText(getSavedUrl())
            setSelection(text.length)
        }

        AlertDialog.Builder(this)
            .setTitle("접속 주소 변경")
            .setMessage("도메인 숫자가 변경되면 새 주소를 입력하세요.")
            .setView(input)
            .setPositiveButton("저장 및 이동") { _, _ ->
                val newUrl = input.text.toString().trim()
                if (newUrl.isNotEmpty()) {
                    saveUrl(newUrl)
                    webView?.loadUrl(getSavedUrl())
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) {
                    exitFullscreen()
                } else if (webView?.canGoBack() == true) {
                    webView?.goBack()
                } else {
                    finish()
                }
            }
        })
    }
}
