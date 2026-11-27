package com.juntos.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/** Averigua qué app está en primer plano usando el permiso "Acceso a datos de uso". */
class UsageTracker(private val ctx: Context) {
    private val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private var lastQuery = System.currentTimeMillis() - 60 * 60 * 1000L
    private var lastPkg: String? = null
    private var screenOff = false

    /** Devuelve el nombre legible de la app actual (o "Pantalla apagada"). */
    fun current(): String {
        val now = System.currentTimeMillis()
        try {
            val events = usm.queryEvents(lastQuery, now)
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        lastPkg = e.packageName
                        screenOff = false
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> screenOff = true
                    UsageEvents.Event.SCREEN_INTERACTIVE -> screenOff = false
                }
            }
            lastQuery = now - 1000
        } catch (e: Exception) {
            // sin permiso o error del sistema: mantenemos el último valor
        }
        if (screenOff) return "Pantalla apagada"
        val pkg = lastPkg ?: return "—"
        return label(pkg)
    }

    private fun label(pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    companion object {
        fun hasPermission(ctx: Context): Boolean {
            val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = ops.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
            )
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
