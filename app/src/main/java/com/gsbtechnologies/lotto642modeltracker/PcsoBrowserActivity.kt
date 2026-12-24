package com.gsbtechnologies.lotto642modeltracker

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.gsbtechnologies.lotto642modeltracker.network.Pcso642Result
import com.gsbtechnologies.lotto642modeltracker.network.PcsoBrowserImport
import org.json.JSONTokener

/** User-operated official search. No JS bridge, TLS overrides, or automatic form submission. */
class PcsoBrowserActivity : ComponentActivity() {
    private lateinit var browser: WebView
    private lateinit var status: TextView
    private lateinit var add: Button
    private lateinit var done: Button
    private val selected = linkedMapOf<String, Pcso642Result>()
    private var pageReady = false
    private var pageGeneration = 0

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        fun text(value: String) = TextView(this).apply {
            text = value; setTextColor(Color.BLACK); textSize = 14f; setPadding(16, 8, 16, 8)
        }
        val close = Button(this).apply { text = "CLOSE PCSO BROWSER"; setOnClickListener { closeBrowser() } }
        root.addView(close)
        root.addView(text("Search Lotto 6/42 on the official PCSO page. Add each results page, then tap Done. Draw dates are imported even when the date column is off-screen."))
        browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setSupportMultipleWindows(false)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame && !PcsoBrowserImport.isOfficialUrl(request.url.toString())
                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    pageGeneration++; pageReady = false; add.isEnabled = false
                    status.text = "Loading official PCSO page…"
                }
                override fun onPageFinished(view: WebView, url: String?) {
                    pageReady = url?.let(PcsoBrowserImport::isOfficialUrl) == true
                    add.isEnabled = pageReady
                    status.text = "${selected.size} results selected. Search or browse the next results page."
                }
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        status = text("Loading official PCSO page…")
        root.addView(status)
        add = Button(this).apply { text = "ADD DISPLAYED RESULTS"; isEnabled = false; setOnClickListener { readDisplayedResults() } }
        root.addView(add)
        done = Button(this).apply { text = "DONE (0 RESULTS)"; isEnabled = false; setOnClickListener { returnResults() } }
        root.addView(done)
        setContentView(root)
        WindowInsetsControllerCompat(window,root).apply {
            isAppearanceLightStatusBars=true
            isAppearanceLightNavigationBars=true
        }
        savedInstanceState?.getStringArrayList(ROWS)?.let { rows ->
            runCatching { PcsoBrowserImport.decodeRows(rows) }.getOrNull()?.forEach { selected[it.drawDate] = it }
            updateCount()
        }
        if (savedInstanceState == null || browser.restoreState(savedInstanceState) == null) {
            browser.loadUrl("https://www.pcso.gov.ph/SearchLottoResult.aspx")
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (browser.canGoBack()) browser.goBack() else closeBrowser() }
        })
    }

    private fun readDisplayedResults() {
        val url = browser.url ?: return
        if (!pageReady || !PcsoBrowserImport.isOfficialUrl(url)) return
        val generation = pageGeneration
        add.isEnabled = false
        // The URL is checked before and after evaluating a read-only, fixed DOM expression.
        browser.evaluateJavascript("document.documentElement.outerHTML") { encoded ->
            add.isEnabled = pageReady
            if (!pageReady || generation != pageGeneration || browser.url != url || isFinishing) return@evaluateJavascript
            val result = runCatching {
                val html = JSONTokener(encoded).nextValue() as? String ?: error("The results page could not be read.")
                PcsoBrowserImport.parsePage(url, html)
            }
            result.onSuccess { rows ->
                val combined = runCatching { PcsoBrowserImport.validate(selected.values.toList() + rows) }
                if (combined.isFailure) { status.text = combined.exceptionOrNull()?.message; return@onSuccess }
                AlertDialog.Builder(this).setTitle("Add ${rows.size} results?")
                    .setMessage("Official PCSO Lotto 6/42\n${rows.first().drawDate} to ${rows.last().drawDate}\n\nThis adds only the displayed results page. Browse other pages to add more. Existing verified results will not be overwritten if they disagree.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Add results") { _, _ ->
                        combined.getOrThrow().forEach { selected[it.drawDate] = it }
                        updateCount()
                        status.text = "${selected.size} results selected. Add another page, or tap Done to import."
                    }.show()
            }.onFailure { status.text = it.message ?: "The results page could not be read." }
        }
    }

    private fun updateCount() { done.text = "DONE (${selected.size} RESULTS)"; done.isEnabled = selected.isNotEmpty() }
    private fun encodedRows() = ArrayList(selected.values.map { "${it.drawDate}|${it.numbers.joinToString(",")}|${it.jackpotCentavos ?: ""}|${it.jackpotWinners ?: ""}" })
    private fun returnResults() {
        if (selected.isEmpty()) return
        setResult(RESULT_OK, Intent().putStringArrayListExtra(ROWS, encodedRows()))
        finish()
    }
    private fun closeBrowser() {
        if (selected.isEmpty()) { finish(); return }
        AlertDialog.Builder(this).setTitle("Import selected results?")
            .setMessage("${selected.size} results are selected.")
            .setPositiveButton("Import and close") { _, _ -> returnResults() }
            .setNegativeButton("Discard") { _, _ -> finish() }
            .setNeutralButton("Keep browsing", null).show()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        browser.saveState(outState); outState.putStringArrayList(ROWS, encodedRows()); super.onSaveInstanceState(outState)
    }
    override fun onDestroy() { browser.stopLoading(); browser.destroy(); super.onDestroy() }
    companion object { const val ROWS = "pcso_result_rows" }
}
