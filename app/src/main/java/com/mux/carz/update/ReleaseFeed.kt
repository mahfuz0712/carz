package com.mux.carz.update

import com.mux.carz.utils.Version
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A published release that is newer than the installed game. */
data class Update(val version: String, val url: String, val size: Long, val sha256: String?, val notes: String)

/** Reads the newest release of the game from GitHub. Both calls block; use a background thread. */
object ReleaseFeed {
    private const val LATEST = "https://api.github.com/repos/mahfuz0712/carz/releases/latest"

    /** Null when the installed version is up to date. */
    @Throws(IOException::class)
    fun newerThan(current: String): Update? {
        val connection = open(LATEST)
        val body = try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
        return try {
            read(JSONObject(body), current)
        } catch (e: org.json.JSONException) {
            throw IOException("Unreadable release", e)
        }
    }

    private fun read(release: JSONObject, current: String): Update? {
        val version = release.getString("tag_name")
        if (!Version.isNewer(version, current)) return null
        val assets = release.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.getString("name")
            val url = asset.getString("browser_download_url")
            if (!name.endsWith(".apk") || "arm64-v8a" !in name || !url.startsWith("https://github.com/")) continue
            val digest = asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
            val notes = if (release.isNull("body")) "" else release.optString("body")
            return Update(version, url, asset.getLong("size"), digest, notes)
        }
        return null
    }

    fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "Carz")
    }
}
