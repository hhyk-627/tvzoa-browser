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
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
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

    private lateinit var topMenuBar: LinearLayout
    private lateinit var topSearchBar: LinearLayout
    private lateinit var paginationBar: LinearLayout
    private lateinit var btnPrevPage: Button
    private lateinit var btnPageIndicator: Button
    private lateinit var btnNextPage: Button

    private lateinit var playerControlBar: LinearLayout
    private lateinit var btnVideoPlayPause: Button
    private lateinit var btnVideoFullscreen: Button

    private lateinit var btnMenuMovie: Button
    private lateinit var btnMenuDrama: Button
    private lateinit var btnMenuEnt: Button
    private lateinit var btnMenuDoc: Button
    private lateinit var btnMenuAll: Button
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: Button
    private lateinit var btnSearch: Button

    private val defaultUrl = "https://tvzota.top/"
    // 확인된 이전 주소 -> 새 주소만 사용자 확인 없이 변경한다.
    private val verifiedSiteMigrations = mapOf("tvzoa04.live" to "tvzota.top")
    private var addressCheckPending = false
    private var addressChangePromptOpen = false
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isExpandedFullscreen = false
    private var resourceInjectCount = 0

    private var currentPageNum = 1
    private var totalPageNum = 1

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

        topMenuBar = findViewById(R.id.topMenuBar)
        topSearchBar = findViewById(R.id.topSearchBar)
        paginationBar = findViewById(R.id.paginationBar)
        btnPrevPage = findViewById(R.id.btnPrevPage)
        btnPageIndicator = findViewById(R.id.btnPageIndicator)
        btnNextPage = findViewById(R.id.btnNextPage)

        playerControlBar = findViewById(R.id.playerControlBar)
        btnVideoPlayPause = findViewById(R.id.btnVideoPlayPause)
        btnVideoFullscreen = findViewById(R.id.btnVideoFullscreen)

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
        setupPaginationControls()
        setupPlayerControls()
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
            loadSitePage(getSavedUrl())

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
        btnPrevPage.background = createFocusDrawable(Color.parseColor("#263238"), Color.parseColor("#37474F"), 6f)
        btnPageIndicator.background = createFocusDrawable(Color.parseColor("#222B35"), Color.parseColor("#323F4B"), 6f)
        btnNextPage.background = createFocusDrawable(Color.parseColor("#263238"), Color.parseColor("#37474F"), 6f)
        btnVideoPlayPause.background = createFocusDrawable(Color.parseColor("#263238"), Color.parseColor("#37474F"), 6f)
        btnVideoFullscreen.background = createFocusDrawable(Color.parseColor("#263238"), Color.parseColor("#37474F"), 6f)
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
        val previous = Uri.parse(getSavedUrl())
        val next = Uri.parse(formatted)
        val editor = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("home_url", formatted)
        if (previous.scheme != next.scheme || previous.authority != next.authority) {
            editor.remove("search_form_info")
        }
        editor.apply()
    }

    private fun isCurrentSite(uri: Uri): Boolean {
        val home = Uri.parse(getSavedUrl())
        val homeHost = home.host?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return (uri.scheme == "https" || uri.scheme == "http") &&
            uri.userInfo == null &&
            (host == homeHost || host.endsWith(".$homeHost"))
    }

    private fun loadSitePage(url: String) {
        // 주소 감지는 앱 시작 및 앱의 목록 메뉴 이동에 한정한다.
        addressCheckPending = true
        webView?.loadUrl(url)
    }

    private fun migrationOrigin(uri: Uri): String? {
        val host = uri.host?.lowercase() ?: return null
        val path = uri.path.orEmpty()
        // 외부 광고 링크, 플레이어, 비 HTTPS 주소 등은 주소 변경 후보에서 제외.
        if (uri.scheme != "https" || uri.userInfo != null ||
            (uri.port != -1 && uri.port != 443) ||
            !host.matches(Regex("[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}")) ||
            host.contains("..") || isBlockedAdRequest(uri) ||
            (path.isNotEmpty() && path != "/" && path != "/detail.php")) return null
        return Uri.Builder().scheme("https").authority(host).path("/").build().toString()
    }

    private fun requestAddressChange(newOrigin: String) {
        if (addressChangePromptOpen || isFinishing || isDestroyed) return
        addressCheckPending = false
        addressChangePromptOpen = true
        AlertDialog.Builder(this)
            .setTitle("사이트 주소 변경 감지")
            .setMessage("서버가 다른 사이트 주소로 이동을 요청했습니다.\n\n$newOrigin\n\n새 주소를 신뢰할 수 있을 때만 변경하세요.")
            .setPositiveButton("변경 및 이동") { _, _ ->
                saveUrl(newOrigin)
                loadSitePage(getSavedUrl())
            }
            .setNegativeButton("취소", null)
            .setOnDismissListener { addressChangePromptOpen = false }
            .show()
    }

    private fun saveSearchFormInfo(jsonStr: String) {
        try {
            val obj = JSONObject(jsonStr)
            if (isCurrentSite(Uri.parse(obj.optString("action")))) {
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
            JSONObject(raw).takeIf { isCurrentSite(Uri.parse(it.optString("action"))) }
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
            .authority(base.authority ?: "tvzota.top")
            .path("/detail.php")
        if (!catParam.isNullOrEmpty()) {
            builder.appendQueryParameter("cat", catParam)
        }
        return builder.build().toString()
    }

    private fun setupTopMenus() {
        btnMenuMovie.setOnClickListener {
            highlightMenu(btnMenuMovie)
            loadSitePage(buildCategoryUrl("movie"))
        }
        btnMenuDrama.setOnClickListener {
            highlightMenu(btnMenuDrama)
            loadSitePage(buildCategoryUrl("drama"))
        }
        btnMenuEnt.setOnClickListener {
            highlightMenu(btnMenuEnt)
            loadSitePage(buildCategoryUrl("variety"))
        }
        btnMenuDoc.setOnClickListener {
            highlightMenu(btnMenuDoc)
            loadSitePage(buildCategoryUrl("news"))
        }
        btnMenuAll.setOnClickListener {
            highlightMenu(btnMenuAll)
            loadSitePage(buildCategoryUrl(null))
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

    private fun setupPaginationControls() {
        btnPrevPage.setOnClickListener {
            if (currentPageNum > 1) {
                navigateToPage(currentPageNum - 1)
            } else {
                Toast.makeText(this, "첫 페이지입니다.", Toast.LENGTH_SHORT).show()
            }
        }
        btnNextPage.setOnClickListener {
            if (currentPageNum < totalPageNum) {
                navigateToPage(currentPageNum + 1)
            } else {
                Toast.makeText(this, "마지막 페이지입니다.", Toast.LENGTH_SHORT).show()
            }
        }
        btnPageIndicator.setOnClickListener {
            showPageJumpDialog()
        }
    }

    private fun showPageJumpDialog() {
        if (totalPageNum <= 1) return
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "1 ~ $totalPageNum"
            setText(currentPageNum.toString())
            setSelection(text.length)
        }

        AlertDialog.Builder(this)
            .setTitle("페이지 바로 이동")
            .setMessage("이동할 페이지 번호를 입력하세요 (1 ~ $totalPageNum)")
            .setView(input)
            .setPositiveButton("이동") { _, _ ->
                val target = input.text.toString().trim().toIntOrNull()
                if (target != null && target in 1..totalPageNum) {
                    navigateToPage(target)
                } else {
                    Toast.makeText(this, "1부터 $totalPageNum 사이의 번호를 입력하세요.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun navigateToPage(targetPage: Int) {
        val wv = webView ?: return
        val isNext = targetPage == currentPageNum + 1
        val isPrev = targetPage == currentPageNum - 1

        val js = """
            (function() {
                var target = $targetPage;
                var isNext = $isNext;
                var isPrev = $isPrev;
                var candidates = Array.from(document.querySelectorAll('a, button, [onclick], [data-page]'));

                // 1. 페이지에 직접 존재하는 다음/이전 또는 목표 페이지 번호 요소 클릭
                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    var href = el.getAttribute('href') || '';
                    var onclick = el.getAttribute('onclick') || '';
                    var dp = el.getAttribute('data-page') || '';
                    var rel = (el.getAttribute('rel') || '').toLowerCase();
                    var txt = (el.innerText || el.textContent || '').replace(/\s+/g, '');

                    if (dp === String(target)) {
                        if (href && href !== '#' && href.indexOf('javascript:') !== 0) {
                            location.href = href;
                        } else if (typeof el.click === 'function') {
                            el.click();
                        }
                        window.scrollTo(0, 0);
                        return 'CLICKED';
                    }

                    if (isNext && (rel === 'next' || txt === '다음' || txt === '다음페이지' || txt === '>' || txt === '›' || txt === '»')) {
                        if (href && href !== '#' && href.indexOf('javascript:') !== 0) {
                            location.href = href;
                        } else if (typeof el.click === 'function') {
                            el.click();
                        }
                        window.scrollTo(0, 0);
                        return 'CLICKED';
                    }

                    if (isPrev && (rel === 'prev' || txt === '이전' || txt === '이전페이지' || txt === '<' || txt === '‹' || txt === '«')) {
                        if (href && href !== '#' && href.indexOf('javascript:') !== 0) {
                            location.href = href;
                        } else if (typeof el.click === 'function') {
                            el.click();
                        }
                        window.scrollTo(0, 0);
                        return 'CLICKED';
                    }

                    if (txt === String(target) && (href.indexOf('page=') !== -1 || href.indexOf('p=') !== -1 || href.indexOf('paged=') !== -1 || onclick.length > 0)) {
                        if (href && href !== '#' && href.indexOf('javascript:') !== 0) {
                            location.href = href;
                        } else if (typeof el.click === 'function') {
                            el.click();
                        }
                        window.scrollTo(0, 0);
                        return 'CLICKED';
                    }
                }

                // 2. 기존 페이지네이션 링크에서 실제 쿼리 파라미터 이름(page / p / paged)을 추출해 URL 이동
                var paramName = 'page';
                for (var j = 0; j < candidates.length; j++) {
                    var h = candidates[j].getAttribute('href') || '';
                    var m = h.match(/[?&](page|p|paged)=\d+/);
                    if (m && m[1]) {
                        paramName = m[1];
                        break;
                    }
                }

                var u = new URL(location.href);
                u.searchParams.set(paramName, String(target));
                location.href = u.toString();
                return 'URL_NAV';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js, null)
    }

    private fun updatePaginationBarVisibility(current: Int, total: Int) {
        runOnUiThread {
            currentPageNum = current.coerceAtLeast(1)
            totalPageNum = total.coerceAtLeast(1)

            if (isExpandedFullscreen || customView != null || playerControlBar.visibility == View.VISIBLE || totalPageNum <= 1) {
                paginationBar.visibility = View.GONE
                return@runOnUiThread
            }

            paginationBar.visibility = View.VISIBLE
            btnPageIndicator.text = "$currentPageNum / $totalPageNum 페이지"
            btnPrevPage.alpha = if (currentPageNum > 1) 1.0f else 0.45f
            btnNextPage.alpha = if (currentPageNum < totalPageNum) 1.0f else 0.45f
        }
    }

    private fun setupPlayerControls() {
        btnVideoPlayPause.setOnClickListener {
            togglePlayPauseOnPlayer()
        }
        btnVideoFullscreen.setOnClickListener {
            if (isExpandedFullscreen) {
                exitExpandedFullscreen()
            } else {
                enterExpandedFullscreen()
            }
        }
    }

    private fun updatePlayerBarVisibility(visible: Boolean) {
        runOnUiThread {
            if (isExpandedFullscreen || customView != null) {
                playerControlBar.visibility = View.GONE
                paginationBar.visibility = View.GONE
                return@runOnUiThread
            }
            val wasGone = playerControlBar.visibility != View.VISIBLE
            playerControlBar.visibility = if (visible) View.VISIBLE else View.GONE
            if (visible) {
                paginationBar.visibility = View.GONE
                if (wasGone && isTvDevice()) {
                    btnVideoPlayPause.requestFocus()
                }
            }
        }
    }

    private fun simulateCenterTapOnWebView(cssX: Float, cssY: Float) {
        val wv = webView ?: return
        if (wv.width <= 0 || wv.height <= 0) return

        val density = resources.displayMetrics.density
        val targetX = if (cssX > 0f) (cssX * density) else (wv.width / 2f)
        val targetY = if (cssY > 0f) (cssY * density) else (wv.height / 2f)

        val clampedX = targetX.coerceIn(2f, (wv.width - 2).toFloat())
        val clampedY = targetY.coerceIn(2f, (wv.height - 2).toFloat())

        val downTime = SystemClock.uptimeMillis()
        val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, clampedX, clampedY, 0)
        val upEvent = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, clampedX, clampedY, 0)
        wv.dispatchTouchEvent(downEvent)
        wv.dispatchTouchEvent(upEvent)
        downEvent.recycle()
        upEvent.recycle()
    }

    private fun togglePlayPauseOnPlayer() {
        val wv = webView ?: return
        val js = """
            (function() {
                var targetEl = null;
                var videos = document.querySelectorAll('video');
                for (var i = 0; i < videos.length; i++) {
                    var r = videos[i].getBoundingClientRect();
                    if (r.width > 120 && r.height > 80) {
                        targetEl = videos[i];
                        if (videos[i].paused) {
                            videos[i].play();
                        } else {
                            videos[i].pause();
                        }
                        break;
                    }
                }
                if (!targetEl) {
                    var iframes = document.querySelectorAll('iframe');
                    for (var j = 0; j < iframes.length; j++) {
                        if (iframes[j].dataset && iframes[j].dataset.tvzoaHidden === '1') continue;
                        var ir = iframes[j].getBoundingClientRect();
                        if (ir.width > 150 && ir.height > 100) {
                            targetEl = iframes[j];
                            break;
                        }
                    }
                }
                if (targetEl) {
                    var rect = targetEl.getBoundingClientRect();
                    return JSON.stringify({
                        hasVideoTag: targetEl.tagName === 'VIDEO',
                        cx: rect.left + rect.width / 2,
                        cy: rect.top + rect.height / 2
                    });
                }
                return '';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { raw ->
            val cleaned = raw?.trim()?.removeSurrounding("\"")?.replace("\\\"", "\"") ?: ""
            if (cleaned.startsWith("{")) {
                try {
                    val obj = JSONObject(cleaned)
                    val hasVideoTag = obj.optBoolean("hasVideoTag", false)
                    val cx = obj.optDouble("cx", -1.0).toFloat()
                    val cy = obj.optDouble("cy", -1.0).toFloat()
                    if (!hasVideoTag) {
                        simulateCenterTapOnWebView(cx, cy)
                    }
                } catch (_: Exception) {
                    simulateCenterTapOnWebView(-1f, -1f)
                }
            } else {
                simulateCenterTapOnWebView(-1f, -1f)
            }
            Toast.makeText(this, "⏯ 재생 / 일시정지", Toast.LENGTH_SHORT).show()
        }
    }

    private fun enterExpandedFullscreen() {
        val wv = webView ?: return
        val js = """
            (function() {
                var target = null;
                var videos = document.querySelectorAll('video');
                for (var i = 0; i < videos.length; i++) {
                    var vr = videos[i].getBoundingClientRect();
                    if (vr.width > 120 && vr.height > 80) {
                        target = videos[i];
                        break;
                    }
                }
                if (!target) {
                    var iframes = document.querySelectorAll('iframe');
                    for (var j = 0; j < iframes.length; j++) {
                        if (iframes[j].dataset && iframes[j].dataset.tvzoaHidden === '1') continue;
                        var ir = iframes[j].getBoundingClientRect();
                        if (ir.width > 150 && ir.height > 100) {
                            target = iframes[j];
                            break;
                        }
                    }
                }
                if (!target) return 'NO_PLAYER';

                window.__tvzoaFullscreenTarget = target;
                window.__tvzoaSavedStyle = target.getAttribute('style') || '';

                target.style.setProperty('position', 'fixed', 'important');
                target.style.setProperty('top', '0', 'important');
                target.style.setProperty('left', '0', 'important');
                target.style.setProperty('width', '100vw', 'important');
                target.style.setProperty('height', '100vh', 'important');
                target.style.setProperty('max-width', '100vw', 'important');
                target.style.setProperty('max-height', '100vh', 'important');
                target.style.setProperty('z-index', '2147483647', 'important');
                target.style.setProperty('background', '#000000', 'important');
                target.style.setProperty('margin', '0', 'important');
                target.style.setProperty('padding', '0', 'important');
                target.style.setProperty('border', 'none', 'important');

                document.documentElement.style.setProperty('overflow', 'hidden', 'important');
                document.body.style.setProperty('overflow', 'hidden', 'important');
                return 'EXPANDED';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { raw ->
            val res = raw?.replace("\"", "") ?: ""
            if (res == "EXPANDED") {
                isExpandedFullscreen = true
                topMenuBar.visibility = View.GONE
                topSearchBar.visibility = View.GONE
                paginationBar.visibility = View.GONE
                playerControlBar.visibility = View.GONE
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                wv.requestFocus()
                Toast.makeText(
                    this,
                    "전체화면 전환됨 (확인: 재생/일시정지, 뒤로: 일반화면)",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(this, "재생 중인 영상 플레이어를 찾지 못했습니다.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun exitExpandedFullscreen() {
        val wv = webView ?: return
        val js = """
            (function() {
                var target = window.__tvzoaFullscreenTarget;
                if (target) {
                    var prev = window.__tvzoaSavedStyle || '';
                    if (prev) {
                        target.setAttribute('style', prev);
                    } else {
                        target.removeAttribute('style');
                    }
                    window.__tvzoaFullscreenTarget = null;
                }
                document.documentElement.style.removeProperty('overflow');
                document.body.style.removeProperty('overflow');
                return 'RESTORED';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js, null)
        isExpandedFullscreen = false
        topMenuBar.visibility = View.VISIBLE
        topSearchBar.visibility = View.VISIBLE
        playerControlBar.visibility = View.VISIBLE
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (isTvDevice()) {
            btnVideoFullscreen.requestFocus()
        }
    }

    private fun exitNativeCustomView() {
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

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> exitNativeCustomView()
                    isExpandedFullscreen -> exitExpandedFullscreen()
                    webView?.canGoBack() == true -> {
                        injectCleanerAndAdSkipper(webView)
                        webView?.goBack()
                    }
                    else -> finish()
                }
            }
        })
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val action = event.action

        if (keyCode == KeyEvent.KEYCODE_BACK && (customView != null || isExpandedFullscreen)) {
            if (action == KeyEvent.ACTION_UP) {
                if (customView != null) {
                    exitNativeCustomView()
                } else {
                    exitExpandedFullscreen()
                }
            }
            return true
        }

        if (action == KeyEvent.ACTION_DOWN) {
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY,
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    togglePlayPauseOnPlayer()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    seekVideo(-10)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    seekVideo(10)
                    return true
                }
            }
        }

        if (customView != null || isExpandedFullscreen) {
            if (action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        togglePlayPauseOnPlayer()
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        seekVideo(-10)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        seekVideo(10)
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

        // 검색창에서 아래 방향키: 플레이어 바 -> 페이지 이동 바 -> 웹뷰 첫 포스터 순서로 이동
        if (action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            val focused = currentFocus
            if (focused == etSearch || focused == btnClearSearch || focused == btnSearch) {
                if (playerControlBar.visibility == View.VISIBLE) {
                    btnVideoPlayPause.requestFocus()
                    return true
                }
                if (paginationBar.visibility == View.VISIBLE) {
                    btnNextPage.requestFocus()
                    return true
                }
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
            if (focused == btnPrevPage || focused == btnPageIndicator || focused == btnNextPage ||
                focused == btnVideoPlayPause || focused == btnVideoFullscreen
            ) {
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun seekVideo(deltaSeconds: Int) {
        val js = """
            (function() {
                var d = $deltaSeconds;
                var videos = document.querySelectorAll('video');
                for (var i = 0; i < videos.length; i++) {
                    var v = videos[i];
                    var maxT = isFinite(v.duration) ? v.duration : (v.currentTime + d);
                    v.currentTime = Math.max(0, Math.min(maxT, v.currentTime + d));
                }
            })();
        """.trimIndent()
        webView?.evaluateJavascript(js, null)
        val label = if (deltaSeconds < 0) "⏪ 10초 뒤로" else "⏩ 10초 앞으로"
        Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
    }

    private fun focusFirstVisibleItemInWebView() {
        val js = """
            (function() {
                var links = Array.from(document.querySelectorAll('a[href], button, [tabindex="0"]'));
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
                    loadSitePage(getSavedUrl())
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
        fun onPlayerStateChanged(hasPlayer: Boolean) {
            updatePlayerBarVisibility(hasPlayer)
        }

        @JavascriptInterface
        fun onPaginationStateChanged(current: Int, total: Int) {
            updatePaginationBarVisibility(current, total)
        }

        @JavascriptInterface
        fun onWebViewTopReached() {
            runOnUiThread {
                when {
                    playerControlBar.visibility == View.VISIBLE -> btnVideoPlayPause.requestFocus()
                    paginationBar.visibility == View.VISIBLE -> btnNextPage.requestFocus()
                    else -> etSearch.requestFocus()
                }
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

        if (path.endsWith(".gif")) {
            return true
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
            path.contains("/popup") ||
            full.contains("vast.xml") ||
            full.contains("popunder") ||
            full.contains("jusozoa") ||
            full.contains("urlmoum")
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
                if (request == null || !request.isForMainFrame) {
                    return false
                }

                val targetUri = request.url
                if (isCurrentSite(targetUri)) return false

                // 서버에서 직접 보낸 HTTP 리다이렉트만 주소 변경 후보로 처리.
                // 일반 외부 웹 링크와 영상/광고 이동의 기존 차단은 유지한다.
                if (addressCheckPending && request.isRedirect && !request.hasGesture()) {
                    val newOrigin = migrationOrigin(targetUri)
                    if (newOrigin != null) {
                        val oldHost = Uri.parse(getSavedUrl()).host?.lowercase()
                        val newHost = targetUri.host?.lowercase()
                        if (oldHost != null && newHost != null &&
                            verifiedSiteMigrations[oldHost] == newHost) {
                            saveUrl(newOrigin)
                            addressCheckPending = false
                            Toast.makeText(this@MainActivity, "사이트 주소가 자동 변경되었습니다.", Toast.LENGTH_SHORT).show()
                            return false
                        }
                        requestAddressChange(newOrigin)
                        return true
                    }
                }

                Toast.makeText(this@MainActivity, "외부 광고 이동 차단됨", Toast.LENGTH_SHORT).show()
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                // 콜백을 거치지 않은 예외적인 외부 메인 프레임 이동도 차단한다.
                if (url != null && !isCurrentSite(Uri.parse(url))) {
                    addressCheckPending = false
                    view?.stopLoading()
                    topProgressBar.visibility = View.GONE
                    return
                }
                resourceInjectCount = 0
                if (isExpandedFullscreen) {
                    exitExpandedFullscreen()
                }
                val isPlayUrl = (url ?: "").contains("play.php")
                updatePlayerBarVisibility(isPlayUrl)
                updatePaginationBarVisibility(1, 1)
                topProgressBar.progress = 20
                topProgressBar.visibility = View.VISIBLE
                injectCleanerAndAdSkipper(view)
            }

            override fun onLoadResource(view: WebView?, url: String?) {
                super.onLoadResource(view, url)
                if (resourceInjectCount < 5) {
                    resourceInjectCount++
                    injectCleanerAndAdSkipper(view)
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                injectCleanerAndAdSkipper(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null && isCurrentSite(Uri.parse(url))) addressCheckPending = false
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
                exitNativeCustomView()
            }
        }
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
                        a:focus, button:focus, input:focus, [tabindex]:focus, video:focus {
                            outline: 3px solid #FFD54F !important;
                            outline-offset: 2px !important;
                            box-shadow: 0 0 14px rgba(255, 213, 79, 0.9) !important;
                            border-radius: 6px !important;
                            position: relative !important;
                            z-index: 9999 !important;
                        }
                        /* 비콘텐츠 배너·공지·상하단 앱 메뉴만 숨기고, 페이지네이션(<nav>/paging)은 보존 */
                        a:not([href*="play.php"]):not([href*="detail.php"]) img,
                        div:has(> a:not([href*="play.php"]):not([href*="detail.php"]) > img),
                        p:has(> a:not([href*="play.php"]):not([href*="detail.php"]) > img),
                        div:has(> a[href*="urlmoum"]),
                        div:has(> a[href*="jusozoa"]),
                        div:has(> form input[placeholder*="검색"]),
                        header, .header, #header,
                        .navbar,
                        .bottom-nav, .bottom_nav, .bottom-bar, .bottom_bar, .tab-bar, .mobile-nav,
                        .notice, .top-notice, .alert-bar, marquee,
                        a[target="_blank"],
                        a[href*="urlmoum"],
                        a[href*="jusozoa"],
                        a[href*="go.php"],
                        a[href*="link.php"],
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
                        img[src$=".gif"],
                        img[src*=".gif?"],
                        img[src*="banner"],
                        img[src*="/ad/"],
                        img[src*="/ads/"] {
                            display: none !important;
                            height: 0 !important;
                            min-height: 0 !important;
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

                    // 콘텐츠 목록 필터의 중복 검색 입력칸만 숨긴다.
                    // 검색 form/input은 제거하지 않아 앱 상단 검색과 필터 제출은 유지된다.
                    var duplicateSearchInputs = document.querySelectorAll('form.filter-bar input[type="search"][name="q"]');
                    for (var ds = 0; ds < duplicateSearchInputs.length; ds++) {
                        var duplicateInput = duplicateSearchInputs[ds];
                        var searchGroup = duplicateInput.closest('.filter-group');
                        if (searchGroup && !searchGroup.querySelector('select, textarea, button, input:not([name="q"])')) {
                            searchGroup.style.setProperty('display', 'none', 'important');
                        } else {
                            duplicateInput.style.setProperty('display', 'none', 'important');
                        }
                        duplicateInput.setAttribute('tabindex', '-1');
                    }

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
                    var anchors = document.querySelectorAll('a');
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
                            if (rawHref && rawHref !== '#' && rawHref.indexOf('javascript:') !== 0) {
                                var u = new URL(link.href, location.origin);
                                if (u.hostname && u.hostname !== currentHost && !u.hostname.endsWith('.' + currentHost)) {
                                    hideElementAndEmptyParent(link);
                                    continue;
                                }
                            }
                            // href 없는 페이지 이동 버튼·링크도 리모컨 방향키로 선택 가능하도록 tabindex 보장
                            if (!link.hasAttribute('tabindex')) {
                                link.setAttribute('tabindex', '0');
                            }
                        } catch (e) {}
                    }

                    var buttons = document.querySelectorAll('button, [onclick], [data-page]');
                    for (var bIdx = 0; bIdx < buttons.length; bIdx++) {
                        var btn = buttons[bIdx];
                        if (btn.dataset.tvzoaHidden === '1') continue;
                        if (!btn.hasAttribute('tabindex')) {
                            btn.setAttribute('tabindex', '0');
                        }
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

                    // 페이지 번호(예: 1/49 page) 감지 후 상단 페이지 이동 바 업데이트
                    var curPage = 1;
                    var totPage = 1;
                    var bodyText = document.body.innerText || '';
                    var pageMatch = bodyText.match(/(\d+)\s*\/\s*(\d+)\s*page/i);
                    if (pageMatch) {
                        curPage = parseInt(pageMatch[1], 10) || 1;
                        totPage = parseInt(pageMatch[2], 10) || 1;
                    }
                    if (window.AndroidBridge && window.AndroidBridge.onPaginationStateChanged) {
                        window.AndroidBridge.onPaginationStateChanged(curPage, totPage);
                    }

                    var hasPlayer = location.href.indexOf('play.php') !== -1 || document.querySelector('video') !== null;
                    if (!hasPlayer) {
                        var frames = document.querySelectorAll('iframe');
                        for (var f = 0; f < frames.length; f++) {
                            if (frames[f].dataset && frames[f].dataset.tvzoaHidden === '1') continue;
                            var fr = frames[f].getBoundingClientRect();
                            if (fr.width > 150 && fr.height > 100) {
                                hasPlayer = true;
                                break;
                            }
                        }
                    }
                    if (window.AndroidBridge && window.AndroidBridge.onPlayerStateChanged) {
                        window.AndroidBridge.onPlayerStateChanged(hasPlayer);
                    }
                }

                function skipPreRollAdsAndPreferHighQuality(doc) {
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

                        if (!doc.__tvzoaQualityChecked) {
                            var qItems = doc.querySelectorAll('[data-quality], .vjs-menu-item, .jw-settings-content-item, .plyr__menu__container button');
                            var bestItem = null;
                            var bestScore = 0;
                            for (var q = 0; q < qItems.length; q++) {
                                var qt = (qItems[q].innerText || qItems[q].getAttribute('data-quality') || '').toLowerCase();
                                var score = 0;
                                if (qt.indexOf('1080') !== -1) score = 1080;
                                else if (qt.indexOf('720') !== -1) score = 720;
                                else if (qt.indexOf('480') !== -1) score = 480;
                                if (score > bestScore) {
                                    bestScore = score;
                                    bestItem = qItems[q];
                                }
                            }
                            if (bestItem && bestScore >= 720 && typeof bestItem.click === 'function') {
                                doc.__tvzoaQualityChecked = true;
                                bestItem.click();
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
                    skipPreRollAdsAndPreferHighQuality(document);
                    var frames = document.querySelectorAll('iframe');
                    for (var i = 0; i < frames.length; i++) {
                        try {
                            var fDoc = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
                            if (fDoc) skipPreRollAdsAndPreferHighQuality(fDoc);
                        } catch (e) {}
                    }
                }

                cleanPageFast();
                runAdSkipperAllFrames();

                if (!window.__tvzoaHooksInstalled && document.documentElement) {
                    window.__tvzoaHooksInstalled = true;

                    window.addEventListener('pageshow', function() {
                        cleanPageFast();
                    });

                    document.addEventListener('focusin', function(e) {
                        var el = e.target;
                        if (el && typeof el.scrollIntoView === 'function') {
                            el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
                        }
                    }, true);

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
