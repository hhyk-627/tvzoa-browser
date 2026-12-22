package com.simple.tvbrowser

import org.json.JSONArray
import org.json.JSONObject

/** Strictly bounded native command envelope; unknown or malformed calls fail closed. */
internal data class SecureBridgeCall(val action: String, val args: JSONArray) {
    companion object {
        private val arity = mapOf(
            "onWatchHistoryRecord" to 1, "onPageRequested" to 1,
            "onPageJumpRequested" to 0, "onSearchFormExtracted" to 1,
            "onPlayerStateChanged" to 1, "onPaginationStateChanged" to 2,
            "onWebViewLeftReached" to 0, "onEpisodeSelected" to 0,
            "onWebViewTopReached" to 0
        )

        fun parse(raw: String, expectedToken: String): SecureBridgeCall? {
            if (raw.length > 16384 || expectedToken.isBlank()) return null
            return try {
                val obj = JSONObject(raw)
                if (obj.opt("token") != expectedToken) return null
                val action = obj.opt("action") as? String ?: return null
                val count = arity[action] ?: return null
                val args = obj.optJSONArray("args") ?: return null
                if (args.length() != count) return null
                SecureBridgeCall(action, args)
            } catch (_: Exception) { null }
        }
    }
}
