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
    private var tvSearchOpen = false
    private var tvSearchMenu: Button? = null
    private var selectedMenu: Button? = null
    private var playbackHud: TextView? = null
    private val hideHud = Runnable { playbackHud?.visibility = View.GONE }
    private var speedDialogOpen = false
    private var lastPlaybackRate = 1.0
    private var lastMediaActionAt = 0L
    private var currentMainPageIsPlayer = false
    private var foregroundActive = false
    private var tvHistoryMenu: Button? = null
    private var tvSettingsMenu: Button? = null
    private var tvClock: TextView? = null
    private var pendingPosterFocus = false
    private var posterFocusGeneration = 0
    private var pendingHistoryEpisode: String? = null
    private var pendingHistoryPage: String? = null
    private val clockHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            tvClock?.text = java.text.SimpleDateFormat("MM월 dd일 (EEE)\nHH:mm", java.util.Locale.KOREAN)
                .format(java.util.Date())
            if (foregroundActive && tvClock != null) clockHandler.postDelayed(this, 15000L)
        }
    }

    override fun onResume() {
        super.onResume()
        foregroundActive = true
        updateScreenAwake()
        clockHandler.removeCallbacks(clockTick)
        clockTick.run()
    }

    override fun onPause() {
        foregroundActive = false
        clockHandler.removeCallbacks(clockTick)
        updateScreenAwake()
        super.onPause()
    }

    private fun updateScreenAwake() {
        if (foregroundActive && (currentMainPageIsPlayer || isExpandedFullscreen || customView != null))
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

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

        if (isTvDevice()) setupTvSidebar()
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
                highlightMenu(btnMenuAll)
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    // TV 전용: 기존 메뉴/검색/콘텐츠 뷰를 재배치한다. 모바일 XML은 변경하지 않는다.
    private fun setupTvSidebar() {
        val contentChildren = (0 until mainContainer.childCount)
            .map { mainContainer.getChildAt(it) }.filter { it !== topMenuBar }
        mainContainer.removeAllViews()
        mainContainer.orientation = LinearLayout.HORIZONTAL

        topMenuBar.removeAllViews()
        topMenuBar.orientation = LinearLayout.VERTICAL
        topMenuBar.gravity = Gravity.TOP
        topMenuBar.setPadding(dp(8), dp(12), dp(8), dp(12))
        topMenuBar.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.16f)
        val searchMenu = Button(this).apply {
            id = View.generateViewId()
            text = "검색"
            textSize = 15f
            setTextColor(Color.WHITE)
            isFocusable = true
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#333333"))
            setOnClickListener {
                tvSearchOpen = true
                topSearchBar.visibility = View.VISIBLE
                etSearch.requestFocus()
                etSearch.post { (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT) }
            }
        }
        tvSearchMenu = searchMenu
        val clock = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#E0E0E0"))
            gravity = Gravity.CENTER
            isFocusable = false
            setPadding(0, dp(4), 0, dp(8))
        }
        tvClock = clock
        topMenuBar.addView(clock, LinearLayout.LayoutParams(-1, -2))
        val railBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val railScroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            isFocusable = false
            isVerticalScrollBarEnabled = false
            addView(railBody, FrameLayout.LayoutParams(-1, -2))
        }
        topMenuBar.addView(railScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        fun utility(label: String, action: () -> Unit) = Button(this).apply {
            id = View.generateViewId()
            text = label
            setTextColor(Color.WHITE)
            isFocusable = true
            minHeight = 0
            minimumHeight = 0
            background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#333333"))
            setOnClickListener { action() }
        }
        val history = utility("시청 히스토리") { showWatchHistory() }
        val settings = utility("설정") { showTvSettings() }
        tvHistoryMenu = history
        tvSettingsMenu = settings
        val menus = listOf(searchMenu, btnMenuAll, btnMenuMovie, btnMenuDrama, btnMenuEnt, btnMenuDoc, history, settings)
        for ((index, button) in menus.withIndex()) {
            button.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply {
                bottomMargin = dp(2)
            }
            button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            button.setPadding(dp(9), 0, dp(4), 0)
            button.textSize = 15f
            button.nextFocusUpId = menus[(index - 1).coerceAtLeast(0)].id
            button.nextFocusDownId = menus[(index + 1).coerceAtMost(menus.lastIndex)].id
            button.nextFocusLeftId = button.id
            button.nextFocusRightId = webViewContainer.id
            if (button == history || button == settings) topMenuBar.addView(button) else railBody.addView(button)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.84f)
        }
        for (child in contentChildren) content.addView(child)
        mainContainer.addView(topMenuBar)
        mainContainer.addView(content)
        topSearchBar.visibility = View.GONE
    }

    private fun focusSidebar() {
        pendingPosterFocus = false
        posterFocusGeneration++
        (selectedMenu ?: btnMenuAll).requestFocus()
    }

    private fun focusFullscreenControl() {
        if (playerControlBar.visibility != View.VISIBLE || isExpandedFullscreen || customView != null) return
        webView?.evaluateJavascript("if(document.activeElement && document.activeElement.blur) document.activeElement.blur(); window.scrollTo(0,0);", null)
        webView?.clearFocus()
        webView?.scrollTo(0, 0)
        btnVideoFullscreen.requestFocus()
        btnVideoFullscreen.post {
            if (playerControlBar.visibility == View.VISIBLE && !isExpandedFullscreen && currentFocus == null)
                btnVideoFullscreen.requestFocus()
        }
    }

    // 안내 문구와 키 동작은 동일한 액션 정의를 사용한다.
    private enum class FullscreenAction(val caption: String, val seconds: Int = 0) {
        SEEK_BACK("◀", -10),
        TOGGLE("OK 재생 / 일시정지"),
        SEEK_FORWARD("▶", 10),
        GUIDE("▲ 조작 안내"),
        SPEED("▼ 배속 설정"),
        EXIT("뒤로가기: 일반화면");

        fun label(): String = when {
            seconds < 0 -> "$caption ${-seconds}초 뒤로"
            seconds > 0 -> "$caption ${seconds}초 앞으로"
            else -> caption
        }
    }

    private fun fullscreenActionForKey(key: Int): FullscreenAction? = when (key) {
        KeyEvent.KEYCODE_DPAD_LEFT -> FullscreenAction.SEEK_BACK
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> FullscreenAction.TOGGLE
        KeyEvent.KEYCODE_DPAD_RIGHT -> FullscreenAction.SEEK_FORWARD
        KeyEvent.KEYCODE_DPAD_UP -> FullscreenAction.GUIDE
        KeyEvent.KEYCODE_DPAD_DOWN -> FullscreenAction.SPEED
        KeyEvent.KEYCODE_BACK -> FullscreenAction.EXIT
        else -> null
    }

    private fun fullscreenGuideText(): String {
        fun line(vararg actions: FullscreenAction) = actions.joinToString("     ") { it.label() }
        return listOf(
            line(FullscreenAction.SEEK_BACK, FullscreenAction.TOGGLE, FullscreenAction.SEEK_FORWARD),
            line(FullscreenAction.GUIDE, FullscreenAction.SPEED, FullscreenAction.EXIT)
        ).joinToString("\n")
    }

    private fun showFullscreenEntryGuide() {
        // 레이아웃 변경 후에도 전체화면인 경우에만 안내를 표시한다.
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return
        root.post {
            if (!isExpandedFullscreen && customView == null) return@post
            if (speedDialogOpen) return@post
            if (isTvDevice() || resources.configuration.navigation == Configuration.NAVIGATION_DPAD) showPlaybackHud(guideOnly = true)
            else showPlaybackHud("전체화면 · 뒤로가기: 일반화면")
        }
    }

    private fun showPlaybackHud(message: String? = null, guideOnly: Boolean = false) {
        val root = findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        val fullscreen = isExpandedFullscreen || customView != null
        if (guideOnly && !fullscreen) return
        if (!guideOnly && message == null) return
        val hud = playbackHud ?: TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            textSize = if (isTvDevice()) 19f else 14f
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(12), dp(20), dp(12))
            setLineSpacing(dp(4).toFloat(), 1.0f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#D91A1A1A"))
                cornerRadius = dp(10).toFloat()
            }
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            root.addView(this, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(26) })
            playbackHud = this
        }
        hud.text = if (guideOnly) fullscreenGuideText() else message ?: return
        hud.maxWidth = (root.width - dp(32)).takeIf { it > dp(160) }
            ?: (resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(160))
        hud.removeCallbacks(hideHud)
        hud.visibility = View.VISIBLE
        hud.bringToFront()
        hud.postDelayed(hideHud, if (guideOnly) 4500L else 1800L)
    }

    private fun hidePlaybackHud() {
        playbackHud?.removeCallbacks(hideHud)
        playbackHud?.visibility = View.GONE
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
        if (isTvDevice()) {
            tvSearchOpen = false
            topSearchBar.visibility = View.GONE
        }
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
        selectedMenu = selected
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

    private fun navigateCategory(url: String) {
        if (!isTvDevice()) {
            loadSitePage(url)
            return
        }
        pendingPosterFocus = true
        posterFocusGeneration++
        val wv = webView ?: return
        if (wv.url == url) {
            tvSearchOpen = false
            topSearchBar.visibility = View.GONE
            focusCategoryPoster(posterFocusGeneration)
        } else loadSitePage(url)
    }

    private fun focusCategoryPoster(generation: Int, attempt: Int = 0) {
        val wv = webView ?: return
        if (!pendingPosterFocus || generation != posterFocusGeneration || currentMainPageIsPlayer) return
        wv.requestFocus()
        focusFirstVisibleItemInWebView(true) { ok ->
            if (generation != posterFocusGeneration || !pendingPosterFocus) return@focusFirstVisibleItemInWebView
            if (ok || attempt >= 10) {
                pendingPosterFocus = false
                if (!ok) focusSidebar()
            } else wv.postDelayed({ focusCategoryPoster(generation, attempt + 1) }, 200L)
        }
    }

    private fun setupTopMenus() {
        btnMenuMovie.setOnClickListener {
            highlightMenu(btnMenuMovie)
            navigateCategory(buildCategoryUrl("movie"))
        }
        btnMenuDrama.setOnClickListener {
            highlightMenu(btnMenuDrama)
            navigateCategory(buildCategoryUrl("drama"))
        }
        btnMenuEnt.setOnClickListener {
            highlightMenu(btnMenuEnt)
            navigateCategory(buildCategoryUrl("variety"))
        }
        btnMenuDoc.setOnClickListener {
            highlightMenu(btnMenuDoc)
            navigateCategory(buildCategoryUrl("news"))
        }
        btnMenuAll.setOnClickListener {
            highlightMenu(btnMenuAll)
            navigateCategory(buildCategoryUrl(null))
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
        if (isTvDevice()) { pendingPosterFocus = true; posterFocusGeneration++ }
        val isNext = targetPage == currentPageNum + 1
        val isPrev = targetPage == currentPageNum - 1

        val js = """
            (function() {
                var target = $targetPage;
                var isNext = $isNext;
                var isPrev = $isPrev;
                var candidates = Array.from(document.querySelectorAll('a, button, [onclick], [data-page]')).filter(function(el){return !el.closest('#tvzoa-bottom-pager');});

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

            if (isTvDevice() || isExpandedFullscreen || customView != null || playerControlBar.visibility == View.VISIBLE || totalPageNum <= 1) {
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
            if (isTvDevice()) {
                topMenuBar.visibility = if (visible) View.GONE else View.VISIBLE
                topSearchBar.visibility = if (!visible && tvSearchOpen) View.VISIBLE else View.GONE
            }
            if (visible) {
                paginationBar.visibility = View.GONE
                if (wasGone && isTvDevice()) btnVideoFullscreen.requestFocus()
            } else if (!wasGone && isTvDevice()) {
                focusSidebar()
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

    // 실제 영상 하나만 조작하고 접근 가능한 같은 출처 iframe도 지원한다.
    private fun videoCommand(command: String, callback: (String) -> Unit) {
        val wv = webView ?: return
        val js = """
            (function() {
                function findVideo(doc, depth) {
                    if (!doc || depth > 3) return null;
                    var main = doc.querySelector('#mac-video');
                    if (main && main.tagName === 'VIDEO') return main;
                    var videos = Array.from(doc.querySelectorAll('video')).filter(function(v) {
                        var r = v.getBoundingClientRect();
                        return r.width > 100 && r.height > 60 && !v.closest('.preroll-ad');
                    });
                    videos.sort(function(a,b) { return (b.clientWidth*b.clientHeight)-(a.clientWidth*a.clientHeight); });
                    if (videos.length) return videos[0];
                    var frames = doc.querySelectorAll('iframe');
                    for (var i=0; i<frames.length; i++) {
                        try { var result = findVideo(frames[i].contentDocument, depth+1); if (result) return result; } catch(e) {}
                    }
                    return null;
                }
                var v = findVideo(document, 0);
                if (!v) return 'UNAVAILABLE';
                try { $command } catch(e) { return 'UNAVAILABLE'; }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { raw -> callback(raw?.trim()?.removeSurrounding("\"") ?: "UNAVAILABLE") }
    }

    private fun togglePlayPauseOnPlayer(forcePlay: Boolean? = null) {
        val now = SystemClock.uptimeMillis()
        if (now - lastMediaActionAt < 250) return
        lastMediaActionAt = now
        val mode = when (forcePlay) { true -> "play"; false -> "pause"; null -> "toggle" }
        videoCommand("var mode = '$mode'; if (mode === 'play' || (mode === 'toggle' && v.paused)) { var p = v.play(); if(p && p.catch) p.catch(function(){}); return 'PLAY'; } v.pause(); return 'PAUSE';") { result ->
            when (result) {
                "PLAY" -> showPlaybackHud("▶ 재생")
                "PAUSE" -> showPlaybackHud("Ⅱ 일시정지")
                else -> {
                    // 교차 출처 iframe은 직접 재생 상태를 읽을 수 없다. 기존 중앙 탭 방식만 유지.
                    if (forcePlay == null && customView == null) {
                        simulateCenterTapOnWebView(-1f, -1f)
                        showPlaybackHud("재생/정지 요청")
                    } else showPlaybackHud("이 플레이어는 직접 제어할 수 없습니다.")
                }
            }
        }
    }

    private fun showSpeedDialog() {
        if (speedDialogOpen) return
        speedDialogOpen = true
        hidePlaybackHud()
        videoCommand("return String(v.playbackRate);") { current ->
            if (!isExpandedFullscreen && customView == null) {
                speedDialogOpen = false
                return@videoCommand
            }
            val existing = current.toDoubleOrNull()
            if (existing == null) {
                speedDialogOpen = false
                showPlaybackHud("이 플레이어는 배속 설정을 지원하지 않습니다.")
                return@videoCommand
            }
            lastPlaybackRate = existing
            val rates = doubleArrayOf(0.75, 1.0, 1.25, 1.5, 2.0)
            val names = rates.map { it.toString().removeSuffix(".0") + "×" }.toTypedArray()
            val index = rates.indexOfFirst { kotlin.math.abs(it - existing) < 0.001 }
            AlertDialog.Builder(this).setTitle("재생 배속")
                .setSingleChoiceItems(names, index) { dialog, which ->
                    val rate = rates[which]
                    dialog.dismiss()
                    videoCommand("v.playbackRate = $rate; return String(v.playbackRate);") { reply ->
                        val actual = reply.toDoubleOrNull()
                        if (actual != null) {
                            lastPlaybackRate = actual
                            showPlaybackHud("재생 배속 " + actual.toString().removeSuffix(".0") + "×")
                        } else showPlaybackHud("배속 설정을 적용할 수 없습니다.")
                    }
                }
                .setNegativeButton("닫기", null)
                .setOnDismissListener { speedDialogOpen = false }
                .show()
        }
    }

    private fun enterExpandedFullscreen() {
        val wv = webView ?: return
        val tv = isTvDevice()
        val js = """
            (function() {
                var target = document.querySelector('#mac-video');
                var videos = document.querySelectorAll('video');
                for (var i = 0; !target && i < videos.length; i++) {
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
                window.__tvzoaSavedControls = target.tagName === 'VIDEO' ? target.controls : null;
                if ($tv && target.tagName === 'VIDEO') { target.controls = false; target.blur(); }
                document.documentElement.classList.add('tvzoa-expanded');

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
                if (!isTvDevice()) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                updateScreenAwake()
                wv.requestFocus()
                showFullscreenEntryGuide()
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
                    if (target.tagName === 'VIDEO' && window.__tvzoaSavedControls !== null) target.controls = window.__tvzoaSavedControls;
                    window.__tvzoaFullscreenTarget = null;
                }
                document.documentElement.classList.remove('tvzoa-expanded');
                document.documentElement.style.removeProperty('overflow');
                document.body.style.removeProperty('overflow');
                if(document.activeElement && document.activeElement.blur) document.activeElement.blur();
                function resetScroll() {
                    window.scrollTo(0,0);
                    document.documentElement.scrollTop=0;
                    document.body.scrollTop=0;
                }
                resetScroll();
                requestAnimationFrame(function(){ resetScroll(); requestAnimationFrame(resetScroll); });
                return 'RESTORED';
            })();
        """.trimIndent()

        isExpandedFullscreen = false
        hidePlaybackHud()
        topMenuBar.visibility = if (isTvDevice()) View.GONE else View.VISIBLE
        topSearchBar.visibility = if (isTvDevice()) View.GONE else View.VISIBLE
        playerControlBar.visibility = View.VISIBLE
        if (!isTvDevice()) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        updateScreenAwake()
        wv.evaluateJavascript(js) {
            wv.post {
                wv.scrollTo(0, 0)
                if (isTvDevice() && currentMainPageIsPlayer) focusFullscreenControl()
            }
        }
    }

    private fun exitNativeCustomView() {
        if (customView == null) return
        hidePlaybackHud()
        fullscreenContainer.removeView(customView)
        fullscreenContainer.visibility = View.GONE
        mainContainer.visibility = View.VISIBLE
        customViewCallback?.onCustomViewHidden()
        customView = null
        customViewCallback = null
        if (!isTvDevice()) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        updateScreenAwake()
        if (isTvDevice()) focusFullscreenControl()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> exitNativeCustomView()
                    isExpandedFullscreen -> exitExpandedFullscreen()
                    isTvDevice() && tvSearchOpen && topSearchBar.visibility == View.VISIBLE -> {
                        tvSearchOpen = false
                        topSearchBar.visibility = View.GONE
                        focusSidebar()
                    }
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
        val key = event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN
        val fullscreen = customView != null || isExpandedFullscreen
        val onPlayer = fullscreen || playerControlBar.visibility == View.VISIBLE

        if (speedDialogOpen) return super.dispatchKeyEvent(event)
        val action = if (fullscreen) fullscreenActionForKey(key) else null
        if (action == FullscreenAction.EXIT) {
            if (event.action == KeyEvent.ACTION_UP) {
                if (customView != null) exitNativeCustomView() else exitExpandedFullscreen()
            }
            return true
        }
        if (onPlayer && key in listOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)) {
            if (down && event.repeatCount == 0) when (key) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> togglePlayPauseOnPlayer()
                KeyEvent.KEYCODE_MEDIA_PLAY -> togglePlayPauseOnPlayer(true)
                KeyEvent.KEYCODE_MEDIA_PAUSE -> togglePlayPauseOnPlayer(false)
                KeyEvent.KEYCODE_MEDIA_REWIND -> seekVideo(FullscreenAction.SEEK_BACK.seconds)
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> seekVideo(FullscreenAction.SEEK_FORWARD.seconds)
            }
            return true
        }
        if (action != null) {
            if (down && event.repeatCount == 0) when (action) {
                FullscreenAction.TOGGLE -> togglePlayPauseOnPlayer()
                FullscreenAction.SEEK_BACK, FullscreenAction.SEEK_FORWARD -> seekVideo(action.seconds)
                FullscreenAction.GUIDE -> showPlaybackHud(guideOnly = true)
                FullscreenAction.SPEED -> showSpeedDialog()
                FullscreenAction.EXIT -> Unit // 뒤로가기는 ACTION_UP에서 처리
            }
            return true
        }
        if (isTvDevice() && down) {
            val focused = currentFocus
            val rail: List<View?> = listOf(tvSearchMenu, btnMenuAll, btnMenuMovie, btnMenuDrama, btnMenuEnt, btnMenuDoc, tvHistoryMenu, tvSettingsMenu)
            if (focused in rail && key in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
                pendingPosterFocus = false
                posterFocusGeneration++
            }
            if (focused in rail && key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
            if (focused in listOf<View?>(etSearch, btnClearSearch, btnSearch, btnPrevPage, btnPageIndicator, btnNextPage,
                    btnVideoPlayPause, btnVideoFullscreen) && key == KeyEvent.KEYCODE_DPAD_DOWN) {
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
            if (focused in listOf<View?>(etSearch, btnPrevPage) && key == KeyEvent.KEYCODE_DPAD_LEFT &&
                topMenuBar.visibility == View.VISIBLE) {
                focusSidebar()
                return true
            }
            if (focused in listOf<View?>(btnPrevPage, btnPageIndicator, btnNextPage) && key == KeyEvent.KEYCODE_DPAD_UP) {
                if (topSearchBar.visibility == View.VISIBLE) etSearch.requestFocus() else focusSidebar()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun seekVideo(deltaSeconds: Int) {
        videoCommand("var n = v.currentTime + $deltaSeconds; if (!isFinite(v.duration) || v.duration <= 0) return 'UNAVAILABLE'; v.currentTime = Math.max(0, Math.min(v.duration, n)); return 'OK';") { result ->
            val label = (if (deltaSeconds < 0) FullscreenAction.SEEK_BACK else FullscreenAction.SEEK_FORWARD).label()
            showPlaybackHud(if (result == "OK") label else "이 플레이어에서 탐색할 수 없습니다.")
        }
    }

    private fun focusFirstVisibleItemInWebView(fromTop: Boolean = false, onResult: ((Boolean) -> Unit)? = null) {
        val js = """
            (function() {
                function visible(el) {
                    if (!el || el.closest('[data-tvzoa-hidden="1"], [hidden]')) return false;
                    var r=el.getBoundingClientRect(), c=getComputedStyle(el);
                    return r.width > 10 && r.height > 10 && c.visibility !== 'hidden' && c.display !== 'none';
                }
                if ($fromTop) window.scrollTo(0, 0);
                var selector = location.pathname.indexOf('play.php') !== -1
                    ? '.mac-ep-btn.active, .mac-ep-btn' : 'a.card-img-wrap[href*="play.php"]';
                var items = Array.from(document.querySelectorAll(selector)).filter(visible);
                var target = items.find(function(el){return el.classList.contains('active');}) || items[0];
                if (!target) target = Array.from(document.querySelectorAll('main a[href*="play.php"], main [data-page]')).find(visible);
                if (target) {
                    target.setAttribute('tabindex','0');
                    target.focus({preventScroll:true});
                    if (target.closest('.mac-ep-btn')) {
                        var panel=target.closest('.mac-info-box');
                        if (panel) {
                            var r=target.getBoundingClientRect(), p=panel.getBoundingClientRect();
                            if(r.top<p.top+4) panel.scrollTop+=r.top-p.top-4;
                            else if(r.bottom>p.bottom-4) panel.scrollTop+=r.bottom-p.bottom+4;
                        }
                        window.scrollTo(0,0);
                    } else target.scrollIntoView({behavior:'auto',block:'nearest',inline:'nearest'});
                    return document.activeElement === target ? 'OK' : 'NO_ITEM';
                }
                return 'NO_ITEM';
            })();
        """.trimIndent()
        webView?.evaluateJavascript(js) { result ->
            val ok = result == "\"OK\""
            if (onResult != null) onResult(ok)
            else if (!ok && isTvDevice()) {
                if (playerControlBar.visibility == View.VISIBLE) btnVideoFullscreen.requestFocus() else focusSidebar()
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
                    loadSitePage(getSavedUrl())
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun watchHistory(): org.json.JSONArray {
        val raw = getSharedPreferences("tv_browser_prefs", MODE_PRIVATE).getString("watch_history", "[]")
        return try { org.json.JSONArray(raw ?: "[]") } catch (_: Exception) { org.json.JSONArray() }
    }

    private fun saveWatchHistory(entries: org.json.JSONArray) {
        getSharedPreferences("tv_browser_prefs", MODE_PRIVATE).edit()
            .putString("watch_history", entries.toString()).apply()
    }

    private fun recordWatchHistory(payload: String) {
        try {
            if (payload.length > 8192 || pendingHistoryEpisode != null) return
            val entry = JSONObject(payload)
            val page = entry.optString("page")
            val uri = Uri.parse(page)
            if (!isCurrentSite(uri) || uri.path?.contains("play.php") != true ||
                webView?.url != page || !currentMainPageIsPlayer) return
            val title = entry.optString("title").take(200).trim()
            val episode = entry.optString("episode").take(200).trim()
            if (title.isBlank()) return
            val item = JSONObject().put("page", page).put("title", title)
                .put("episode", episode).put("watchedAt", System.currentTimeMillis())
            val old = watchHistory()
            val next = org.json.JSONArray().put(item)
            for (i in 0 until old.length()) {
                val row = old.optJSONObject(i) ?: continue
                if (row.optString("page") == page && row.optString("episode") == episode) continue
                if (next.length() >= 10) break
                next.put(row)
            }
            saveWatchHistory(next)
        } catch (_: Exception) {}
    }

    private fun showWatchHistory(deleteMode: Boolean = false) {
        val rows = watchHistory()
        if (rows.length() == 0) {
            AlertDialog.Builder(this).setTitle("시청 히스토리").setMessage("시청 기록이 없습니다.")
                .setPositiveButton("확인", null).show()
            return
        }
        val format = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.KOREAN)
        val labels = Array(rows.length()) { i ->
            val row = rows.optJSONObject(i) ?: JSONObject()
            val title = row.optString("title")
            val ep = row.optString("episode")
            val label = if (ep.isBlank() || title.contains(ep)) title else "$title · $ep"
            label + "  (" + format.format(java.util.Date(row.optLong("watchedAt"))) + ")"
        }
        val builder = AlertDialog.Builder(this)
            .setTitle(if (deleteMode) "삭제할 시청 기록 선택" else "시청 히스토리")
            .setItems(labels) { _, i ->
                if (deleteMode) {
                    val next = org.json.JSONArray()
                    for (j in 0 until rows.length()) if (i != j) next.put(rows.optJSONObject(j))
                    saveWatchHistory(next)
                    showWatchHistory(true)
                } else {
                    val row = rows.optJSONObject(i) ?: return@setItems
                    var uri = Uri.parse(row.optString("page"))
                    if (!isCurrentSite(uri)) {
                        val verified = verifiedSiteMigrations[uri.host?.lowercase()]
                        if (verified == null || Uri.parse(getSavedUrl()).host != verified) {
                            Toast.makeText(this, "현재 사이트 주소와 다른 기록입니다.", Toast.LENGTH_SHORT).show()
                            return@setItems
                        }
                        val home = Uri.parse(getSavedUrl())
                        uri = uri.buildUpon().scheme(home.scheme).authority(home.authority).build()
                    }
                    if (uri.path?.contains("play.php") != true) return@setItems
                    pendingHistoryEpisode = row.optString("episode").takeIf { it.isNotBlank() }
                    pendingHistoryPage = uri.toString()
                    webView?.loadUrl(uri.toString())
                }
            }
            .setNegativeButton("닫기", null)
        if (!deleteMode) builder.setNeutralButton("개별 삭제") { _, _ -> showWatchHistory(true) }
            .setPositiveButton("전체 삭제") { _, _ ->
                AlertDialog.Builder(this).setTitle("전체 기록을 삭제하시겠습니까?")
                    .setNegativeButton("취소", null)
                    .setPositiveButton("삭제") { _, _ -> saveWatchHistory(org.json.JSONArray()) }.show()
            }
        builder.show()
    }

    private fun restoreHistoryEpisode(attempt: Int = 0) {
        val episode = pendingHistoryEpisode ?: return
        val page = pendingHistoryPage ?: return
        val wv = webView ?: return
        if (wv.url != page) return
        val js = """
            (function(){
                var wanted = ${JSONObject.quote(episode)};
                var target=Array.from(document.querySelectorAll('.mac-ep-btn')).find(function(e){
                    return (e.getAttribute('data-name') || (e.textContent || '').trim()) === wanted;
                });
                if(!target) return 'WAIT';
                if(!target.classList.contains('active')) target.click();
                return 'OK';
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { result ->
            if (pendingHistoryPage != page || pendingHistoryEpisode != episode) return@evaluateJavascript
            if (result == "\"OK\"" || attempt >= 10) {
                pendingHistoryEpisode = null
                pendingHistoryPage = null
                wv.evaluateJavascript("window.__tvzoaLastHistoryKey=null; if(window.__tvzoaRecordHistory) window.__tvzoaRecordHistory();", null)
                if (result != "\"OK\"") Toast.makeText(this, "저장한 회차를 찾지 못했습니다.", Toast.LENGTH_SHORT).show()
            } else wv.postDelayed({ restoreHistoryEpisode(attempt + 1) }, 250L)
        }
    }

    private fun showTvSettings() {
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
        AlertDialog.Builder(this).setTitle("설정")
            .setItems(arrayOf("사이트 주소 변경", "캐시 지우기", "앱 정보 · " + version)) { _, index ->
                when (index) {
                    0 -> showUrlDialog()
                    1 -> AlertDialog.Builder(this).setTitle("캐시 지우기")
                        .setMessage("임시 파일만 삭제합니다. 시청 기록은 유지됩니다.")
                        .setNegativeButton("취소", null)
                        .setPositiveButton("삭제") { _, _ ->
                            webView?.clearCache(true)
                            Toast.makeText(this, "캐시를 지웠습니다.", Toast.LENGTH_SHORT).show()
                        }.show()
                    2 -> AlertDialog.Builder(this).setTitle("TVZOA")
                        .setMessage("버전 " + version + "\n현재 사이트: " + getSavedUrl())
                        .setPositiveButton("확인", null).show()
                }
            }.setNegativeButton("닫기", null).show()
    }

    inner class WebAppBridge {
        @JavascriptInterface
        fun onWatchHistoryRecord(payload: String) {
            runOnUiThread { recordWatchHistory(payload) }
        }

        @JavascriptInterface
        fun onPageRequested(page: Int) {
            runOnUiThread {
                if (isTvDevice() && !currentMainPageIsPlayer && page in 1..totalPageNum && page != currentPageNum)
                    navigateToPage(page)
            }
        }

        @JavascriptInterface
        fun onPageJumpRequested() {
            runOnUiThread { if (isTvDevice() && !currentMainPageIsPlayer && totalPageNum > 1) showPageJumpDialog() }
        }

        @JavascriptInterface
        fun onSearchFormExtracted(jsonStr: String) {
            saveSearchFormInfo(jsonStr)
        }

        @JavascriptInterface
        fun onPlayerStateChanged(hasPlayer: Boolean) {
            runOnUiThread {
                if (hasPlayer == currentMainPageIsPlayer) updatePlayerBarVisibility(hasPlayer)
            }
        }

        @JavascriptInterface
        fun onPaginationStateChanged(current: Int, total: Int) {
            updatePaginationBarVisibility(current, total)
        }

        @JavascriptInterface
        fun onWebViewLeftReached() {
            runOnUiThread {
                if (isTvDevice() && topMenuBar.visibility == View.VISIBLE) focusSidebar()
            }
        }

        @JavascriptInterface
        fun onEpisodeSelected() {
            runOnUiThread {
                if (isTvDevice() && !isExpandedFullscreen && customView == null &&
                    playerControlBar.visibility == View.VISIBLE) {
                    focusFullscreenControl()
                }
            }
        }

        @JavascriptInterface
        fun onWebViewTopReached() {
            runOnUiThread {
                when {
                    playerControlBar.visibility == View.VISIBLE -> focusFullscreenControl()
                    paginationBar.visibility == View.VISIBLE -> btnPageIndicator.requestFocus()
                    isTvDevice() -> focusSidebar()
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
                hidePlaybackHud()
                lastPlaybackRate = 1.0
                if (isExpandedFullscreen) {
                    exitExpandedFullscreen()
                }
                val isPlayUrl = url?.let { Uri.parse(it).path?.contains("play.php") == true } ?: false
                currentMainPageIsPlayer = isPlayUrl
                if (pendingHistoryPage != null && url != pendingHistoryPage) { pendingHistoryPage = null; pendingHistoryEpisode = null }
                if (isPlayUrl) { pendingPosterFocus = false; posterFocusGeneration++ }
                updateScreenAwake()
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
                if (pendingPosterFocus && !currentMainPageIsPlayer) focusCategoryPoster(posterFocusGeneration)
                if (currentMainPageIsPlayer) restoreHistoryEpisode()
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
                if (!isTvDevice()) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                updateScreenAwake()
                showFullscreenEntryGuide()
            }

            override fun onHideCustomView() {
                exitNativeCustomView()
            }
        }
    }

    private fun injectCleanerAndAdSkipper(view: WebView?) {
        val tv = isTvDevice()
        val js = """
            (function() {
                window.open = function() { return null; };
                var tvMode = $tv;
                if (document.documentElement) {
                    document.documentElement.classList.toggle('tvzoa-tv', tvMode);
                    document.documentElement.classList.toggle('tvzoa-phone', !tvMode);
                }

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
                        a:focus, button:focus, input:focus, [tabindex]:not(video):focus {
                            outline: 3px solid #FFD54F !important;
                            outline-offset: 2px !important;
                            box-shadow: 0 0 14px rgba(255, 213, 79, 0.9) !important;
                            border-radius: 6px !important;
                            position: relative !important;
                            z-index: 9999 !important;
                        }
                        /* TV 리모컨에 중복 웹 메뉴를 노출하지 않는다. */
                        html.tvzoa-tv #sideCats, html.tvzoa-tv #sideMask,
                        html.tvzoa-tv .mobile-bottom-menu { display:none !important; }
                        html.tvzoa-tv main.tvzoa-list-main {
                            width:100% !important; max-width:none !important;
                            margin:0 auto !important; padding:8px 12px 16px !important;
                            box-sizing:border-box !important;
                        }
                        .tvzoa-poster-grid {
                            display:grid !important; gap:10px !important; padding:5px !important;
                            width:100% !important; box-sizing:border-box !important;
                        }
                        html.tvzoa-tv .tvzoa-poster-grid {
                            grid-template-columns:repeat(6,minmax(0,1fr)) !important;
                        }
                        html.tvzoa-phone .tvzoa-poster-grid {
                            grid-template-columns:repeat(4,minmax(0,1fr)) !important;
                            gap:6px !important; padding:4px !important;
                        }
                        @media (max-width:330px) {
                            html.tvzoa-phone .tvzoa-poster-grid {grid-template-columns:repeat(3,minmax(0,1fr)) !important;}
                        }
                        .tvzoa-poster-grid .card {min-width:0 !important; width:100% !important;}
                        .tvzoa-poster-grid .card-img-wrap {display:block !important;width:100% !important;}
                        .tvzoa-poster-grid .card-img-wrap img {
                            width:100% !important; height:auto !important; aspect-ratio:2/3 !important;object-fit:cover !important;
                        }
                        html.tvzoa-phone .tvzoa-poster-grid .info {padding:4px !important;}
                        html.tvzoa-phone .tvzoa-poster-grid .info .t {font-size:12px !important;}
                        html.tvzoa-tv.tvzoa-player-page:not(.tvzoa-expanded),
                        html.tvzoa-tv.tvzoa-player-page:not(.tvzoa-expanded) body {
                            height:100vh !important;overflow:hidden !important;margin:0 !important;padding:0 !important;
                        }
                        html.tvzoa-tv.tvzoa-player-page:not(.tvzoa-expanded) main {
                            width:100% !important;max-width:none !important;max-height:100vh !important;
                            margin:0 !important;padding:0 !important;overflow:hidden !important;
                        }
                        html.tvzoa-tv.tvzoa-player-page footer,
                        html.tvzoa-tv.tvzoa-player-page .footer,
                        html.tvzoa-tv.tvzoa-player-page .tvzoa-player-split > p {display:none !important;}
                        html.tvzoa-tv #tvzoa-bottom-pager {
                            display:flex;align-items:center;justify-content:center;gap:12px;padding:16px 0 20px;
                        }
                        html.tvzoa-tv #tvzoa-bottom-pager button {
                            background:#263238;color:#fff;border:1px solid #53616c;border-radius:6px;
                            font-size:16px;padding:10px 16px;min-width:70px;
                        }
                        html.tvzoa-tv #tvzoa-bottom-pager button:disabled {opacity:.45;}
                        html.tvzoa-tv:not(.tvzoa-expanded) .mac-player-container.tvzoa-player-split {
                            display:grid !important;grid-template-columns:minmax(0,7fr) minmax(0,3fr) !important;
                            align-items:start !important;gap:12px !important;
                            width:100% !important;max-width:none !important;margin:0 auto !important;
                            padding:10px !important;box-sizing:border-box !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box {
                            width:100% !important;max-height:calc(100vh - 20px) !important;
                            margin:0 !important;min-width:0 !important;aspect-ratio:16/9 !important;
                            height:auto !important;overflow:hidden !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box video {
                            width:100% !important;height:100% !important;max-height:calc(100vh - 20px) !important;
                            object-fit:contain !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-info-box {
                            width:100% !important;max-height:calc(100vh - 20px) !important;
                            min-width:0 !important;overflow:auto !important;padding:10px !important;
                            box-sizing:border-box !important;margin:0 !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-episode-grid {
                            grid-template-columns:minmax(0,1fr) !important;max-height:none !important;
                            overflow:visible !important;gap:6px !important;padding:4px !important;
                        }
                        html.tvzoa-tv .tvzoa-player-split .mac-ep-btn {font-size:16px !important;padding:10px !important;}
                        html.tvzoa-tv .tvzoa-player-split .mac-title {font-size:17px !important;overflow-wrap:anywhere;}
                        html.tvzoa-tv .tvzoa-player-split > p {grid-column:1/-1;}
                        html.tvzoa-tv video:focus { outline:none !important; box-shadow:none !important; }
                        /* 비콘텐츠 배너·공지·상하단 앱 메뉴만 숨기고, 페이지네이션(<nav>/paging)은 보존 */
                        a:not([href*="play.php"]):not([href*="detail.php"]) img,
                        div:has(> a:not([href*="play.php"]):not([href*="detail.php"]) > img),
                        p:has(> a:not([href*="play.php"]):not([href*="detail.php"]) > img),
                        div:has(> a[href*="urlmoum"]),
                        div:has(> a[href*="jusozoa"]),
                        div:has(> form:not(.filter-bar) input[placeholder*="검색"]),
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

                function isVisibleFocus(el) {
                    if (!el || el.closest('[data-tvzoa-hidden="1"], [hidden]')) return false;
                    var r = el.getBoundingClientRect(), c = getComputedStyle(el);
                    return r.width > 10 && r.height > 10 && c.display !== 'none' && c.visibility !== 'hidden' && c.opacity !== '0';
                }

                function revealTvItem(el) {
                    if (el.matches('.mac-ep-btn')) {
                        var panel=el.closest('.mac-info-box');
                        if(panel) {
                            var r=el.getBoundingClientRect(), p=panel.getBoundingClientRect();
                            if(r.top<p.top+5) panel.scrollTop+=r.top-p.top-5;
                            else if(r.bottom>p.bottom-5) panel.scrollTop+=r.bottom-p.bottom+5;
                        }
                        window.scrollTo(0,0);
                    } else el.scrollIntoView({behavior:'auto',block:'nearest',inline:'nearest'});
                }
                function focusTvItem(el) {
                    if (!el || !isVisibleFocus(el)) return false;
                    el.focus({preventScroll:true});
                    revealTvItem(el);
                    return true;
                }

                function recordHistory() {
                    if (location.pathname.indexOf('play.php')===-1) return;
                    var v=document.querySelector('#mac-video');
                    if(!v || v.paused || v.ended || v.readyState<2) return;
                    var title=document.querySelector('.mac-title');
                    var name=(title ? title.textContent : document.title || '').trim();
                    var active=document.querySelector('.mac-ep-btn.active');
                    var ep=active ? (active.getAttribute('data-name') || (active.textContent || '').trim()) : '';
                    if(!name || !window.AndroidBridge || !AndroidBridge.onWatchHistoryRecord) return;
                    var key=location.href+'|'+ep;
                    if(window.__tvzoaLastHistoryKey===key) return;
                    window.__tvzoaLastHistoryKey=key;
                    AndroidBridge.onWatchHistoryRecord(JSON.stringify({title:name,episode:ep,page:location.href}));
                }
                window.__tvzoaRecordHistory=recordHistory;

                function updateBottomPager(cur, total) {
                    if (!tvMode || location.pathname.indexOf('play.php')!==-1) return;
                    var grids=document.querySelectorAll('.tvzoa-poster-grid');
                    if(!grids.length) return;
                    var pager=document.getElementById('tvzoa-bottom-pager');
                    if(total<=1) {if(pager) pager.remove(); return;}
                    if(!pager) {
                        pager=document.createElement('div');
                        pager.id='tvzoa-bottom-pager';
                        ['prev','jump','next'].forEach(function(role) {
                            var btn=document.createElement('button');
                            btn.type='button';
                            btn.setAttribute('data-tvzoa-page-role',role);
                            btn.addEventListener('click',function(){
                                if(!window.AndroidBridge) return;
                                if(role==='jump') AndroidBridge.onPageJumpRequested();
                                else AndroidBridge.onPageRequested(Number(pager.dataset.current)+(role==='prev'?-1:1));
                            });
                            pager.appendChild(btn);
                        });
                        grids[grids.length-1].insertAdjacentElement('afterend',pager);
                    }
                    if(pager.dataset.current!==String(cur) || pager.dataset.total!==String(total)) {
                        pager.dataset.current=String(cur);pager.dataset.total=String(total);
                        var b=pager.querySelectorAll('button');
                        b[0].textContent='◀ 이전';b[0].disabled=cur<=1;
                        b[1].textContent=cur+' / '+total+' 페이지';
                        b[2].textContent='다음 ▶';b[2].disabled=cur>=total;
                    }
                    // 원래 페이지 링크는 URL 탐색을 위해 보존하되, 페이지 전용 컨테이너만 숨긴다.
                    var pageLinks=Array.from(document.querySelectorAll('a[href]')).filter(function(a){
                        return /[?&](page|p|paged)=\d+/.test(a.getAttribute('href')||'') &&
                            !a.closest('.card') && !a.closest('form');
                    });
                    pageLinks.forEach(function(a){
                        var p=a.parentElement;
                        for(var i=0;p && i<3;i++,p=p.parentElement){
                            if(p===document.body || p.tagName==='MAIN' || p.contains(pager) ||
                                p.querySelector('.card, .tvzoa-poster-grid, form, video')) break;
                            var links=Array.from(p.querySelectorAll('a[href]'));
                            if(links.length>=2 && links.every(function(l){return pageLinks.indexOf(l)!==-1;})) {
                                p.style.setProperty('display','none','important');
                            }
                        }
                    });
                }

                function configureContentLayout() {
                    var cards = document.querySelectorAll('.card-img-wrap[href*="play.php"]');
                    for (var ci=0; ci<cards.length; ci++) {
                        var a = cards[ci], card = a.closest('.card');
                        if (!card || !card.parentElement) continue;
                        var grid = card.parentElement;
                        if (grid.classList.contains('grid') || getComputedStyle(grid).display === 'grid') {
                            grid.classList.add('tvzoa-poster-grid');
                            var main = grid.closest('main');
                            if (main) main.classList.add('tvzoa-list-main');
                        }
                        if (tvMode) {
                            a.setAttribute('tabindex','0');
                            // 제목과 포스터는 같은 주소이므로 한 콘텐츠당 하나의 포커스만 유지.
                            var duplicates=card.querySelectorAll('a[href]');
                            for (var di=0; di<duplicates.length; di++) {
                                if (duplicates[di] !== a && duplicates[di].href === a.href)
                                    duplicates[di].setAttribute('tabindex','-1');
                            }
                        }
                    }
                    document.documentElement.classList.toggle('tvzoa-player-page',location.pathname.indexOf('play.php')!==-1);
                    var playerContainer=document.querySelector('.mac-player-container');
                    if (playerContainer && playerContainer.querySelector('.mac-player-box') &&
                        playerContainer.querySelector('.mac-info-box .mac-episode-grid')) {
                        playerContainer.classList.add('tvzoa-player-split');
                    }
                    if (tvMode) {
                        var episodes=document.querySelectorAll('.mac-ep-btn');
                        for (var ei=0; ei<episodes.length; ei++) {
                            episodes[ei].setAttribute('tabindex','0');
                            episodes[ei].setAttribute('role','button');
                        }
                        // 앱의 재생/전체화면 버튼을 사용하도록 native video UI의 중복 포커스를 제거.
                        var mainVideo=document.querySelector('#mac-video');
                        if (mainVideo) {
                            mainVideo.setAttribute('tabindex','-1');
                            if (mainVideo.controls) mainVideo.controls=false;
                            if (document.activeElement === mainVideo) mainVideo.blur();
                        }
                    }
                }

                function cleanPageFast() {
                    if (!document.body) return;

                    var pageBeforeHide=(document.body.innerText||'').match(/(\d+)\s*\/\s*(\d+)\s*(?:page|페이지)/i);
                    var searchUrl=new URL(location.href);
                    var isSearch=location.pathname.indexOf('search.php')!==-1 ||
                        ['q','keyword','search','stx'].some(function(k){return !!(searchUrl.searchParams.get(k)||'').trim();});
                    var forms=document.querySelectorAll('form.filter-bar');
                    for(var f=0;f<forms.length;f++) {
                        if(!isSearch) forms[f].style.setProperty('display','none','important');
                    }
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
                        if (block.querySelector('video, iframe, form.filter-bar, .card') || block.closest('form.filter-bar, #tvzoa-bottom-pager')) continue;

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

                    configureContentLayout();

                    // 페이지 번호(예: 1/49 page) 감지 후 상단 페이지 이동 바 업데이트
                    var curPage = 1;
                    var totPage = 1;
                    var bodyText = document.body.innerText || '';
                    var pageMatch = pageBeforeHide || bodyText.match(/(\d+)\s*\/\s*(\d+)\s*(?:page|페이지)/i);
                    if (pageMatch) {
                        curPage = parseInt(pageMatch[1], 10) || 1;
                        totPage = parseInt(pageMatch[2], 10) || 1;
                        window.__tvzoaPageState=[curPage,totPage];
                    } else if(window.__tvzoaPageState) {
                        curPage=window.__tvzoaPageState[0];totPage=window.__tvzoaPageState[1];
                    }
                    if(tvMode && totPage>1) {
                        Array.from(document.querySelectorAll('div,span,p,small')).forEach(function(el){
                            if(el.closest('#tvzoa-bottom-pager') || el.querySelector('a,button,form,.card,video') || el.children.length>0) return;
                            var t=(el.textContent||'').trim();
                            if(t.length<100 && /\d+\s*\/\s*\d+\s*(?:page|페이지)/i.test(t)) el.style.setProperty('display','none','important');
                        });
                        updateBottomPager(curPage,totPage);
                    }
                    var historyVideo=document.querySelector('#mac-video');
                    if(historyVideo && !historyVideo.__tvzoaHistoryListener){
                        historyVideo.__tvzoaHistoryListener=true;
                        historyVideo.addEventListener('playing',function(){setTimeout(recordHistory,400);});
                        historyVideo.addEventListener('loadeddata',function(){setTimeout(recordHistory,400);});
                    }
                    recordHistory();
                    if (window.AndroidBridge && window.AndroidBridge.onPaginationStateChanged) {
                        window.AndroidBridge.onPaginationStateChanged(curPage, totPage);
                    }

                    var hasPlayer = location.pathname.indexOf('play.php') !== -1;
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

                    if (tvMode) {
                        // Episode button은 div이므로 리모컨 OK를 한 번만 전달하고 원래 onclick을 보존한다.
                        document.addEventListener('click', function(e) {
                            var episode=e.target && e.target.closest && e.target.closest('.mac-ep-btn');
                            if (episode && window.AndroidBridge && AndroidBridge.onEpisodeSelected) {
                                setTimeout(function(){ AndroidBridge.onEpisodeSelected(); }, 0);
                            }
                        }, true);
                        document.addEventListener('focusin', function(e) {
                            var el=e.target;
                            if (el && (el.matches('a.card-img-wrap') || el.matches('.mac-ep-btn'))) {
                                revealTvItem(el);
                            }
                        }, true);
                        document.addEventListener('keydown', function(e) {
                            var el=document.activeElement, k=e.keyCode;
                            if (!el || document.documentElement.classList.contains('tvzoa-expanded')) return;
                            var episode=el.closest('.mac-ep-btn');
                            if (episode) {
                                var episodes=Array.from(document.querySelectorAll('.mac-ep-btn')).filter(isVisibleFocus);
                                var ei=episodes.indexOf(episode);
                                if (k===13 || k===32) {
                                    e.preventDefault();e.stopPropagation();
                                    if (!e.repeat) episode.click();
                                    return;
                                }
                                if ([37,38,39,40].indexOf(k)!==-1) {
                                    e.preventDefault();e.stopPropagation();
                                    if (k===40 && ei<episodes.length-1) focusTvItem(episodes[ei+1]);
                                    else if (k===38 && ei>0) focusTvItem(episodes[ei-1]);
                                    else if ((k===37 || k===38 && ei===0) && window.AndroidBridge) {
                                        episode.blur();window.scrollTo(0,0);
                                        AndroidBridge.onWebViewTopReached();
                                    }
                                    return;
                                }
                            }
                            var poster=el.closest('a.card-img-wrap[href*="play.php"]');
                            if (poster && [37,38,39,40].indexOf(k)!==-1) {
                                var grid=poster.closest('.tvzoa-poster-grid');
                                if (!grid) return;
                                var posters=Array.from(grid.querySelectorAll('a.card-img-wrap[href*="play.php"]')).filter(isVisibleFocus);
                                var idx=posters.indexOf(poster);
                                if(idx<0) return;
                                var columns=getComputedStyle(grid).gridTemplateColumns.trim().split(/\s+/).length || 1;
                                var rows=Array.from(document.querySelectorAll('.tvzoa-poster-grid'));
                                var gi=rows.indexOf(grid), next=-1;
                                e.preventDefault();e.stopPropagation();
                                if (k===37) {
                                    if (idx%columns===0) {if(window.AndroidBridge) AndroidBridge.onWebViewLeftReached();}
                                    else next=idx-1;
                                } else if (k===39) {
                                    if (idx%columns<columns-1 && idx<posters.length-1) next=idx+1;
                                } else if (k===38) {
                                    if (idx>=columns) next=idx-columns;
                                    else if (gi>0) {
                                        var prev=Array.from(rows[gi-1].querySelectorAll('a.card-img-wrap[href*="play.php"]')).filter(isVisibleFocus);
                                        focusTvItem(prev[Math.max(0,prev.length-columns+idx%columns)] || prev[prev.length-1]);
                                    } else {
                                        var filter=Array.from(document.querySelectorAll('form.filter-bar select')).find(isVisibleFocus);
                                        if (filter) focusTvItem(filter);
                                        else if (window.AndroidBridge) AndroidBridge.onWebViewTopReached();
                                    }
                                } else if (k===40) {
                                    if(idx+columns<posters.length) next=idx+columns;
                                    else if (gi>=0 && gi<rows.length-1) {
                                        var following=Array.from(rows[gi+1].querySelectorAll('a.card-img-wrap[href*="play.php"]')).filter(isVisibleFocus);
                                        focusTvItem(following[Math.min(idx%columns,following.length-1)]);
                                    } else focusTvItem(document.querySelector('#tvzoa-bottom-pager [data-tvzoa-page-role="jump"]'));
                                }
                                if(next>=0) focusTvItem(posters[next]);
                                return;
                            }
                            var pager=el.closest('#tvzoa-bottom-pager');
                            if(pager && [37,38,39,40].indexOf(k)!==-1) {
                                e.preventDefault();e.stopPropagation();
                                var controls=Array.from(pager.querySelectorAll('button:not(:disabled)'));
                                var bi=controls.indexOf(el);
                                if(k===37 && bi>0) focusTvItem(controls[bi-1]);
                                else if(k===39 && bi<controls.length-1) focusTvItem(controls[bi+1]);
                                else if(k===38) {
                                    var all=Array.from(document.querySelectorAll('.tvzoa-poster-grid a.card-img-wrap')).filter(isVisibleFocus);
                                    focusTvItem(all[all.length-1]);
                                } else if(k===37 && window.AndroidBridge) AndroidBridge.onWebViewLeftReached();
                                return;
                            }
                            if (el.closest('form.filter-bar') && k===38 && window.AndroidBridge) {
                                e.preventDefault();e.stopPropagation();AndroidBridge.onWebViewTopReached();return;
                            }
                            if (el.closest('form.filter-bar') && k===40) {
                                var first=Array.from(document.querySelectorAll('a.card-img-wrap[href*="play.php"]')).find(isVisibleFocus);
                                if(first){e.preventDefault();e.stopPropagation();focusTvItem(first);return;}
                            }
                            if (k===38 && window.scrollY<=30 && el.getBoundingClientRect().top<240 && window.AndroidBridge) {
                                e.preventDefault();e.stopPropagation();AndroidBridge.onWebViewTopReached();
                            }
                        }, true);
                    }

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
