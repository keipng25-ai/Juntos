package com.juntos.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/**
 * Servicio en primer plano: cada pocos segundos mira qué app estás usando y,
 * si cambió, la publica. Muestra siempre una notificación visible.
 */
class TrackerService : Service() {
    @Volatile private var running = false
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("Juntos está activo")
            .setContentText("Tu pareja puede ver qué app estás usando")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

        if (!running) {
            running = true
            worker = Thread { loop() }.also { it.start() }
        }
        return START_STICKY
    }

    private fun loop() {
        val prefs = getSharedPreferences("juntos", MODE_PRIVATE)
        val code = prefs.getString("code", "") ?: ""
        val id = prefs.getString("id", "") ?: ""
        val name = prefs.getString("name", "") ?: ""
        val tracker = UsageTracker(applicationContext)

        var lastSent: String? = null
        var lastPush = 0L
        while (running) {
            val app = tracker.current()
            val now = System.currentTimeMillis()
            // Publica si cambió la app, o cada 60 s como "sigo conectado".
            if (app != lastSent || now - lastPush > 60_000) {
                if (Api.push(code, id, name, app)) {
                    lastSent = app
                    lastPush = now
                }
            }
            try {
                Thread.sleep(4000)
            } catch (e: InterruptedException) {
                break
            }
        }
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        // Avisa a tu pareja de que dejaste de compartir.
        val prefs = getSharedPreferences("juntos", MODE_PRIVATE)
        val code = prefs.getString("code", "") ?: ""
        val id = prefs.getString("id", "") ?: ""
        val name = prefs.getString("name", "") ?: ""
        Thread { Api.push(code, id, name, "Compartir desactivado") }.start()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Juntos", NotificationManager.IMPORTANCE_LOW)
        )
    }

    companion object {
        private const val CHANNEL = "juntos_channel"
    }
}
