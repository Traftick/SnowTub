package com.snowtube.app

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.http.SslError
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.webkit.HttpAuthHandler
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var prefs: SharedPreferences

    private val panelColor = Color.rgb(7, 18, 39)
    private val fieldColor = Color.rgb(11, 27, 55)
    private val blue = Color.rgb(91, 177, 255)
    private val paleBlue = Color.rgb(205, 233, 255)
    private val muted = Color.rgb(158, 180, 211)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("proxy_settings", MODE_PRIVATE)
        webView = findViewById(R.id.webview)
        setupWebView()

        if (savedInstanceState == null) {
            applyProxyAndLoad()
        } else {
            webView.restoreState(savedInstanceState)
        }

        findViewById<ImageButton>(R.id.btnProxy).setOnClickListener { showProxyDialog() }
    }

    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            builtInZoomControls = false
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase()
                val host = uri.host?.lowercase().orEmpty()
                val allowedHosts = setOf(
                    "m.youtube.com", "www.youtube.com", "youtube.com", "music.youtube.com",
                    "accounts.google.com", "accounts.youtube.com", "apis.google.com",
                    "ssl.gstatic.com", "www.gstatic.com"
                )
                if (scheme == "https" && (host in allowedHosts || host.endsWith(".youtube.com"))) {
                    return false
                }
                if (scheme != "http" && scheme != "https") return true
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onReceivedHttpAuthRequest(
                view: WebView,
                handler: HttpAuthHandler,
                host: String,
                realm: String
            ) {
                val login = prefs.getString("login", "") ?: ""
                val pass = prefs.getString("pass", "") ?: ""
                if (login.isNotEmpty()) handler.proceed(login, pass) else handler.cancel()
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
            }
        }
    }

    private fun applyProxyAndLoad() {
        val proxySupported = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
        if (!proxySupported) {
            Toast.makeText(
                this,
                "Прокси не поддерживается этим WebView. Обнови Android System WebView.",
                Toast.LENGTH_LONG
            ).show()
            webView.loadUrl("https://m.youtube.com")
            return
        }

        val host = prefs.getString("host", "")?.trim() ?: ""
        val controller = ProxyController.getInstance()

        if (host.isEmpty()) {
            controller.clearProxyOverride({ command -> command.run() }, {})
            webView.loadUrl("https://m.youtube.com")
            return
        }

        val port = prefs.getString("port", "8080")?.trim()?.ifEmpty { "8080" } ?: "8080"
        val config = ProxyConfig.Builder().addProxyRule("$host:$port").build()
        controller.setProxyOverride(config, { command -> command.run() }) {
            runOnUiThread { webView.loadUrl("https://m.youtube.com") }
        }
    }

    // Новое оформление окна прокси. Сохранение и применение настроек остаются прежними.
    private fun showProxyDialog() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = roundedBackground(panelColor, dp(28).toFloat(), Color.rgb(57, 126, 202), dp(1))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(root)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val snowIcon = TextView(this).apply {
            text = "❄"
            textSize = 34f
            setTextColor(paleBlue)
            gravity = Gravity.CENTER
        }
        header.addView(snowIcon, LinearLayout.LayoutParams(dp(48), dp(48)))

        val titleBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBlock.addView(label("Прокси-сервер", 20f, Color.WHITE, true))
        titleBlock.addView(label("Настрой подключение к серверу", 12f, muted, false).apply {
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(titleBlock, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val close = TextView(this).apply {
            text = "×"
            textSize = 30f
            setTextColor(paleBlue)
            gravity = Gravity.CENTER
            background = roundedBackground(Color.rgb(17, 39, 76), dp(30).toFloat(), Color.rgb(55, 104, 166), dp(1))
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(42), dp(42)))
        root.addView(header)

        val currentHost = prefs.getString("host", "")?.trim().orEmpty()
        val configured = currentHost.isNotEmpty()
        val status = TextView(this).apply {
            text = if (configured) "●  ПРОКСИ НАСТРОЕН" else "●  ПРОКСИ НЕ НАСТРОЕН"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (configured) Color.rgb(255, 202, 91) else Color.rgb(255, 190, 92))
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = roundedBackground(Color.rgb(48, 39, 27), dp(30).toFloat(), Color.rgb(120, 91, 42), dp(1))
        }
        val statusWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(8))
            addView(status, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        root.addView(statusWrap)

        fun field(hint: String, key: String, icon: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(13), 0, dp(12), 0)
                background = roundedBackground(fieldColor, dp(18).toFloat(), Color.rgb(57, 91, 143), dp(1))
            }
            val iconView = TextView(this).apply {
                text = icon
                textSize = 19f
                setTextColor(blue)
                gravity = Gravity.CENTER
            }
            row.addView(iconView, LinearLayout.LayoutParams(dp(35), dp(52)))
            val input = EditText(this).apply {
                this.hint = hint
                setHintTextColor(muted)
                setTextColor(Color.WHITE)
                textSize = 14f
                this.inputType = inputType
                background = null
                setSingleLine(true)
                setPadding(dp(8), 0, dp(4), 0)
                setText(prefs.getString(key, "") ?: "")
            }
            row.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f))
            root.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply {
                topMargin = dp(8)
            })
            return input
        }

        val etHost = field("IP-адрес или домен", "host", "◎")
        val etPort = field("Порт (например 8080)", "port", "▣", InputType.TYPE_CLASS_NUMBER)
        val etLogin = field("Логин · необязательно", "login", "♙")
        val etPass = field(
            "Пароль · необязательно", "pass", "▣",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )

        val connect = TextView(this).apply {
            text = "❄   СОХРАНИТЬ И ПОДКЛЮЧИТЬ"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(5, 28, 57))
            gravity = Gravity.CENTER
            background = roundedBackground(blue, dp(30).toFloat(), Color.rgb(174, 221, 255), dp(1))
            elevation = dp(5).toFloat()
            setOnClickListener {
                val host = etHost.text.toString().trim()
                val port = etPort.text.toString().trim()
                if (host.isNotEmpty() && port.isNotEmpty() && port.toIntOrNull() == null) {
                    Toast.makeText(this@MainActivity, "Проверь порт: он должен состоять из цифр", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("host", host)
                    .putString("port", port)
                    .putString("login", etLogin.text.toString().trim())
                    .putString("pass", etPass.text.toString())
                    .apply()
                dialog.dismiss()
                applyProxyAndLoad()
                Toast.makeText(this@MainActivity, if (host.isEmpty()) "Прокси не задан: используется прямое подключение" else "Настройки прокси сохранены", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(connect, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply {
            topMargin = dp(16)
        })

        val disconnect = TextView(this).apply {
            text = "⊘   ОТКЛЮЧИТЬ ПРОКСИ"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(paleBlue)
            gravity = Gravity.CENTER
            background = roundedBackground(Color.rgb(13, 30, 59), dp(30).toFloat(), Color.rgb(57, 91, 143), dp(1))
            setOnClickListener {
                prefs.edit()
                    .putString("host", "")
                    .putString("port", "")
                    .putString("login", "")
                    .putString("pass", "")
                    .apply()
                if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                    ProxyController.getInstance().clearProxyOverride({ command -> command.run() }, {})
                }
                dialog.dismiss()
                webView.loadUrl("https://m.youtube.com")
                Toast.makeText(this@MainActivity, "Прокси отключён", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(disconnect, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(9)
        })

        val cancel = TextView(this).apply {
            text = "ОТМЕНА"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, dp(2))
            setOnClickListener { dialog.dismiss() }
        }
        root.addView(cancel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)))

        dialog.setContentView(scroll)
        dialog.setOnShowListener {
            dialog.window?.apply {
                setBackgroundDrawableResource(android.R.color.transparent)
                addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setDimAmount(0.78f)
                setLayout((resources.displayMetrics.widthPixels - dp(32)), WindowManager.LayoutParams.WRAP_CONTENT)
            }
        }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setDimAmount(0.78f)
            setLayout((resources.displayMetrics.widthPixels - dp(32)), WindowManager.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun roundedBackground(color: Int, radius: Float, strokeColor: Int, strokeWidth: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            setStroke(strokeWidth, strokeColor)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }
}
