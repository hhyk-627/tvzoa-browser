package com.simple.tvbrowser

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private var webView: WebView? = null
    private lateinit var webViewContainer: FrameLayout
    private lateinit var mainContainer: LinearLayout
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var topProgressBar: ProgressBar

    private lateinit var btnMenuMovie: Button
    private lateinit var btnMenuDrama: Button
    private lateinit var btnMenuEnt: Button
    private lateinit var btnMenuDoc: Button
    private lateinit var btnMenuAll: Button
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: Button
    private lateinit var btnSearch: Button

    private val defaultUrl = "https://tvzoa04.live/"
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val uiHandler = Handler(Looper.getMainLooper())
    private var revealRunnable: Runnable? = null

    private val blockedAdHosts = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "googletagservices.com",
        "imasdk.googleapis.com",
        "adservice.google",
        "exoclick.com",
        "exosrv.com",
        "realsrv.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "hilltopads.net",
        "clickadu.com",
        "monetag.com",
        "juicyads.com",
        "trafficjunky.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "criteo.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "smartadserver.com",
        "urlmoum.com",
        "jusozoa.com"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webViewContainer = findViewById(R.id.webViewContainer)
        mainContainer = findViewById(R.id.mainContainer)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)

        btnMenuMovie = findViewById(R.id.btnMenuMovie)
        btnMenuDrama = findViewById(R.id.btnMenuDrama)
        btnMenuEnt = findViewById(R.id.btnMenuEnt)
        btnMenuDoc = findViewById(R.id.btnMenuDoc)
        btnMenuAll = findViewById(R.id.btnMenuAll)
        etSearch = findViewById(R.id.etSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        btnSearch = findViewById(R.id.btnSearch)

        setupTopMenus()
        setupTopSearch()
        setupBackNavigation()

        try {
            val wv = WebView(this)
            wv.setBackgroundColor(Color.parseColor("#121212"))
            wv.alpha = 0f
            webView = wv
            webViewContainer.addView(
                wv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            topProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = 0
                visibility = View.GONE
                progressTintList = ColorStateList.valueOf(Color.parseColor("#FFD54F"))
                progressBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            }
            webViewContainer.addView(
                topProgressBar,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    6,
                    Gravity.TOP
                )
            )

            setupWebView(wv)
            wv.loadUrl(getSavedUrl())
        } catch (e: Exception) {
            showErrorOnScreen("브라우저 초기화 오류:\n${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun hideWebViewBriefly(wv: WebView?) {
        if (wv == null) return
        revealRunnable?.let { uiHandler.removeCallbacks(it) }
        wv.alpha = 0f
        // 최대 600ms까지만 대기해 화면 전환 지연을 원천 차단
        val fallback = Runnable {
            wv.scrollTo(0, wv.scrollY)
            wv.alpha = 1f
        }
        revealRunnable = fallback
        uiHandler.postDelayed(fallback, 600L)
    }

    private fun revealWebViewNow(wv: WebView?, delayMs: Long = 50L) {
        if (wv == null) return
        revealRunnable?.let { uiHandler.removeCallbacks(it) }
        val reveal = Runnable {
            wv.scrollTo(0, wv.scrollY)
            wv.alpha = 1f
        }
        revealRunnable = reveal
        uiHandler.postDelayed(reveal, delayMs)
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

    private fun saveExtractedMenuMap(jsonStr: String) {
        try {
            val incoming = JSONObject(jsonStr)
            if (incoming.length() == 0) return
            val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
            val existing = JSONObject(prefs.getString("menu_url_map", "{}") ?: "{}")
            val keys = incoming.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = incoming.optString(k)
                if (v.startsWith("http")) {
                    existing.put(k, v)
                }
            }
            prefs.edit().putString("menu_url_map", existing.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun getCachedMenuUrl(key: String): String? {
        return try {
            val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
            val map = JSONObject(prefs.getString("menu_url_map", "{}") ?: "{}")
            val url = map.optString(key, "")
            if (url.startsWith("http")) url else null
        } catch (_: Exception) {
            null
        }
    }

    private fun saveSearchFormInfo(jsonStr: String) {
        try {
            val obj = JSONObject(jsonStr)
            if (obj.optString("action").isNotEmpty()) {
                getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("search_form_info", jsonStr)
                    .apply()
            }
        } catch (_: Exception) {
        }
    }

    private fun getCachedSearchFormInfo(): JSONObject? {
        return try {
            val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
            val raw = prefs.getString("search_form_info", null) ?: return null
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun highlightMenu(selected: Button) {
        val allButtons = listOf(btnMenuMovie, btnMenuDrama, btnMenuEnt, btnMenuDoc, btnMenuAll)
        for (btn in allButtons) {
            if (btn == selected) {
                btn.setTextColor(Color.parseColor("#FFD54F"))
                btn.setTypeface(null, Typeface.BOLD)
            } else {
                btn.setTextColor(Color.parseColor("#E0E0E0"))
                btn.setTypeface(null, Typeface.NORMAL)
            }
        }
    }

    private fun setupTopMenus() {
        btnMenuMovie.setOnClickListener {
            highlightMenu(btnMenuMovie)
            openCategoryMenu("movie", listOf("영화"))
        }
        btnMenuDrama.setOnClickListener {
            highlightMenu(btnMenuDrama)
            openCategoryMenu("drama", listOf("드라마"))
        }
        btnMenuEnt.setOnClickListener {
            highlightMenu(btnMenuEnt)
            openCategoryMenu("ent", listOf("예능"))
        }
        btnMenuDoc.setOnClickListener {
            highlightMenu(btnMenuDoc)
            openCategoryMenu("doc", listOf("시사교양", "시사/교양", "교양"))
        }
        btnMenuAll.setOnClickListener {
            highlightMenu(btnMenuAll)
            openCategoryMenu("all", listOf("전체콘텐츠", "전체 콘텐츠", "전체보기"))
        }

        // 추후 도메인 숫자 변경 시 '전체콘텐츠' 길게 누르면 주소 변경 가능
        btnMenuAll.setOnLongClickListener {
            showUrlDialog()
            true
        }
    }

    private fun openCategoryMenu(key: String, keywords: List<String>) {
        val wv = webView ?: return
        val cachedUrl = getCachedMenuUrl(key)
        // 이미 추출된 실제 메뉴 URL이 있으면 왕복 대기 없이 즉시 이동
        if (cachedUrl != null) {
            wv.loadUrl(cachedUrl)
            return
        }

        val keywordsJson = JSONObject.wrap(keywords)?.toString() ?: "[]"
        val js = """
            (function() {
                var targets = $keywordsJson;
                var anchors = Array.from(document.querySelectorAll('a[href]'));
                for (var i = 0; i < targets.length; i++) {
                    var t = targets[i].replace(/\s+/g, '');
                    var found = anchors.find(function(a) {
                        var txt = (a.innerText || a.textContent || '').replace(/\s+/g, '');
                        return txt === t && a.href && a.href.indexOf('javascript:') !== 0;
                    });
                    if (found) {
                        location.href = found.href;
                        return 'FOUND';
                    }
                }
                return 'NOT_FOUND';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { result ->
            if (result == null || !result.contains("FOUND")) {
                wv.loadUrl(getSavedUrl())
            }
        }
    }

    private fun setupTopSearch() {
        btnClearSearch.setOnClickListener {
            etSearch.setText("")
        }

        btnSearch.setOnClickListener {
            triggerSiteSearch()
        }

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                triggerSiteSearch()
                true
            } else {
                false
            }
        }
    }

    private fun triggerSiteSearch() {
        val query = etSearch.text.toString().trim()
        if (query.isEmpty()) {
            Toast.makeText(this, "검색어를 입력하세요.", Toast.LENGTH_SHORT).show()
            return
        }

        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)

        val wv = webView ?: return
        val escapedQuery = JSONObject.quote(query)

        val js = """
            (function() {
                var q = $escapedQuery;
                var inputs = Array.from(document.querySelectorAll('input'));
                var searchInput = inputs.find(function(el) {
                    var ph = (el.getAttribute('placeholder') || '');
                    var nm = (el.getAttribute('name') || '').toLowerCase();
                    var tp = (el.getAttribute('type') || 'text').toLowerCase();
                    return (tp === 'text' || tp === 'search') &&
                           (ph.indexOf('검색') !== -1 || nm.indexOf('search') !== -1 || nm === 'q' || nm === 'keyword' || nm === 'stx');
                });

                if (searchInput) {
                    searchInput.value = q;
                    searchInput.dispatchEvent(new Event('input', { bubbles: true }));
                    searchInput.dispatchEvent(new Event('change', { bubbles: true }));
                    var form = searchInput.closest('form');
                    if (form) {
                        form.submit();
                        return 'SUBMITTED';
                    }
                    var parent = searchInput.parentElement;
                    if (parent) {
                        var btn = parent.querySelector('button, [type="submit"], svg, i');
                        if (btn && btn.click) {
                            btn.click();
                            return 'CLICKED';
                        }
                    }
                }
                return 'NO_FORM';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { result ->
            if (result == null || result.contains("NO_FORM")) {
                val formInfo = getCachedSearchFormInfo()
                if (formInfo != null) {
                    val action = formInfo.optString("action")
                    val paramName = formInfo.optString("param", "q")
                    if (action.startsWith("http")) {
                        val uri = Uri.parse(action).buildUpon()
                            .appendQueryParameter(paramName, query)
                            .build()
                        wv.loadUrl(uri.toString())
                    }
                }
            }
        }
    }

    private fun showUrlDialog() {
        val input = EditText(this).apply {
            setText(getSavedUrl())
            setSelection(text.length)
        }

        AlertDialog.Builder(this)
            .setTitle("사이트 주소 변경")
            .setMessage("새 주소를 입력하세요.")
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

    inner class WebAppBridge {
        @JavascriptInterface
        fun onMenusExtracted(jsonStr: String) {
            saveExtractedMenuMap(jsonStr)
        }

        @JavascriptInterface
        fun onSearchFormExtracted(jsonStr: String) {
            saveSearchFormInfo(jsonStr)
        }
    }

    private fun isBlockedAdRequest(uri: Uri): Boolean {
        val host = uri.host?.lowercase() ?: return false
        val path = uri.path?.lowercase() ?: ""
        val full = uri.toString().lowercase()

        // 영상 본편 스트리밍 조각은 절대 차단하지 않음
        if (path.endsWith(".m3u8") || path.endsWith(".ts") || path.endsWith(".key") || path.endsWith(".vtt")) {
            return false
        }

        for (blocked in blockedAdHosts) {
            if (host == blocked || host.endsWith(".$blocked")) {
                return true
            }
        }

        if (path.contains("/vast") ||
            path.contains("/preroll") ||
            path.contains("/ad/") ||
            path.contains("/ads/") ||
            path.contains("/banner") ||
            full.contains("vast.xml") ||
            full.contains("popunder")
        ) {
            return true
        }

        return false
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(wv: WebView) {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }

        wv.addJavascriptInterface(WebAppBridge(), "AndroidBridge")

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            // 모바일 실제 폭으로 즉시 고정하여 오른쪽→왼쪽 화면 쏠림 방지
            useWideViewPort = true
            loadWithOverviewMode = false
        }
        wv.setInitialScale(0)

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val uri = request?.url ?: return super.shouldInterceptRequest(view, request)
                if (isBlockedAdRequest(uri)) {
                    return WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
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
                topProgressBar.progress = 15
                topProgressBar.visibility = View.VISIBLE
                hideWebViewBriefly(view)
                injectCleanerAndAdSkipper(view)
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                injectCleanerAndAdSkipper(view)
                // HTML/CSS 반영 직후 즉시 화면을 열어 목록 전환 지연 제거
                revealWebViewNow(view, 40L)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                topProgressBar.visibility = View.GONE
                injectCleanerAndAdSkipper(view)
                revealWebViewNow(view, 0L)
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress in 1..99) {
                    topProgressBar.visibility = View.VISIBLE
                    topProgressBar.progress = newProgress
                } else {
                    topProgressBar.visibility = View.GONE
                }
            }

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

    private fun injectCleanerAndAdSkipper(view: WebView?) {
        val js = """
            (function() {
                window.open = function() { return null; };

                // 0. 가로 폭 고정, 슬라이드 애니메이션 차단, 상·하단 바 및 배너 즉시 숨김
                var styleId = 'tvzoa-clean-ui-style';
                if (!document.getElementById(styleId) && document.documentElement) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.innerHTML = `
                        html, body {
                            width: 100% !important;
                            max-width: 100% !important;
                            overflow-x: hidden !important;
                            padding-top: 0 !important;
                            padding-bottom: 0 !important;
                            margin-top: 0 !important;
                            margin-bottom: 0 !important;
                        }
                        *, *::before, *::after {
                            transition: none !important;
                            animation-duration: 0.001s !important;
                        }
                        header, .header, #header,
                        nav, .nav, .navbar,
                        footer, .footer, #footer,
                        .bottom-nav, .bottom_nav, .bottom-bar, .bottom_bar, .tab-bar, .mobile-nav,
                        .notice, .top-notice, .alert-bar, marquee,
                        a[target="_blank"],
                        a[href*="urlmoum"],
                        a[href*="jusozoa"],
                        [class*="banner"],
                        [id*="banner"],
                        [class*="ad-"],
                        [class*="ad_"],
                        [id*="ad-"],
                        [id*="ad_"],
                        [class*="sponsor"],
                        [class*="preroll"],
                        [id*="preroll"],
                        [class*="vast"],
                        [id*="vast"],
                        .popup,
                        .modal-backdrop,
                        img[src*="banner"],
                        img[src*="/ad/"],
                        img[src*="/ads/"] {
                            display: none !important;
                            height: 0 !important;
                            margin: 0 !important;
                            padding: 0 !important;
                            overflow: hidden !important;
                        }
                    `;
                    document.documentElement.appendChild(style);
                }

                function hideElementAndEmptyParent(el) {
                    if (!el || el.dataset.tvzoaHidden === '1') return;
                    if (el.querySelector('video, iframe')) return;
                    el.dataset.tvzoaHidden = '1';
                    el.style.setProperty('display', 'none', 'important');
                    el.style.setProperty('height', '0', 'important');
                    el.style.setProperty('margin', '0', 'important');
                    el.style.setProperty('padding', '0', 'important');

                    var p = el.parentElement;
                    if (p && p !== document.body && p !== document.documentElement && !p.querySelector('video, iframe')) {
                        var hasVisible = false;
                        for (var i = 0; i < p.children.length; i++) {
                            var c = p.children[i];
                            if (c.dataset.tvzoaHidden !== '1' && c.tagName !== 'SCRIPT' && c.tagName !== 'STYLE') {
                                hasVisible = true;
                                break;
                            }
                        }
                        if (!hasVisible && (p.innerText || '').trim().length < 25) {
                            p.dataset.tvzoaHidden = '1';
                            p.style.setProperty('display', 'none', 'important');
                            p.style.setProperty('height', '0', 'important');
                            p.style.setProperty('margin', '0', 'important');
                            p.style.setProperty('padding', '0', 'important');
                        }
                    }
                }

                function cleanPageFast() {
                    if (!document.body) return;

                    // 1. 메뉴 링크 추출 (1회만 수행)
                    if (!window.__tvzoaMenusSent) {
                        var menuMap = {};
                        var allLinks = document.querySelectorAll('a[href]');
                        for (var i = 0; i < allLinks.length; i++) {
                            var a = allLinks[i];
                            var txt = (a.innerText || a.textContent || '').replace(/\s+/g, '');
                            var href = a.href || '';
                            if (!href || href.indexOf('http') !== 0) continue;
                            if (txt === '영화' && !menuMap.movie) menuMap.movie = href;
                            if (txt === '드라마' && !menuMap.drama) menuMap.drama = href;
                            if (txt === '예능' && !menuMap.ent) menuMap.ent = href;
                            if ((txt === '시사교양' || txt === '시사/교양' || txt === '교양') && !menuMap.doc) menuMap.doc = href;
                            if ((txt === '전체콘텐츠' || txt === '전체보기') && !menuMap.all) menuMap.all = href;
                        }
                        if (window.AndroidBridge && Object.keys(menuMap).length > 0) {
                            window.__tvzoaMenusSent = true;
                            window.AndroidBridge.onMenusExtracted(JSON.stringify(menuMap));
                        }
                    }

                    // 2. 검색 폼 추출 (1회만 수행)
                    if (!window.__tvzoaSearchSent) {
                        var inputs = document.querySelectorAll('input');
                        for (var j = 0; j < inputs.length; j++) {
                            var el = inputs[j];
                            var ph = (el.getAttribute('placeholder') || '');
                            var nm = (el.getAttribute('name') || '').toLowerCase();
                            if (ph.indexOf('검색') !== -1 || nm.indexOf('search') !== -1 || nm === 'q' || nm === 'keyword' || nm === 'stx') {
                                if (window.AndroidBridge) {
                                    window.__tvzoaSearchSent = true;
                                    var form = el.closest('form');
                                    window.AndroidBridge.onSearchFormExtracted(JSON.stringify({
                                        action: form ? (form.action || location.origin + '/') : (location.origin + '/'),
                                        param: el.getAttribute('name') || 'q'
                                    }));
                                }
                                break;
                            }
                        }
                    }

                    // 3. 상단 헤더, 빨간 공지 띠, 하단 고정 바 제거 (getComputedStyle 미사용으로 고속 처리)
                    var candidates = document.querySelectorAll('div, section, nav, header, footer, aside, p');
                    for (var k = 0; k < candidates.length; k++) {
                        var block = candidates[k];
                        if (block.dataset.tvzoaHidden === '1') continue;
                        if (block.querySelector('video, iframe')) continue;

                        var text = (block.innerText || '').trim();
                        if (text.length === 0 || text.length > 130) continue;

                        if (text.indexOf('티비좋아') !== -1 && text.length < 55) {
                            hideElementAndEmptyParent(block);
                        } else if (text.indexOf('urlmoum') !== -1 ||
                                   text.indexOf('기억하고 확인하시면') !== -1 ||
                                   text.indexOf('다시보기 사이트 주소') !== -1) {
                            hideElementAndEmptyParent(block);
                        } else if (text.indexOf('앱 다운로드') !== -1 ||
                                   (text.indexOf('카테고리') !== -1 && text.indexOf('검색') !== -1 && text.length < 70)) {
                            hideElementAndEmptyParent(block);
                        }
                    }

                    // 4. 외부 링크 및 가로 배너 이미지 제거
                    var currentHost = location.hostname;
                    var anchors = document.querySelectorAll('a[href]');
                    for (var m = 0; m < anchors.length; m++) {
                        var link = anchors[m];
                        if (link.dataset.tvzoaHidden === '1') continue;
                        try {
                            var rawHref = link.getAttribute('href') || '';
                            var onclickAttr = link.getAttribute('onclick') || '';
                            if (onclickAttr.indexOf('window.open') !== -1 ||
                                rawHref.indexOf('banner') !== -1 ||
                                rawHref.indexOf('/ad') !== -1 ||
                                rawHref.indexOf('go.php') !== -1 ||
                                rawHref.indexOf('link.php') !== -1) {
                                hideElementAndEmptyParent(link);
                                continue;
                            }
                            var u = new URL(link.href, location.origin);
                            if (u.hostname && u.hostname !== currentHost && !u.hostname.endsWith('.' + currentHost)) {
                                hideElementAndEmptyParent(link);
                            }
                        } catch (e) {}
                    }

                    var imgs = document.querySelectorAll('img');
                    for (var n = 0; n < imgs.length; n++) {
                        var img = imgs[n];
                        if (img.dataset.tvzoaHidden === '1') continue;
                        var nw = img.naturalWidth || 0;
                        var nh = img.naturalHeight || 0;
                        var w = img.width || 0;
                        var h = img.height || 0;
                        var alt = (img.getAttribute('alt') || '') + ' ' + (img.getAttribute('src') || '');

                        var isWide = (nw >= 300 && nh > 0 && (nw / nh) >= 2.0) || (w >= 200 && h > 0 && (w / h) >= 2.0);
                        var isAdWord = /토토|먹튀|릴게임|카지노|텔레그램|광고문의|주소좋아|urlmoum|jusozoa|banner/i.test(alt);

                        if (isWide || isAdWord) {
                            var wrapA = img.closest('a');
                            hideElementAndEmptyParent(wrapA || img);
                        }
                    }
                }

                // 5. 영상 재생 전 선행(프리롤) 광고 즉시 스킵
                function skipPreRollAdsInDoc(doc) {
                    if (!doc) return;
                    try {
                        // 광고 건너뛰기 / 닫기 버튼 자동 클릭
                        var btns = doc.querySelectorAll('button, a, div, span');
                        for (var i = 0; i < btns.length; i++) {
                            var b = btns[i];
                            var t = (b.innerText || '').replace(/\s+/g, '');
                            if (t === '광고건너뛰기' || t === '건너뛰기' || t === 'SkipAd' || t === 'SkipAds' || t === 'SKIP') {
                                if (typeof b.click === 'function') b.click();
                            }
                        }

                        // 짧은 선행 광고 비디오(45초 이하, 비-m3u8/비-blob) 즉시 종료 처리
                        var videos = doc.querySelectorAll('video');
                        for (var vIdx = 0; vIdx < videos.length; vIdx++) {
                            var v = videos[vIdx];
                            var src = (v.currentSrc || v.src || '').toLowerCase();
                            var cls = ((v.className || '') + ' ' + (v.id || '')).toLowerCase();
                            var isStream = src.indexOf('blob:') === 0 || src.indexOf('.m3u8') !== -1;
                            var isShortAd = !isStream && v.duration > 0 && v.duration <= 45;
                            var isMarkedAd = cls.indexOf('ad') !== -1 || cls.indexOf('preroll') !== -1 || cls.indexOf('vast') !== -1;

                            if (isShortAd || isMarkedAd) {
                                v.muted = true;
                                v.playbackRate = 16.0;
                                if (isFinite(v.duration) && v.duration > 0.2 && v.currentTime < v.duration - 0.15) {
                                    v.currentTime = v.duration - 0.1;
                                }
                            }
                        }
                    } catch (e) {}
                }

                function runAdSkipperAllFrames() {
                    skipPreRollAdsInDoc(document);
                    var frames = document.querySelectorAll('iframe');
                    for (var i = 0; i < frames.length; i++) {
                        try {
                            var fDoc = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
                            if (fDoc) skipPreRollAdsInDoc(fDoc);
                        } catch (e) {}
                    }
                }

                cleanPageFast();
                runAdSkipperAllFrames();

                // 프레임당 최대 1회(rAF)로 가볍게 실행하여 클릭/스크롤 버벅임 방지
                if (!window.__tvzoaHooksInstalled && document.documentElement) {
                    window.__tvzoaHooksInstalled = true;
                    var rafPending = false;
                    var observer = new MutationObserver(function() {
                        if (rafPending) return;
                        rafPending = true;
                        requestAnimationFrame(function() {
                            rafPending = false;
                            cleanPageFast();
                        });
                    });
                    observer.observe(document.documentElement, { childList: true, subtree: true });

                    setInterval(runAdSkipperAllFrames, 350);
                }
            })();
        """.trimIndent()

        view?.evaluateJavascript(js, null)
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
