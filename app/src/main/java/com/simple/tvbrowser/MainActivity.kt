package com.simple.tvbrowser

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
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

    private val blockedAdHosts = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "googletagservices.com", "imasdk.googleapis.com", "adservice.google",
        "exoclick.com", "exosrv.com", "realsrv.com", "popads.net", "popcash.net",
        "propellerads.com", "adsterra.com", "hilltopads.net", "clickadu.com",
        "monetag.com", "juicyads.com", "trafficjunky.com", "taboola.com",
        "outbrain.com", "mgid.com", "criteo.com", "pubmatic.com",
        "rubiconproject.com", "openx.net", "adnxs.com", "smartadserver.com",
        "urlmoum.com", "jusozoa.com"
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

        applyRemoteFocusStyles()
        setupTopMenus()
        setupTopSearch()
        setupBackNavigation()

        try {
            val wv = WebView(this)
            wv.setBackgroundColor(Color.parseColor("#121212"))
            wv.isFocusable = true
            wv.isFocusableInTouchMode = true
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

            // TV 기기에서 실행 시 첫 포커스를 상단 '전체콘텐츠'에 명확히 배치
            if (isTvDevice()) {
                btnMenuAll.requestFocus()
            }
        } catch (e: Exception) {
            showErrorOnScreen("브라우저 초기화 오류:\n${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun isTvDevice(): Boolean {
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }

    private fun createFocusDrawable(normalBgColor: Int, focusedBgColor: Int, radiusDp: Float = 6f): StateListDrawable {
        val density = resources.displayMetrics.density
        val radiusPx = radiusDp * density
        val strokePx = (2.5f * density).toInt()

        val focusedDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(focusedBgColor)
            setStroke(strokePx, Color.parseColor("#FFD54F"))
        }

        val normalDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(normalBgColor)
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focusedDrawable)
            addState(intArrayOf(android.R.attr.state_pressed), focusedDrawable)
            addState(intArrayOf(), normalDrawable)
        }
    }

    private fun applyRemoteFocusStyles() {
        val menuButtons = listOf(btnMenuMovie, btnMenuDrama, btnMenuEnt, btnMenuDoc, btnMenuAll)
        for (btn in menuButtons) {
            btn.background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#333333"), 6f)
        }
        etSearch.background = createFocusDrawable(Color.parseColor("#2E2E2E"), Color.parseColor("#3C3C3C"), 6f)
        btnClearSearch.background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#383838"), 6f)
        btnSearch.background = createFocusDrawable(Color.parseColor("#2E7D32"), Color.parseColor("#388E3C"), 6f)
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

    private fun buildCategoryUrl(catParam: String?): String {
        val base = Uri.parse(getSavedUrl())
        val builder = Uri.Builder()
            .scheme(base.scheme ?: "https")
            .authority(base.authority ?: "tvzoa04.live")
            .path("/detail.php")
        if (!catParam.isNullOrEmpty()) {
            builder.appendQueryParameter("cat", catParam)
        }
        return builder.build().toString()
    }

    private fun setupTopMenus() {
        btnMenuMovie.setOnClickListener {
            highlightMenu(btnMenuMovie)
            webView?.loadUrl(buildCategoryUrl("movie"))
        }
        btnMenuDrama.setOnClickListener {
            highlightMenu(btnMenuDrama)
            webView?.loadUrl(buildCategoryUrl("drama"))
        }
        btnMenuEnt.setOnClickListener {
            highlightMenu(btnMenuEnt)
            webView?.loadUrl(buildCategoryUrl("variety"))
        }
        btnMenuDoc.setOnClickListener {
            highlightMenu(btnMenuDoc)
            webView?.loadUrl(buildCategoryUrl("news"))
        }
        btnMenuAll.setOnClickListener {
            highlightMenu(btnMenuAll)
            webView?.loadUrl(buildCategoryUrl(null))
        }
        btnMenuAll.setOnLongClickListener {
            showUrlDialog()
            true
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
        // TV 리모컨에서 검색창 지나갈 때 키보드가 강제로 뜨지 않고, 확인(OK) 버튼을 누를 때만 입력창 활성화
        etSearch.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN &&
                (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
            ) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
                true
            } else {
                false
            }
        }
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val action = event.action

        // 1. 리모컨 전용 미디어 버튼 (재생 / 일시정지 / 되감기 / 빨리감기)
        if (action == KeyEvent.ACTION_DOWN) {
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    controlVideoPlayback("TOGGLE")
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    controlVideoPlayback("PLAY")
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    controlVideoPlayback("PAUSE")
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    controlVideoPlayback("SEEK_BACK")
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    controlVideoPlayback("SEEK_FORWARD")
                    return true
                }
            }
        }

        // 2. 영상 전체화면 재생 중 리모컨 확인(OK) 및 좌/우 방향키 제어
        if (customView != null) {
            if (action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        controlVideoPlayback("TOGGLE")
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        controlVideoPlayback("SEEK_BACK")
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        controlVideoPlayback("SEEK_FORWARD")
                        return true
                    }
                }
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                keyCode == KeyEvent.KEYCODE_ENTER ||
                keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            ) {
                return true
            }
        }

        // 3. 검색창/상단 메뉴에서 아래 방향키 누르면 웹뷰 포스터 영역으로 자연스럽게 포커스 이동
        if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            val focused = currentFocus
            if (focused == etSearch || focused == btnClearSearch || focused == btnSearch) {
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun focusFirstVisibleItemInWebView() {
        val js = """
            (function() {
                var active = document.activeElement;
                if (active && active !== document.body && active !== document.documentElement) {
                    active.scrollIntoView({ behavior: 'smooth', block: 'center' });
                    return;
                }
                var links = Array.from(document.querySelectorAll('a[href], button, video'));
                var target = links.find(function(el) {
                    if (el.dataset && el.dataset.tvzoaHidden === '1') return false;
                    var r = el.getBoundingClientRect();
                    return r.width > 20 && r.height > 20 && r.top >= 0 && r.top < window.innerHeight;
                });
                if (target) {
                    target.focus();
                    target.scrollIntoView({ behavior: 'smooth', block: 'center' });
                }
            })();
        """.trimIndent()
        webView?.evaluateJavascript(js, null)
    }

    private fun controlVideoPlayback(command: String) {
        val js = """
            (function() {
                var cmd = '$command';
                function applyToDoc(doc) {
                    if (!doc) return null;
                    var videos = doc.querySelectorAll('video');
                    for (var i = 0; i < videos.length; i++) {
                        var v = videos[i];
                        if (cmd === 'TOGGLE') {
                            if (v.paused) {
                                v.play();
                                return 'PLAYING';
                            } else {
                                v.pause();
                                return 'PAUSED';
                            }
                        } else if (cmd === 'PLAY') {
                            v.play();
                            return 'PLAYING';
                        } else if (cmd === 'PAUSE') {
                            v.pause();
                            return 'PAUSED';
                        } else if (cmd === 'SEEK_BACK') {
                            v.currentTime = Math.max(0, v.currentTime - 10);
                            return 'BACK_10';
                        } else if (cmd === 'SEEK_FORWARD') {
                            var maxT = isFinite(v.duration) ? v.duration : (v.currentTime + 10);
                            v.currentTime = Math.min(maxT, v.currentTime + 10);
                            return 'FWD_10';
                        }
                    }
                    // video 태그 직접 접근이 막힌 플레이어 버튼 대체 클릭
                    if (cmd === 'TOGGLE' || cmd === 'PLAY' || cmd === 'PAUSE') {
                        var playBtn = doc.querySelector('.vjs-play-control, .jw-icon-playback, .plyr__control[data-plyr="play"], button[aria-label*="Play"], button[aria-label*="Pause"], button[title*="재생"], button[title*="일시정지"]');
                        if (playBtn && typeof playBtn.click === 'function') {
                            playBtn.click();
                            return 'BTN_CLICKED';
                        }
                    }
                    return null;
                }

                var res = applyToDoc(document);
                if (res) return res;

                var frames = document.querySelectorAll('iframe');
                for (var j = 0; j < frames.length; j++) {
                    try {
                        var fDoc = frames[j].contentDocument || (frames[j].contentWindow && frames[j].contentWindow.document);
                        var fRes = applyToDoc(fDoc);
                        if (fRes) return fRes;
                    } catch (e) {}
                }
                return 'NONE';
            })();
        """.trimIndent()

        webView?.evaluateJavascript(js) { raw ->
            val result = raw?.replace("\"", "") ?: ""
            when (result) {
                "PLAYING" -> Toast.makeText(this, "▶ 재생", Toast.LENGTH_SHORT).show()
                "PAUSED" -> Toast.makeText(this, "⏸ 일시정지", Toast.LENGTH_SHORT).show()
                "BACK_10" -> Toast.makeText(this, "⏪ 10초 뒤로", Toast.LENGTH_SHORT).show()
                "FWD_10" -> Toast.makeText(this, "⏩ 10초 앞으로", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun isChosungOnly(text: String): Boolean {
        val compact = text.replace("\\s+".toRegex(), "")
        if (compact.isEmpty()) return false
        return compact.all { it in '\u3131'..'\u314E' }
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

        if (isChosungOnly(query)) {
            val chosungJs = """
                (function() {
                    var target = $escapedQuery.replace(/\s+/g, '');
                    var CHO = ['ㄱ','ㄲ','ㄴ','ㄷ','ㄸ','ㄹ','ㅁ','ㅂ','ㅃ','ㅅ','ㅆ','ㅇ','ㅈ','ㅉ','ㅊ','ㅋ','ㅌ','ㅍ','ㅎ'];
                    function toChosung(str) {
                        var out = '';
                        for (var i = 0; i < str.length; i++) {
                            var code = str.charCodeAt(i) - 0xAC00;
                            if (code >= 0 && code <= 11171) {
                                out += CHO[Math.floor(code / 588)];
                            } else if (str[i] !== ' ') {
                                out += str[i];
                            }
                        }
                        return out;
                    }
                    var links = Array.from(document.querySelectorAll('a[href]'));
                    for (var j = 0; j < links.length; j++) {
                        var a = links[j];
                        var href = a.href || '';
                        if (href.indexOf('play.php') === -1 && href.indexOf('view') === -1 && href.indexOf('slug=') === -1) continue;
                        var title = (a.innerText || a.textContent || '').trim();
                        if (!title) continue;
                        if (toChosung(title).indexOf(target) !== -1) {
                            location.href = href;
                            return 'MATCHED';
                        }
                    }
                    return 'NO_MATCH';
                })();
            """.trimIndent()

            wv.evaluateJavascript(chosungJs) { res ->
                if (res != null && res.contains("MATCHED")) {
                    Toast.makeText(this, "현재 목록에서 일치하는 작품으로 이동합니다.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        this,
                        "초성 검색은 사이트 서버에서 지원하지 않습니다. 완성된 글자로 검색해 주세요.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            return
        }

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
        fun onSearchFormExtracted(jsonStr: String) {
            saveSearchFormInfo(jsonStr)
        }

        @JavascriptInterface
        fun onWebViewTopReached() {
            runOnUiThread {
                etSearch.requestFocus()
            }
        }
    }

    private fun isBlockedAdRequest(uri: Uri): Boolean {
        val host = uri.host?.lowercase() ?: return false
        val path = uri.path?.lowercase() ?: ""
        val full = uri.toString().lowercase()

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

        wv.setDownloadListener { _, _, _, _, _ ->
            Toast.makeText(this@MainActivity, "보안을 위해 파일 다운로드가 차단되었습니다.", Toast.LENGTH_SHORT).show()
        }

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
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
                topProgressBar.progress = 20
                topProgressBar.visibility = View.VISIBLE
                injectCleanerAndAdSkipper(view)
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                injectCleanerAndAdSkipper(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                topProgressBar.visibility = View.GONE
                injectCleanerAndAdSkipper(view)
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
                        /* TV 리모컨 방향키 이동 시 현재 선택된 포스터·버튼 강조 */
                        a:focus, button:focus, input:focus, [tabindex]:focus, video:focus {
                            outline: 3px solid #FFD54F !important;
                            outline-offset: 2px !important;
                            box-shadow: 0 0 14px rgba(255, 213, 79, 0.9) !important;
                            border-radius: 6px !important;
                            position: relative !important;
                            z-index: 9999 !important;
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
                            } else {
                                // 정상 내부 링크는 리모컨 방향키로 선택 가능하도록 보장
                                if (!link.hasAttribute('tabindex')) {
                                    link.setAttribute('tabindex', '0');
                                }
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

                function skipPreRollAdsInDoc(doc) {
                    if (!doc) return;
                    try {
                        var btns = doc.querySelectorAll('button, a, div, span');
                        for (var i = 0; i < btns.length; i++) {
                            var b = btns[i];
                            var t = (b.innerText || '').replace(/\s+/g, '');
                            if (t === '광고건너뛰기' || t === '건너뛰기' || t === 'SkipAd' || t === 'SkipAds' || t === 'SKIP') {
                                if (typeof b.click === 'function') b.click();
                            }
                        }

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

                if (!window.__tvzoaHooksInstalled && document.documentElement) {
                    window.__tvzoaHooksInstalled = true;

                    // 리모컨 방향키로 포스터 이동 시 화면 중앙으로 자동 스크롤
                    document.addEventListener('focusin', function(e) {
                        var el = e.target;
                        if (el && typeof el.scrollIntoView === 'function') {
                            el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
                        }
                    }, true);

                    // 페이지 최상단 포스터에서 위쪽 방향키 누르면 상단 검색창으로 포커스 복귀
                    document.addEventListener('keydown', function(e) {
                        if (e.keyCode === 38 && window.scrollY <= 30) {
                            var active = document.activeElement;
                            if (active) {
                                var rect = active.getBoundingClientRect();
                                if (rect.top < 240 && window.AndroidBridge && window.AndroidBridge.onWebViewTopReached) {
                                    window.AndroidBridge.onWebViewTopReached();
                                }
                            }
                        }
                    }, true);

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
}
// === END OF FILE ===
