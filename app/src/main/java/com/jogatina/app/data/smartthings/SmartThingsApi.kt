package com.jogatina.app.data.smartthings

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class StDevice(val id: String, val label: String, val capabilities: List<String>)

class SmartThingsHttpException(val code: Int, message: String) : IOException(message)

/**
 * Cliente mínimo da API REST do SmartThings (https://api.smartthings.com/v1).
 * Chamadas bloqueantes: use em Dispatchers.IO.
 */
class SmartThingsApi(private val token: String) {

    fun listDevices(): List<StDevice> {
        val result = mutableListOf<StDevice>()
        var url: String? = "$BASE/devices"
        while (url != null) {
            val json = JSONObject(request("GET", url))
            val items = json.optJSONArray("items") ?: JSONArray()
            for (i in 0 until items.length()) {
                val d = items.getJSONObject(i)
                val caps = mutableListOf<String>()
                val comps = d.optJSONArray("components") ?: JSONArray()
                for (c in 0 until comps.length()) {
                    val list = comps.getJSONObject(c).optJSONArray("capabilities") ?: continue
                    for (k in 0 until list.length()) caps += list.getJSONObject(k).optString("id")
                }
                result += StDevice(
                    id = d.optString("deviceId"),
                    label = d.optString("label").ifBlank { d.optString("name") },
                    capabilities = caps.distinct(),
                )
            }
            url = json.optJSONObject("_links")?.optJSONObject("next")?.optString("href")?.takeIf { it.isNotBlank() }
        }
        return result
    }

    /** Lê o estado do componente principal: interruptor e/ou botão da tag. */
    fun readDevice(deviceId: String): DeviceReading {
        val json = JSONObject(request("GET", "$BASE/devices/$deviceId/components/main/status"))
        val switch = json.optJSONObject("switch")?.optJSONObject("switch")
        val tag = json.optJSONObject("tag.tagButton")?.optJSONObject("tagButton")
        val button = json.optJSONObject("button")?.optJSONObject("button")
        val btn = tag ?: button
        return DeviceReading(
            switchOn = switch?.optString("value")?.let { it == "on" },
            buttonValue = btn?.optString("value")?.takeIf { it.isNotBlank() && it != "null" },
            buttonTimestamp = btn?.optString("timestamp")?.takeIf { it.isNotBlank() && it != "null" },
        )
    }

    fun switchOff(deviceId: String) {
        val body = """{"commands":[{"component":"main","capability":"switch","command":"off"}]}"""
        request("POST", "$BASE/devices/$deviceId/commands", body)
    }

    private fun request(method: String, url: String, body: String? = null): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val msg = when (code) {
                    401 -> "Token inválido ou expirado (401). Tokens pessoais do SmartThings valem 24 h."
                    403 -> "Sem permissão (403). Verifique os escopos do token (r:devices:* e x:devices:*)."
                    404 -> "Dispositivo não encontrado (404). Confira o ID."
                    429 -> "Muitas consultas (429). Aumente o intervalo."
                    else -> "Erro HTTP $code"
                }
                throw SmartThingsHttpException(code, msg)
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val BASE = "https://api.smartthings.com/v1"
    }
}
