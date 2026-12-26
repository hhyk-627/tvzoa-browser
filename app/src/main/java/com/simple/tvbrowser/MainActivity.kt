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
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.net.http.SslError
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
import android.webkit.JsPromptResult
import android.webkit.SslErrorHandler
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.ScriptHandler
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebSettingsCompat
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

    private lateinit var playerControlBar: LinearLayout
    private lateinit var btnVideoPlayPause: Button
    private lateinit var btnVideoFullscreen: Button

    private lateinit var btnMenuMovie: Button
    private lateinit var btnMenuDrama: Button
    private lateinit var btnMenuEnt: Button
    private lateinit var btnMenuDoc: Button
    private lateinit var btnMenuAll: Button
    private lateinit var etSearch: RemoteSearchEditText
    private lateinit var btnClearSearch: Button
    private lateinit var btnSearch: Button

    private val defaultUrl = "https://tvzota.top/"
    // 확인된 이전 주소 -> 새 주소만 사용자 확인 없이 변경한다.
    private val verifiedSiteMigrations = mapOf("tvzoa04.live" to "tvzota.top")
    private var addressCheckPending = false
    private var addressChangePromptOpen = false
    // A candidate becomes persistent only after a successful HTTPS document commit.
    private var pendingSiteUrl: String? = null
    private var connectionRecoveryView: View? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isExpandedFullscreen = false
    private var systemBarsHiddenByApp = false
    private var tvSearchOpen = false
    private var remoteSearchImeSeen = false
    private var searchContainerFocusMode: Int? = null
    private var tvSearchMenu: Button? = null
    private var selectedMenu: Button? = null
    private var playbackHud: TextView? = null
    private val hideHud = Runnable { playbackHud?.visibility = View.GONE }
    private var remoteGuideHud: LinearLayout? = null
    private var remoteGuideStatus: TextView? = null
    private var remoteGuideTimeline: LinearLayout? = null
    private var remoteGuideCurrent: TextView? = null
    private var remoteGuideTotal: TextView? = null
    private var remoteGuideProgress: ProgressBar? = null
    private var remoteGuideGeneration = 0
    private val hideRemoteGuide = Runnable {
        remoteGuideGeneration++
        remoteGuideHud?.visibility = View.GONE
    }
    private var seekHud: LinearLayout? = null
    private var seekHudTime: TextView? = null
    private var seekHudBar: ProgressBar? = null
    private val hideSeekHud = Runnable { seekHud?.visibility = View.GONE }
    private val seekHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var tvSeekGeneration = 0
    private var tvSeekKey = 0
    private val commitSeekTimeout = Runnable { commitTvSeek() }
    private var speedDialogOpen = false
    private var lastMediaActionAt = 0L
    private var currentMainPageIsPlayer = false
    private var foregroundActive = false
    private var isTabletDevice = false
    private var tabletSide = false
    private var tabletRail: LinearLayout? = null
    private val tabletMenuButtons = linkedMapOf<Button, Button>()
    private var tabletLayoutGeneration = 0
    private var phoneHistoryRow: LinearLayout? = null
    private var currentMainUrl: String? = null
    private val secureMessageName = "TvzoaNativeMessages"
    private val securePromptName = "TVZOA_NATIVE_MESSAGE_V1"
    private var bridgeListenerRegistered = false
    private var bridgeOriginKey: String? = null
    private var bridgePageToken: String? = null
    private var bridgePromptForPage = false
    private var phoneListTopPending = false
    private var phoneRestoreGeneration = 0
    private var tvHistoryMenu: Button? = null
    private var tvSettingsMenu: Button? = null
    private var tvExitMenu: Button? = null
    private var fireViewportScale = 0f
    private var fireViewportRefreshSerial = 0
    private var explicitExitRequested = false
    private val appUpdater = lazy { TvzoaUpdater(this, isTvDevice() || (isTabletDevice && tabletSide)) }
    private var updateDialog: AlertDialog? = null
    private var tvClock: LinearLayout? = null
    private var clockTime: TextView? = null
    private var clockDate: TextView? = null
    private var pendingPosterFocus = false
    private var posterFocusGeneration = 0
    private var pageGeneration = 0L
    private var listReadyGeneration = -1L
    private var cleanInFlightGeneration = -1L
    private var earlyStyleHandler: ScriptHandler? = null
    private var earlyStyleKey: String? = null
    private var listGate: View? = null
    private var listGateTimeout: Runnable? = null
    private var pendingHistoryEpisode: String? = null
    private var pendingHistoryPage: String? = null
    private val clockHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            val prefs = getSharedPreferences("tv_browser_prefs", MODE_PRIVATE)
            val showTime = prefs.getBoolean("show_time", true)
            val showDate = prefs.getBoolean("show_date", true)
            val now = java.util.Date()
            clockTime?.apply {
                visibility = if (showTime) View.VISIBLE else View.GONE
                if (showTime) text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.KOREAN).format(now)
            }
            clockDate?.apply {
                visibility = if (showDate) View.VISIBLE else View.GONE
                if (showDate) text = java.text.SimpleDateFormat("M월 d일 (E)", java.util.Locale.KOREAN).format(now)
            }
            tvClock?.visibility = if (showTime || showDate) View.VISIBLE else View.GONE
            if (foregroundActive && tvClock != null && (showTime || showDate) && (!isTabletDevice || tabletSide))
                clockHandler.postDelayed(this, 60000L - System.currentTimeMillis() % 60000L)
        }
    }

    override fun onResume() {
        super.onResume()
        foregroundActive = true
        syncFullscreenBars()
        updateScreenAwake()
        clockHandler.removeCallbacks(clockTick)
        clockTick.run()
        if (isTabletDevice) syncTabletLayout()
    }

    override fun onPause() {
        foregroundActive = false
        endRemoteSearchInput()
        clockHandler.removeCallbacks(clockTick)
        cancelTvSeek()
        hidePlaybackHud()
        updateScreenAwake()
        super.onPause()
    }

    private fun createSidebarClock(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        isFocusable = false
        setPadding(0, dp(4), 0, dp(8))
        clockTime = TextView(this@MainActivity).apply {
            textSize = 28f
            setTextColor(Color.parseColor("#FFD54F"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isFocusable = false
            maxLines = 1
            if (android.os.Build.VERSION.SDK_INT >= 26)
                setAutoSizeTextTypeUniformWithConfiguration(18, 28, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            else if (isTabletDevice) textSize = 22f
        }
        clockDate = TextView(this@MainActivity).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#E0E0E0"))
            gravity = Gravity.CENTER
            isFocusable = false
            maxLines = 1
            if (android.os.Build.VERSION.SDK_INT >= 26)
                setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            else if (isTabletDevice) textSize = 12f
        }
        addView(clockTime, LinearLayout.LayoutParams(-1, dp(38)))
        addView(clockDate, LinearLayout.LayoutParams(-1, dp(23)))
        tvClock = this
    }

    private fun showClockSettings() {
        val prefs = getSharedPreferences("tv_browser_prefs", MODE_PRIVATE)
        val keys = arrayOf("show_time", "show_date")
        val dialog = AlertDialog.Builder(this).setTitle("날짜 및 시간")
            .setMultiChoiceItems(arrayOf("시간 표시", "날짜 표시"),
                BooleanArray(2) { prefs.getBoolean(keys[it], true) }) { _, index, checked ->
                prefs.edit().putBoolean(keys[index], checked).apply()
                clockHandler.removeCallbacks(clockTick)
                clockTick.run()
            }
            .setPositiveButton("닫기", null).show()
        styleSettingsList(dialog)
    }

    private fun styleSettingsList(dialog: AlertDialog) {
        val list = dialog.listView ?: return
        list.divider = ColorDrawable(Color.parseColor("#505050"))
        list.dividerHeight = dp(1)
        // 기본 ListView 동작(체크/선택/클릭)은 그대로 두고 TV 포커스만 선명하게 한다.
        if (isTvDevice() || (isTabletDevice && tabletSide && resources.configuration.navigation == Configuration.NAVIGATION_DPAD)) {
            val highlighted = GradientDrawable().apply {
                setColor(Color.parseColor("#37352D"))
                setStroke(dp(2), Color.parseColor("#FFD54F"))
                cornerRadius = dp(5).toFloat()
            }
            val pressed = GradientDrawable().apply {
                setColor(Color.parseColor("#4C4533"))
                setStroke(dp(2), Color.parseColor("#FFD54F"))
                cornerRadius = dp(5).toFloat()
            }
            list.selector = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), pressed)
                addState(intArrayOf(android.R.attr.state_focused), highlighted)
                addState(intArrayOf(android.R.attr.state_selected), GradientDrawable().apply {
                    setColor(Color.parseColor("#37352D"))
                    setStroke(dp(2), Color.parseColor("#FFD54F"))
                    cornerRadius = dp(5).toFloat()
                })
                addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
            }
            list.setDrawSelectorOnTop(false)
        }
    }

    override fun onStop() {
        if (appUpdater.isInitialized()) appUpdater.value.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        updateDialog?.dismiss()
        if (appUpdater.isInitialized()) appUpdater.value.close()
        cancelTvSeek()
        hidePlaybackHud()
        clockHandler.removeCallbacks(clockTick)
        endListGate(pageGeneration)
        earlyStyleHandler?.remove()
        earlyStyleHandler = null
        bridgePageToken = null
        webView?.let { removeSecureBridgeListener(it) }
        if (explicitExitRequested) {
            val wv = webView
            webView = null
            if (wv != null) {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        super.onDestroy()
    }

    // 앱 확장 전체화면과 WebChromeClient 전체화면 모두 시스템 상태/내비게이션 바를 숨긴다.
    private fun syncFullscreenBars() {
        if (isTvDevice()) return
        val fullscreen = isExpandedFullscreen || customView != null
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            systemBarsHiddenByApp = true
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else if (systemBarsHiddenByApp) {
            systemBarsHiddenByApp = false
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && (isExpandedFullscreen || customView != null || systemBarsHiddenByApp))
            syncFullscreenBars()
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
        // 기존 버전에서 저장한 HTTP 주소도 최초 연결 전에 HTTPS로 정리한다.
        restoreHttpsSitePreference()
        setContentView(R.layout.activity_main)

        webViewContainer = findViewById(R.id.webViewContainer)
        mainContainer = findViewById(R.id.mainContainer)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)

        topMenuBar = findViewById(R.id.topMenuBar)
        topSearchBar = findViewById(R.id.topSearchBar)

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

        isTabletDevice = !isTvDevice() && resources.configuration.smallestScreenWidthDp >= 600
        tabletSide = desiredTabletSide()
        if (isTvDevice()) setupTvSidebar()
        else {
            setupPhoneMenu()
            if (isTabletDevice) setupTabletShell()
        }
        applyRemoteFocusStyles()
        setupTopMenus()
        setupTopSearch()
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
            if (isFireTv()) wv.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
                if (r-l != oldR-oldL || b-t != oldB-oldT) refreshFirePlayerViewport()
            }
            loadSitePage(getSavedUrl())

            highlightMenu(btnMenuAll)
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

    // Fire OS WebView의 영상/viewport 호환 경로. 정상 Android TV와 휴대폰은 기존 경로 유지.
    private fun isFireTv(): Boolean = isTvDevice() &&
        (android.os.Build.MANUFACTURER.equals("Amazon", ignoreCase = true) ||
            android.os.Build.MODEL.startsWith("AFT", ignoreCase = true))

    @Suppress("DEPRECATION")
    private fun currentFireViewportScale(view: WebView?): Float {
        if (!isFireTv() || view == null) return 0f
        // getScale() is only a legacy fallback; onScaleChanged supplies the actual page zoom.
        val scale = if (fireViewportScale > 0f) fireViewportScale else view.scale
        return if (scale.isFinite() && scale > 0f) scale else 0f
    }

    private fun refreshFirePlayerViewport() {
        if (!isFireTv() || !currentMainPageIsPlayer || customView != null || isFinishing || isDestroyed) return
        val wv = webView ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        val generation = pageGeneration
        val scale = currentFireViewportScale(wv)
        wv.evaluateJavascript("window.__tvzoaFireResize && window.__tvzoaFireResize(${wv.width},${wv.height},$scale);") {
            if (generation == pageGeneration && currentMainPageIsPlayer && customView == null)
                wv.postInvalidateOnAnimation()
        }
    }

    // Native toolbar / WebView viewport and compositor can settle in separate frames on Fire OS.
    // Only these bounded transition checks are added; no continuous polling or player reload.
    private fun settleFirePlayerViewport() {
        if (!isFireTv() || !currentMainPageIsPlayer || customView != null || isFinishing || isDestroyed) return
        val wv = webView ?: return
        val serial = ++fireViewportRefreshSerial
        val generation = pageGeneration
        refreshFirePlayerViewport()
        for (delay in longArrayOf(120L, 350L)) wv.postDelayed({
            if (serial == fireViewportRefreshSerial && generation == pageGeneration && wv === webView)
                refreshFirePlayerViewport()
        }, delay)
    }

    private var exitDialog: AlertDialog? = null
    private fun showExitDialog() {
        if (isFinishing || isDestroyed || exitDialog?.isShowing == true) return
        val dialog = AlertDialog.Builder(this).setTitle("앱 종료")
            .setMessage("앱을 종료하시겠습니까?")
            .setNegativeButton("취소", null)
            .setPositiveButton("종료") { _, _ ->
                // 종료만 수행한다. 시청기록/설정/캐시는 그대로 보존한다.
                explicitExitRequested = true
                webView?.stopLoading()
                webView?.onPause()
                finish()
            }.create()
        exitDialog = dialog
        dialog.setOnDismissListener { if (exitDialog === dialog) exitDialog = null }
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).requestFocus()
        }
        dialog.show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun setupPhoneMenu() {
        topMenuBar.removeView(btnMenuAll)
        topMenuBar.addView(btnMenuAll, 0, LinearLayout.LayoutParams(0, -1, 0.65f))
        btnMenuAll.text = "⌂"
        btnMenuAll.textSize = 24f
        btnMenuAll.contentDescription = "홈"
        btnMenuAll.nextFocusLeftId = btnMenuAll.id
        btnMenuAll.nextFocusRightId = btnMenuMovie.id
        btnMenuMovie.nextFocusLeftId = btnMenuAll.id
        btnMenuDoc.nextFocusRightId = btnMenuDoc.id
        val row = LinearLayout(this).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#1A1A1A"))
            setPadding(dp(8), 0, dp(8), 0)
            visibility = View.GONE
        }
        val history = Button(this).apply {
            text = "◷ 시청기록"
            textSize = 14f
            setTextColor(Color.parseColor("#FFD54F"))
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(12), 0, dp(12), 0)
            background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#333333"))
            setOnClickListener { showWatchHistory() }
        }
        row.addView(history, LinearLayout.LayoutParams(-2, dp(40)))
        run {
            val settings = Button(this).apply {
                text = "설정"
                textSize = 14f
                setTextColor(Color.parseColor("#FFD54F"))
                minHeight = 0
                minimumHeight = 0
                setPadding(dp(12), 0, dp(12), 0)
                background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#333333"))
                setOnClickListener { if (isTabletDevice) showTabletSettings() else showTvSettings() }
            }
            row.addView(settings, LinearLayout.LayoutParams(-2, dp(40)))
        }
        mainContainer.addView(row, mainContainer.indexOfChild(topSearchBar) + 1, LinearLayout.LayoutParams(-1, dp(40)))
        phoneHistoryRow = row
    }

    private fun desiredTabletSide(config: Configuration = resources.configuration): Boolean {
        if (!isTabletDevice) return false
        return when (getSharedPreferences("tv_browser_prefs", MODE_PRIVATE).getString("tablet_layout", "auto")) {
            "top" -> false
            "side" -> true
            else -> config.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
    }

    private fun tabletRailWidth(config: Configuration = resources.configuration): Int =
        dp((config.screenWidthDp * 0.15f).toInt().coerceIn(112, 200))

    // 태블릿은 시작할 때만 컨테이너를 구성한다. 회전 중에는 WebView를 분리하지 않는다.
    private fun setupTabletShell() {
        val contentChildren = (0 until mainContainer.childCount).map { mainContainer.getChildAt(it) }
        mainContainer.removeAllViews()
        mainContainer.orientation = LinearLayout.HORIZONTAL
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(Color.parseColor("#151922"))
            layoutParams = LinearLayout.LayoutParams(tabletRailWidth(), -1)
        }
        tabletRail = rail
        rail.addView(createSidebarClock(), LinearLayout.LayoutParams(-1, -2))
        addSidebarDivider(rail)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(body, FrameLayout.LayoutParams(-1, -2))
        }
        rail.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        fun item(label: String, action: () -> Unit): Button = Button(this).apply {
            id = View.generateViewId()
            text = label
            textSize = 15f
            setTextColor(Color.parseColor("#E0E0E0"))
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(9), 0, dp(4), 0)
            styleSidebarButton(this, label, false)
            layoutParams = LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(2) }
            setOnClickListener { action() }
        }
        body.addView(item("검색") {
            tvSearchOpen = true
            updatePhoneChrome()
            showRemoteSearchKeyboard()
        })
        for ((original, label) in listOf(
            btnMenuAll to "홈", btnMenuMovie to "영화", btnMenuDrama to "드라마",
            btnMenuEnt to "예능", btnMenuDoc to "시사교양"
        )) {
            val duplicate = item(label) { original.performClick() }
            tabletMenuButtons[original] = duplicate
            body.addView(duplicate)
        }
        addSidebarDivider(rail)
        rail.addView(item("시청기록") { showWatchHistory() })
        rail.addView(item("앱 종료") { showExitDialog() })
        rail.addView(item("설정") { showTabletSettings() })
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
        }
        // 자식들은 WebView 생성 전 한 번만 이동한다.
        for (child in contentChildren) content.addView(child)
        mainContainer.addView(rail)
        mainContainer.addView(content)
        updatePhoneChrome()
    }

    private fun showTabletSettings() {
        val prefs = getSharedPreferences("tv_browser_prefs", MODE_PRIVATE)
        val keys = arrayOf("auto", "top", "side")
        val names = arrayOf("자동 (세로: 상단 / 가로: 왼쪽)", "항상 상단", "항상 왼쪽")
        val selected = keys.indexOf(prefs.getString("tablet_layout", "auto").orEmpty()).coerceAtLeast(0)
        val dialog = AlertDialog.Builder(this).setTitle("태블릿 메뉴 배치")
            .setSingleChoiceItems(names, selected) { dialog, which ->
                prefs.edit().putString("tablet_layout", keys[which]).apply()
                dialog.dismiss()
                syncTabletLayout()
            }
            .setNeutralButton("기타 설정") { _, _ -> showTvSettings() }
            .setNegativeButton("닫기", null)
            .show()
        styleSettingsList(dialog)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        syncFullscreenBars()
        if (isTabletDevice) syncTabletLayout(newConfig)
    }

    private fun syncTabletLayout(config: Configuration = resources.configuration) {
        if (!isTabletDevice || isExpandedFullscreen || customView != null || isFinishing || isDestroyed) return
        val rail = tabletRail ?: return
        val next = desiredTabletSide(config)
        rail.layoutParams = rail.layoutParams.apply { width = tabletRailWidth(config) }
        if (tabletSide == next) {
            updatePhoneChrome()
            return
        }
        val generation = ++tabletLayoutGeneration
        val wv = webView
        val expectedPage = currentMainUrl
        // 목록에서는 현재 보이는 포스터를 기억하여 레이아웃을 바꾼 후 다시 표시한다.
        fun applyLayout() {
            if (generation != tabletLayoutGeneration || isExpandedFullscreen || customView != null || isFinishing || isDestroyed) return
            if (next != desiredTabletSide()) return
            if (tabletSide && !next) endRemoteSearchInput(hideKeyboard = true)
            tabletSide = next
            webView?.let { registerEarlyStyle(it) }
            tvSearchOpen = false
            updatePhoneChrome()
            clockHandler.removeCallbacks(clockTick)
            if (tabletSide && foregroundActive) clockTick.run()
            wv?.post {
                if (generation != tabletLayoutGeneration || expectedPage != currentMainUrl) return@post
                val js = """
                    (function(){
                        var root=document.documentElement;
                        if(!root) return;
                        root.classList.toggle('tvzoa-tablet-side', $next);
                        root.classList.toggle('tvzoa-phone', !$next);
                        var anchor=window.__tvzoaTabletAnchor;
                        window.__tvzoaTabletAnchor=null;
                        if(!anchor || location.pathname.indexOf('play.php')!==-1) return;
                        requestAnimationFrame(function(){requestAnimationFrame(function(){
                            var a=Array.from(document.querySelectorAll('a.card-img-wrap[href*="play.php"]')).find(function(el){return el.href===anchor.href;});
                            if(a) window.scrollTo(0,Math.max(0,window.scrollY+a.getBoundingClientRect().top-anchor.top));
                        });});
                    })();
                """.trimIndent()
                wv.evaluateJavascript(js, null)
            }
        }
        if (wv == null || currentMainPageIsPlayer) applyLayout()
        else wv.evaluateJavascript("""
            (function(){
                var a=Array.from(document.querySelectorAll('a.card-img-wrap[href*="play.php"]')).find(function(el){
                    var r=el.getBoundingClientRect();return r.width>0&&r.height>0&&r.bottom>0&&r.top<window.innerHeight;
                });
                window.__tvzoaTabletAnchor=a?{href:a.href,top:a.getBoundingClientRect().top}:null;
            })();
        """.trimIndent()) { applyLayout() }
    }

    private fun isHomeListUrl(url: String?, firstPageOnly: Boolean = false): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(url)
            if (!isCurrentSite(uri) || uri.path.orEmpty() !in listOf("", "/", "/index.php", "/detail.php")) return false
            val allowed = setOf("page", "p", "paged", "cat", "sort")
            if (uri.getQueryParameter("sort").orEmpty() !in listOf("", "latest", "new", "newest", "recent", "date", "desc")) return false
            if (uri.queryParameterNames.any { it !in allowed && !uri.getQueryParameter(it).isNullOrBlank() }) return false
            val cat = uri.getQueryParameter("cat").orEmpty()
            if (cat.isNotBlank() && cat != "all") return false
            val page = listOf("page", "p", "paged").mapNotNull { uri.getQueryParameter(it)?.toIntOrNull() }.firstOrNull() ?: 1
            !firstPageOnly || page == 1
        } catch (_: Exception) { false }
    }

    private fun updatePhoneChrome() {
        val showList = !currentMainPageIsPlayer && !isExpandedFullscreen && customView == null
        val side = isTabletDevice && tabletSide
        tabletRail?.visibility = if (showList && side) View.VISIBLE else View.GONE
        topMenuBar.visibility = if (showList && !side) View.VISIBLE else View.GONE
        topSearchBar.visibility = if (showList && (!side || tvSearchOpen)) View.VISIBLE else View.GONE
        phoneHistoryRow?.visibility = if (showList && !side && isHomeListUrl(currentMainUrl)) View.VISIBLE else View.GONE
    }

    private fun scrollListToTop() {
        val wv = webView ?: return
        wv.scrollTo(0, 0)
        wv.evaluateJavascript("window.scrollTo(0,0);", null)
    }

    private fun navigateHome() {
        highlightMenu(btnMenuAll)
        if (connectionRecoveryView != null) {
            loadSitePage(getSavedUrl())
            return
        }
        if (isHomeListUrl(webView?.url, firstPageOnly = true)) {
            if (isTvDevice()) {
                tvSearchOpen = false
                topSearchBar.visibility = View.GONE
                pendingPosterFocus = true
                posterFocusGeneration++
                focusCategoryPoster(posterFocusGeneration)
            } else {
                if (isTabletDevice && tabletSide) tvSearchOpen = false
                updatePhoneChrome()
                scrollListToTop()
            }
        } else navigateCategory(buildCategoryUrl(null))
    }

    // TV 전용: 기존 메뉴/검색/콘텐츠 뷰를 재배치한다.
    private fun setupTvSidebar() {
        val contentChildren = (0 until mainContainer.childCount)
            .map { mainContainer.getChildAt(it) }.filter { it !== topMenuBar }
        mainContainer.removeAllViews()
        mainContainer.orientation = LinearLayout.HORIZONTAL

        topMenuBar.removeAllViews()
        btnMenuAll.text = "홈"
        topMenuBar.orientation = LinearLayout.VERTICAL
        topMenuBar.gravity = Gravity.TOP
        topMenuBar.setBackgroundColor(Color.parseColor("#151922"))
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
                showRemoteSearchKeyboard()
            }
        }
        tvSearchMenu = searchMenu
        topMenuBar.addView(createSidebarClock(), LinearLayout.LayoutParams(-1, -2))
        addSidebarDivider(topMenuBar)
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
        val history = utility("시청기록") { showWatchHistory() }
        val settings = utility("설정") { showTvSettings() }
        val exit = utility("앱 종료") { showExitDialog() }
        tvHistoryMenu = history
        tvSettingsMenu = settings
        tvExitMenu = exit
        val menus = listOf(searchMenu, btnMenuAll, btnMenuMovie, btnMenuDrama, btnMenuEnt, btnMenuDoc, history, exit, settings)
        for ((index, button) in menus.withIndex()) {
            button.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply {
                bottomMargin = dp(2)
            }
            button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            button.setPadding(dp(9), 0, dp(4), 0)
            styleSidebarButton(button, button.text.toString(), false)
            button.nextFocusUpId = menus[(index - 1).coerceAtLeast(0)].id
            button.nextFocusDownId = menus[(index + 1).coerceAtMost(menus.lastIndex)].id
            button.nextFocusLeftId = button.id
            button.nextFocusRightId = webViewContainer.id
            if (button == history) addSidebarDivider(topMenuBar)
            if (button == history || button == settings || button == exit) topMenuBar.addView(button) else railBody.addView(button)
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

    private fun addSidebarDivider(rail: LinearLayout) {
        rail.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#343A45"))
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(-1, dp(1)).apply {
            leftMargin = dp(5)
            rightMargin = dp(5)
            topMargin = dp(4)
            bottomMargin = dp(4)
        })
    }

    // Selected category and remote focus are deliberately distinct.
    private fun styleSidebarButton(button: Button, label: String, selected: Boolean) {
        val color = Color.parseColor(if (selected) "#FFD54F" else "#E0E4EA")
        button.setTextColor(color)
        button.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        button.textSize = 14f
        button.maxLines = 1
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            button.setAutoSizeTextTypeUniformWithConfiguration(11, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        } else if (isTabletDevice) button.textSize = 12f
        button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        button.setPadding(dp(5), 0, dp(3), 0)
        button.minWidth = 0
        button.minimumWidth = 0
        button.minHeight = 0
        button.minimumHeight = 0
        button.backgroundTintList = null
        button.background = createFocusDrawable(
            if (selected) Color.parseColor("#39352B") else Color.TRANSPARENT,
            Color.parseColor("#3A414D"), 6f
        )
        val icon = SidebarIcon(label, color).apply { setBounds(0, 0, dp(17), dp(17)) }
        button.setCompoundDrawablesRelative(icon, null, null, null)
        button.compoundDrawablePadding = dp(5)
    }

    private fun focusSidebar() {
        if (etSearch.remoteInputLocked) return
        pendingPosterFocus = false
        posterFocusGeneration++
        (selectedMenu ?: btnMenuAll).requestFocus()
    }

    private fun focusFullscreenControl() {
        if (playerControlBar.visibility != View.VISIBLE || isExpandedFullscreen || customView != null) return
        val wv = webView
        // 먼저 native 포커스를 확보한다. DOM 포커스를 먼저 지우면 리모컨 커서가 사라질 수 있다.
        if (btnVideoFullscreen.requestFocus()) {
            wv?.scrollTo(0, 0)
            wv?.evaluateJavascript("window.scrollTo(0,0);", null)
        } else {
            btnVideoFullscreen.post {
                if (playerControlBar.visibility == View.VISIBLE && !isExpandedFullscreen && customView == null &&
                    (currentFocus == null || currentFocus === wv)) btnVideoFullscreen.requestFocus()
            }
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

    // MTV-style keycaps are only a native display; no WebView, key routing or playback changes.
    private fun supportsFastRemoteSeek(): Boolean = isTvDevice() || (isTabletDevice && tabletSide)

    private fun remoteHelpRows(): LinearLayout {
        val gold = Color.parseColor("#E7B962")
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = false
            isClickable = false
        }
        val groups = listOf(
            "◀ ▶" to ("${FullscreenAction.SEEK_FORWARD.seconds}초 이동" +
                if (supportsFastRemoteSeek()) " · 길게: 빠른 탐색" else ""),
            "OK" to "재생/일시정지",
            "▼" to "배속 선택"
        )
        groups.forEachIndexed { index, group ->
            if (index > 0) line.addView(View(this).apply {
                setBackgroundColor(Color.parseColor("#777777"))
                isFocusable = false
            }, LinearLayout.LayoutParams(dp(1), dp(20)).apply {
                leftMargin = dp(7); rightMargin = dp(7)
            })
            // More width for the seek explanation; one row even on compact TV layouts.
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = false
            }
            cell.addView(TextView(this).apply {
                text = group.first
                setTextColor(gold)
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(2), dp(5), dp(2))
                background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(1), gold)
                    cornerRadius = dp(3).toFloat()
                }
                isFocusable = false
            }, LinearLayout.LayoutParams(-2, -2))
            cell.addView(androidx.appcompat.widget.AppCompatTextView(this).apply {
                text = group.second
                textSize = 15f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                setHorizontallyScrolling(false)
                ellipsize = android.text.TextUtils.TruncateAt.END
                androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                    this, 10, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                isFocusable = false
                setPadding(dp(5), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, dp(25), 1f))
            val weight = when (index) { 0 -> if (supportsFastRemoteSeek()) 2.2f else 1.2f; 1 -> 1.25f; else -> 1f }
            line.addView(cell, LinearLayout.LayoutParams(0, -2, weight))
        }
        return line
    }

    private fun hideMessageAndGuide() {
        playbackHud?.removeCallbacks(hideHud)
        playbackHud?.visibility = View.GONE
        remoteGuideHud?.removeCallbacks(hideRemoteGuide)
        remoteGuideGeneration++
        remoteGuideHud?.visibility = View.GONE
    }

    private fun showRemoteGuide(root: FrameLayout) {
        val hud = remoteGuideHud ?: LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(9), dp(16), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EB101010"))
                cornerRadius = dp(10).toFloat()
            }
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            remoteGuideStatus = TextView(this@MainActivity).apply {
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
            }
            addView(remoteGuideStatus, LinearLayout.LayoutParams(-1, -2))
            remoteGuideTimeline = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                val times = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    remoteGuideCurrent = TextView(this@MainActivity).apply {
                        textSize = 15f; setTextColor(Color.WHITE)
                    }
                    remoteGuideTotal = TextView(this@MainActivity).apply {
                        textSize = 15f; gravity = Gravity.END; setTextColor(Color.WHITE)
                    }
                    addView(remoteGuideCurrent, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(remoteGuideTotal, LinearLayout.LayoutParams(0, -2, 1f))
                }
                addView(times, LinearLayout.LayoutParams(-1, -2))
                remoteGuideProgress = ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 10000
                    progressTintList = ColorStateList.valueOf(Color.parseColor("#E7B962"))
                    progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#555555"))
                    isFocusable = false
                }
                addView(remoteGuideProgress, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(2) })
            }
            addView(remoteGuideTimeline, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            addView(remoteHelpRows(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            root.addView(this, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
            remoteGuideHud = this
        }
        val side = (root.width * 0.05f).toInt().coerceIn(dp(12), dp(48))
        (hud.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.leftMargin = side; it.rightMargin = side; it.bottomMargin = dp(26)
            hud.layoutParams = it
        }
        remoteGuideStatus?.text = "재생 상태 확인 중"
        remoteGuideCurrent?.text = "--:--"
        remoteGuideTotal?.text = "--:--"
        remoteGuideProgress?.progress = 0
        remoteGuideTimeline?.visibility = View.VISIBLE
        hud.removeCallbacks(hideRemoteGuide)
        hud.visibility = View.VISIBLE
        hud.bringToFront()
        hud.postDelayed(hideRemoteGuide, 4000L)
        val generation = ++remoteGuideGeneration
        // Read a snapshot once, not a timer or playback command. Even when inaccessible, the guide remains readable.
        videoCommand("return [v.currentTime,v.duration,v.paused?'PAUSE':'PLAY',v.playbackRate].join('|');") { reply ->
            if (generation != remoteGuideGeneration || hud.visibility != View.VISIBLE ||
                (!isExpandedFullscreen && customView == null) || speedDialogOpen) return@videoCommand
            val parts = reply.split("|")
            val at = parts.getOrNull(0)?.toDoubleOrNull()
            val duration = parts.getOrNull(1)?.toDoubleOrNull()
            val state = when (parts.getOrNull(2)) { "PLAY" -> "재생 중"; "PAUSE" -> "일시정지"; else -> null }
            val rate = parts.getOrNull(3)?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
            remoteGuideStatus?.text = if (state != null) state + (rate?.let { " · " + it.toString().removeSuffix(".0") + "×" } ?: "") else "상태 확인 불가"
            if (at != null && duration != null && at.isFinite() && duration.isFinite() && duration > 0) {
                remoteGuideCurrent?.text = playbackTime(at.coerceIn(0.0, duration))
                remoteGuideTotal?.text = playbackTime(duration)
                remoteGuideProgress?.progress = (at.coerceIn(0.0, duration) / duration * 10000).toInt()
                remoteGuideTimeline?.visibility = View.VISIBLE
            }
        }
    }

    private fun showFullscreenEntryGuide() {
        // 레이아웃 변경 후에도 전체화면인 경우에만 안내를 표시한다.
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return
        root.post {
            if (!isExpandedFullscreen && customView == null) return@post
            if (speedDialogOpen) return@post
            if (supportsFastRemoteSeek() || resources.configuration.navigation == Configuration.NAVIGATION_DPAD) showPlaybackHud(guideOnly = true)
            else showPlaybackHud("전체화면 · 뒤로가기: 일반화면")
        }
    }

    private fun showPlaybackHud(message: String? = null, guideOnly: Boolean = false) {
        val root = findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        val fullscreen = isExpandedFullscreen || customView != null
        if (guideOnly && !fullscreen) return
        if (!guideOnly && message == null) return
        seekHandler.removeCallbacks(hideSeekHud)
        seekHud?.visibility = View.GONE
        hideMessageAndGuide()
        if (guideOnly) { showRemoteGuide(root); return }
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
        hud.text = message ?: return
        hud.maxWidth = (root.width - dp(32)).takeIf { it > dp(160) }
            ?: (resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(160))
        hud.removeCallbacks(hideHud)
        hud.visibility = View.VISIBLE
        hud.bringToFront()
        hud.postDelayed(hideHud, 1800L)
    }

    private fun hidePlaybackHud() {
        hideMessageAndGuide()
        seekHandler.removeCallbacks(hideSeekHud)
        seekHud?.visibility = View.GONE
    }

    private fun playbackTime(seconds: Double): String {
        val n = seconds.toLong().coerceAtLeast(0)
        return if (n >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", n/3600, n/60%60, n%60)
        else String.format(java.util.Locale.US, "%02d:%02d", n/60, n%60)
    }

    private fun showSeekHud(reply: String, generation: Int) {
        if (generation != tvSeekGeneration || (!isExpandedFullscreen && customView == null) || speedDialogOpen || !foregroundActive) return
        val values = reply.split("|")
        val at = values.getOrNull(0)?.toDoubleOrNull()
        val duration = values.getOrNull(1)?.toDoubleOrNull()
        if (at == null || duration == null || !at.isFinite() || !duration.isFinite() || duration <= 0) {
            showPlaybackHud("이 플레이어에서 탐색할 수 없습니다.")
            return
        }
        val root = findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        hideMessageAndGuide()
        val hud = seekHud ?: LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(9), dp(16), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EB101010"))
                cornerRadius = dp(10).toFloat()
            }
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            seekHudTime = TextView(this@MainActivity).apply {
                gravity = Gravity.CENTER
                textSize = 18f
                setTextColor(Color.WHITE)
            }
            addView(seekHudTime, LinearLayout.LayoutParams(-1, -2))
            seekHudBar = ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 10000
                progressTintList = ColorStateList.valueOf(Color.parseColor("#E7B962"))
                progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#555555"))
                isFocusable = false
            }
            addView(seekHudBar, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(4); bottomMargin = dp(4) })
            addView(remoteHelpRows(), LinearLayout.LayoutParams(-1, -2))
            root.addView(this, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                leftMargin = dp(36); rightMargin = dp(36); bottomMargin = dp(24)
            })
            seekHud = this
        }
        seekHudTime?.text = playbackTime(at) + "  /  " + playbackTime(duration) +
            if (tvSeekKey != 0) "    이동 위치" else ""
        seekHudBar?.progress = (at.coerceIn(0.0, duration) / duration * 10000).toInt()
        seekHandler.removeCallbacks(hideSeekHud)
        hud.visibility = View.VISIBLE
        hud.bringToFront()
        seekHandler.postDelayed(hideSeekHud, 3800L)
    }

    // TV의 연속 탐색은 목표만 갱신한다. 키를 놓을 때 한 번 실제 seek를 실행한다.
    private fun previewTvSeek(key: Int, delta: Int, newGesture: Boolean) {
        if (newGesture || tvSeekKey != key) {
            if (tvSeekKey != 0) commitTvSeek()
            tvSeekGeneration++
            tvSeekKey = key
        }
        val generation = tvSeekGeneration
        val command = """
            var state=window.__tvzoaSeek;
            if (!isFinite(v.duration) || v.duration<=0 || !v.seekable || !v.seekable.length) return 'UNAVAILABLE';
            if(!state || state.id!==$generation || state.v!==v) state={id:$generation,v:v,target:v.currentTime};
            var wanted=Math.max(0,Math.min(v.duration,state.target+$delta)), best=null, dist=Infinity;
            for(var i=0;i<v.seekable.length;i++){
                var t=Math.max(v.seekable.start(i),Math.min(v.seekable.end(i),wanted));
                if(Math.abs(t-wanted)<dist){best=t;dist=Math.abs(t-wanted);}
            }
            if(best===null) return 'UNAVAILABLE';
            state.target=best;window.__tvzoaSeek=state;
            return String(best)+'|'+String(v.duration);
        """.trimIndent()
        videoCommand(command) { reply -> showSeekHud(reply, generation) }
    }

    private fun commitTvSeek() {
        seekHandler.removeCallbacks(commitSeekTimeout)
        if (tvSeekKey == 0) return
        tvSeekKey = 0
        val generation = tvSeekGeneration
        val command = """
            var state=window.__tvzoaSeek;
            if(!state || state.id!==$generation || state.v!==v) return 'UNAVAILABLE';
            window.__tvzoaSeek=null;
            if(!isFinite(v.duration) || v.duration<=0 || !v.seekable || !v.seekable.length) return 'UNAVAILABLE';
            var wanted=Math.max(0,Math.min(v.duration,state.target)), best=null, dist=Infinity;
            for(var i=0;i<v.seekable.length;i++){
                var t=Math.max(v.seekable.start(i),Math.min(v.seekable.end(i),wanted));
                if(Math.abs(t-wanted)<dist){best=t;dist=Math.abs(t-wanted);}
            }
            if(best===null) return 'UNAVAILABLE';
            v.currentTime=best;
            return String(best)+'|'+String(v.duration);
        """.trimIndent()
        videoCommand(command) { reply -> showSeekHud(reply, generation) }
    }

    private fun cancelTvSeek() {
        seekHandler.removeCallbacks(commitSeekTimeout)
        tvSeekKey = 0
        tvSeekGeneration++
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
            if (!isTvDevice()) btn.background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#333333"), 6f)
        }
        etSearch.background = createFocusDrawable(Color.parseColor("#2E2E2E"), Color.parseColor("#3C3C3C"), 6f)
        btnClearSearch.background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#383838"), 6f)
        btnSearch.background = createFocusDrawable(Color.parseColor("#2E7D32"), Color.parseColor("#388E3C"), 6f)
        btnVideoPlayPause.background = createFocusDrawable(Color.parseColor("#263238"), Color.parseColor("#37474F"), 6f)
        btnVideoFullscreen.background = createFocusDrawable(Color.parseColor("#263238"), Color.parseColor("#37474F"), 6f)
    }

    private fun showErrorOnScreen(message: String) {
        showConnectionRecovery("브라우저를 시작하지 못했습니다. 다시 연결해 주세요.")
    }

    private fun clearConnectionRecovery() {
        connectionRecoveryView?.let { webViewContainer.removeView(it) }
        connectionRecoveryView = null
        webView?.visibility = View.VISIBLE
    }

    // Native controls: no DOM, JavaScript, or successfully loaded website required.
    private fun showConnectionRecovery(message: String) {
        if (isFinishing || isDestroyed || connectionRecoveryView != null) return
        addressCheckPending = false
        bridgePageToken = null
        pendingPosterFocus = false
        posterFocusGeneration++
        endListGate(pageGeneration)
        pageGeneration++
        cleanInFlightGeneration = -1L
        listReadyGeneration = -1L
        endRemoteSearchInput(hideKeyboard = true)
        tvSearchOpen = false
        currentMainPageIsPlayer = false
        if (customView != null) exitNativeCustomView(false)
        else if (isExpandedFullscreen) exitExpandedFullscreen(false)
        updatePlayerBarVisibility(false)
        updateScreenAwake()
        if (::topProgressBar.isInitialized) topProgressBar.visibility = View.GONE
        webView?.visibility = View.INVISIBLE

        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.parseColor("#121212"))
            isFocusable = false
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(20), dp(24), dp(20))
        }
        panel.addView(TextView(this).apply {
            text = "사이트에 연결할 수 없습니다"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(-1, -2))
        panel.addView(TextView(this).apply {
            text = message + "\n\n현재 주소: " + getSavedUrl()
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#CCCCCC"))
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(12) })
        fun addAction(label: String, action: () -> Unit): Button {
            val button = Button(this).apply {
                id = View.generateViewId()
                text = label
                textSize = 16f
                isFocusable = true
                isFocusableInTouchMode = true
                setTextColor(Color.WHITE)
                background = createFocusDrawable(Color.parseColor("#29333B"), Color.parseColor("#404952"))
                setOnClickListener { action() }
            }
            panel.addView(button, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
            return button
        }
        val retry = addAction("다시 연결") {
            if (webView == null || webView?.parent !== webViewContainer) recreate()
            else loadSitePage(getSavedUrl())
        }
        val change = addAction("사이트 주소 변경") { showUrlDialog() }
        val settings = addAction("설정 / 앱 업데이트") { showTvSettings() }
        val buttons = listOf(retry, change, settings)
        for ((i, button) in buttons.withIndex()) {
            button.nextFocusUpId = buttons[(i - 1).coerceAtLeast(0)].id
            button.nextFocusDownId = buttons[(i + 1).coerceAtMost(buttons.lastIndex)].id
            button.nextFocusLeftId = button.id
            button.nextFocusRightId = button.id
        }
        scroll.addView(panel, FrameLayout.LayoutParams(-1, -1))
        connectionRecoveryView = scroll
        webViewContainer.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        webView?.stopLoading()
        if (remoteSearchMode()) retry.requestFocus()
    }

    private fun getSavedUrl(): String = pendingSiteUrl ?: storedSiteUrl()

    private fun storedSiteUrl(): String {
        val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
        return prefs.getString("home_url", defaultUrl) ?: defaultUrl
    }

    // 사용자 입력은 HTTPS만 허용한다. 기존 버전에서 보존된 HTTP 링크만
    // HTTPS로 옮기며, 실패 시 HTTP로 재시도하지 않는다.
    private fun normalizeHttpsUrl(raw: String, upgradeLegacy: Boolean = false): String? {
        return try {
            val input = raw.trim()
            if (input.isEmpty()) return null
            val text = if (input.contains("://")) input else "https://$input"
            val parsed = java.net.URI(text)
            val scheme = parsed.scheme?.lowercase() ?: return null
            if (scheme != "https" && !(upgradeLegacy && scheme == "http")) return null
            val host = parsed.host ?: return null
            if (host.isBlank() || parsed.rawUserInfo != null ||
                parsed.port == 0 || parsed.port > 65535 || parsed.isOpaque) return null
            if (scheme == "https") return parsed.toASCIIString().replaceFirst(Regex("^https:", RegexOption.IGNORE_CASE), "https:")
            // HTTP의 기본 포트(80)는 HTTPS 기본 포트로 변경한다.
            val authority = host + if (parsed.port > 0 && parsed.port != 80) ":${parsed.port}" else ""
            Uri.parse(text).buildUpon().scheme("https").encodedAuthority(authority).build().toString()
        } catch (_: Exception) { null }
    }

    private fun restoreHttpsSitePreference() {
        val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("home_url", null) ?: return
        val secure = normalizeHttpsUrl(raw, upgradeLegacy = true) ?: defaultUrl
        if (raw != secure) prefs.edit().putString("home_url", secure).remove("search_form_info").apply()
    }

    private fun saveUrl(url: String): Boolean {
        val formatted = normalizeHttpsUrl(url) ?: return false
        val previous = Uri.parse(getSavedUrl())
        val next = Uri.parse(formatted)
        val editor = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("home_url", formatted)
        if (previous.scheme != next.scheme || previous.authority != next.authority) {
            editor.remove("search_form_info")
        }
        editor.apply()
        if (previous.scheme != next.scheme || previous.authority != next.authority) {
            bridgePageToken = null
            webView?.let {
                registerSecureBridgeListener(it)
                registerEarlyStyle(it)
            }
        }
        return true
    }

    private fun isCurrentSite(uri: Uri): Boolean {
        val home = Uri.parse(getSavedUrl())
        val homeHost = home.host?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.userInfo == null &&
            (if (uri.port == -1) 443 else uri.port) == (if (home.port == -1) 443 else home.port) &&
            (host == homeHost || host.endsWith(".$homeHost"))
    }

    private fun loadSitePage(url: String) {
        if (!isCurrentSite(Uri.parse(url))) {
            Toast.makeText(this, "허용되지 않은 사이트 주소입니다. HTTPS 주소를 확인하세요.", Toast.LENGTH_SHORT).show()
            return
        }
        // 주소 감지는 앱 시작 및 앱의 목록 메뉴 이동에 한정한다.
        clearConnectionRecovery()
        addressCheckPending = pendingSiteUrl == null
        if (isTvDevice() || (isTabletDevice && tabletSide)) {
            endRemoteSearchInput(hideKeyboard = true)
            tvSearchOpen = false
            topSearchBar.visibility = View.GONE
        }
        webView?.loadUrl(url)
    }

    private fun migrationOrigin(uri: Uri): String? {
        val host = uri.host?.lowercase() ?: return null
        val path = uri.path.orEmpty()
        val scheme = uri.scheme?.lowercase() ?: return null
        // Treat HTTP Location as address data only. Never request its cleartext URL.
        if (scheme !in listOf("http", "https") || uri.userInfo != null ||
            (uri.port != -1 && uri.port != (if (scheme == "http") 80 else 443)) ||
            !host.matches(Regex("[a-z0-9.-]+\\.[a-z]{2,}")) ||
            host.contains("..") || isBlockedAdRequest(uri) ||
            (path.isNotEmpty() && path != "/" && path != "/detail.php" && path != "/index.php")) return null
        return Uri.Builder().scheme("https").authority(host).path("/").build().toString()
    }

    private fun trySiteAddress(newUrl: String) {
        val secure = normalizeHttpsUrl(newUrl) ?: return
        pendingSiteUrl = secure
        bridgePageToken = null
        // Bind both native message transports and document-start styling to the candidate.
        webView?.let {
            registerSecureBridgeListener(it)
            registerEarlyStyle(it)
        }
        if (webView == null || webView?.parent !== webViewContainer) {
            // No usable WebView exists. Keep an explicitly entered secure address for restart.
            pendingSiteUrl = null
            saveUrl(secure)
            recreate()
            return
        }
        loadSitePage(secure)
    }

    private fun commitSiteAddress() {
        val candidate = pendingSiteUrl ?: return
        val prefs = getSharedPreferences("tv_browser_prefs", Context.MODE_PRIVATE)
        val previous = Uri.parse(storedSiteUrl())
        val next = Uri.parse(candidate)
        val editor = prefs.edit().putString("home_url", candidate)
        if (secureBridgeOrigin(previous) != secureBridgeOrigin(next)) editor.remove("search_form_info")
        editor.apply()
        pendingSiteUrl = null
        Toast.makeText(this, "HTTPS 사이트 주소가 저장되었습니다.", Toast.LENGTH_SHORT).show()
    }

    private fun requestAddressChange(newOrigin: String) {
        if (addressChangePromptOpen || isFinishing || isDestroyed) return
        addressCheckPending = false
        addressChangePromptOpen = true
        AlertDialog.Builder(this)
            .setTitle("사이트 주소 변경 감지")
            .setMessage("서버가 다른 사이트 주소로 이동을 요청했습니다.\n\n$newOrigin\n\n신뢰하는 주소라면 HTTPS로 연결하고, 연결이 성공한 뒤 저장합니다.")
            .setPositiveButton("HTTPS로 연결") { _, _ ->
                trySiteAddress(newOrigin)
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
            if (isTvDevice()) styleSidebarButton(btn, btn.text.toString(), btn == selected)
            tabletMenuButtons[btn]?.let { copy -> styleSidebarButton(copy, copy.text.toString(), btn == selected) }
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
        if (connectionRecoveryView != null) {
            loadSitePage(url)
            return
        }
        if (!isTvDevice()) {
            if (webView?.url == url) {
                if (isTabletDevice && tabletSide) { tvSearchOpen = false; updatePhoneChrome() }
                scrollListToTop()
            } else { phoneListTopPending = true; loadSitePage(url) }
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

    private fun focusCategoryPoster(generation: Int, attempt: Int = 0, onFinished: (() -> Unit)? = null) {
        val wv = webView ?: run { onFinished?.invoke(); return }
        if (etSearch.remoteInputLocked || !pendingPosterFocus || generation != posterFocusGeneration || currentMainPageIsPlayer) {
            onFinished?.invoke()
            return
        }
        if (attempt == 0) wv.requestFocus()
        focusFirstVisibleItemInWebView(true) { ok ->
            if (generation != posterFocusGeneration || !pendingPosterFocus) {
                onFinished?.invoke()
                return@focusFirstVisibleItemInWebView
            }
            if (ok || attempt >= 3) {
                pendingPosterFocus = false
                if (!ok) {
                    if (tvSearchOpen && topSearchBar.visibility == View.VISIBLE) etSearch.requestFocus()
                    else focusSidebar()
                }
                onFinished?.invoke()
            } else wv.postDelayed({ focusCategoryPoster(generation, attempt + 1, onFinished) }, 150L)
        }
    }

    // 화면을 재로딩하지 않고, 모든 기기의 목록 첫 정리 프레임만 원본 화면 위에서 가린다.
    // WebView 자체는 계속 표시/로딩되므로 이미지를 기다리거나 캐시를 변경하지 않는다.
    private fun beginListGate(generation: Long) {
        val gate = listGate ?: View(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            webViewContainer.addView(this, FrameLayout.LayoutParams(-1, -1))
            listGate = this
        }
        gate.visibility = View.VISIBLE
        gate.bringToFront()
        topProgressBar.bringToFront()
        listGateTimeout?.let { gate.removeCallbacks(it) }
        val timeout = Runnable { endListGate(generation) }
        listGateTimeout = timeout
        gate.postDelayed(timeout, 6000L)
    }

    private fun endListGate(generation: Long) {
        if (generation != pageGeneration) return
        val gate = listGate ?: return
        listGateTimeout?.let { gate.removeCallbacks(it) }
        listGateTimeout = null
        gate.visibility = View.GONE
    }

    private fun revealCleanList(wv: WebView, generation: Long) {
        if (generation != pageGeneration || listGate?.visibility != View.VISIBLE) return
        // 최종 CSS/포커스를 반영한 다음 compositor 프레임에서 원본 화면 가림을 해제한다.
        try {
            wv.postVisualStateCallback(generation, object : WebView.VisualStateCallback() {
                override fun onComplete(requestId: Long) {
                    if (requestId == pageGeneration) endListGate(requestId)
                }
            })
        } catch (_: Exception) { endListGate(generation) }
    }

    private fun cleanVisiblePage(view: WebView?, url: String?) {
        val wv = view ?: return
        val generation = pageGeneration
        if (connectionRecoveryView != null || url != currentMainUrl || listReadyGeneration == generation || cleanInFlightGeneration == generation) return
        val listPage = !currentMainPageIsPlayer
        val mobileList = listPage && !isTvDevice()
        // onPageStarted에서만 가린다. 타임아웃 등으로 이미 표시한 목록을 다시 가리지 않는다.
        cleanInFlightGeneration = generation
        fun finish() {
            cleanInFlightGeneration = -1L
        }
        fun attempt(index: Int) {
            if (generation != pageGeneration || url != currentMainUrl) return
            fun retry() {
                if (index < 60) wv.postDelayed({ attempt(index + 1) }, 80L)
                else finish()
            }
            fun inject() {
                injectCleanerAndAdSkipper(wv) { ready ->
                    if (generation != pageGeneration || url != currentMainUrl) return@injectCleanerAndAdSkipper
                    if (!ready) { retry(); return@injectCleanerAndAdSkipper }
                    finish()
                    if (listReadyGeneration == generation) return@injectCleanerAndAdSkipper
                    listReadyGeneration = generation
                    if (currentMainPageIsPlayer) settleFirePlayerViewport()
                    if (!currentMainPageIsPlayer && isTvDevice() && pendingPosterFocus)
                        focusCategoryPoster(posterFocusGeneration, onFinished = { revealCleanList(wv, generation) })
                    else if (mobileList && phoneListTopPending) {
                        // 목록을 가린 상태에서 메뉴 이동 스크롤을 한 번만 정리한다.
                        // 이미 타임아웃으로 표시했다면 사용자가 이동한 화면을 뒤늦게 움직이지 않는다.
                        phoneListTopPending = false
                        if (listGate?.visibility == View.VISIBLE) {
                            wv.scrollTo(0, 0)
                            wv.evaluateJavascript("window.scrollTo(0,0);") {
                                if (generation == pageGeneration && url == currentMainUrl) revealCleanList(wv, generation)
                            }
                        } else revealCleanList(wv, generation)
                    } else revealCleanList(wv, generation)
                }
            }
            // 모든 기기에서 목록 HTML 파싱을 마친 뒤 첫 정리 프레임을 공개한다.
            // 큰 정리 스크립트를 반복 전송하거나 포스터 이미지 다운로드를 기다리지 않는다.
            if (listPage) {
                wv.evaluateJavascript("!!(document.body && document.readyState !== 'loading')") { ready ->
                    if (generation != pageGeneration || url != currentMainUrl) return@evaluateJavascript
                    if (ready == "true") inject() else retry()
                }
            } else inject()
        }
        attempt(0)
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
        btnMenuAll.setOnClickListener { navigateHome() }
        btnMenuAll.setOnLongClickListener {
            showUrlDialog()
            true
        }
    }

    // Only the remote search session owns focus. The IME receives D-pad events first;
    // the app handles only its unconsumed fallback events. No polling or keyboard replacement.
    private fun remoteSearchMode(): Boolean = isTvDevice() || (isTabletDevice && tabletSide)

    private fun beginRemoteSearchInput() {
        if (connectionRecoveryView != null || !remoteSearchMode() || topSearchBar.visibility != View.VISIBLE) return
        if (!etSearch.remoteInputLocked) {
            pendingPosterFocus = false
            posterFocusGeneration++
            remoteSearchImeSeen = ViewCompat.getRootWindowInsets(etSearch)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            etSearch.remoteInputLocked = true
            searchContainerFocusMode = webViewContainer.descendantFocusability
            webViewContainer.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        etSearch.requestFocus()
    }

    private fun endRemoteSearchInput(hideKeyboard: Boolean = false) {
        if (!::etSearch.isInitialized || !etSearch.remoteInputLocked) return
        etSearch.remoteInputLocked = false
        remoteSearchImeSeen = false
        searchContainerFocusMode?.let { webViewContainer.descendantFocusability = it }
        searchContainerFocusMode = null
        if (hideKeyboard) {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.hideSoftInputFromWindow(etSearch.windowToken, 0)
        }
    }

    private fun showRemoteSearchKeyboard() {
        beginRemoteSearchInput()
        etSearch.post {
            if (!etSearch.remoteInputLocked || !etSearch.hasFocus()) return@post
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val sent = imm?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT) == true
            if (!sent && !remoteSearchImeSeen &&
                ViewCompat.getRootWindowInsets(etSearch)?.isVisible(WindowInsetsCompat.Type.ime()) != true) {
                endRemoteSearchInput()
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (::etSearch.isInitialized && etSearch.remoteInputLocked && event.actionMasked == MotionEvent.ACTION_DOWN) {
            val bounds = android.graphics.Rect()
            if (!etSearch.getGlobalVisibleRect(bounds) || !bounds.contains(event.rawX.toInt(), event.rawY.toInt())) {
                endRemoteSearchInput(hideKeyboard = true)
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun setupTopSearch() {
        // Insets release the session on IME dismissal; pre-IME Back also covers older TV keyboards.
        etSearch.onRemoteBack = { endRemoteSearchInput(hideKeyboard = true) }
        if (isTvDevice() || isTabletDevice) {
            ViewCompat.setOnApplyWindowInsetsListener(mainContainer) { view, insets ->
                if (etSearch.remoteInputLocked) {
                    val visible = insets.isVisible(WindowInsetsCompat.Type.ime())
                    if (visible) remoteSearchImeSeen = true
                    else if (remoteSearchImeSeen) endRemoteSearchInput()
                }
                ViewCompat.onApplyWindowInsets(view, insets)
            }
            etSearch.setOnClickListener {
                if (remoteSearchMode() && topSearchBar.visibility == View.VISIBLE) showRemoteSearchKeyboard()
            }
        }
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
                if (remoteSearchMode()) showRemoteSearchKeyboard()
                else {
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
                }
                true
            } else {
                false
            }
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
        if (targetPage !in 1..totalPageNum || currentMainPageIsPlayer) return
        if (targetPage == currentPageNum) { scrollListToTop(); return }
        if (isTvDevice()) { pendingPosterFocus = true; posterFocusGeneration++ }
        else phoneListTopPending = true
        val js = """
            (function() {
                var target = $targetPage;
                var current = new URL(location.href), paramName = 'page';
                var links=Array.from(document.querySelectorAll('a[href]'));
                for(var i=0;i<links.length;i++) {
                    if(links[i].closest('.card,form,#tvzoa-bottom-pager')) continue;
                    try {
                        var u=new URL(links[i].getAttribute('href'),location.href);
                        if(u.origin!==current.origin) continue;
                        var aliases=['/','/index.php','/detail.php'];
                        if(u.pathname!==current.pathname && !(aliases.indexOf(u.pathname)!==-1 && aliases.indexOf(current.pathname)!==-1)) continue;
                        var sameFilters=['cat','q','keyword','search','stx','day','year','sort'].every(function(k){
                            return (u.searchParams.get(k)||'')===(current.searchParams.get(k)||'');
                        });
                        if(!sameFilters) continue;
                        var names=['page','p','paged'];
                        var param=names.find(function(name){return /^\d+$/.test(u.searchParams.get(name)||'');});
                        if(!param) continue;
                        paramName=param;
                        if(Number(u.searchParams.get(param))===target) {
                            location.href=u.toString();
                            return 'LINK';
                        }
                    } catch(e) {}
                }
                current.searchParams.set(paramName,String(target));
                location.href=current.toString();
                return 'URL';
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    private fun updatePaginationState(current: Int, total: Int) {
        runOnUiThread {
            currentPageNum = current.coerceAtLeast(1)
            totalPageNum = total.coerceAtLeast(1)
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
                return@runOnUiThread
            }
            val wasGone = playerControlBar.visibility != View.VISIBLE
            playerControlBar.visibility = if (visible) View.VISIBLE else View.GONE
            if (isTvDevice()) {
                topMenuBar.visibility = if (visible) View.GONE else View.VISIBLE
                topSearchBar.visibility = if (!visible && tvSearchOpen) View.VISIBLE else View.GONE
            } else updatePhoneChrome()
            if (visible) {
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
        val fire = isFireTv()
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
                if ($fire) {
                    document.documentElement.classList.add('tvzoa-fire-player');
                    // 고정 위치 영상이 이전 플레이어의 clip/transform에 갇히지 않게 한다.
                    for(var p=target.parentElement;p && p!==document.body;p=p.parentElement)
                        p.classList.add('tvzoa-fire-full-parent');
                    window.scrollTo(0,0);
                    if(window.__tvzoaFireResize) window.__tvzoaFireResize();
                }
                return 'EXPANDED';
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { raw ->
            val res = raw?.replace("\"", "") ?: ""
            if (res == "EXPANDED") {
                isExpandedFullscreen = true
                endListGate(pageGeneration)
                topMenuBar.visibility = View.GONE
                topSearchBar.visibility = View.GONE
                phoneHistoryRow?.visibility = View.GONE
                tabletRail?.visibility = View.GONE
                playerControlBar.visibility = View.GONE
                if (fire) wv.post { settleFirePlayerViewport() }
                if (!isTvDevice() && !isTabletDevice) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                syncFullscreenBars()
                updateScreenAwake()
                wv.requestFocus()
                showFullscreenEntryGuide()
            } else {
                Toast.makeText(this, "재생 중인 영상 플레이어를 찾지 못했습니다.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun exitExpandedFullscreen(restorePosition: Boolean = true) {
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
                document.querySelectorAll('.tvzoa-fire-full-parent').forEach(function(p){p.classList.remove('tvzoa-fire-full-parent');});
                if(window.__tvzoaFireResize) window.__tvzoaFireResize();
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
        cancelTvSeek()
        hidePlaybackHud()
        topMenuBar.visibility = View.GONE
        topSearchBar.visibility = View.GONE
        playerControlBar.visibility = if (currentMainPageIsPlayer) View.VISIBLE else View.GONE
        if (!isTvDevice()) updatePhoneChrome()
        if (isTabletDevice) syncTabletLayout()
        if (!isTvDevice() && !isTabletDevice) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        syncFullscreenBars()
        updateScreenAwake()
        wv.evaluateJavascript(js) {
            if (isFireTv()) wv.post { settleFirePlayerViewport() }
            if (restorePosition) {
                if (isTvDevice()) wv.post {
                    wv.scrollTo(0, 0)
                    if (currentMainPageIsPlayer) focusFullscreenControl()
                } else restorePhoneEpisodeLayout()
            }
        }
    }

    private fun exitNativeCustomView(restorePosition: Boolean = true) {
        if (customView == null) return
        cancelTvSeek()
        hidePlaybackHud()
        fullscreenContainer.removeView(customView)
        fullscreenContainer.visibility = View.GONE
        mainContainer.visibility = View.VISIBLE
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        callback?.onCustomViewHidden()
        // 웹 자체 전체화면과 앱 확장 전체화면이 겹쳤을 때 한번에 복구한다.
        if (isExpandedFullscreen) {
            exitExpandedFullscreen(restorePosition)
            return
        }
        if (!isTvDevice() && !isTabletDevice) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        syncFullscreenBars()
        updateScreenAwake()
        updatePlayerBarVisibility(currentMainPageIsPlayer)
        if (isFireTv()) webView?.post { settleFirePlayerViewport() }
        if (isTabletDevice) syncTabletLayout()
        if (restorePosition) {
            if (isTvDevice()) focusFullscreenControl()
            else restorePhoneEpisodeLayout()
        }
    }

    private fun restorePhoneEpisodeLayout() {
        val wv = webView ?: return
        if (isTvDevice() || !currentMainPageIsPlayer) return
        if (isTabletDevice && tabletSide) { wv.scrollTo(0, 0); return }
        val generation = ++phoneRestoreGeneration
        val expectedPage = currentMainUrl
        fun attempt(index: Int) {
            if (phoneRestoreGeneration != generation || expectedPage != currentMainUrl ||
                !currentMainPageIsPlayer || isExpandedFullscreen || customView != null) return
            if (!isTabletDevice && resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
                wv.width > wv.height && index < 5) {
                wv.postDelayed({ attempt(index + 1) }, 150L)
                return
            }
            val js = """
                (function(){
                    if(location.pathname.indexOf('play.php')===-1) return 'OTHER';
                    var d=document, root=d.documentElement;
                    root.classList.remove('tvzoa-expanded');
                    root.style.removeProperty('overflow');d.body.style.removeProperty('overflow');
                    if(d.fullscreenElement && d.exitFullscreen) {try {d.exitFullscreen().catch(function(){});} catch(e){}}
                    var box=d.querySelector('.mac-player-box');
                    var ep=d.querySelector('.mac-episode-grid');
                    if(!box || !ep) return 'WAIT';
                    var br=box.getBoundingClientRect(), er=ep.getBoundingClientRect();
                    var y=window.scrollY;
                    var top=Math.max(0,y+br.top-4);
                    // 세로 화면에서 영상과 회차 목록의 처음 부분을 함께 보이게 한다.
                    if(er.top-br.top+56>window.innerHeight) top=Math.max(top,y+er.top-Math.max(90,window.innerHeight*0.65));
                    window.scrollTo(0,top);
                    return 'OK';
                })();
            """.trimIndent()
            wv.evaluateJavascript(js) { result ->
                if (result != "\"OK\"" && index < 8) wv.postDelayed({ attempt(index + 1) }, 160L)
            }
        }
        wv.postDelayed({ attempt(0) }, 180L)
    }

    // Return to the most recent actual list, skipping intermediate episodes on every device.
    private fun backToWorkList(): Boolean {
        if (!currentMainPageIsPlayer) return false
        val wv = webView ?: return false
        val stack = wv.copyBackForwardList()
        for (i in stack.currentIndex - 1 downTo 0) {
            val item = stack.getItemAtIndex(i) ?: continue
            val uri = Uri.parse(item.url ?: continue)
            if (isCurrentSite(uri) && uri.path.orEmpty() in listOf("", "/", "/index.php", "/detail.php", "/search.php")) {
                wv.goBackOrForward(i - stack.currentIndex)
                return true
            }
        }
        loadSitePage(buildCategoryUrl(null))
        return true
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> exitNativeCustomView()
                    isExpandedFullscreen -> exitExpandedFullscreen()
                    etSearch.remoteInputLocked -> endRemoteSearchInput(hideKeyboard = true)
                    connectionRecoveryView != null -> showExitDialog()
                    (isTvDevice() || (isTabletDevice && tabletSide)) && tvSearchOpen && topSearchBar.visibility == View.VISIBLE -> {
                        tvSearchOpen = false
                        topSearchBar.visibility = View.GONE
                        if (isTvDevice()) focusSidebar() else updatePhoneChrome()
                    }
                    backToWorkList() -> Unit
                    isHomeListUrl(currentMainUrl ?: webView?.url, firstPageOnly = true) -> showExitDialog()
                    currentMainUrl == null && webView?.url == null -> showExitDialog()
                    else -> navigateHome()
                }
            }
        })
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN
        val fullscreen = customView != null || isExpandedFullscreen
        val onPlayer = fullscreen || playerControlBar.visibility == View.VISIBLE

        if (speedDialogOpen || connectionRecoveryView != null) return super.dispatchKeyEvent(event)
        if (!onPlayer && remoteSearchMode() && etSearch.remoteInputLocked &&
            key in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)) {
            // The IME did not consume this direction: never move app focus to posters or the rail.
            if (down && !etSearch.hasFocus()) etSearch.requestFocus()
            return true
        }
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
            if ((isTvDevice() || (isTabletDevice && tabletSide)) &&
                (action == FullscreenAction.SEEK_BACK || action == FullscreenAction.SEEK_FORWARD)) {
                if (down) {
                    if (event.repeatCount == 0) previewTvSeek(key, action.seconds, true)
                    else if (tvSeekKey != key || event.repeatCount % 3 == 0)
                        previewTvSeek(key, action.seconds * 3, tvSeekKey != key)
                    seekHandler.removeCallbacks(commitSeekTimeout)
                    seekHandler.postDelayed(commitSeekTimeout, 520L)
                } else if (event.action == KeyEvent.ACTION_UP && tvSeekKey == key) {
                    if (event.isCanceled) cancelTvSeek() else commitTvSeek()
                }
                return true
            }
            if (down && event.repeatCount == 0 && tvSeekKey != 0) commitTvSeek()
            if (down && event.repeatCount == 0) when (action) {
                FullscreenAction.TOGGLE -> togglePlayPauseOnPlayer()
                FullscreenAction.SEEK_BACK, FullscreenAction.SEEK_FORWARD -> seekVideo(action.seconds)
                FullscreenAction.GUIDE -> showPlaybackHud(guideOnly = true)
                FullscreenAction.SPEED -> showSpeedDialog()
                FullscreenAction.EXIT -> Unit // 뒤로가기는 ACTION_UP에서 처리
            }
            return true
        }
        if (remoteSearchMode() && down &&
            currentFocus in listOf<View?>(etSearch, btnClearSearch, btnSearch) && key == KeyEvent.KEYCODE_DPAD_DOWN) {
            webView?.requestFocus()
            focusFirstVisibleItemInWebView(preferFilter = true)
            return true
        }
        if (isTvDevice() && down) {
            val focused = currentFocus
            if ((focused === btnVideoFullscreen || focused === btnVideoPlayPause) &&
                key == KeyEvent.KEYCODE_DPAD_UP && playerControlBar.visibility == View.VISIBLE) {
                btnVideoFullscreen.requestFocus()
                return true
            }
            val rail: List<View?> = listOf(tvSearchMenu, btnMenuAll, btnMenuMovie, btnMenuDrama, btnMenuEnt, btnMenuDoc, tvHistoryMenu, tvExitMenu, tvSettingsMenu)
            if (focused in rail && key in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
                pendingPosterFocus = false
                posterFocusGeneration++
            }
            if (focused in rail && key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
            if (focused in listOf<View?>(btnVideoPlayPause, btnVideoFullscreen) && key == KeyEvent.KEYCODE_DPAD_DOWN) {
                webView?.requestFocus()
                focusFirstVisibleItemInWebView()
                return true
            }
            if (focused == etSearch && key == KeyEvent.KEYCODE_DPAD_LEFT &&
                topMenuBar.visibility == View.VISIBLE) {
                focusSidebar()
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

    private fun focusFirstVisibleItemInWebView(fromTop: Boolean = false, preferFilter: Boolean = false, onResult: ((Boolean) -> Unit)? = null) {
        if (connectionRecoveryView != null) { onResult?.invoke(false); return }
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
                var filter = $preferFilter && Array.from(document.querySelectorAll('form.filter-bar select, form.filter-bar button')).find(visible);
                var target = filter || items.find(function(el){return el.classList.contains('active');}) || items[0];
                if (!target && !$fromTop) target = Array.from(document.querySelectorAll('main a[href*="play.php"], main [data-page]')).find(visible);
                if (target) {
                    target.setAttribute('tabindex','0');
                    if (document.activeElement !== target) target.focus({preventScroll:true});
                    if (target.closest('.mac-ep-btn')) {
                        var panel=target.closest('.mac-info-box');
                        if (panel) {
                            var r=target.getBoundingClientRect(), p=panel.getBoundingClientRect();
                            if(r.top<p.top+4) panel.scrollTop+=r.top-p.top-4;
                            else if(r.bottom>p.bottom-4) panel.scrollTop+=r.bottom-p.bottom+4;
                        }
                        window.scrollTo(0,0);
                    } else if (!window.__tvzoaRevealPosterCard || !window.__tvzoaRevealPosterCard(target)) {
                        target.scrollIntoView({behavior:'auto',block:'nearest',inline:'nearest'});
                    }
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
        if (connectionRecoveryView != null) {
            Toast.makeText(this, "먼저 사이트를 다시 연결해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        val query = etSearch.text.toString().trim()
        if (query.isEmpty()) {
            Toast.makeText(this, "검색어를 입력하세요.", Toast.LENGTH_SHORT).show()
            return
        }

        endRemoteSearchInput()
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
                    if (isCurrentSite(Uri.parse(action))) {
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
            .setMessage("새 사이트 주소를 입력하세요. HTTP 주소도 HTTPS로 전환하여 연결하며, 실제 HTTP 통신은 차단됩니다.")
            .setView(input)
            .setPositiveButton("저장 및 이동") { _, _ ->
                val newUrl = input.text.toString().trim()
                if (newUrl.isNotEmpty()) {
                    val secure = normalizeHttpsUrl(newUrl, upgradeLegacy = true)
                    if (secure != null) trySiteAddress(secure)
                    else Toast.makeText(this, "올바른 사이트 주소를 입력하세요.", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun watchHistory(): org.json.JSONArray {
        val raw = getSharedPreferences("tv_browser_prefs", MODE_PRIVATE).getString("watch_history", "[]")
        return try {
            val stored = org.json.JSONArray(raw ?: "[]")
            val unique = org.json.JSONArray()
            val seen = mutableSetOf<String>()
            for (i in 0 until stored.length()) {
                val row = stored.optJSONObject(i) ?: continue
                val page = row.optString("page")
                if (page.isNotBlank() && seen.add(page)) unique.put(row)
                if (unique.length() == 10) break
            }
            unique
        } catch (_: Exception) { org.json.JSONArray() }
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
                if (row.optString("page") == page) continue
                if (next.length() >= 10) break
                next.put(row)
            }
            saveWatchHistory(next)
        } catch (_: Exception) {}
    }

    private fun openWatchEntry(row: JSONObject) {
        // 이전 시청기록의 HTTP 링크는 저장된 기록을 삭제하지 않고 HTTPS로만 재생한다.
        val secureLink = normalizeHttpsUrl(row.optString("page"), upgradeLegacy = true)
        if (secureLink == null) {
            Toast.makeText(this, "안전하지 않은 시청기록 주소입니다.", Toast.LENGTH_SHORT).show()
            return
        }
        var uri = Uri.parse(secureLink)
        if (!isCurrentSite(uri)) {
            val verified = verifiedSiteMigrations[uri.host?.lowercase()]
            if (verified == null || Uri.parse(getSavedUrl()).host != verified) {
                Toast.makeText(this, "현재 사이트 주소와 다른 기록입니다.", Toast.LENGTH_SHORT).show()
                return
            }
            val home = Uri.parse(getSavedUrl())
            uri = uri.buildUpon().scheme(home.scheme).authority(home.authority).build()
        }
        if (!isCurrentSite(uri) || uri.path?.contains("play.php") != true) return
        pendingHistoryEpisode = row.optString("episode").takeIf { it.isNotBlank() }
        pendingHistoryPage = uri.toString()
        webView?.loadUrl(uri.toString())
    }

    private fun showWatchHistory(focusIndex: Int = 0) {
        val entries = watchHistory()
        val tv = isTvDevice() || (isTabletDevice && tabletSide)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = false
            isFocusable = false
            addView(list)
        }
        // 헤더는 스크롤 밖에 배치해 10개 기록에서도 항상 보인다.
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(3), dp(5), dp(8))
        }
        val heading = TextView(this).apply {
            text = "시청기록 (" + entries.length() + "/10)"
            textSize = if (tv) 21f else 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
        }
        val clear = Button(this).apply {
            id = View.generateViewId()
            text = "전체 삭제"
            textSize = if (tv) 16f else 13f
            setTextColor(Color.WHITE)
            isEnabled = entries.length() > 0
            isFocusable = isEnabled
            minHeight = 0
            background = createFocusDrawable(Color.parseColor("#454545"), Color.parseColor("#665537"))
        }
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(clear, LinearLayout.LayoutParams(dp(if (tv) 116 else 92), dp(if (tv) 48 else 44)))
        body.addView(header, LinearLayout.LayoutParams(-1, -2))
        body.addView(scroll, LinearLayout.LayoutParams(-1,
            if (entries.length() > 3) (resources.displayMetrics.heightPixels * 0.52f).toInt() else -2))
        val dialog = AlertDialog.Builder(this)
            .setView(body).setNegativeButton("닫기", null).create()
        clear.setOnClickListener {
            // 확인 중 취소해도 기존 목록으로 돌아온다.
            dialog.dismiss()
            AlertDialog.Builder(this).setTitle("전체 기록을 삭제하시겠습니까?")
                .setNegativeButton("취소") { _, _ -> showWatchHistory(focusIndex) }
                .setPositiveButton("삭제") { _, _ ->
                    saveWatchHistory(org.json.JSONArray()); showWatchHistory()
                }
                .setOnCancelListener { showWatchHistory(focusIndex) }
                .show()
        }
        val format = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.KOREAN)
        val titles = mutableListOf<View>()
        val deletes = mutableListOf<View>()
        if (entries.length() == 0) list.addView(TextView(this).apply {
            text = "시청 기록이 없습니다."
            setTextColor(Color.parseColor("#E0E0E0"))
            setPadding(dp(8), dp(16), dp(8), dp(16))
        })
        for (i in 0 until entries.length()) {
            val item = entries.optJSONObject(i) ?: continue
            val title = item.optString("title")
            val ep = item.optString("episode")
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(5), dp(4), dp(5), dp(4))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#292929"))
                    setStroke(dp(1), Color.parseColor("#626262"))
                    cornerRadius = dp(8).toFloat()
                }
            }
            val main = LinearLayout(this).apply {
                id = View.generateViewId()
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(if (tv) 80 else 70)
                setPadding(dp(10), dp(8), dp(8), dp(8))
                isClickable = true
                isFocusable = true
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#3B382C"))
                setOnClickListener { dialog.dismiss(); openWatchEntry(item) }
                addView(TextView(this@MainActivity).apply {
                    text = title
                    textSize = if (tv) 19f else 16f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
                if (ep.isNotBlank() && !title.contains(ep)) addView(TextView(this@MainActivity).apply {
                    text = ep
                    textSize = if (tv) 16f else 14f
                    setTextColor(Color.parseColor("#E0E0E0"))
                })
                addView(TextView(this@MainActivity).apply {
                    text = format.format(java.util.Date(item.optLong("watchedAt")))
                    textSize = if (tv) 14f else 12f
                    setTextColor(Color.parseColor("#BDBDBD"))
                })
            }
            val delete = Button(this).apply {
                id = View.generateViewId()
                text = "삭제"
                textSize = if (tv) 16f else 13f
                setTextColor(Color.WHITE)
                background = createFocusDrawable(Color.parseColor("#454545"), Color.parseColor("#665537"))
                setOnClickListener {
                    dialog.dismiss()
                    AlertDialog.Builder(this@MainActivity).setTitle("시청기록 삭제")
                        .setMessage(title + " 기록을 삭제하시겠습니까?")
                        .setNegativeButton("취소") { _, _ -> showWatchHistory(i) }
                        .setPositiveButton("삭제") { _, _ ->
                            val updated = org.json.JSONArray()
                            val current = watchHistory()
                            for (j in 0 until current.length()) {
                                val old = current.optJSONObject(j) ?: continue
                                if (old.optString("page") != item.optString("page")) updated.put(old)
                            }
                            saveWatchHistory(updated)
                            showWatchHistory(i)
                        }.show()
                }
            }
            main.nextFocusRightId = delete.id
            delete.nextFocusLeftId = main.id
            titles.add(main)
            deletes.add(delete)
            row.addView(main, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(delete, LinearLayout.LayoutParams(dp(if (tv) 100 else 72), dp(if (tv) 52 else 44)))
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
        }
        dialog.show()
        val close = dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)
        if (isTvDevice() || (isTabletDevice && tabletSide && resources.configuration.navigation == Configuration.NAVIGATION_DPAD)) {
            if (close.id == View.NO_ID) close.id = View.generateViewId()
            close.background = createFocusDrawable(Color.TRANSPARENT, Color.parseColor("#3B382C"))
            for (i in titles.indices) {
                titles[i].nextFocusUpId = titles.getOrNull(i-1)?.id ?: clear.id
                deletes[i].nextFocusUpId = deletes.getOrNull(i-1)?.id ?: clear.id
                titles[i].nextFocusDownId = titles.getOrNull(i+1)?.id ?: close.id
                deletes[i].nextFocusDownId = deletes.getOrNull(i+1)?.id ?: close.id
            }
            if (titles.isNotEmpty()) {
                close.nextFocusUpId = titles.last().id
                clear.nextFocusUpId = clear.id
                clear.nextFocusDownId = titles.first().id
                clear.nextFocusLeftId = clear.id
                clear.nextFocusRightId = clear.id
                val selected = titles[focusIndex.coerceIn(0, titles.lastIndex)]
                selected.requestFocus()
                selected.post { scroll.smoothScrollTo(0, (selected.parent as View).top) }
            } else close.requestFocus()
        }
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

    private fun showAppUpdateDialog() {
        if (isFinishing || isDestroyed || updateDialog?.isShowing == true) return
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(12))
        }
        fun line(label: String) = TextView(this).apply {
            text = label
            textSize = 16f
            setPadding(0, dp(8), 0, dp(8))
            body.addView(this)
        }
        line("현재 버전  " + version)
        val latest = line("최신 버전  확인 전")
        var selected: TvzoaUpdater.Release? = null
        fun action(label: String) = Button(this).apply {
            text = label
            textSize = 16f
            setTextColor(Color.WHITE)
            backgroundTintList = null
            background = createFocusDrawable(Color.parseColor("#29333B"), Color.parseColor("#404952"))
            layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) }
        }
        val check = action("최신 버전 확인")
        val install = action("앱 업데이트").apply { visibility = View.GONE }
        body.addView(check)
        body.addView(install)
        val dialog = AlertDialog.Builder(this).setTitle("앱 업데이트")
            .setView(body).setNegativeButton("닫기", null).create()
        updateDialog = dialog
        dialog.setOnDismissListener { if (updateDialog === dialog) updateDialog = null }
        check.setOnClickListener {
            latest.text = "최신 버전  확인 중…"
            install.visibility = View.GONE
            selected = null
            appUpdater.value.check { result ->
                if (updateDialog === dialog && dialog.isShowing && !isFinishing && !isDestroyed) {
                    latest.text = result.message
                    selected = result.release
                    install.visibility = if (selected != null) View.VISIBLE else View.GONE
                }
            }
        }
        install.setOnClickListener { selected?.let { appUpdater.value.confirmDownload(it) } }
        dialog.setOnShowListener { check.requestFocus() }
        dialog.show()
    }

    private fun showTvSettings() {
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
        val dialog = AlertDialog.Builder(this).setTitle("설정")
            .setItems(arrayOf("앱 업데이트 · " + version, "날짜 및 시간", "사이트 주소 변경", "캐시 지우기", "앱 정보 · " + version)) { _, index ->
                when (index) {
                    0 -> showAppUpdateDialog()
                    1 -> showClockSettings()
                    2 -> showUrlDialog()
                    3 -> AlertDialog.Builder(this).setTitle("캐시 지우기")
                        .setMessage("임시 파일만 삭제합니다. 시청 기록은 유지됩니다.")
                        .setNegativeButton("취소", null)
                        .setPositiveButton("삭제") { _, _ ->
                            webView?.clearCache(true)
                            Toast.makeText(this, "캐시를 지웠습니다.", Toast.LENGTH_SHORT).show()
                        }.show()
                    4 -> AlertDialog.Builder(this).setTitle("TVZOA")
                        .setMessage("버전 " + version + "\n현재 사이트: " + getSavedUrl())
                        .setPositiveButton("확인", null).show()
                }
            }.setNegativeButton("닫기", null).show()
        styleSettingsList(dialog)
    }

    // Exact HTTPS origin comparison, with default ports normalized.
    private fun secureBridgeOrigin(uri: Uri): String? {
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.userInfo != null) return null
        val host = uri.host?.lowercase() ?: return null
        if (host.isBlank() || uri.port == 0 || uri.port > 65535) return null
        val authority = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        return "https://" + authority + if (uri.port == -1 || uri.port == 443) "" else ":${uri.port}"
    }

    private fun removeSecureBridgeListener(wv: WebView) {
        if (bridgeListenerRegistered) {
            try { WebViewCompat.removeWebMessageListener(wv, secureMessageName) } catch (_: Exception) {}
        }
        bridgeListenerRegistered = false
        bridgeOriginKey = null
    }

    private fun registerSecureBridgeListener(wv: WebView) {
        val home = Uri.parse(getSavedUrl())
        val origin = secureBridgeOrigin(home)
        if (bridgeListenerRegistered && bridgeOriginKey == origin) return
        removeSecureBridgeListener(wv)
        if (origin == null || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        val origins = mutableSetOf(origin)
        val host = home.host?.lowercase().orEmpty()
        // Keep already-supported site subdomains, not unrelated external origins.
        if (host.matches(Regex("[a-z0-9.-]+\\.[a-z]{2,}")) && !host.contains("..")) {
            val port = if (home.port == -1 || home.port == 443) "" else ":${home.port}"
            origins.add("https://*.$host$port")
        }
        try {
            WebViewCompat.addWebMessageListener(wv, secureMessageName, origins) { view, message, source, mainFrame, _ ->
                if (mainFrame && !bridgePromptForPage && message.type == WebMessageCompat.TYPE_STRING) {
                    acceptSecureBridgeMessage(view, source, message.data)
                }
            }
            bridgeListenerRegistered = true
            bridgeOriginKey = origin
        } catch (_: Exception) {
            // Some older Fire TV WebView builds lack a working message listener.
            // A validated prompt transport is used instead; never install a Java object.
            try { WebViewCompat.removeWebMessageListener(wv, secureMessageName) } catch (_: Exception) {}
            bridgeListenerRegistered = false
            bridgeOriginKey = null
        }
    }

    private fun acceptSecureBridgeMessage(view: WebView, source: Uri, raw: String?) {
        if (view !== webView || isFinishing || isDestroyed || raw == null || raw.length > 16384) return
        val token = bridgePageToken ?: return
        val top = view.url?.let { Uri.parse(it) } ?: return
        val active = currentMainUrl?.let { Uri.parse(it) } ?: return
        val origin = secureBridgeOrigin(top) ?: return
        if (!isCurrentSite(top) || !isCurrentSite(active) || !isCurrentSite(source) ||
            secureBridgeOrigin(source) != origin || secureBridgeOrigin(active) != origin) return
        val call = SecureBridgeCall.parse(raw, token) ?: return
        val args = call.args
        fun intAt(index: Int): Int? {
            val n = args.opt(index) as? Number ?: return null
            val d = n.toDouble()
            return if (d in 1.0..Int.MAX_VALUE.toDouble() && d == d.toInt().toDouble()) d.toInt() else null
        }
        fun textAt(index: Int, limit: Int): String? =
            (args.opt(index) as? String)?.takeIf { it.length <= limit }
        when (call.action) {
            "onWatchHistoryRecord" -> textAt(0, 8192)?.let { recordWatchHistory(it) }
            "onPageRequested" -> {
                val page = intAt(0) ?: return
                if (!isExpandedFullscreen && customView == null && !currentMainPageIsPlayer &&
                    page in 1..totalPageNum && page != currentPageNum) navigateToPage(page)
            }
            "onPageJumpRequested" -> {
                if (!isExpandedFullscreen && customView == null && !currentMainPageIsPlayer && totalPageNum > 1)
                    showPageJumpDialog()
            }
            "onSearchFormExtracted" -> {
                val payload = textAt(0, 4096) ?: return
                try {
                    val form = JSONObject(payload)
                    val action = form.opt("action") as? String ?: return
                    val param = form.opt("param") as? String ?: return
                    if (action.length in 1..2048 && param.length in 1..128 &&
                        param.none { it.isISOControl() } && param.isNotBlank() &&
                        isCurrentSite(Uri.parse(action))) {
                        // Only retain the two supported fields.
                        saveSearchFormInfo(JSONObject().put("action", action).put("param", param).toString())
                    }
                } catch (_: Exception) {}
            }
            "onPlayerStateChanged" -> {
                val hasPlayer = args.opt(0) as? Boolean ?: return
                if (hasPlayer == currentMainPageIsPlayer) updatePlayerBarVisibility(hasPlayer)
            }
            "onPaginationStateChanged" -> {
                val current = intAt(0) ?: return
                val total = intAt(1) ?: return
                if (current <= total) updatePaginationState(current, total)
            }
            "onWebViewLeftReached" -> {
                if (isTvDevice() && topMenuBar.visibility == View.VISIBLE && !etSearch.remoteInputLocked) focusSidebar()
            }
            "onEpisodeSelected" -> {
                if (isTvDevice() && !isExpandedFullscreen && customView == null &&
                    playerControlBar.visibility == View.VISIBLE) focusFullscreenControl()
            }
            "onWebViewTopReached" -> {
                when {
                    playerControlBar.visibility == View.VISIBLE -> focusFullscreenControl()
                    isTvDevice() && topSearchBar.visibility == View.VISIBLE && tvSearchOpen -> {
                        pendingPosterFocus = false
                        posterFocusGeneration++
                        etSearch.requestFocus()
                    }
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
    @Suppress("DEPRECATION")
    private fun setupWebView(wv: WebView) {
        WebView.setWebContentsDebuggingEnabled(false)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }

        registerSecureBridgeListener(wv)

        wv.setDownloadListener { _, _, _, _, _ ->
            Toast.makeText(this@MainActivity, "보안을 위해 파일 다운로드가 차단되었습니다.", Toast.LENGTH_SHORT).show()
        }

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
                WebSettingsCompat.setSafeBrowsingEnabled(this, true)
            }
            setGeolocationEnabled(false)
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = false
        }
        wv.setInitialScale(0)
        registerEarlyStyle(wv)

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val uri = request?.url ?: return super.shouldInterceptRequest(view, request)
                // OS 네트워크 정책 및 혼합 콘텐츠 차단에 더해 HTTP 요청을 직접 거부한다.
                if (uri.scheme.equals("http", ignoreCase = true)) {
                    return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
                        mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(ByteArray(0)))
                }
                val filtered = isBlockedAdRequest(uri)
                if (filtered) {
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
                if (connectionRecoveryView != null) return true
                val cleartext = targetUri.scheme.equals("http", ignoreCase = true)
                if (!cleartext && isCurrentSite(targetUri)) return false

                // HTTP redirect metadata is safe to inspect; the HTTP destination itself
                // is never loaded. Only a server redirect during app-initiated navigation
                // can initiate migration. Unverified domains always require consent.
                if (addressCheckPending && request.isRedirect && !request.hasGesture()) {
                    val newOrigin = migrationOrigin(targetUri)
                    if (newOrigin != null && secureBridgeOrigin(Uri.parse(newOrigin)) != secureBridgeOrigin(Uri.parse(getSavedUrl()))) {
                        val oldHost = Uri.parse(getSavedUrl()).host?.lowercase()
                        val newHost = Uri.parse(newOrigin).host?.lowercase()
                        val known = oldHost != null && newHost != null && verifiedSiteMigrations[oldHost] == newHost
                        showConnectionRecovery("사이트 주소가 변경된 것으로 보입니다. HTTPS 연결만 허용됩니다.")
                        view?.post {
                            if (connectionRecoveryView != null && !isFinishing && !isDestroyed) {
                                if (known) trySiteAddress(newOrigin)
                                else requestAddressChange(newOrigin)
                            }
                        }
                        return true
                    }
                }
                if (cleartext || addressCheckPending || pendingSiteUrl != null) {
                    if (addressCheckPending || pendingSiteUrl != null ||
                        (!request.hasGesture() && !currentMainPageIsPlayer && listReadyGeneration != pageGeneration)) {
                        showConnectionRecovery(if (cleartext)
                            "보안을 위해 HTTP 이동을 차단했습니다. HTTPS 주소로 다시 연결하거나 주소를 변경해 주세요."
                            else "허용되지 않은 사이트 이동입니다. 주소를 확인해 주세요.")
                    } else if (cleartext) {
                        Toast.makeText(this@MainActivity, "보안을 위해 HTTP 연결이 차단되었습니다.", Toast.LENGTH_SHORT).show()
                    }
                    return true
                }

                Toast.makeText(this@MainActivity, "외부 광고 이동 차단됨", Toast.LENGTH_SHORT).show()
                return true
            }

            override fun onScaleChanged(view: WebView?, oldScale: Float, newScale: Float) {
                super.onScaleChanged(view, oldScale, newScale)
                if (isFireTv() && newScale.isFinite() && newScale > 0f) {
                    fireViewportScale = newScale
                    if (currentMainPageIsPlayer) view?.post { refreshFirePlayerViewport() }
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (connectionRecoveryView != null) { view?.stopLoading(); return }
                // Invalidate any message from the previous document before accepting the next.
                bridgePageToken = null
                // 콜백을 거치지 않은 예외적인 외부 메인 프레임 이동도 차단한다.
                if (url != null && !isCurrentSite(Uri.parse(url))) {
                    val candidate = if (addressCheckPending) migrationOrigin(Uri.parse(url)) else null
                    showConnectionRecovery("보안을 위해 허용되지 않은 사이트 연결을 차단했습니다.")
                    // A callback without redirect provenance cannot auto-authorize even a known candidate.
                    if (candidate != null && secureBridgeOrigin(Uri.parse(candidate)) != secureBridgeOrigin(Uri.parse(getSavedUrl())))
                        requestAddressChange(candidate)
                    return
                }
                if (url != null && view === webView) {
                    bridgePageToken = java.util.UUID.randomUUID().toString()
                    bridgePromptForPage = !bridgeListenerRegistered
                }
                pageGeneration++
                if (isFireTv()) { fireViewportScale = 0f; fireViewportRefreshSerial++ }
                listReadyGeneration = -1L
                cleanInFlightGeneration = -1L
                cancelTvSeek()
                hidePlaybackHud()
                phoneRestoreGeneration++
                tabletLayoutGeneration++
                currentMainUrl = url
                val isPlayUrl = url?.let { Uri.parse(it).path?.contains("play.php") == true } ?: false
                currentMainPageIsPlayer = isPlayUrl
                if (customView != null) exitNativeCustomView(false)
                else if (isExpandedFullscreen) exitExpandedFullscreen(false)
                if (isPlayUrl) phoneListTopPending = false
                if (!isPlayUrl && url != null) {
                    val cat = Uri.parse(url).getQueryParameter("cat")
                    val menu = when (cat) {
                        "movie" -> btnMenuMovie
                        "drama" -> btnMenuDrama
                        "variety" -> btnMenuEnt
                        "news" -> btnMenuDoc
                        else -> if (isHomeListUrl(url)) btnMenuAll else null
                    }
                    if (menu != null) highlightMenu(menu)
                }
                if (pendingHistoryPage != null && url != pendingHistoryPage) { pendingHistoryPage = null; pendingHistoryEpisode = null }
                if (isPlayUrl) {
                    endRemoteSearchInput(hideKeyboard = true)
                    pendingPosterFocus = false; posterFocusGeneration++
                }
                updateScreenAwake()
                updatePlayerBarVisibility(isPlayUrl)
                if (isTabletDevice) syncTabletLayout()
                updatePaginationState(1, 1)
                topProgressBar.progress = 20
                topProgressBar.visibility = View.VISIBLE
                // 스마트폰/태블릿 상단 메뉴도 TV처럼 정리 전 원본 웹 메뉴를 노출하지 않는다.
                beginListGate(pageGeneration)
            }

            // Never proceed past a TLS certificate validation error.
            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                val failed = error?.url
                if (failed != null && (failed == currentMainUrl || failed == getSavedUrl()))
                    showConnectionRecovery("HTTPS 인증서를 확인할 수 없습니다. 주소를 확인해 주세요.")
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true &&
                    (request.url.toString() == currentMainUrl || addressCheckPending || pendingSiteUrl != null)) {
                    val candidate = if (addressCheckPending && request.url.scheme.equals("http", ignoreCase = true))
                        migrationOrigin(request.url) else null
                    showConnectionRecovery("사이트 연결에 실패했습니다. 네트워크와 주소를 확인해 주세요.")
                    if (candidate != null && secureBridgeOrigin(Uri.parse(candidate)) != secureBridgeOrigin(Uri.parse(getSavedUrl())))
                        requestAddressChange(candidate)
                }
            }

            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                super.onReceivedHttpError(view, request, errorResponse)
                if (request?.isForMainFrame == true && (request.url.toString() == currentMainUrl ||
                    ((addressCheckPending || pendingSiteUrl != null) && isCurrentSite(request.url)))) {
                    showConnectionRecovery("서버가 요청을 처리하지 못했습니다. (HTTP 상태 " + (errorResponse?.statusCode ?: 0) + ")")
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                if (connectionRecoveryView != null) return
                if (view === webView && url != null && url == currentMainUrl && isCurrentSite(Uri.parse(url)))
                    commitSiteAddress()
                cleanVisiblePage(view, url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (connectionRecoveryView != null) return
                if (url != null && isCurrentSite(Uri.parse(url))) addressCheckPending = false
                if (url != currentMainUrl) return
                topProgressBar.visibility = View.GONE
                cleanVisiblePage(view, url)
                if (currentMainPageIsPlayer) restoreHistoryEpisode()
                // 목록 스크롤은 첫 화면 표시 전에 이미 처리한다. 이미지 로딩 완료 후에는 이동시키지 않는다.
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onJsPrompt(view: WebView?, url: String?, message: String?,
                                    defaultValue: String?, result: JsPromptResult?): Boolean {
                if (message != securePromptName) return super.onJsPrompt(view, url, message, defaultValue, result)
                // The legacy transport is allowed only for this document and only with
                // the same HTTPS origin and secret token as the main-frame injection.
                // Confirm before dispatch so native WebView operations cannot reenter a suspended script.
                result?.confirm("")
                if (bridgePromptForPage && view != null && url != null &&
                    defaultValue != null && defaultValue.length <= 16384) {
                    view.post {
                        if (bridgePromptForPage) acceptSecureBridgeMessage(view, Uri.parse(url), defaultValue)
                    }
                }
                return true
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (connectionRecoveryView != null) { topProgressBar.visibility = View.GONE; return }
                if (newProgress in 1..99) {
                    topProgressBar.visibility = View.VISIBLE
                    topProgressBar.progress = newProgress
                } else {
                    topProgressBar.visibility = View.GONE
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (connectionRecoveryView != null || customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                phoneHistoryRow?.visibility = View.GONE
                endListGate(pageGeneration)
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
                if (isFireTv()) fullscreenContainer.post {
                    if (customView === view) {
                        view?.requestLayout()
                        view?.postInvalidateOnAnimation()
                    }
                }
                if (!isTvDevice() && !isTabletDevice) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                syncFullscreenBars()
                updateScreenAwake()
                showFullscreenEntryGuide()
            }

            override fun onHideCustomView() {
                exitNativeCustomView()
            }
        }
    }

    private fun cleanerStyleCss(): String = """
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
                        html.tvzoa-tablet-side #sideCats, html.tvzoa-tablet-side #sideMask,
                        html .mobile-bottom-menu { display:none !important; }
                        html.tvzoa-tv main.tvzoa-list-main,
                        html.tvzoa-tablet-side main.tvzoa-list-main,
                        html.tvzoa-phone main.tvzoa-list-main {
                            width:100% !important; max-width:none !important;
                            margin:0 auto !important; padding:8px 12px 16px !important;
                            box-sizing:border-box !important;
                        }
                        html.tvzoa-phone main.tvzoa-list-main {
                            padding:6px 8px 8px !important;min-height:0 !important;
                        }
                        /* 일반 목록은 제목 제거 후에도 첫 포스터까지 20/16/12px 여백을 유지한다.
                           grid의 기존 5px(폰 4px) 상단 padding을 합산한 값이다. 검색 제목의 여백은 유지한다. */
                        html.tvzoa-tv:not(.tvzoa-search-page) main.tvzoa-list-main {padding-top:15px !important;}
                        html.tvzoa-tablet-side:not(.tvzoa-search-page) main.tvzoa-list-main {padding-top:11px !important;}
                        html.tvzoa-phone:not(.tvzoa-search-page) main.tvzoa-list-main {padding-top:8px !important;}
                        html.tvzoa-tablet.tvzoa-phone:not(.tvzoa-search-page) main.tvzoa-list-main {padding-top:12px !important;}
                        .tvzoa-poster-grid {
                            display:grid !important; gap:10px !important; padding:5px !important;
                            width:100% !important; box-sizing:border-box !important;
                        }
                        html.tvzoa-tv .tvzoa-poster-grid,
                        html.tvzoa-tablet-side .tvzoa-poster-grid {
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
                        html.tvzoa-tablet-side.tvzoa-player-page:not(.tvzoa-expanded),
                        html.tvzoa-tv.tvzoa-player-page:not(.tvzoa-expanded) body,
                        html.tvzoa-tablet-side.tvzoa-player-page:not(.tvzoa-expanded) body {
                            height:100vh !important;overflow:hidden !important;margin:0 !important;padding:0 !important;
                        }
                        html.tvzoa-tv.tvzoa-player-page:not(.tvzoa-expanded) main,
                        html.tvzoa-tablet-side.tvzoa-player-page:not(.tvzoa-expanded) main {
                            width:100% !important;max-width:none !important;max-height:100vh !important;
                            margin:0 !important;padding:0 !important;overflow:hidden !important;
                        }
                        footer, .footer, #footer,
                        [data-tvzoa-list-heading="1"], [data-tvzoa-pager-hidden="1"],
                        html.tvzoa-tv.tvzoa-player-page .tvzoa-player-split > p,
                        html.tvzoa-tablet-side.tvzoa-player-page .tvzoa-player-split > p {display:none !important;}
                        html.tvzoa-phone:not(.tvzoa-expanded) .mac-player-container.tvzoa-player-split {
                            display:flex !important;flex-direction:column !important;gap:8px !important;
                            width:100% !important;max-width:none !important;min-height:0 !important;
                            margin:0 auto !important;padding:6px !important;box-sizing:border-box !important;
                        }
                        html.tvzoa-phone:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box {
                            width:100% !important;min-width:0 !important;min-height:0 !important;
                            height:calc(56.25vw - 6.75px) !important;max-height:60vh !important;aspect-ratio:16/9 !important;
                            margin:0 !important;overflow:hidden !important;box-sizing:border-box !important;
                            flex-shrink:0 !important;background:#000 !important;overflow-anchor:none !important;
                        }
                        html.tvzoa-phone:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box video,
                        html.tvzoa-phone:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box iframe {
                            display:block !important;width:100% !important;height:100% !important;object-fit:contain !important;
                            min-height:0 !important;max-height:100% !important;
                        }
                        html.tvzoa-phone:not(.tvzoa-expanded) .tvzoa-player-split .mac-info-box {
                            width:100% !important;max-height:none !important;min-height:0 !important;
                            box-sizing:border-box !important;margin:0 !important;padding:6px !important;overflow:visible !important;
                        }
                        html.tvzoa-phone:not(.tvzoa-expanded) .tvzoa-player-split .mac-episode-grid {
                            max-height:none !important;overflow:visible !important;gap:6px !important;
                        }
                        html.tvzoa-phone .mac-ep-btn.active,
                        html.tvzoa-tablet-side .mac-ep-btn.active {
                            outline:2px solid #FFD54F !important;outline-offset:-2px !important;
                        }
                        html.tvzoa-phone #tvzoa-bottom-pager,
                        html.tvzoa-tablet-side #tvzoa-bottom-pager {
                            display:grid;grid-template-columns:minmax(40px,1fr) minmax(40px,1fr) minmax(79px,2fr) minmax(40px,1fr) minmax(40px,1fr);
                            gap:5px;align-items:center;margin:10px auto 12px;padding:5px 2px;max-width:440px;
                        }
                        html.tvzoa-phone #tvzoa-bottom-pager button,
                        html.tvzoa-tablet-side #tvzoa-bottom-pager button {
                            min-width:0;min-height:44px;padding:6px 2px;border:1px solid #454C54;border-radius:7px;
                            background:#2C333A;color:#fff;font-size:20px;line-height:1.2;white-space:nowrap;
                        }
                        html.tvzoa-phone #tvzoa-bottom-pager button[data-tvzoa-page-role="jump"],
                        html.tvzoa-tablet-side #tvzoa-bottom-pager button[data-tvzoa-page-role="jump"] {
                            color:#FFD54F;font-size:15px;font-weight:bold;background:#343B42;
                        }
                        html.tvzoa-phone #tvzoa-bottom-pager button:disabled,
                        html.tvzoa-tablet-side #tvzoa-bottom-pager button:disabled {opacity:.35;}
                        html.tvzoa-tv #tvzoa-bottom-pager {
                            display:flex;align-items:center;justify-content:center;gap:12px;padding:16px 0 20px;
                        }
                        html.tvzoa-tv #tvzoa-bottom-pager button {
                            background:#263238;color:#fff;border:1px solid #53616c;border-radius:6px;
                            font-size:16px;padding:10px 16px;min-width:70px;
                        }
                        html.tvzoa-tv #tvzoa-bottom-pager button:disabled {opacity:.45;}
                        html.tvzoa-tv:not(.tvzoa-expanded) .mac-player-container.tvzoa-player-split,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .mac-player-container.tvzoa-player-split {
                            display:grid !important;grid-template-columns:minmax(0,7fr) minmax(0,3fr) !important;
                            align-items:start !important;gap:12px !important;
                            width:100% !important;max-width:none !important;margin:0 auto !important;
                            padding:10px !important;box-sizing:border-box !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box {
                            width:100% !important;max-height:calc(100vh - 20px) !important;
                            margin:0 !important;min-width:0 !important;aspect-ratio:16/9 !important;
                            height:calc(39.375vw - 12.6px) !important;overflow:hidden !important;
                            box-sizing:border-box !important;background:#000 !important;overflow-anchor:none !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box video,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box video,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box iframe {
                            display:block !important;width:100% !important;height:100% !important;max-height:100% !important;
                            object-fit:contain !important;min-height:0 !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-info-box,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .tvzoa-player-split .mac-info-box {
                            width:100% !important;height:calc(100vh - 20px) !important;max-height:calc(100vh - 20px) !important;
                            min-width:0 !important;min-height:0 !important;overflow:auto !important;padding:10px !important;
                            scrollbar-gutter:stable;
                            box-sizing:border-box !important;margin:0 !important;
                        }
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-episode-grid,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .tvzoa-player-split .mac-episode-grid {
                            grid-template-columns:minmax(0,1fr) !important;max-height:none !important;
                            overflow:visible !important;gap:6px !important;padding:4px !important;
                        }
                        html.tvzoa-tv .tvzoa-player-split .mac-ep-btn,
                        html.tvzoa-tablet-side .tvzoa-player-split .mac-ep-btn {font-size:16px !important;padding:10px !important;}
                        html.tvzoa-tv .tvzoa-player-split .mac-title,
                        html.tvzoa-tablet-side .tvzoa-player-split .mac-title {font-size:17px !important;overflow-wrap:anywhere;}
                        html.tvzoa-tv .tvzoa-player-split > p,
                        html.tvzoa-tablet-side .tvzoa-player-split > p {grid-column:1/-1;}
                        /* Fire OS: grid/vw 대신 실제 WebView 크기에 맞춘 flex 및 고정 회차 행. */
                        html.tvzoa-tv.tvzoa-player-page.tvzoa-fire-player:not(.tvzoa-expanded),
                        html.tvzoa-tv.tvzoa-player-page.tvzoa-fire-player:not(.tvzoa-expanded) body,
                        html.tvzoa-tv.tvzoa-player-page.tvzoa-fire-player:not(.tvzoa-expanded) main {
                            width:var(--tvzoa-fire-w,100%) !important;max-width:100% !important;
                            height:var(--tvzoa-fire-h,100%) !important;max-height:none !important;
                            box-sizing:border-box !important;margin:0 !important;padding:0 !important;
                            -webkit-text-size-adjust:100% !important;text-size-adjust:100% !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) main {
                            overflow:visible !important;transform:none !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .mac-player-container.tvzoa-player-split {
                            display:flex !important;flex-direction:row !important;flex-wrap:nowrap !important;
                            gap:0 !important;align-items:flex-start !important;justify-content:flex-start !important;
                            width:var(--tvzoa-fire-w,100%) !important;max-width:100% !important;min-width:0 !important;
                            margin:0 !important;padding:10px !important;box-sizing:border-box !important;
                            overflow:visible !important;border:0 !important;transform:none !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box {
                            flex:0 1 calc(70% - 8.4px) !important;width:calc(70% - 8.4px) !important;
                            max-width:70% !important;min-width:0 !important;
                            height:var(--tvzoa-fire-video-h,56vh) !important;min-height:0 !important;max-height:none !important;
                            margin:0 12px 0 0 !important;padding:0 !important;border:0 !important;
                            box-sizing:border-box !important;position:relative !important;aspect-ratio:auto !important;
                            overflow:visible !important;border-radius:0 !important;transform:none !important;
                            clip-path:none !important;filter:none !important;contain:none !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box video,
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box iframe {
                            display:block !important;width:100% !important;height:100% !important;
                            min-width:0 !important;min-height:0 !important;max-width:100% !important;max-height:100% !important;
                            object-fit:contain !important;object-position:50% 50% !important;
                            position:absolute !important;top:0 !important;left:0 !important;right:auto !important;bottom:auto !important;
                            margin:0 !important;padding:0 !important;border:0 !important;border-radius:0 !important;
                            transform:none !important;clip-path:none !important;filter:none !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .tvzoa-player-split .mac-info-box {
                            flex:1 1 0% !important;width:0 !important;
                            max-width:100% !important;min-width:0 !important;
                            height:var(--tvzoa-fire-list-h,calc(100vh - 20px)) !important;max-height:none !important;
                            box-sizing:border-box !important;overflow-x:hidden !important;overflow-y:auto !important;
                            margin:0 !important;scrollbar-gutter:auto !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .tvzoa-player-split .mac-episode-grid {
                            display:block !important;width:100% !important;max-width:100% !important;box-sizing:border-box !important;
                            height:auto !important;max-height:none !important;overflow:visible !important;
                        }
                        html.tvzoa-tv.tvzoa-fire-player:not(.tvzoa-expanded) .tvzoa-player-split .mac-ep-btn {
                            display:flex !important;align-items:center !important;justify-content:center !important;
                            width:100% !important;max-width:100% !important;min-width:0 !important;
                            height:44px !important;min-height:44px !important;max-height:44px !important;
                            box-sizing:border-box !important;margin:0 0 6px !important;padding:6px !important;
                            font-size:16px !important;line-height:1.2 !important;white-space:nowrap !important;
                        }
                        html.tvzoa-fire-player.tvzoa-expanded,html.tvzoa-fire-player.tvzoa-expanded body {
                            width:100% !important;height:100% !important;margin:0 !important;padding:0 !important;
                            overflow:hidden !important;background:#000 !important;transform:none !important;
                        }
                        html.tvzoa-fire-player.tvzoa-expanded body::before {
                            content:'' !important;display:block !important;position:fixed !important;
                            top:0 !important;right:0 !important;bottom:0 !important;left:0 !important;
                            background:#000 !important;z-index:2147483646 !important;pointer-events:none !important;
                        }
                        html.tvzoa-fire-player.tvzoa-expanded .tvzoa-fire-full-parent {
                            position:static !important;z-index:auto !important;overflow:visible !important;
                            max-height:none !important;max-width:none !important;
                            transform:none !important;perspective:none !important;filter:none !important;
                            contain:none !important;clip-path:none !important;border-radius:0 !important;
                            will-change:auto !important;
                        }
                        html.tvzoa-tv video:focus { outline:none !important; box-shadow:none !important; }
                        /* play.php: 한 줄 슬라이더 광고는 영상/회차와 분리된 직접 자식이다.
                           구형 WebView에서도 동작하도록 :has() 규칙과 분리한다. */
                        .mac-player-container > .notice-slider,
                        .mac-player-container > #notice-slider {
                            display:none !important;
                            height:0 !important;
                            min-height:0 !important;
                            margin:0 !important;
                            padding:0 !important;
                            overflow:hidden !important;
                        }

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

                        html:not(.tvzoa-search-page) form.filter-bar,
                        [data-tvzoa-search-only="1"], [data-tvzoa-search-shell="1"],
                        [data-tvzoa-search-hidden="1"], [data-tvzoa-early-hidden="1"] {display:none !important;}
                        html.tvzoa-tv:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box,
                        html.tvzoa-tablet-side:not(.tvzoa-expanded) .tvzoa-player-split .mac-player-box {min-height:0 !important;}
    """.trimIndent()

    private fun searchFormScript(): String = """
        function tvzoaIsQueryInput(el) {
            if (!el || el.tagName!=='INPUT') return false;
            var type=(el.type||'text').toLowerCase();
            var nm=(el.name||'').toLowerCase();
            return type==='search' || ((type==='text'||type==='hidden') &&
                (['q','keyword','search','stx'].indexOf(nm)!==-1 || (el.placeholder||'').indexOf('검색')!==-1));
        }
        function tvzoaMarker(el,key,on) {
            if (!el) return;
            if (on) {if(el.getAttribute(key)!=='1') el.setAttribute(key,'1');}
            else if(el.hasAttribute(key)) el.removeAttribute(key);
        }
        function tvzoaSearchPage() {
            var u=new URL(location.href);
            return u.pathname.indexOf('search.php')!==-1 ||
                ['q','keyword','search','stx'].some(function(k){return !!(u.searchParams.get(k)||'').trim();});
        }
        function tvzoaFilterControls(form) {
            return Array.from(form.querySelectorAll('select,textarea,input')).filter(function(el) {
                if (el.disabled || el.hidden || tvzoaIsQueryInput(el)) return false;
                if (el.tagName==='INPUT' && ['hidden','button','reset','submit','image','search'].indexOf(el.type)!==-1) return false;
                // 명시적으로 숨긴 필터는 중복 검색 폼을 유지할 이유가 없다.
                for(var p=el;p&&p!==form;p=p.parentElement) {
                    if(p.hidden || p.style.display==='none' || p.style.visibility==='hidden') return false;
                }
                return true;
            });
        }
        function tvzoaUpdateSearchForm(form, measure) {
            if(!form) return;
            var parent=form.parentElement, queryInputs=Array.from(form.querySelectorAll('input')).filter(tvzoaIsQueryInput);
            var search=tvzoaSearchPage();
            var controls=tvzoaFilterControls(form);
            // 폼 자체를 임시로 표시하지 않는다. 숨김 상태에서도 실제 필터의 CSS는 자식에서 확인 가능하다.
            // getClientRects()는 폼을 숨기면 모두 0이어서 반복해서 표시/숨김이 바뀔 수 있다.
            if(measure && search && controls.length) {
                controls=controls.filter(function(el){
                    for(var node=el;node&&node!==form;node=node.parentElement){
                        if(node.getAttribute('data-tvzoa-search-hidden')==='1') continue;
                        var css=getComputedStyle(node);
                        if(css.display==='none'||css.visibility==='hidden'||css.visibility==='collapse') return false;
                    }
                    return true;
                });
            }
            var only=search && controls.length===0;
            tvzoaMarker(form,'data-tvzoa-search-only',only);
            // 폼만 들어 있는 전용 상자는 배경/여백까지 숨긴다. 제목, 포스터, 본문은 건드리지 않는다.
            if(parent && parent!==document.body && parent!==document.documentElement && parent.tagName==='DIV' &&
                !parent.matches('.card,.mac-info-box,.mac-player-box') &&
                Array.from(parent.children).every(function(c){return c===form || c.tagName==='SCRIPT'||c.tagName==='STYLE';}) &&
                !Array.from(parent.childNodes).some(function(n){return n.nodeType===3 && n.textContent.trim();})) {
                tvzoaMarker(parent,'data-tvzoa-search-shell',only);
            } else if(parent && parent.getAttribute('data-tvzoa-search-shell')==='1') {
                tvzoaMarker(parent,'data-tvzoa-search-shell',false);
            }
            queryInputs.forEach(function(input) {
                tvzoaMarker(input,'data-tvzoa-search-hidden',true);
                if(input.getAttribute('tabindex')!=='-1') input.setAttribute('tabindex','-1');
                var group=input.closest('.filter-group');
                if(group) tvzoaMarker(group,'data-tvzoa-search-hidden',
                    !group.querySelector('select,textarea,button,input[type="submit"]') &&
                    !Array.from(group.querySelectorAll('input')).some(function(el){return !tvzoaIsQueryInput(el)&&el.type!=='hidden';}));
            });
            if(!only && search && controls.length) {
                // 실제 필터가 있는 경우 제출 동작을 보존한다. 불필요한 검색 전용 버튼은 위에서 폼 전체를 숨긴다.
                Array.from(form.querySelectorAll('button,input[type="submit"]')).forEach(function(btn) {
                    var label=(btn.tagName==='INPUT'?btn.value:btn.textContent||'').trim();
                    if(label==='검색' && (btn.tagName==='BUTTON' ? btn.children.length===0 : !btn.name)) {
                        if(btn.tagName==='INPUT') btn.value='필터 적용'; else btn.textContent='필터 적용';
                    }
                });
            }
        }
    """.trimIndent()

    // 최초 화면이 그려지기 전에 같은 스타일을 설치한다. 승인된 사이트의 메인 문서만 대상이다.
    private fun listHeadingScript(): String = """
        var tvzoaHeadingSelector='h1,h2,h3,h4,h5,h6,[role="heading"],.list-title,.section-title,div,p,span,strong,b,section';
        function tvzoaHideListHeading(el) {
            if(!el||el.nodeType!==1)return;
            // 콘텐츠 제목/검색 결과/회차/버튼은 숨기지 않는다. 일반 목록 제목만 정확히 비교한다.
            var candidate=location.pathname.indexOf('play.php')===-1 &&
                !el.closest('.card,.tvzoa-poster-grid,.mac-info-box,.mac-player-box,form,#tvzoa-bottom-pager') &&
                el.children.length<=4 && !el.querySelector('a[href],button,input,select,textarea,img,video,iframe,.card,.tvzoa-poster-grid,form');
            var t=candidate?(el.textContent||'').replace(/[\s\u200B-\u200D\uFEFF]/g,''):'';
            var hide=/^(?:콘텐츠|컨텐츠|콘텐트|컨텐트)목록[:：]?$/.test(t);
            tvzoaMarker(el,'data-tvzoa-list-heading',hide);
        }
    """.trimIndent()

    private fun registerEarlyStyle(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val uri = Uri.parse(getSavedUrl())
        val scheme = uri.scheme?.lowercase() ?: return
        val host = uri.host?.lowercase() ?: return
        if (scheme != "https" || uri.userInfo != null || !host.matches(Regex("[a-z0-9.-]+"))) return
        val port = uri.port
        val origin = scheme + "://" + host + (if (port == -1 || (scheme == "https" && port == 443) || (scheme == "http" && port == 80)) "" else ":" + port)
        val tv = isTvDevice()
        val side = isTabletDevice && tabletSide
        val tablet = isTabletDevice
        val key = "$origin|$tv|$side|$tablet"
        if (earlyStyleKey == key && earlyStyleHandler != null) return
        try {
            earlyStyleHandler?.remove()
            earlyStyleHandler = null
            earlyStyleKey = null
            val js = """
                (function(){
                    if(window!==window.top || location.origin!==${JSONObject.quote(origin)}) return;
                    ${searchFormScript()}
                    ${listHeadingScript()}
                    function prepareRoot(){
                        var root=document.documentElement;
                        if(!root) return false;
                        if(!root.matches('.tvzoa-tv,.tvzoa-tablet-side,.tvzoa-phone')){
                            root.classList.toggle('tvzoa-tv', $tv);
                            root.classList.toggle('tvzoa-tablet-side', $side);
                            root.classList.toggle('tvzoa-phone', !$tv && !$side);
                        }
                        root.classList.toggle('tvzoa-tablet', $tablet);
                        root.classList.toggle('tvzoa-search-page',tvzoaSearchPage());
                        root.classList.toggle('tvzoa-player-page',location.pathname.indexOf('play.php')!==-1);
                        if(!document.getElementById('tvzoa-clean-ui-style')){
                            var style=document.createElement('style');
                            style.id='tvzoa-clean-ui-style';
                            style.textContent=${JSONObject.quote(cleanerStyleCss())};
                            root.appendChild(style);
                        }
                        return true;
                    }
                    function forMatches(node,selector,fn) {
                        if(!node || node.nodeType!==1) return;
                        if(node.matches(selector)) fn(node);
                        node.querySelectorAll(selector).forEach(fn);
                    }
                    function markCard(a){
                        var card=a.closest('.card'), grid=card&&card.parentElement;
                        if(!grid || !grid.classList.contains('grid') && !grid.classList.contains('tvzoa-poster-grid')) return;
                        grid.classList.add('tvzoa-poster-grid');
                        var main=grid.closest('main');if(main)main.classList.add('tvzoa-list-main');
                    }
                    function markPlayer(el){
                        var p=el.closest('.mac-player-container');
                        if(p && !p.classList.contains('tvzoa-player-split') &&
                            p.querySelector('.mac-player-box') && p.querySelector('.mac-info-box .mac-episode-grid'))
                            p.classList.add('tvzoa-player-split');
                    }
                    function markHeading(el){
                        if(!el)return;
                        tvzoaHideListHeading(el);
                        var safe=!el.children.length || (el.children.length===1&&!el.firstElementChild.children.length);
                        if(!safe||el.closest('.card,.mac-info-box,.mac-player-box,form,.tvzoa-poster-grid')||
                            el.querySelector('a[href*="play.php"],img,video,iframe,form,button,.card')){
                            tvzoaMarker(el,'data-tvzoa-early-hidden',false);
                            return;
                        }
                        var t=(el.textContent||'').replace(/\s+/g,'');
                        tvzoaMarker(el,'data-tvzoa-early-hidden',t==='티비좋다'||t==='티비좋아');
                    }
                    var headingSelector=tvzoaHeadingSelector;
                    function earlyNode(node){
                        if(!node||node.nodeType!==1) return;
                        forMatches(node,headingSelector,markHeading);
                        forMatches(node,'.card-img-wrap[href*="play.php"]',markCard);
                        forMatches(node,'.mac-player-container,.mac-player-box,.mac-info-box,.mac-episode-grid',markPlayer);
                        forMatches(node,'form.filter-bar',function(f){tvzoaUpdateSearchForm(f,false);});
                        var form=node.closest('form.filter-bar');
                        if(form)tvzoaUpdateSearchForm(form,false);
                    }
                    if(prepareRoot() && document.body) earlyNode(document.body);
                    // 파싱 중 새 구조가 생길 때만 분류한다. 렌더링/영상/이미지 로딩을 기다리지 않는다.
                    var early=new MutationObserver(function(records){
                        if(!document.documentElement)return;
                        if(!document.getElementById('tvzoa-clean-ui-style'))prepareRoot();
                        records.forEach(function(r){
                            var target=r.target.nodeType===1?r.target:r.target.parentElement;
                            if(target){
                                if(target.matches('.mac-player-container,.mac-info-box,.mac-player-box'))markPlayer(target);
                                if(target.matches(headingSelector))markHeading(target);
                                var marked=target.parentElement&&target.parentElement.closest('[data-tvzoa-list-heading="1"]');
                                if(marked)tvzoaHideListHeading(marked);
                                var form=target.closest('form.filter-bar');
                                if(form)tvzoaUpdateSearchForm(form,false);
                            }
                            r.addedNodes.forEach(earlyNode);
                        });
                    });
                    early.observe(document,{childList:true,subtree:true,characterData:true});
                    // 초기 파싱 후 일반 정리 코드가 후속 변경을 맡는다.
                    window.__tvzoaStopEarlyStyleObserver=function(){early.disconnect();};
                    document.addEventListener('DOMContentLoaded',function(){
                        if(!window.__tvzoaCleanNow && prepareRoot() && document.body)earlyNode(document.body);
                        early.disconnect();
                    },{once:true});
                })();
            """.trimIndent()
            earlyStyleHandler = WebViewCompat.addDocumentStartJavaScript(wv, js, setOf(origin))
            earlyStyleKey = key
        } catch (_: Exception) {
            // 구형 WebView/실패 기기는 기존 native 가림 + 첫 layout callback 경로를 사용한다.
            earlyStyleHandler = null
            earlyStyleKey = null
        }
    }

    private fun injectCleanerAndAdSkipper(view: WebView?, onReady: ((Boolean) -> Unit)? = null) {
        val token = bridgePageToken
        val origin = currentMainUrl?.let { secureBridgeOrigin(Uri.parse(it)) }
        if (token == null || origin == null || view !== webView) {
            onReady?.invoke(false)
            return
        }
        val expectedGeneration = pageGeneration
        val useMessageListener = !bridgePromptForPage
        val tv = isTvDevice()
        val tabletSideMode = isTabletDevice && tabletSide
        val tablet = isTabletDevice
        val fire = isFireTv()
        val nativeWidth = view?.width ?: 0
        val nativeHeight = view?.height ?: 0
        val nativeScale = currentFireViewportScale(view)
        val js = """
            (function() {
                if (!document.documentElement || !document.body) return 'WAIT';
                if (window.top !== window || location.origin !== ${JSONObject.quote(origin)}) return 'WAIT';
                var bridgeToken = ${JSONObject.quote(token)};
                var bridgeUseMessage = $useMessageListener;
                if (bridgeUseMessage && (!window.TvzoaNativeMessages ||
                    typeof window.TvzoaNativeMessages.postMessage !== 'function')) return 'BRIDGE_UNAVAILABLE';
                function sendNative(action, args) {
                    if (window.top !== window || !bridgeToken) return;
                    try {
                        var data = JSON.stringify({token:bridgeToken, action:action, args:args});
                        if (data.length > 16384) return;
                        if (bridgeUseMessage) window.TvzoaNativeMessages.postMessage(data);
                        else window.prompt('TVZOA_NATIVE_MESSAGE_V1', data);
                    } catch (_) {}
                }
                // Kept local to the native-injected main-frame script. The website receives
                // no globally exported Java object or Android callbacks.
                var AndroidBridge = {
                    onWatchHistoryRecord:function(v){sendNative('onWatchHistoryRecord',[v]);},
                    onPageRequested:function(v){sendNative('onPageRequested',[v]);},
                    onPageJumpRequested:function(){sendNative('onPageJumpRequested',[]);},
                    onSearchFormExtracted:function(v){sendNative('onSearchFormExtracted',[v]);},
                    onPlayerStateChanged:function(v){sendNative('onPlayerStateChanged',[v]);},
                    onPaginationStateChanged:function(c,t){sendNative('onPaginationStateChanged',[c,t]);},
                    onWebViewLeftReached:function(){sendNative('onWebViewLeftReached',[]);},
                    onEpisodeSelected:function(){sendNative('onEpisodeSelected',[]);},
                    onWebViewTopReached:function(){sendNative('onWebViewTopReached',[]);}
                };
                var tvMode = $tv;
                var pageGeneration = $pageGeneration;
                var tabletSideMode = $tabletSideMode;
                document.documentElement.classList.toggle('tvzoa-tv', tvMode);
                document.documentElement.classList.toggle('tvzoa-tablet-side', tabletSideMode);
                document.documentElement.classList.toggle('tvzoa-phone', !tvMode && !tabletSideMode);
                document.documentElement.classList.toggle('tvzoa-tablet', $tablet);
                ${searchFormScript()}
                ${listHeadingScript()}
                document.documentElement.classList.toggle('tvzoa-search-page',tvzoaSearchPage());
                // 최초 HTML의 구조만 기다린다. 영상/이미지 준비 상태는 기다리지 않는다.
                var player=location.pathname.indexOf('play.php')!==-1;
                var firePlayer=$fire && player;
                if (document.readyState==='loading') {
                    if (!player || !(document.querySelector('.mac-player-container .mac-player-box') &&
                        document.querySelector('.mac-player-container .mac-info-box .mac-episode-grid .mac-ep-btn'))) return 'WAIT';
                }
                if (window.__tvzoaScheduleClean) {
                    // Existing closures on a restored document must use its fresh native token.
                    if (typeof window.__tvzoaRefreshBridge === 'function')
                        window.__tvzoaRefreshBridge(bridgeToken, bridgeUseMessage);
                    // 뒤로가기 캐시 포함: 새 page generation만 동기 정리한 뒤 가림을 해제한다.
                    if (window.__tvzoaPageGeneration!==pageGeneration) {
                        window.__tvzoaPageGeneration=pageGeneration;
                        window.__tvzoaSentPage=null;window.__tvzoaSentPlayer=null;
                        if (window.__tvzoaCleanNow) window.__tvzoaCleanNow();
                    }
                    return 'READY';
                }
                window.__tvzoaPageGeneration=pageGeneration;
                window.__tvzoaRefreshBridge=function(nextToken, nextMode){
                    bridgeToken=nextToken;bridgeUseMessage=nextMode;
                };
                window.open = function() { return null; };

                var styleId = 'tvzoa-clean-ui-style';
                if (!document.getElementById(styleId) && document.documentElement) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.textContent = ${JSONObject.quote(cleanerStyleCss())};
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

                // 포커스는 이미지 링크에 유지하되 전체 카드(작품명/날짜) 기준으로 필요한 만큼만 이동한다.
                function revealPosterCard(el) {
                    if(!el || !el.matches('a.card-img-wrap[href*="play.php"]') ||
                        !document.documentElement.matches('.tvzoa-tv,.tvzoa-tablet-side')) return false;
                    var card=el.closest('.card')||el;
                    var r=card.getBoundingClientRect(), h=window.innerHeight||document.documentElement.clientHeight;
                    if(!h || r.width<=0 || r.height<=0) return false;
                    var top=r.top, bottom=r.bottom, margin=20;
                    var info=card.querySelector('.info');
                    if(info){
                        var ir=info.getBoundingClientRect();
                        bottom=Math.max(bottom,ir.bottom);
                    }
                    // 낮은 가로 화면에서는 카드 전체보다 제목/날짜가 보이는 쪽을 우선한다.
                    if(bottom-top>h-2*margin){
                        if(bottom>h-margin || bottom<margin) window.scrollBy(0,bottom-h+margin);
                    }else if(top<margin) window.scrollBy(0,top-margin);
                    else if(bottom>h-margin) window.scrollBy(0,bottom-h+margin);
                    return true;
                }
                window.__tvzoaRevealPosterCard=revealPosterCard;

                function revealTvItem(el) {
                    if (el.matches('.mac-ep-btn')) {
                        var panel=el.closest('.mac-info-box');
                        if(panel) {
                            var r=el.getBoundingClientRect(), p=panel.getBoundingClientRect();
                            if(r.top<p.top+5) panel.scrollTop+=r.top-p.top-5;
                            else if(r.bottom>p.bottom-5) panel.scrollTop+=r.bottom-p.bottom+5;
                        }
                        window.scrollTo(0,0);
                    } else {
                        var grid=el.closest('.tvzoa-poster-grid');
                        if(grid && !tvzoaSearchPage() && grid===document.querySelector('.tvzoa-poster-grid')){
                            var cols=getComputedStyle(grid).gridTemplateColumns.trim().split(/\s+/).length||1;
                            var all=Array.from(grid.querySelectorAll('a.card-img-wrap[href*="play.php"]'));
                            if(all.indexOf(el)>=0&&all.indexOf(el)<cols){window.scrollTo(0,0);revealPosterCard(el);return;}
                        }
                        if(!revealPosterCard(el)) el.scrollIntoView({behavior:'auto',block:'nearest',inline:'nearest'});
                    }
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
                    if(!name || !AndroidBridge || !AndroidBridge.onWatchHistoryRecord) return;
                    var key=location.href+'|'+ep;
                    if(window.__tvzoaLastHistoryKey===key) return;
                    window.__tvzoaLastHistoryKey=key;
                    AndroidBridge.onWatchHistoryRecord(JSON.stringify({title:name,episode:ep,page:location.href}));
                }
                window.__tvzoaRecordHistory=recordHistory;

                function updateBottomPager(cur, total) {
                    if (location.pathname.indexOf('play.php')!==-1) return;
                    var grids=document.querySelectorAll('.tvzoa-poster-grid');
                    if(!grids.length) return;
                    var pager=document.getElementById('tvzoa-bottom-pager');
                    if(total<=1) {if(pager) pager.remove(); return;}
                    var roles=tvMode?['prev','jump','next']:['first','prev','jump','next','last'];
                    if(!pager) {
                        pager=document.createElement('div');
                        pager.id='tvzoa-bottom-pager';
                        pager.setAttribute('aria-label','페이지 이동');
                        roles.forEach(function(role) {
                            var btn=document.createElement('button');
                            btn.type='button';
                            btn.setAttribute('data-tvzoa-page-role',role);
                            btn.setAttribute('aria-label',({first:'맨 앞 페이지',prev:'이전 페이지',jump:'페이지 직접 이동',next:'다음 페이지',last:'맨 뒤 페이지'})[role]);
                            btn.addEventListener('click',function(){
                                if(!AndroidBridge) return;
                                var c=Number(pager.dataset.current), t=Number(pager.dataset.total);
                                if(role==='jump') AndroidBridge.onPageJumpRequested();
                                else AndroidBridge.onPageRequested(role==='first'?1:role==='last'?t:c+(role==='prev'?-1:1));
                            });
                            pager.appendChild(btn);
                        });
                        grids[grids.length-1].insertAdjacentElement('afterend',pager);
                    }
                    if(pager.dataset.current!==String(cur) || pager.dataset.total!==String(total)) {
                        pager.dataset.current=String(cur);pager.dataset.total=String(total);
                        var names=tvMode?{prev:'◀ 이전',jump:cur+' / '+total+' 페이지',next:'다음 ▶'}:
                            {first:'«',prev:'‹',jump:cur+' / '+total,next:'›',last:'»'};
                        roles.forEach(function(role) {
                            var b=pager.querySelector('[data-tvzoa-page-role="'+role+'"]');
                            b.textContent=names[role];
                            b.disabled=((role==='first'||role==='prev')&&cur<=1)||((role==='last'||role==='next')&&cur>=total);
                        });
                    }
                    // 원 사이트의 링크는 그대로 유지하되 페이지 전용 영역만 보이지 않게 한다.
                    var pageLinks=Array.from(document.querySelectorAll('a[href]')).filter(function(a){
                        return /[?&](page|p|paged)=\d+/.test(a.getAttribute('href')||'') &&
                            !a.closest('.card,form,#tvzoa-bottom-pager');
                    });
                    function isPageOnly(p) {
                        if(!p || p===document.body || p.tagName==='MAIN' || p.contains(pager) ||
                            p.querySelector('.card,.tvzoa-poster-grid,form,video,iframe')) return false;
                        var links=Array.from(p.querySelectorAll('a[href]'));
                        return links.length>=1 && links.every(function(l){
                            if(pageLinks.indexOf(l)!==-1) return true;
                            try {
                                var u=new URL(l.href,location.href);
                                return u.origin===location.origin && u.pathname===location.pathname &&
                                    /^(?:\d+|[«‹›»<>]|[«‹›»<>]?\s*(?:맨앞|앞으로|뒤로|맨뒤|이전|다음)\s*[«‹›»<>]?)$/.test((l.textContent||'').trim());
                            } catch(e){return false;}
                        });
                    }
                    document.querySelectorAll('.pagination,.paging,.pager,nav[aria-label*="페이지"]').forEach(function(p){
                        if(isPageOnly(p) && p.querySelector('a[href*="page="],a[href*="p="],a[href*="paged="]')) p.dataset.tvzoaPagerHidden='1';
                    });
                    pageLinks.forEach(function(a){
                        var p=a.parentElement;
                        for(var i=0;p && i<3;i++,p=p.parentElement){
                            if(p===document.body || p.tagName==='MAIN' || p.contains(pager) ||
                                p.querySelector('.card,.tvzoa-poster-grid,form,video,iframe')) break;
                            if(isPageOnly(p) && p.querySelectorAll('a[href]').length>=2) p.dataset.tvzoaPagerHidden='1';
                        }
                    });
                }

                var posterLinkSelector='.card-img-wrap[href*="play.php"]';
                function configurePosterCards(cards) {
                    var gridsSeen=new Set();
                    for (var ci=0; ci<cards.length; ci++) {
                        var a = cards[ci], card = a.closest('.card');
                        if (!card || !card.parentElement) continue;
                        var grid = card.parentElement;
                        if (!gridsSeen.has(grid)) {
                            gridsSeen.add(grid);
                            if (grid.classList.contains('grid') || grid.classList.contains('tvzoa-poster-grid') || getComputedStyle(grid).display === 'grid') {
                                grid.classList.add('tvzoa-poster-grid');
                                var main = grid.closest('main');
                                if (main) main.classList.add('tvzoa-list-main');
                            }
                        }
                        if (tvMode) {
                            if(a.getAttribute('tabindex')!=='0') a.setAttribute('tabindex','0');
                            // 제목과 포스터는 같은 주소이므로 한 콘텐츠당 하나의 포커스만 유지.
                            var duplicates=card.querySelectorAll('a[href]');
                            for (var di=0; di<duplicates.length; di++) {
                                if (duplicates[di] !== a && duplicates[di].href === a.href && duplicates[di].getAttribute('tabindex')!=='-1')
                                    duplicates[di].setAttribute('tabindex','-1');
                            }
                        }
                    }
                }

                function configureContentLayout() {
                    configurePosterCards(document.querySelectorAll(posterLinkSelector));
                    configurePlayerLayout();
                }

                function configureFirePlayer() {
                    if(!firePlayer) return;
                    var root=document.documentElement;
                    root.classList.add('tvzoa-fire-player');
                    if (!window.__tvzoaFireResize) {
                        var viewport=document.querySelector('meta[name="viewport"]');
                        if(!viewport && document.head){viewport=document.createElement('meta');viewport.name='viewport';document.head.appendChild(viewport);}
                        if(viewport) viewport.setAttribute('content','width=device-width, initial-scale=1, minimum-scale=1, maximum-scale=1, user-scalable=no');
                        var physicalWidth=0,physicalHeight=0,pageScale=0;
                        function valid(v){return typeof v==='number' && isFinite(v) && v>0;}
                        function px(name,value){
                            var v=Math.max(1,Math.floor(value))+'px';
                            if(root.style.getPropertyValue(name)!==v) root.style.setProperty(name,v);
                        }
                        function fireViewportBounds(pw,ph,scale){
                            var vv=window.visualViewport;
                            var hasNative=valid(pw)&&valid(ph);
                            var hasVisual=vv&&vv.width>100&&vv.height>100;
                            var width=0,height=0,left=0,top=0;
                            // visualViewport is the visible CSS area, not the potentially oversized layout viewport.
                            // Ignore one transitional visualViewport sample if its aspect disagrees with native bounds.
                            if(hasVisual && (!hasNative || Math.abs((vv.width/vv.height)/(pw/ph)-1)<0.035)){
                                width=vv.width;height=vv.height;
                                left=valid(vv.offsetLeft)?vv.offsetLeft:0;top=valid(vv.offsetTop)?vv.offsetTop:0;
                                // Uniform stale viewport dimensions can have the correct aspect but the wrong zoom.
                                // Prefer the smaller visible rectangle until the native scale and viewport agree.
                                if(hasNative&&valid(scale)&&pw/scale<width*0.97){
                                    width=pw/scale;height=ph/scale;
                                }
                            }else if(hasNative&&valid(scale)){
                                // Older Fire WebViews: real page scale includes zoom; DPR alone does not.
                                width=pw/scale;height=ph/scale;
                            }else if(hasNative&&hasVisual){
                                // Width often settles first when the native playback bar disappears.
                                width=vv.width;height=width*ph/pw;
                            }else if(window.innerWidth>100&&window.innerHeight>100&&(!hasNative||Math.abs((window.innerWidth/window.innerHeight)/(pw/ph)-1)<0.035)){
                                width=window.innerWidth;height=window.innerHeight;
                            }else if(hasNative){
                                var ratio=window.devicePixelRatio||1;width=pw/ratio;height=ph/ratio;
                            }
                            return {width:Math.floor(width),height:Math.floor(height),left:left,top:top};
                        }
                        window.__tvzoaFireResize=function(w,h,scale){
                            if(location.pathname.indexOf('play.php')===-1) return;
                            if(w>0 && h>0){physicalWidth=w;physicalHeight=h;}
                            if(valid(scale))pageScale=scale;
                            var bounds=fireViewportBounds(physicalWidth,physicalHeight,pageScale);
                            var width=bounds.width,height=bounds.height;
                            if(width<100||height<100) return;
                            if(root.classList.contains('tvzoa-expanded')){
                                var video=window.__tvzoaFullscreenTarget;
                                if(!video || !document.documentElement.contains(video)) return;
                                // Do not move or reload the decoded video. Only its screen rectangle is corrected.
                                var style=video.style;
                                var fitWidth=width,fitHeight=height;
                                // Explicit contain geometry works even if an older compositor ignores object-fit.
                                if(video.tagName==='VIDEO' && video.videoWidth>0 && video.videoHeight>0){
                                    var aspect=video.videoWidth/video.videoHeight;
                                    if(width/height>aspect) fitWidth=Math.floor(height*aspect);
                                    else fitHeight=Math.floor(width/aspect);
                                }
                                var fitLeft=bounds.left+Math.floor((width-fitWidth)/2);
                                var fitTop=bounds.top+Math.floor((height-fitHeight)/2);
                                [['position','fixed'],['left',fitLeft+'px'],['top',fitTop+'px'],
                                ['width',fitWidth+'px'],['height',fitHeight+'px'],['max-width',fitWidth+'px'],['max-height',fitHeight+'px'],
                                ['min-width','0'],['min-height','0'],['object-fit','contain'],['object-position','50% 50%'],
                                ['box-sizing','border-box'],['transform','none'],['border-radius','0'],['clip-path','none'],
                                ['right','auto'],['bottom','auto']].forEach(function(pair){
                                    if(style.getPropertyValue(pair[0])!==pair[1] || style.getPropertyPriority(pair[0])!=='important')
                                        style.setProperty(pair[0],pair[1],'important');
                                });
                                return;
                            }
                            px('--tvzoa-fire-w',width);px('--tvzoa-fire-h',height);
                            px('--tvzoa-fire-list-h',height-20);
                            // Percent-based flex sizes allocate the remaining width to the episode list.
                            // Measure the resulting box to keep its original 16:9 ratio even if a parent constrains it.
                            var box=document.querySelector('.tvzoa-player-split .mac-player-box');
                            var measured=box?box.getBoundingClientRect().width:0;
                            var available=Math.max(2,width-32), expected=available*0.70;
                            var videoWidth=measured>0&&measured<=expected+2 ? measured : expected;
                            px('--tvzoa-fire-video-h',Math.min(videoWidth*9/16,height-20));
                        };
                        var resizePending=false;
                        function resizeSoon(){
                            if(resizePending)return;
                            resizePending=true;
                            requestAnimationFrame(function(){resizePending=false;window.__tvzoaFireResize();});
                        }
                        window.addEventListener('resize',resizeSoon);
                        if(window.visualViewport && window.visualViewport.addEventListener) window.visualViewport.addEventListener('resize',resizeSoon);
                        // Only structural / metadata changes, not buffering frames, trigger layout.
                        document.addEventListener('loadedmetadata',resizeSoon,true);
                        window.__tvzoaFireResize($nativeWidth,$nativeHeight,$nativeScale);
                        resizeSoon();
                    } else window.__tvzoaFireResize();
                }

                function configurePlayerLayout(updateEpisodes) {
                    var root=document.documentElement, onPlayerPage=location.pathname.indexOf('play.php')!==-1;
                    if(root.classList.contains('tvzoa-player-page')!==onPlayerPage)
                        root.classList.toggle('tvzoa-player-page',onPlayerPage);
                    var playerContainer=document.querySelector('.mac-player-container');
                    // 영상 노드가 교체되어도 회차 영역의 기존 split 클래스나 배치를 다시 쓰지 않는다.
                    if (playerContainer && !playerContainer.classList.contains('tvzoa-player-split') &&
                        playerContainer.querySelector('.mac-player-box') &&
                        playerContainer.querySelector('.mac-info-box .mac-episode-grid')) {
                        playerContainer.classList.add('tvzoa-player-split');
                    }
                    configureFirePlayer();
                    if (tvMode) {
                        // 새 회차/버튼 교체 때만 미설정 요소를 처리한다. 영상 재초기화는 회차를 건드리지 않는다.
                        if(updateEpisodes!==false){
                            var episodes=document.querySelectorAll('.mac-ep-btn:not([tabindex="0"]),.mac-ep-btn:not([role="button"])');
                            for (var ei=0; ei<episodes.length; ei++) {
                                if(episodes[ei].getAttribute('tabindex')!=='0') episodes[ei].setAttribute('tabindex','0');
                                if(episodes[ei].getAttribute('role')!=='button') episodes[ei].setAttribute('role','button');
                            }
                        }
                        // 앱의 재생/전체화면 버튼을 사용하도록 native video UI의 중복 포커스를 제거.
                        var mainVideo=document.querySelector('#mac-video');
                        if (mainVideo) {
                            if(mainVideo.getAttribute('tabindex')!=='-1') mainVideo.setAttribute('tabindex','-1');
                            if (mainVideo.controls) mainVideo.controls=false;
                            if (document.activeElement === mainVideo) mainVideo.blur();
                        }
                    }
                }

                function bindHistoryVideo() {
                    var historyVideo=document.querySelector('#mac-video');
                    if(historyVideo && !historyVideo.__tvzoaHistoryListener){
                        historyVideo.__tvzoaHistoryListener=true;
                        historyVideo.addEventListener('playing',function(){setTimeout(recordHistory,400);});
                        historyVideo.addEventListener('loadeddata',function(){setTimeout(recordHistory,400);});
                    }
                    recordHistory();
                }

                function refreshPlayerStructure(updateEpisodes) {
                    configurePlayerLayout(updateEpisodes);
                    bindHistoryVideo();
                }

                function cleanPageFast() {
                    if (!document.body) return;

                    var hasPlayer=location.pathname.indexOf('play.php')!==-1;
                    var pageBeforeHide=hasPlayer?null:(document.body.innerText||'').match(/(\d+)\s*\/\s*(\d+)\s*(?:page|페이지)/i);
                    if(!hasPlayer) document.querySelectorAll(tvzoaHeadingSelector).forEach(tvzoaHideListHeading);
                    document.documentElement.classList.toggle('tvzoa-search-page',tvzoaSearchPage());
                    document.querySelectorAll('form.filter-bar').forEach(function(form){tvzoaUpdateSearchForm(form,true);});

                    if (!window.__tvzoaSearchSent) {
                        var inputs = document.querySelectorAll('input');
                        for (var j = 0; j < inputs.length; j++) {
                            var el = inputs[j];
                            var ph = (el.getAttribute('placeholder') || '');
                            var nm = (el.getAttribute('name') || '').toLowerCase();
                            if (ph.indexOf('검색') !== -1 || nm.indexOf('search') !== -1 || nm === 'q' || nm === 'keyword' || nm === 'stx') {
                                if (AndroidBridge) {
                                    window.__tvzoaSearchSent = true;
                                    var form = el.closest('form');
                                    AndroidBridge.onSearchFormExtracted(JSON.stringify({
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
                        if (block.querySelector('video, iframe, form.filter-bar, .card') || block.closest('form.filter-bar, #tvzoa-bottom-pager, .card, .mac-info-box, .mac-player-box')) continue;

                        var text = (block.innerText || '').trim();
                        if (text.length === 0 || text.length > 130) continue;
                        if ((text.indexOf('티비좋아') !== -1 || ((tvMode || tabletSideMode) && text.indexOf('티비좋다') !== -1)) && text.length < 55) {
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
                            if (tvMode && !link.hasAttribute('tabindex')) {
                                link.setAttribute('tabindex', '0');
                            }
                        } catch (e) {}
                    }

                    var buttons = tvMode ? document.querySelectorAll('button, [onclick], [data-page]') : [];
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
                        // 정상 콘텐츠 포스터는 원본 이미지 비율/파일명이 광고와 비슷해도 목록에서 제거하지 않는다.
                        if (img.dataset.tvzoaHidden === '1' || ((!hasPlayer || tvMode || tabletSideMode) && img.closest('.card-img-wrap[href*="play.php"]'))) continue;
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

                    // 페이지 번호를 한 번만 읽어 포스터 아래 공통 페이지 이동 버튼에 전달한다.
                    var curPage = 1;
                    var totPage = 1;
                    var pageMatch = pageBeforeHide;
                    if (pageMatch) {
                        curPage = parseInt(pageMatch[1], 10) || 1;
                        totPage = parseInt(pageMatch[2], 10) || 1;
                        window.__tvzoaPageState=[curPage,totPage];
                    } else if(!hasPlayer && window.__tvzoaPageState) {
                        curPage=window.__tvzoaPageState[0];totPage=window.__tvzoaPageState[1];
                    }
                    if(!hasPlayer && totPage>1) {
                        Array.from(document.querySelectorAll('div,span,p,small')).forEach(function(el){
                            if(el.closest('#tvzoa-bottom-pager') || el.querySelector('a,button,form,.card,video') || el.children.length>0) return;
                            var t=(el.textContent||'').trim();
                            if(t.length<100 && /\d+\s*\/\s*\d+\s*(?:page|페이지)/i.test(t)) el.style.setProperty('display','none','important');
                        });
                        updateBottomPager(curPage,totPage);
                    }
                    bindHistoryVideo();
                    var stateKey=curPage+'/'+totPage;
                    if (AndroidBridge && AndroidBridge.onPaginationStateChanged && window.__tvzoaSentPage!==stateKey) {
                        window.__tvzoaSentPage=stateKey;
                        AndroidBridge.onPaginationStateChanged(curPage, totPage);
                    }
                    if (AndroidBridge && AndroidBridge.onPlayerStateChanged && window.__tvzoaSentPlayer!==hasPlayer) {
                        window.__tvzoaSentPlayer=hasPlayer;
                        AndroidBridge.onPlayerStateChanged(hasPlayer);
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
                    if (document.hidden || location.pathname.indexOf('play.php')===-1) return;
                    skipPreRollAdsAndPreferHighQuality(document);
                    var frames = document.querySelectorAll('iframe');
                    for (var i = 0; i < frames.length; i++) {
                        try {
                            var fDoc = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
                            if (fDoc) skipPreRollAdsAndPreferHighQuality(fDoc);
                        } catch (e) {}
                    }
                }

                window.__tvzoaCleanNow=function(){
                    // 뒤로가기 캐시/첫 표시 준비로 이미 동기 정리했으면 예약된 목록 전체 정리를 중복 실행하지 않는다.
                    if(!player && cleanTimer){clearTimeout(cleanTimer);cleanTimer=0;}
                    cleanPageFast();
                };
                window.__tvzoaCleanNow();
                runAdSkipperAllFrames();

                if (!window.__tvzoaHooksInstalled && document.documentElement) {
                    window.__tvzoaHooksInstalled = true;

                    window.addEventListener('pageshow', function(e) {
                        if(e.persisted){
                            window.__tvzoaSentPage=null;window.__tvzoaSentPlayer=null;
                            scheduleClean();
                            runAdSkipperAllFrames();
                        }
                    });

                    // 태블릿 TV 모드의 기존 키 이동/터치 레이아웃은 유지하고 포스터 포커스 시에만 잘림을 보정한다.
                    if(!tvMode && $tablet){
                        document.addEventListener('focusin',function(e){
                            if(document.documentElement.classList.contains('tvzoa-tablet-side'))
                                revealPosterCard(e.target);
                        },true);
                    }
                    if (tvMode) {
                        // Episode button은 div이므로 리모컨 OK를 한 번만 전달하고 원래 onclick을 보존한다.
                        document.addEventListener('click', function(e) {
                            var episode=e.target && e.target.closest && e.target.closest('.mac-ep-btn');
                            if (episode && AndroidBridge && AndroidBridge.onEpisodeSelected) {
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
                                    else if ((k===37 || k===38 && ei===0) && AndroidBridge) {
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
                                    if (idx%columns===0) {if(AndroidBridge) AndroidBridge.onWebViewLeftReached();}
                                    else next=idx-1;
                                } else if (k===39) {
                                    if (idx%columns<columns-1 && idx<posters.length-1) next=idx+1;
                                } else if (k===38) {
                                    if (idx>=columns) next=idx-columns;
                                    else if (gi>0) {
                                        var prev=Array.from(rows[gi-1].querySelectorAll('a.card-img-wrap[href*="play.php"]')).filter(isVisibleFocus);
                                        focusTvItem(prev[Math.max(0,prev.length-columns+idx%columns)] || prev[prev.length-1]);
                                    } else {
                                        if(!tvzoaSearchPage()) window.scrollTo(0,0);
                                        var filter=Array.from(document.querySelectorAll('form.filter-bar select')).find(isVisibleFocus);
                                        if (filter) focusTvItem(filter);
                                        else if (AndroidBridge) AndroidBridge.onWebViewTopReached();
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
                                } else if(k===37 && AndroidBridge) AndroidBridge.onWebViewLeftReached();
                                return;
                            }
                            if (el.closest('form.filter-bar') && k===38 && AndroidBridge) {
                                e.preventDefault();e.stopPropagation();AndroidBridge.onWebViewTopReached();return;
                            }
                            if (el.closest('form.filter-bar') && k===40) {
                                var first=Array.from(document.querySelectorAll('a.card-img-wrap[href*="play.php"]')).find(isVisibleFocus);
                                if(first){e.preventDefault();e.stopPropagation();focusTvItem(first);return;}
                            }
                            if (k===38 && window.scrollY<=30 && el.getBoundingClientRect().top<240 && AndroidBridge) {
                                e.preventDefault();e.stopPropagation();AndroidBridge.onWebViewTopReached();
                            }
                        }, true);
                    }

                    // 여러 DOM 변경을 한 번에 모아 정리하고 내부 페이지 버튼 갱신은 무시한다.
                    var cleanTimer=0;
                    function scheduleClean() {
                        if(cleanTimer) return;
                        cleanTimer=setTimeout(function(){
                            cleanTimer=0;
                            if(!document.hidden) cleanPageFast();
                        },180);
                    }
                    window.__tvzoaScheduleClean=scheduleClean;
                    var playerRefreshTimer=0, episodeRefreshPending=false;
                    function schedulePlayerRefresh(updateEpisodes) {
                        // 같은 프레임의 여러 변경을 합치되 회차 변경 플래그는 잃지 않는다.
                        if(updateEpisodes!==false) episodeRefreshPending=true;
                        if(playerRefreshTimer) return;
                        playerRefreshTimer=setTimeout(function(){
                            playerRefreshTimer=0;
                            if(!document.hidden){
                                var refreshEpisodes=episodeRefreshPending;
                                episodeRefreshPending=false;
                                refreshPlayerStructure(refreshEpisodes);
                            }
                        },0);
                    }
                    var episodeStructure='.mac-player-container,.mac-info-box,.mac-episode-grid,.mac-ep-btn';
                    var videoStructure='.mac-player-container,.mac-player-box,#mac-video';
                    function touchesStructure(changed,selector) {
                        return changed.some(function(n){
                            return n.nodeType===1&&(n.matches(selector)||n.querySelector(selector));
                        });
                    }
                    // 사진/카드가 추가되는 것은 목록 전체의 HTML을 다시 정리할 이유가 아니다.
                    // 폼, 페이지 번호, 외부 링크 등의 실제 구조 변화는 이전처럼 일반 정리 경로로 보낸다.
                    function collectPosterLinks(node,links){
                        if(!links||!node||node.nodeType!==1||!document.documentElement.contains(node))return;
                        if(node.matches(posterLinkSelector))links.add(node);
                        node.querySelectorAll(posterLinkSelector).forEach(function(a){links.add(a);});
                        var card=node.closest('.card');
                        if(card)card.querySelectorAll(posterLinkSelector).forEach(function(a){links.add(a);});
                    }
                    function hasOtherControls(n){
                        if(!n||n.nodeType!==1)return false;
                        var selector='form,iframe,video,button,input,select,a[href]:not([href*="play.php"]):not([href*="detail.php"])';
                        return n.matches(selector)||!!n.querySelector(selector);
                    }
                    function posterOnlyMutation(node,changed){
                        if(!node||!changed.length)return false;
                        var card=node.closest('.card');
                        if(card&&card.querySelector(posterLinkSelector))
                            return changed.every(function(n){return n.nodeType===3 || (n.nodeType===1&&!hasOtherControls(n));});
                        if(node.matches('.tvzoa-poster-grid,.grid'))
                            return changed.every(function(n){return n.nodeType===3 || (n.nodeType===1&&n.matches('.card')&&!!n.querySelector(posterLinkSelector)&&!hasOtherControls(n));});
                        return false;
                    }
                    var observer = new MutationObserver(function(records) {
                        var isPlayer=location.pathname.indexOf('play.php')!==-1, full=false, playerChanged=false, episodesChanged=false;
                        var touchedForms=!isPlayer&&!tvMode?new Set():null;
                        var touchedPosters=!isPlayer?new Set():null;
                        records.forEach(function(r){
                            var node=r.target.nodeType===1?r.target:r.target.parentElement;
                            if(!node||node.closest('#tvzoa-bottom-pager'))return;
                            var changed=Array.from(r.addedNodes).concat(Array.from(r.removedNodes));
                            if(!isPlayer){
                                if(posterOnlyMutation(node,changed)){
                                    // 포스터 내부 또는 새 카드 변경: 배치/리모컨 포커스 속성만 갱신한다.
                                    var card=node.closest('.card');
                                    if(card)collectPosterLinks(card,touchedPosters);
                                    changed.forEach(function(n){collectPosterLinks(n,touchedPosters);});
                                    return;
                                }
                                changed.forEach(function(n){collectPosterLinks(n,touchedPosters);});
                                // 뒤늦게 생긴 일반 목록 제목도 다음 화면 그리기 전에 제거한다.
                                if(node.matches(tvzoaHeadingSelector))tvzoaHideListHeading(node);
                                var marked=node.parentElement&&node.parentElement.closest('[data-tvzoa-list-heading="1"]');
                                if(marked)tvzoaHideListHeading(marked);
                                changed.forEach(function(n){
                                    if(n.nodeType!==1)return;
                                    if(n.matches(tvzoaHeadingSelector))tvzoaHideListHeading(n);
                                    n.querySelectorAll(tvzoaHeadingSelector).forEach(tvzoaHideListHeading);
                                });
                                // 휴대폰/태블릿 목록에서 파싱 뒤 추가되는 중복 검색폼도 전체 재정리 타이머를 기다리지 않는다.
                                if(touchedForms){
                                    var parentForm=node.closest('form.filter-bar');
                                    if(parentForm)touchedForms.add(parentForm);
                                    changed.forEach(function(n){
                                        if(n.nodeType!==1 || !n.isConnected)return;
                                        if(n.matches('form.filter-bar'))touchedForms.add(n);
                                        n.querySelectorAll('form.filter-bar').forEach(function(f){touchedForms.add(f);});
                                    });
                                }
                                if(r.type==='characterData')return;
                                if(changed.length&&changed.every(function(n){return n.nodeType===1&&n.id==='tvzoa-bottom-pager';}))return;
                                if((tvMode||document.documentElement.classList.contains('tvzoa-tablet-side'))&&
                                    changed.every(function(n){return n.nodeType===3;}))return;
                                full=true;
                                return;
                            }
                            if(r.type!=='childList')return;
                            // 영상 교체와 회차 목록 구조 변경을 구분한다. 버퍼링/영상 변경만으로 회차를 재처리하지 않는다.
                            var episodeMutation=touchesStructure(changed,episodeStructure);
                            var videoMutation=touchesStructure(changed,videoStructure);
                            if(episodeMutation||videoMutation){
                                playerChanged=true;
                                if(episodeMutation) episodesChanged=true;
                                return;
                            }
                            if(node.closest('.mac-player-box,.mac-info-box,.mac-episode-grid,.mac-ep-btn'))return;
                            // 플레이어 내부의 비구조적 변화는 전체 스캔하지 않는다.
                            if(node.closest('.mac-player-container'))return;
                            if(changed.some(function(n){return n.nodeType===1;}))full=true;
                        });
                        if(touchedPosters&&touchedPosters.size){
                            configurePosterCards(Array.from(touchedPosters));
                            // 첫 HTML에는 페이지 정보만 있고 카드가 나중에 들어오는 경우에도 하단 페이저는 유지한다.
                            var state=window.__tvzoaPageState;
                            if(!full && state && state[1]>1 && !document.getElementById('tvzoa-bottom-pager'))
                                updateBottomPager(state[0],state[1]);
                        }
                        if(touchedForms)touchedForms.forEach(function(f){if(document.documentElement.contains(f))tvzoaUpdateSearchForm(f,true);});
                        if(full)scheduleClean();
                        else if(playerChanged)schedulePlayerRefresh(episodesChanged);
                    });
                    observer.observe(document.documentElement, {childList:true,subtree:true,characterData:!player});
                    if(window.__tvzoaStopEarlyStyleObserver)window.__tvzoaStopEarlyStyleObserver();
                    document.addEventListener('visibilitychange',function(){
                        if(!document.hidden){
                            if(location.pathname.indexOf('play.php')!==-1) schedulePlayerRefresh();
                            else scheduleClean();
                            runAdSkipperAllFrames();
                        }
                    });
                    // 목록에서는 영상/광고 스캔 타이머가 필요하지 않다.
                    if(location.pathname.indexOf('play.php')!==-1) setInterval(runAdSkipperAllFrames, 350);
                }
                return 'READY';
            })();
        """.trimIndent()

        view?.evaluateJavascript(js) { result ->
            // The listener may not have been injected into a redirect/restored page on
            // some WebView versions. Switch only this document to the validated fallback.
            if (result == "\"BRIDGE_UNAVAILABLE\"" && expectedGeneration == pageGeneration &&
                bridgePageToken == token && view === webView) {
                bridgePromptForPage = true
            }
            onReady?.invoke(result == "\"READY\"")
        }
    }
}
// === END OF FILE ===

