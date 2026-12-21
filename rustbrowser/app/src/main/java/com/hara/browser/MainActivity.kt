package com.hara.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.FrameLayout
import java.io.File
import java.net.URLEncoder

class MainActivity : Activity() {
    private lateinit var address: EditText
    private lateinit var pages: FrameLayout
    private val tabs = mutableListOf<WebView>()
    private val bookmarks by lazy { File(filesDir, "bookmarks.txt") }
    private val navy = Color.rgb(7, 13, 27)
    private val panel = Color.rgb(17, 27, 48)
    private val blue = Color.rgb(61, 150, 255)
    private val muted = Color.rgb(145, 164, 192)
    private lateinit var active: WebView

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = navy
        window.navigationBarColor = navy
        window.decorView.systemUiVisibility = 0

        address = EditText(this).apply {
            hint = "Search or enter a website"
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(16), 0, dp(14), 0)
            background = rounded(panel, dp(18), Color.rgb(39, 61, 91))
            setSelectAllOnFocus(false)
        }
        address.setOnEditorActionListener { _, _, _ ->
            navigate(address.text.toString())
            true
        }

        pages = FrameLayout(this).apply { setBackgroundColor(navy) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(navy)
            setPadding(dp(12), dp(10), dp(12), dp(8))
        }

        val brand = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(3), 0, dp(3), dp(10))
        }
        val logo = TextView(this).apply {
            text = "H"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(blue, dp(11))
        }
        brand.addView(logo, LinearLayout.LayoutParams(dp(34), dp(34)))
        val name = TextView(this).apply {
            text = "  HARA"
            textSize = 19f
            letterSpacing = .12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        brand.addView(name)
        val spacer = View(this)
        brand.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        val tabCount = TextView(this).apply {
            text = "1 tab"
            textSize = 12f
            setTextColor(muted)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(panel, dp(14))
            setOnClickListener { showTabs() }
        }
        brand.addView(tabCount)
        root.addView(brand)

        val addressRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        addressRow.addView(address, LinearLayout.LayoutParams(0, dp(48), 1f))
        val go = actionText("➜", true) { navigate(address.text.toString()) }
        val goParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { leftMargin = dp(8) }
        addressRow.addView(go, goParams)
        root.addView(addressRow)

        root.addView(pages, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(12)
            bottomMargin = dp(10)
        })

        val toolbar = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = rounded(panel, dp(18))
            setPadding(dp(4), dp(3), dp(4), dp(3))
        }
        toolbar.addView(actionText("‹") { if (this::active.isInitialized && active.canGoBack()) active.goBack() })
        toolbar.addView(actionText("›") { if (this::active.isInitialized && active.canGoForward()) active.goForward() })
        toolbar.addView(actionText("↻") { if (this::active.isInitialized) active.reload() })
        toolbar.addView(actionText("＋") { newTab() })
        toolbar.addView(actionText("☆") { addBookmark() })
        toolbar.addView(actionText("☰") { showBookmarks() })
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(48)))
        setContentView(root)
        newTab()
    }

    private fun rounded(color: Int, radius: Int, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun actionText(label: String, prominent: Boolean = false, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = if (prominent) 19f else 23f
            gravity = Gravity.CENTER
            setTextColor(if (prominent) Color.WHITE else muted)
            if (prominent) background = rounded(blue, dp(16))
            setOnClickListener { action() }
            if (!prominent) layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
        }

    private fun newTab(url: String = "file:///android_asset/home.html") {
        val tab = WebView(this).apply {
            setBackgroundColor(navy)
            enableDarkMode(this)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    if (view == active) address.setText(url?.takeUnless { it.startsWith("file:") } ?: "")
                }
                override fun onPageFinished(view: WebView, url: String?) {
                    if (view == active) address.setText(url?.takeUnless { it.startsWith("file:") } ?: "")
                }
            }
        }
        tabs.add(tab)
        pages.addView(tab, FrameLayout.LayoutParams(-1, -1))
        showTab(tab)
        tab.loadUrl(url)
    }

    @Suppress("DEPRECATION")
    private fun enableDarkMode(view: WebView) {
        if (Build.VERSION.SDK_INT >= 33) {
            view.settings.isAlgorithmicDarkeningAllowed = true
        } else if (Build.VERSION.SDK_INT >= 29) {
            view.settings.forceDark = WebSettings.FORCE_DARK_ON
        }
    }

    private fun showTab(tab: WebView) {
        active = tab
        tabs.forEach { it.visibility = if (it === tab) View.VISIBLE else View.GONE }
        address.setText(tab.url?.takeUnless { it.startsWith("file:") } ?: "")
    }

    private fun navigate(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val url = when {
            input.startsWith("https://", true) || input.startsWith("http://", true) -> input
            input.contains(" ") || !input.contains(".") -> "https://www.google.com/search?q=" + URLEncoder.encode(input, "UTF-8")
            else -> "https://$input"
        }
        active.loadUrl(url)
        active.requestFocus()
    }

    private fun showTabs() {
        val labels = tabs.map { (if (it === active) "● " else "") + (it.title?.takeIf { title -> title.isNotBlank() } ?: "New tab") }.toMutableList()
        labels.add("＋  New tab")
        AlertDialog.Builder(this).setTitle("Your tabs")
            .setItems(labels.toTypedArray()) { _, index ->
                if (index == tabs.size) newTab() else if (index in tabs.indices) showTab(tabs[index])
            }
            .setNegativeButton("Close current tab") { _, _ ->
                if (tabs.size > 1) {
                    val closing = active
                    tabs.remove(closing)
                    pages.removeView(closing)
                    closing.destroy()
                    showTab(tabs.last())
                } else active.loadUrl("file:///android_asset/home.html")
            }
            .setPositiveButton("Done", null)
            .show()
    }

    private fun addBookmark() {
        val url = active.url ?: return
        if (url.startsWith("file:")) {
            Toast.makeText(this, "Open a page first", Toast.LENGTH_SHORT).show()
            return
        }
        val old = bookmarks.takeIf { it.exists() }?.readLines().orEmpty()
        if (url !in old) bookmarks.appendText("$url\n")
        Toast.makeText(this, "Saved to bookmarks", Toast.LENGTH_SHORT).show()
    }

    private fun showBookmarks() {
        val saved = bookmarks.takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }.orEmpty()
        if (saved.isEmpty()) {
            Toast.makeText(this, "No bookmarks yet", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Bookmarks")
            .setItems(saved.toTypedArray()) { _, index -> active.loadUrl(saved[index]) }
            .setNegativeButton("Close", null).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (this::active.isInitialized && active.canGoBack()) active.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        tabs.forEach { it.destroy() }
        tabs.clear()
        super.onDestroy()
    }
}
