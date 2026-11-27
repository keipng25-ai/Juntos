package com.juntos.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Peer(val id: String, val name: String, val app: String, val ts: Long)

/** Comunicación con Firebase Realtime Database usando su API REST (sin SDK). */
object Api {
    private fun base() = Config.DB_URL.trimEnd('/')

    private fun open(path: String, method: String): HttpURLConnection =
        (URL("${base()}/$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = 8000
        }

    /** Publica mi estado actual. Devuelve true si se guardó. */
    fun push(code: String, id: String, name: String, app: String): Boolean = try {
        val body = JSONObject()
            .put("name", name)
            .put("app", app)
            .put("ts", System.currentTimeMillis())
            .toString()
        val c = open("rooms/$code/$id.json", "PUT").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        c.outputStream.use { it.write(body.toByteArray()) }
        val ok = c.responseCode in 200..299
        c.disconnect()
        ok
    } catch (e: Exception) {
        false
    }

    /** Lee a todos los que están en la sala (yo y mi pareja). Null si hubo error de red. */
    fun room(code: String): List<Peer>? = try {
        val c = open("rooms/$code.json", "GET")
        if (c.responseCode !in 200..299) {
            c.disconnect()
            null
        } else {
            val text = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()
            if (text.trim() == "null") {
                emptyList()
            } else {
                val root = JSONObject(text)
                val list = mutableListOf<Peer>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val o = root.optJSONObject(k) ?: continue
                    list.add(Peer(k, o.optString("name"), o.optString("app"), o.optLong("ts")))
                }
                list
            }
        }
    } catch (e: Exception) {
        null
    }
}
