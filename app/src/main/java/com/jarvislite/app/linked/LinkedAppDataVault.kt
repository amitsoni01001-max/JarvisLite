package com.jarvislite.app.linked

import android.content.Context
import com.jarvislite.app.model.LinkedAppDataVaultHelper
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppNotificationEntry
import com.jarvislite.app.model.LinkedAppScreenCache
import com.jarvislite.app.model.LinkedAppVaultSummary
import com.jarvislite.app.safety.SensitiveAppBlocklist
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Thread-safe background data vault enabling zero-open voice access to Personal Linked Apps.
 * Holds sanitized notifications, passive screen-visit text caches, and HTTPS endpoint fetcher.
 */
object LinkedAppDataVault {

    private const val MAX_NOTIFS_PER_PKG = 25
    private const val MAX_ENDPOINT_BYTES = 16 * 1024
    private const val VAULT_FILENAME = "linked_app_vault_v1.json"

    private val lock = Any()
    private val notifMap = ConcurrentHashMap<String, MutableList<LinkedAppNotificationEntry>>()
    private val screenCacheMap = ConcurrentHashMap<String, LinkedAppScreenCache>()

    private val _vaultVersion = MutableStateFlow(0L)
    val vaultVersion: StateFlow<Long> = _vaultVersion.asStateFlow()

    @Volatile
    private var vaultFile: File? = null

    @Volatile
    private var persistScheduled = false

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val htmlTagRegex = Regex("<[^>]+>")

    private val endpointClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    fun init(context: Context) {
        val file = File(context.applicationContext.filesDir, VAULT_FILENAME)
        vaultFile = file
        ioScope.launch {
            loadFromDisk(file)
        }
    }

