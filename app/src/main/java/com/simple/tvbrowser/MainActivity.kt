package com.simple.tvbrowser

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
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
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private var webView: WebView? = null
    private lateinit var webViewContainer: FrameLayout
    private lateinit var mainContainer: LinearLayout
    private lateinit var fullscreenContainer: FrameLayout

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
            openCategoryMenu("all", listOf("전체 콘텐츠", "전체콘텐츠", "전체보기"))
        }

        // 추후 사이트 주소 숫자 변경 시 '전체콘텐츠' 길게 누르면 도메인 수정 가능
        btnMenuAll.setOnLongClickListener {
            showUrlDialog()
            true
        }
    }

    private fun openCategoryMenu(key: String, keywords: List<String>) {
        val wv = webView ?: return
        val cachedUrl = getCachedMenuUrl(key)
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
                if (cachedUrl != null) {
                    wv.loadUrl(cachedUrl)
                } else if (key == "all") {
                    wv.loadUrl(getSavedUrl())
                } else {
                    wv.loadUrl(getSavedUrl())
                }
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
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        wv.webViewClient = object : WebViewClient() {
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
                injectCleanerAndExtractor(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectCleanerAndExtractor(view)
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

    private fun injectCleanerAndExtractor(view: WebView?) {
        val js = """
            (function() {
                window.open = function() { return null; };

                // 1. 실제 햄버거 메뉴 내부 카테고리 링크 추출
                var menuMap = {};
                var anchors = Array.from(document.querySelectorAll('a[href]'));
                anchors.forEach(function(a) {
                    var txt = (a.innerText || a.textContent || '').replace(/\s+/g, '');
                    var href = a.href || '';
                    if (!href || href.indexOf('http') !== 0) return;
                    if (txt === '영화' && !menuMap.movie) menuMap.movie = href;
                    if (txt === '드라마' && !menuMap.drama) menuMap.drama = href;
                    if (txt === '예능' && !menuMap.ent) menuMap.ent = href;
                    if ((txt === '시사교양' || txt === '시사/교양' || txt === '교양') && !menuMap.doc) menuMap.doc = href;
                    if ((txt === '전체콘텐츠' || txt === '전체보기') && !menuMap.all) menuMap.all = href;
                });
                if (window.AndroidBridge && Object.keys(menuMap).length > 0) {
                    window.AndroidBridge.onMenusExtracted(JSON.stringify(menuMap));
                }

                // 2. 실제 검색 폼 정보 추출
                var inputs = Array.from(document.querySelectorAll('input'));
                var searchInput = inputs.find(function(el) {
                    var ph = (el.getAttribute('placeholder') || '');
                    var nm = (el.getAttribute('name') || '').toLowerCase();
                    return ph.indexOf('검색') !== -1 || nm.indexOf('search') !== -1 || nm === 'q' || nm === 'keyword' || nm === 'stx';
                });
                if (searchInput && window.AndroidBridge) {
                    var form = searchInput.closest('form');
                    var actionUrl = form ? (form.action || location.origin + '/') : (location.origin + '/');
                    var paramName = searchInput.getAttribute('name') || 'q';
                    window.AndroidBridge.onSearchFormExtracted(JSON.stringify({
                        action: actionUrl,
                        param: paramName
                    }));
                }

                // 3. 상단 웹 헤더, 빨간 공지 띠, 하단 고정 바(홈/검색/카테고리/앱다운로드), 배너 숨김
                var styleId = 'tvzoa-clean-ui-style';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.innerHTML = `
                        html, body {
                            padding-top: 0 !important;
                            padding-bottom: 0 !important;
                            margin-top: 0 !important;
                            margin-bottom: 0 !important;
                        }
                        header, .header, #header,
                        nav, .nav, .navbar,
                        footer, .footer, #footer,
                        .bottom-nav, .bottom_nav, .bottom-bar, .bottom_bar, .tab-bar, .mobile-nav,
                        .notice, .top-notice, .alert-bar, marquee,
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

                // 4. 클래스명이 난독화되었을 경우를 대비한 텍스트·고정위치 기반 상/하단 바 제거
                var allBlocks = document.querySelectorAll('div, section, nav, header, footer');
                allBlocks.forEach(function(el) {
                    if (el.querySelector('video, iframe')) return;
                    var text = (el.innerText || '').replace(/\s+/g, ' ');
                    var cs = window.getComputedStyle(el);

                    // 상단 햄버거/티비좋아 헤더 또는 빨간 공지 바 제거
                    if ((text.indexOf('티비좋아') !== -1 && text.length < 40) ||
                        text.indexOf('새로운 다시보기 사이트 주소') !== -1) {
                        el.style.setProperty('display', 'none', 'important');
                    }

                    // 하단 홈/검색/카테고리/앱 다운로드 바 제거
                    if (text.indexOf('앱 다운로드') !== -1 && text.indexOf('카테고리') !== -1 && text.length < 60) {
                        el.style.setProperty('display', 'none', 'important');
                    }

                    // 화면 상단/하단에 고정(fixed/sticky)된 네비게이션 바 제거
                    if (cs.position === 'fixed' || cs.position === 'sticky') {
                        var rect = el.getBoundingClientRect();
                        if (rect.height > 0 && rect.height <= 90) {
                            if (rect.top <= 10 || rect.bottom >= window.innerHeight - 10) {
                                el.style.setProperty('display', 'none', 'important');
                            }
                        }
                    }
                });

                // 5. 외부 광고 링크 숨김
                var currentHost = location.hostname;
                anchors.forEach(function(a) {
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
