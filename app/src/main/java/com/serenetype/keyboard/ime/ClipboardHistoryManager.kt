package com.serenetype.keyboard.ime

import com.serenetype.keyboard.data.isUserStorageUnlocked

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal class ClipboardHistoryManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val clipboardManager: ClipboardManager =
        context.getSystemService(ClipboardManager::class.java)
    private val clipPrefs: android.content.SharedPreferences?
        get() {
            if (!context.isUserStorageUnlocked()) return null
            return cachedCePrefs ?: synchronized(this) {
                cachedCePrefs ?: run {
                    val ce = context.getSharedPreferences("serene_clip_state", Context.MODE_PRIVATE)
                    runCatching {
                        val de = context.createDeviceProtectedStorageContext()
                            .getSharedPreferences("serene_clip_state", Context.MODE_PRIVATE)
                        if (de.contains("clip_history_json")) {
                            if (!ce.contains("clip_history_json")) {
                                ce.edit()
                                    .putString("clip_history_json", de.getString("clip_history_json", null))
                                    .putString("dismissed_text", de.getString("dismissed_text", null))
                                    .putLong("dismissed_ts", de.getLong("dismissed_ts", -1L))
                                    .putString("last_captured_text", de.getString("last_captured_text", null))
                                    .putLong("last_captured_ts", de.getLong("last_captured_ts", -1L))
                                    .putStringSet("dismissed_set", de.getStringSet("dismissed_set", null))
                                    .apply()
                            }
                            de.edit().clear().apply()
                        }
                    }
                    ce.also { cachedCePrefs = it }
                }
            }
        }

    @Volatile
    private var cachedCePrefs: android.content.SharedPreferences? = null

    val history = mutableStateListOf<String>()
    var oneTimeSensitiveClip by mutableStateOf<String?>(null)
        private set
    @Volatile
    private var sensitiveOneTimeEnabled: Boolean = true

    fun setSensitiveOneTimeEnabled(enabled: Boolean) {
        sensitiveOneTimeEnabled = enabled
        if (!enabled) oneTimeSensitiveClip = null
    }

    fun dismissOneTimeSensitiveClip() {
        dismissedSensitiveText = oneTimeSensitiveClip
        dismissedSensitiveTs = lastSensitiveClipTs
        lastSensitiveCapturedElapsedMs = -1L
        oneTimeSensitiveClip = null
    }
    private var lastSensitiveClipTs: Long = -1L
    private var lastSensitiveCapturedElapsedMs: Long = -1L
    private var dismissedSensitiveText: String? = null
    private var dismissedSensitiveTs: Long = -1L
    @Volatile
    private var latestPinnedClips: List<String> = emptyList()
    private val dismissedClipTexts = LinkedHashSet<String>()
    private var lastCapturedClipText: String? = null
    private var lastCapturedClipTimestamp: Long = -1L
    private var persistedDismissedText: String? = null
    private var persistedDismissedTs: Long = -1L
    @Volatile
    private var incognitoActive: Boolean = false

    fun setIncognito(active: Boolean) {
        incognitoActive = active
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureClipboard(fromListener = true)
    }

    fun init() {
        persistedDismissedText = clipPrefs?.getString("dismissed_text", null)
        persistedDismissedTs = clipPrefs?.getLong("dismissed_ts", -1L) ?: -1L
        lastCapturedClipText = clipPrefs?.getString("last_captured_text", persistedDismissedText)
        lastCapturedClipTimestamp = clipPrefs?.getLong("last_captured_ts", persistedDismissedTs) ?: persistedDismissedTs
        clipPrefs?.getStringSet("dismissed_set", null)?.let { dismissedClipTexts.addAll(it) }
        loadPersistedHistory()
        clipboardManager.addPrimaryClipChangedListener(clipListener)
        captureClipboard(fromListener = false)
    }

    private fun loadPersistedHistory() {
        val raw = clipPrefs?.getString("clip_history_json", null) ?: return
        runCatching {
            val arr = org.json.JSONArray(raw)
            val loaded = LinkedHashSet<String>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty() && item !in dismissedClipTexts) { loaded.add(item) }
            }
            history.clear()
            history.addAll(loaded.take(20))
        }
    }

    private fun persistHistory() {
        val snapshot = history.toList()
        val lastText = lastCapturedClipText
        val lastTs = lastCapturedClipTimestamp
        scope.launch(Dispatchers.IO) {
            val arr = org.json.JSONArray()
            snapshot.forEach { arr.put(it) }
            clipPrefs?.edit()
                ?.putString("clip_history_json", arr.toString())
                ?.putString("last_captured_text", lastText)
                ?.putLong("last_captured_ts", lastTs)
                ?.apply()
        }
    }

    fun destroy() {
        clipboardManager.removePrimaryClipChangedListener(clipListener)
    }

    fun updatePinnedClips(pinned: List<String>) {
        latestPinnedClips = pinned
    }

    fun currentPrimaryClipText(): String? = runCatching {
        val clip = clipboardManager.primaryClip
        if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0)?.coerceToText(context)?.toString()
        } else null
    }.getOrNull()

    fun captureClipboard(fromListener: Boolean = false) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            scope.launch { captureClipboard(fromListener) }
            return
        }
        if (incognitoActive) return
        if (!clipboardManager.hasPrimaryClip()) return
        val desc = runCatching { clipboardManager.primaryClipDescription }.getOrNull() ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isSensitive = desc.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            if (isSensitive) {
                if (sensitiveOneTimeEnabled) {
                    val sensitiveTs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) desc.timestamp else -1L
                    val elapsedFresh = sensitiveTs > 0L && sensitiveTs == lastSensitiveClipTs &&
                        lastSensitiveCapturedElapsedMs > 0L &&
                        (SystemClock.elapsedRealtime() - lastSensitiveCapturedElapsedMs) in 0L..90_000L
                    val isFresh = fromListener || elapsedFresh
                    if (isFresh) {
                        val sensitiveText = runCatching {
                            val c = clipboardManager.primaryClip
                            if (c != null && c.itemCount > 0) c.getItemAt(0)?.coerceToText(context)?.toString() else null
                        }.getOrNull()
                        if (!sensitiveText.isNullOrEmpty()) {
                            val alreadyDismissed = !fromListener &&
                                ((sensitiveTs > 0L && sensitiveTs == dismissedSensitiveTs) || sensitiveText == dismissedSensitiveText)
                            if (!alreadyDismissed) {
                                if (fromListener || sensitiveTs != lastSensitiveClipTs) {
                                    lastSensitiveCapturedElapsedMs = SystemClock.elapsedRealtime()
                                }
                                lastSensitiveClipTs = sensitiveTs
                                if (fromListener) {
                                    dismissedSensitiveTs = -1L
                                    dismissedSensitiveText = null
                                }
                                oneTimeSensitiveClip = sensitiveText
                            }
                        }
                    }
                }
                return
            }
        }

        val descTs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) desc.timestamp else -1L
        if (!fromListener && descTs > 0L) {
            if (descTs == lastCapturedClipTimestamp || descTs == persistedDismissedTs) return
        }

        val clip = runCatching { clipboardManager.primaryClip }.getOrNull() ?: return
        val text = runCatching {
            clip.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()?.trim() ?: return
        if (text.isEmpty()) return

        val timestamp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) clip.description.timestamp else -1L
        val dismissedText = persistedDismissedText
        val dismissedTs = persistedDismissedTs

        if (!fromListener) {
            if (text in dismissedClipTexts) return
            if (timestamp > 0L && (timestamp == lastCapturedClipTimestamp || (timestamp == dismissedTs && text == dismissedText))) return
            if (timestamp <= 0L && (text == lastCapturedClipText || text == dismissedText)) return
        } else {
            if (timestamp > 0L && timestamp == lastCapturedClipTimestamp && text == lastCapturedClipText) return
            if (timestamp <= 0L && text == lastCapturedClipText) return
            if (dismissedClipTexts.remove(text)) {
                val dismissedSnapshot = HashSet(dismissedClipTexts)
                scope.launch(Dispatchers.IO) {
                    clipPrefs?.edit()?.putStringSet("dismissed_set", dismissedSnapshot)?.apply()
                }
            }
        }

        lastCapturedClipText = text
        if (timestamp > 0L) lastCapturedClipTimestamp = timestamp

        if (sensitiveOneTimeEnabled && fromListener) {
            val otp = extractOtpCode(text)
            if (otp != null) {
                lastSensitiveClipTs = timestamp
                lastSensitiveCapturedElapsedMs = SystemClock.elapsedRealtime()
                oneTimeSensitiveClip = otp
                return
            }
        }
        if (text !in latestPinnedClips) {
            history.remove(text)
            history.add(0, text)
            if (history.size > 20) {
                history.removeAt(history.lastIndex)
            }
        }
        persistHistory()
    }

    companion object {
        private val OTP_KEYWORD_REGEX = Regex("""(?iu)\b(code|otp|pin|passcode|verification|confirm|код|пароль|подтверждения|смс|sms)\b""")
        private val OTP_DIGITS_REGEX = Regex("""(?<!\d)(\d{4,8})(?!\d)""")
        private val OTP_ONLY_DIGITS_REGEX = Regex("""^\d{4,8}$""")

        fun extractOtpCode(text: String): String? {
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.length > 180) return null
            if (OTP_ONLY_DIGITS_REGEX.matches(trimmed)) return trimmed
            if (!OTP_KEYWORD_REGEX.containsMatchIn(trimmed)) return null
            return OTP_DIGITS_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
        }
    }

    private fun recordDismissed(text: String) {
        if (text.length <= 2048) {
            dismissedClipTexts.add(text)
        }
        if (dismissedClipTexts.size > 40) {
            val first = dismissedClipTexts.firstOrNull()
            if (first != null) dismissedClipTexts.remove(first)
        }
        val dismissedSnapshot = HashSet(dismissedClipTexts)
        val isLast = text == lastCapturedClipText
        val lastTs = lastCapturedClipTimestamp
        if (isLast) {
            persistedDismissedText = text
            persistedDismissedTs = lastTs
        }
        scope.launch(Dispatchers.IO) {
            val editor = clipPrefs?.edit()?.putStringSet("dismissed_set", dismissedSnapshot)
            if (isLast) {
                editor?.putString("dismissed_text", text)?.putLong("dismissed_ts", lastTs)
            }
            editor?.apply()
        }
    }

    private inline fun runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            scope.launch(Dispatchers.Main.immediate) { block() }
        }
    }

    fun removeClip(text: String) = runOnMain {
        history.remove(text)
        recordDismissed(text)
        persistHistory()
    }

    fun clearAll() = runOnMain {
        history.forEach { if (it.length <= 2048) dismissedClipTexts.add(it) }
        lastCapturedClipText?.let { if (it.length <= 2048) dismissedClipTexts.add(it) }
        if (dismissedClipTexts.size > 40) {
            val keep = dismissedClipTexts.toList().takeLast(40)
            dismissedClipTexts.clear()
            dismissedClipTexts.addAll(keep)
        }
        val lastText = lastCapturedClipText
        val lastTs = lastCapturedClipTimestamp
        persistedDismissedText = lastText
        persistedDismissedTs = lastTs
        val dismissedSnapshot = HashSet(dismissedClipTexts)
        scope.launch(Dispatchers.IO) {
            clipPrefs?.edit()
                ?.putString("dismissed_text", lastText)
                ?.putLong("dismissed_ts", lastTs)
                ?.putStringSet("dismissed_set", dismissedSnapshot)
                ?.remove("clip_history_json")
                ?.apply()
        }
        history.clear()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { clipboardManager.clearPrimaryClip() }
        }
    }

    fun onTogglePin(text: String) = runOnMain {
        val wasPinned = text in latestPinnedClips
        if (!wasPinned) {
            latestPinnedClips = latestPinnedClips + text
            history.remove(text)
        } else {
            latestPinnedClips = latestPinnedClips.filter { it != text }
            history.remove(text)
            history.add(0, text)
            if (history.size > 20) {
                history.removeAt(history.lastIndex)
            }
        }
        persistHistory()
    }

    fun onRemovePinned(text: String): Boolean {
        val wasPinned = text in latestPinnedClips
        runOnMain {
            history.remove(text)
            if (wasPinned) {
                latestPinnedClips = latestPinnedClips.filter { it != text }
                recordDismissed(text)
            }
            persistHistory()
        }
        return wasPinned
    }

    fun onClearPinned() = runOnMain {
        val pinnedSnapshot = latestPinnedClips.toSet()
        latestPinnedClips = emptyList()
        history.removeAll { it in pinnedSnapshot }
        persistHistory()
    }
}
