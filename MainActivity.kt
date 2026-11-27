package com.juntos.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var tracker: UsageTracker
    private val handler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private var myAppView: TextView? = null
    private var partnerTitleView: TextView? = null
    private var partnerAppView: TextView? = null
    private var partnerWhenView: TextView? = null

    private val refresh = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("juntos", MODE_PRIVATE)
        tracker = UsageTracker(applicationContext)
        if (prefs.getString("id", null) == null) {
            prefs.edit().putString("id", UUID.randomUUID().toString().take(8)).apply()
        }
    }

    override fun onResume() {
        super.onResume()
        render()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    // ---------- UI ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.parseColor("#222222")) =
        TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }

    private fun gap(h: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(h))
    }

    private fun card(title: String): Pair<LinearLayout, TextView> {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F3F8"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val head = text(title, 13f, color = Color.parseColor("#667085"))
        box.addView(head)
        return Pair(box, head)
    }

    private fun render() {
        val name = prefs.getString("name", "") ?: ""
        val code = prefs.getString("code", "") ?: ""
        val sharing = prefs.getBoolean("sharing", false)
        val hasUsage = UsageTracker.hasPermission(this)
        val configured = name.isNotBlank() && code.isNotBlank()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(24))
        }
        col.addView(text("Juntos", 28f, bold = true))
        col.addView(text("Mira qué app usa tu pareja, y que ella vea la tuya.", 14f, color = Color.parseColor("#667085")))
        col.addView(gap(20))

        // Paso 1: nombre y código
        val nameInput = EditText(this).apply { hint = "Tu nombre"; setText(name); setSingleLine() }
        val codeInput = EditText(this).apply {
            hint = "Código secreto compartido (mín. 6 letras/números)"
            setText(code)
            setSingleLine()
        }
        val save = Button(this).apply {
            text = "Guardar"
            setOnClickListener {
                val n = nameInput.text.toString().trim()
                val c = codeInput.text.toString().lowercase().filter { it.isLetterOrDigit() }
                if (n.isEmpty() || c.length < 6) {
                    Toast.makeText(context, "Pon tu nombre y un código de al menos 6 letras/números", Toast.LENGTH_LONG).show()
                } else {
                    prefs.edit().putString("name", n).putString("code", c).apply()
                    render()
                }
            }
        }
        col.addView(text("1. Tu nombre y el código que ambos usarán", 15f, bold = true))
        col.addView(nameInput)
        col.addView(codeInput)
        col.addView(save)
        col.addView(gap(16))

        // Paso 2: permisos
        col.addView(text("2. Permisos", 15f, bold = true))
        if (!hasUsage) {
            col.addView(Button(this).apply {
                text = "Dar acceso a datos de uso"
                setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            })
        } else {
            col.addView(text("✓ Acceso a datos de uso concedido", 14f, color = Color.parseColor("#1B7F3B")))
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            col.addView(Button(this).apply {
                text = "Permitir notificaciones"
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) }
            })
        }
        col.addView(gap(16))

        // Paso 3: compartir
        col.addView(text("3. Compartir", 15f, bold = true))
        col.addView(Button(this).apply {
            text = if (sharing) "Dejar de compartir" else "Empezar a compartir"
            isEnabled = configured && hasUsage
            setOnClickListener {
                if (sharing) {
                    stopService(Intent(context, TrackerService::class.java))
                    prefs.edit().putBoolean("sharing", false).apply()
                } else {
                    startForegroundService(Intent(context, TrackerService::class.java))
                    prefs.edit().putBoolean("sharing", true).apply()
                }
                render()
            }
        })
        col.addView(text(
            "Solo se comparte el nombre de la app en uso, y solo mientras la notificación esté visible. " +
                "Cada uno puede parar cuando quiera.",
            12f, color = Color.parseColor("#667085")
        ))
        col.addView(gap(20))

        // Estado
        val (mine, _) = card("TÚ ESTÁS USANDO")
        myAppView = text("—", 22f, bold = true).also { mine.addView(it) }
        col.addView(mine)
        col.addView(gap(12))

        val (theirs, head) = card("TU PAREJA")
        partnerTitleView = head
        partnerAppView = text("Esperando…", 22f, bold = true).also { theirs.addView(it) }
        partnerWhenView = text("", 12f, color = Color.parseColor("#667085")).also { theirs.addView(it) }
        col.addView(theirs)

        val scroll = ScrollView(this).apply { addView(col) }
        setContentView(scroll)
        refreshStatus()
    }

    // ---------- Estado ----------

    private fun refreshStatus() {
        val code = prefs.getString("code", "") ?: ""
        val myId = prefs.getString("id", "") ?: ""

        myAppView?.text = if (UsageTracker.hasPermission(this)) tracker.current() else "Falta el permiso"

        if (code.isBlank()) return
        io.execute {
            val peers = Api.room(code)
            runOnUiThread {
                if (peers == null) {
                    partnerWhenView?.text = "Sin conexión con el servidor"
                    return@runOnUiThread
                }
                val partner = peers.filter { it.id != myId }.maxByOrNull { it.ts }
                if (partner == null) {
                    partnerTitleView?.text = "TU PAREJA"
                    partnerAppView?.text = "Esperando a que se conecte…"
                    partnerWhenView?.text = "Debe usar el mismo código"
                } else {
                    partnerTitleView?.text = partner.name.uppercase() + " ESTÁ USANDO"
                    partnerAppView?.text = partner.app
                    val secs = (System.currentTimeMillis() - partner.ts) / 1000
                    partnerWhenView?.text = when {
                        secs < 10 -> "ahora mismo"
                        secs < 90 -> "hace ${secs} s"
                        else -> "visto hace ${secs / 60} min"
                    }
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        render()
    }
}
