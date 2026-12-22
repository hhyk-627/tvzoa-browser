package com.simple.tvbrowser

/** Opt-in, in-memory WebView request diagnostics. Never logs full URLs or sends data. */
internal class HttpRequestAudit {
    data class Snapshot(
        val active: Boolean,
        val started: Boolean,
        val httpsObserved: Long,
        val httpObserved: Long,
        val httpFiltered: Long,
        val httpPassed: Long,
        val httpMainNavigations: Long,
        val httpMainRedirects: Long,
        val hosts: List<String>
    )

    @Volatile
    var isActive = false
        private set
    private var started = false
    private var httpsObserved = 0L
    private var httpObserved = 0L
    private var httpFiltered = 0L
    private var httpPassed = 0L
    private var httpMainNavigations = 0L
    private var httpMainRedirects = 0L
    private val hosts = linkedSetOf<String>()

    @Synchronized
    fun start() {
        httpsObserved = 0
        httpObserved = 0
        httpFiltered = 0
        httpPassed = 0
        httpMainNavigations = 0
        httpMainRedirects = 0
        hosts.clear()
        started = true
        isActive = true
    }

    @Synchronized
    fun stop() { isActive = false }

    @Synchronized
    fun recordResource(scheme: String?, host: String?, filtered: Boolean) {
        if (!isActive) return
        when {
            scheme.equals("https", ignoreCase = true) -> httpsObserved++
            scheme.equals("http", ignoreCase = true) -> {
                httpObserved++
                if (filtered) httpFiltered++
                else {
                    httpPassed++
                    if (host != null && hosts.size < 8) hosts.add(host.take(253))
                }
            }
        }
    }

    @Synchronized
    fun recordMainNavigation() { if (isActive) httpMainNavigations++ }

    @Synchronized
    fun recordMainRedirect() { if (isActive) httpMainRedirects++ }

    @Synchronized
    fun snapshot() = Snapshot(isActive, started, httpsObserved, httpObserved,
        httpFiltered, httpPassed, httpMainNavigations, httpMainRedirects, hosts.toList())
}