    private fun loadFromDisk(file: File) {
        if (!file.exists()) return
        runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return
            val root = JSONObject(raw)
            synchronized(lock) {
                val notifsObj = root.optJSONObject("notifications")
                if (notifsObj != null) {
                    val keys = notifsObj.keys()
                    while (keys.hasNext()) {
                        val pkg = keys.next()
                        if (SensitiveAppBlocklist.isBlockedPackage(pkg)) continue
                        val arr = notifsObj.optJSONArray(pkg) ?: continue
                        val list = mutableListOf<LinkedAppNotificationEntry>()
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val id = o.optString("id")
                            val text = o.optString("text")
                            if (id.isBlank() && text.isBlank()) continue
                            list.add(
                                LinkedAppNotificationEntry(
                                    id = id,
                                    packageName = pkg,
                                    title = o.optString("title"),
                                    text = text,
                                    subText = o.optString("subText"),
                                    sender = o.optString("sender"),
                                    timestampMs = o.optLong("timestampMs", 0L),
                                    isActive = false
                                )
                            )
                        }
                        if (list.isNotEmpty()) {
                            notifMap[pkg] = list.take(MAX_NOTIFS_PER_PKG).toMutableList()
                        }
                    }
                }
                val cachesObj = root.optJSONObject("screenCaches")
                if (cachesObj != null) {
                    val keys = cachesObj.keys()
                    while (keys.hasNext()) {
                        val pkg = keys.next()
                        if (SensitiveAppBlocklist.isBlockedPackage(pkg)) continue
                        val o = cachesObj.optJSONObject(pkg) ?: continue
                        val summary = o.optString("summaryText")
                        if (summary.isNotBlank()) {
                            screenCacheMap[pkg] = LinkedAppScreenCache(
                                packageName = pkg,
                                summaryText = summary,
                                capturedAtMs = o.optLong("capturedAtMs", 0L)
                            )
                        }
                    }
                }
            }
            bumpVersion()
        }
    }

    private fun schedulePersist() {
        val file = vaultFile ?: return
        synchronized(lock) {
            if (persistScheduled) return
            persistScheduled = true
        }
        ioScope.launch {
            delay(1200L)
            val snapshot = synchronized(lock) {
                persistScheduled = false
                serializeLocked()
            }
            runCatching {
                file.writeText(snapshot)
            }
        }
    }

    private fun serializeLocked(): String {
        val notifsObj = JSONObject()
        for ((pkg, entries) in notifMap) {
            if (SensitiveAppBlocklist.isBlockedPackage(pkg)) continue
            val arr = JSONArray()
            entries.take(MAX_NOTIFS_PER_PKG).forEach { e ->
                arr.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("title", e.title)
                        .put("text", e.text)
                        .put("subText", e.subText)
                        .put("sender", e.sender)
                        .put("timestampMs", e.timestampMs)
                )
            }
            notifsObj.put(pkg, arr)
        }
        val cachesObj = JSONObject()
        for ((pkg, cache) in screenCacheMap) {
            if (SensitiveAppBlocklist.isBlockedPackage(pkg)) continue
            cachesObj.put(
                pkg,
                JSONObject()
                    .put("summaryText", cache.summaryText)
                    .put("capturedAtMs", cache.capturedAtMs)
            )
        }
        return JSONObject()
            .put("notifications", notifsObj)
            .put("screenCaches", cachesObj)
            .toString()
    }

    private fun bumpVersion() {
        _vaultVersion.value = _vaultVersion.value + 1L
    }

    fun recordNotification(entry: LinkedAppNotificationEntry) {
        if (entry.packageName.isBlank() || SensitiveAppBlocklist.isBlockedPackage(entry.packageName)) return
        val cleanTitle = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(entry.title).take(120)
        val cleanText = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(entry.text).take(420)
        val cleanSub = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(entry.subText).take(100)
        val cleanSender = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(entry.sender).take(80)
        if (cleanTitle.isEmpty() && cleanText.isEmpty()) return

        val sanitized = entry.copy(
            title = cleanTitle,
            text = cleanText,
            subText = cleanSub,
            sender = cleanSender
        )
        synchronized(lock) {
            val list = notifMap.getOrPut(sanitized.packageName) { mutableListOf() }
            // Avoid exact duplicate spam from reposted ongoing notifications
            list.removeAll { it.id == sanitized.id }
            val top = list.firstOrNull()
            if (top != null &&
                top.title == sanitized.title &&
                top.text == sanitized.text &&
                (sanitized.timestampMs - top.timestampMs) < 10_000L
            ) {
                list[0] = sanitized
            } else {
                list.add(0, sanitized)
            }
            while (list.size > MAX_NOTIFS_PER_PKG) {
                list.removeAt(list.lastIndex)
            }
        }
        bumpVersion()
        schedulePersist()
    }

    fun markNotificationRemoved(packageName: String, notifId: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        var changed = false
        synchronized(lock) {
            val list = notifMap[pkg] ?: return
            for (i in list.indices) {
                if (list[i].id == notifId && list[i].isActive) {
                    list[i] = list[i].copy(isActive = false)
                    changed = true
                }
            }
        }
        if (changed) bumpVersion()
    }

    fun syncActiveNotifications(activeEntries: List<LinkedAppNotificationEntry>) {
        val grouped = activeEntries
            .filter { !SensitiveAppBlocklist.isBlockedPackage(it.packageName) }
            .groupBy { it.packageName }
        synchronized(lock) {
            // Mark previously active notifications inactive if no longer present
            for ((pkg, list) in notifMap) {
                val activeIds = grouped[pkg]?.map { it.id }?.toSet().orEmpty()
                for (i in list.indices) {
                    if (list[i].isActive && list[i].id !in activeIds) {
                        list[i] = list[i].copy(isActive = false)
                    }
                }
            }
        }
        activeEntries.forEach { recordNotification(it) }
    }

    fun updateScreenCache(packageName: String, summaryText: String, capturedAtMs: Long = System.currentTimeMillis()) {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || SensitiveAppBlocklist.isBlockedPackage(pkg)) return
        val clean = LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(summaryText).take(1800)
        if (clean.length < 4) return
        screenCacheMap[pkg] = LinkedAppScreenCache(
            packageName = pkg,
            summaryText = clean,
            capturedAtMs = capturedAtMs
        )
        bumpVersion()
        schedulePersist()
    }

    fun getNotifications(packageName: String): List<LinkedAppNotificationEntry> {
        synchronized(lock) {
            return notifMap[packageName]?.toList().orEmpty()
        }
    }

    fun getScreenCache(packageName: String): LinkedAppScreenCache? {
        return screenCacheMap[packageName]
    }

    fun clearPackage(packageName: String) {
        synchronized(lock) {
            notifMap.remove(packageName)
            screenCacheMap.remove(packageName)
        }
        bumpVersion()
        schedulePersist()
    }

    fun clearAll() {
        synchronized(lock) {
            notifMap.clear()
            screenCacheMap.clear()
        }
        bumpVersion()
        schedulePersist()
    }

    fun buildVaultSummaries(linkedApps: List<LinkedAppItem>): Map<String, LinkedAppVaultSummary> {
        val result = LinkedHashMap<String, LinkedAppVaultSummary>(linkedApps.size)
        synchronized(lock) {
            for (app in linkedApps) {
                val notifs = notifMap[app.packageName].orEmpty()
                val activeCount = notifs.count { it.isActive }
                val latest = notifs.firstOrNull()
                val preview = latest?.let {
                    val head = it.sender.ifBlank { it.title }
                    if (head.isNotBlank() && it.text.isNotBlank()) "$head: ${it.text}" else it.text.ifBlank { head }
                }.orEmpty().take(80)
                val cache = screenCacheMap[app.packageName]
                result[app.packageName] = LinkedAppVaultSummary(
                    packageName = app.packageName,
                    activeNotifCount = activeCount,
                    recentNotifCount = notifs.size,
                    lastNotifPreview = preview,
                    lastNotifAtMs = latest?.timestampMs ?: 0L,
                    hasScreenCache = cache != null && cache.summaryText.isNotBlank(),
                    screenCacheAtMs = cache?.capturedAtMs ?: 0L,
                    hasEndpoint = LinkedAppDataVaultHelper.isSafeDataEndpointUrl(app.dataEndpointUrl)
                )
            }
        }
        return result
    }

    /**
     * Fetches a user-configured public HTTPS JSON/text endpoint safely without opening any app.
     */
    fun fetchLiveEndpointText(
        url: String,
        rawHeader: String = "",
        client: OkHttpClient = endpointClient
    ): Result<String> {
        val cleanUrl = url.trim()
        if (!LinkedAppDataVaultHelper.isSafeDataEndpointUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("Only safe public HTTPS data URLs are allowed."))
        }
        return runCatching {
            val builder = Request.Builder()
                .url(cleanUrl)
                .get()
                .header("Accept", "application/json, text/plain, */*")
            LinkedAppDataVaultHelper.parseHeaderLine(rawHeader)?.let { (k, v) ->
                builder.header(k, v)
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}")
                }
                val body = resp.body ?: error("Empty response")
                val rawBytes = body.byteStream().use { ins ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(2048)
                    var total = 0
                    while (total < MAX_ENDPOINT_BYTES) {
                        val read = ins.read(buf, 0, minOf(buf.size, MAX_ENDPOINT_BYTES - total))
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                    }
                    out.toByteArray()
                }
                val text = rawBytes.toString(Charsets.UTF_8)
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val cleaned = if (contentType.contains("html")) {
                    text.replace(htmlTagRegex, " ")
                } else {
                    text
                }
                LinkedAppDataVaultHelper.sanitizeSensitiveDataFromText(cleaned).take(3000)
            }
        }
    }
}
