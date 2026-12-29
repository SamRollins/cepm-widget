package com.cepm.balance

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

object CepmFetcher {
    private const val BASE_URL = "https://oficina.cepm.com.do/balance"
    private val ROW = Pattern.compile(
        "<td[^>]*>\\s*([^<]*?)\\s*</td>\\s*<td[^>]*>\\s*([^<]*?)\\s*</td>"
    )

    private val MONTHS_ES = arrayOf(
        "ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"
    )
    private val MONTHS_EN = arrayOf(
        "jan", "feb", "mar", "apr", "may", "jun",
        "jul", "aug", "sep", "oct", "nov", "dec"
    )

    class FetchResult(
        val balance: String,
        val lectura: String,
        val corteFull: String,
        val corteShort: String,
        val corteEpochMs: Long,
        val datoShort: String
    )

    fun buildPageUrl(meterId: String): String {
        return try {
            val encoded = URLEncoder.encode(meterId.trim(), "UTF-8")
            "$BASE_URL?Medidor=$encoded&btnConsultar=Consultar"
        } catch (e: Exception) {
            "$BASE_URL?Medidor=${meterId.trim()}&btnConsultar=Consultar"
        }
    }

    @Throws(Exception::class)
    fun fetch(meterId: String): FetchResult {
        val body = download(buildPageUrl(meterId))

        val rows = HashMap<String, String>()
        val matcher = ROW.matcher(body)
        while (matcher.find()) {
            rows[decode(matcher.group(1))] = decode(matcher.group(2))
        }

        var balance: String? = null
        var lectura: String? = null
        var corteRaw: String? = null
        var fechaRaw: String? = null
        for ((k, value) in rows) {
            val key = k.lowercase(Locale.ROOT)
            when {
                key == "balance" -> balance = value
                key == "lectura" -> lectura = value
                key.startsWith("fecha aproximada") -> corteRaw = value
                key.startsWith("fecha del balance") -> fechaRaw = value
            }
        }

        if (balance == null || balance.trim().isEmpty()) {
            throw IllegalStateException("No se encontró el balance en la página.")
        }

        val corte = parseDate(corteRaw)
        val dato = parseDate(fechaRaw)

        return FetchResult(
            cleanUnit(balance),
            cleanUnit(lectura),
            corte.full,
            corte.shortDayMonth,
            corte.epochMs,
            dato.shortWithTime
        )
    }

    fun formatNowEs(): String {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return String.format(Locale.ROOT, "%d %s %02d:%02d", day, MONTHS_ES[month], hour, minute)
    }

    fun formatTodayShortEs(): String {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        return cal.get(Calendar.DAY_OF_MONTH).toString() + " " + MONTHS_ES[cal.get(Calendar.MONTH)]
    }

    @Throws(Exception::class)
    private fun download(pageUrl: String): String {
        val connection = URL(pageUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android)")
        connection.setRequestProperty("Accept", "text/html")
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP $code")
            }
            val body = StringBuilder()
            BufferedReader(
                InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)
            ).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    body.append(line).append('\n')
                }
            }
            return body.toString()
        } finally {
            connection.disconnect()
        }
    }

    private fun cleanUnit(raw: String?): String {
        if (raw == null) return ""
        return raw.replace(Regex("(?i)\\s*kwh\\s*$"), "").trim()
    }

    private fun decode(raw: String): String {
        return raw.replace("&#243;", "ó")
            .replace("&oacute;", "ó")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .trim()
    }

    private class ParsedDate(
        val full: String,
        val shortDayMonth: String,
        val shortWithTime: String,
        val epochMs: Long
    )

    private fun parseDate(raw: String?): ParsedDate {
        if (raw == null || raw.trim().isEmpty()) {
            return ParsedDate("", "", "", 0L)
        }
        val trimmed = raw.trim()
        val parts = trimmed.split(Regex("\\s+"))
        val date = parts[0].split("-")
        if (date.size == 3) {
            try {
                val year = date[0].toInt()
                val month = monthIndex(date[1])
                val day = date[2].toInt()
                if (month >= 0) {
                    var time = if (parts.size > 1) parts[1] else ""
                    if (time.length > 5) {
                        time = time.substring(0, 5)
                    }
                    val cal = Calendar.getInstance(TimeZone.getDefault())
                    cal.clear()
                    var hour = 0
                    var minute = 0
                    if (time.isNotEmpty()) {
                        val hm = time.split(":")
                        if (hm.size >= 2) {
                            hour = hm[0].toInt()
                            minute = hm[1].toInt()
                        }
                    }
                    cal.set(year, month, day, hour, minute, 0)

                    val shortDayMonth = "$day ${MONTHS_ES[month]}"
                    val full = shortDayMonth + " " + year + (if (time.isEmpty()) "" else " · $time")
                    val shortWithTime = shortDayMonth + (if (time.isEmpty()) "" else " $time")
                    return ParsedDate(full, shortDayMonth, shortWithTime, cal.timeInMillis)
                }
            } catch (ignored: NumberFormatException) {
                // Usa texto original si no cumple formato esperado.
            }
        }
        return ParsedDate(trimmed, trimmed, trimmed, 0L)
    }

    private fun monthIndex(name: String?): Int {
        if (name == null) return -1
        var key = name.lowercase(Locale.ROOT)
        if (key.length < 3) return -1
        key = key.substring(0, 3)
        for (i in 0 until 12) {
            if (MONTHS_ES[i] == key || MONTHS_EN[i] == key) {
                return i
            }
        }
        try {
            val numeric = name.trim().toInt()
            if (numeric in 1..12) {
                return numeric - 1
            }
        } catch (ignored: NumberFormatException) {
            // No es numérico.
        }
        return -1
    }
}
