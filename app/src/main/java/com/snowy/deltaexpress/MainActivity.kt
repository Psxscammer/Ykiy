package com.snowy.deltaexpress

import android.app.Activity
import android.os.Bundle
import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.widget.*
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("delta_express_v2", MODE_PRIVATE) }
    private val bg = Color.rgb(15, 15, 18)
    private val panel = Color.rgb(29, 29, 34)
    private val red = Color.rgb(235, 45, 58)
    private val white = Color.WHITE
    private val muted = Color.rgb(170, 170, 180)

    private lateinit var url: EditText
    private lateinit var key: EditText
    private lateinit var status: TextView
    private lateinit var history: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
        handleDeepLink(intent)
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && prefs.getBoolean("waiting_for_browser", false)) {
            prefs.edit().putBoolean("waiting_for_browser", false).apply()
            status.text = "Back from browser. Paste the key issued by Delta."
            log("Returned from browser • ${timeNow()}")
        }
    }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(25), dp(20), dp(26))
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(TextView(this).apply {
            text = "DELTA"
            textSize = 31f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(red)
        })
        root.addView(TextView(this).apply {
            text = "KEY EXPRESS  /  V2"
            textSize = 12f
            letterSpacing = .16f
            setTextColor(muted)
        })

        val main = card(root)
        main.addView(title("ONE-TAP RETRIEVAL"))
        status = TextView(this).apply {
            text = "Ready for a fresh Get Key URL"
            textSize = 17f
            setTextColor(white)
            setPadding(0, dp(4), 0, dp(12))
        }
        main.addView(status)
        url = EditText(this).apply {
            hint = "Paste your fresh Delta URL here"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(40, 40, 46))
        }
        main.addView(url, match())
        main.addView(actionButton("PASTE URL") { pasteInto(url, "URL") })
        main.addView(actionButton("GET KEY") { launchCheckpoint() })
        main.addView(TextView(this).apply {
            text = "The checkpoint opens in your browser. Complete Delta's required steps there, then return here."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(10), 0, 0)
        })

        val keyCard = card(root)
        keyCard.addView(title("ISSUED KEY"))
        key = EditText(this).apply {
            hint = "Paste the key shown by Delta"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            minLines = 2
            gravity = Gravity.TOP
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(40, 40, 46))
        }
        keyCard.addView(key, match())
        keyCard.addView(actionButton("PASTE KEY FROM CLIPBOARD") { pasteInto(key, "Key") })
        keyCard.addView(actionButton("SAVE KEY") { saveKey() })
        keyCard.addView(actionButton("COPY SAVED KEY") { copySavedKey() })

        val historyCard = card(root)
        historyCard.addView(title("RECENT ACTIVITY"))
        history = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
        }
        historyCard.addView(history)
        historyCard.addView(actionButton("CLEAR HISTORY") {
            prefs.edit().remove("history").apply()
            refresh()
        })

        root.addView(TextView(this).apply {
            text = "Delta Key Express does not create keys or bypass checkpoint verification. Only Delta can confirm whether a key is valid."
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(16), 0, 0)
        })
    }

    private fun launchCheckpoint() {
        val raw = url.text.toString().trim()
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        if (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank()) {
            status.text = "Paste a valid HTTPS URL supplied by Delta."
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            prefs.edit()
                .putBoolean("waiting_for_browser", true)
                .putLong("last_session_started", System.currentTimeMillis())
                .putString("last_host", uri.host)
                .apply()
            status.text = "Checkpoint opened. Complete the steps, then return here."
            log("Checkpoint opened: ${uri.host} • ${timeNow()}")
        } catch (_: Exception) {
            status.text = "Could not open a browser. Check that one is installed."
        }
    }

    private fun pasteInto(target: EditText, label: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip == null || clip.itemCount == 0) {
            status.text = "Clipboard is empty."
            return
        }
        val value = runCatching { clip.getItemAt(0).coerceToText(this).toString().trim() }.getOrNull()
        if (value.isNullOrBlank()) {
            status.text = "Clipboard has no text."
            return
        }
        target.setText(value)
        status.text = "$label pasted. Check the content before continuing."
    }

    private fun saveKey() {
        val value = key.text.toString().trim()
        if (value.length !in 8..512 || value.any { it.isWhitespace() }) {
            status.text = "Key text looks incomplete. Paste the exact key issued by Delta."
            return
        }
        prefs.edit()
            .putString("saved_key", value)
            .putLong("saved_at", System.currentTimeMillis())
            .apply()
        log("Key saved locally • ${timeNow()}")
        status.text = "Saved locally. Delta must still validate it."
        refresh()
    }

    private fun copySavedKey() {
        val value = prefs.getString("saved_key", null)
        if (value.isNullOrBlank()) {
            status.text = "There is no saved key."
            return
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Delta key", value))
        status.text = "Saved key copied."
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent?.data?.scheme == "deltaexpress") {
            status.text = "Provider return link received. Paste the issued key if needed."
            log("Provider callback received • ${timeNow()}")
        }
    }

    private fun log(entry: String) {
        val previous = prefs.getString("history", "").orEmpty()
        val updated = (listOf(entry) + previous.lines().filter { it.isNotBlank() }).take(20)
        prefs.edit().putString("history", updated.joinToString("\n")).apply()
        if (::history.isInitialized) refresh()
    }

    private fun refresh() {
        if (!::history.isInitialized) return
        val entries = prefs.getString("history", "").orEmpty()
        history.text = if (entries.isBlank()) "No retrieval activity yet." else entries
    }

    private fun card(parent: LinearLayout): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(15), dp(15), dp(15))
            setBackgroundColor(panel)
        }
        parent.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        return box
    }

    private fun title(text: String) = TextView(this).apply {
        this.text = text
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(white)
        setPadding(0, 0, 0, dp(8))
    }

    private fun actionButton(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        setTextColor(white)
        setBackgroundColor(red)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
    }

    private fun match() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) }
    private fun timeNow(): String =
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date())
    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()
}
