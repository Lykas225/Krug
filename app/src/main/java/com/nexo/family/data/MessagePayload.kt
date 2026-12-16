package com.nexo.family.data

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Текст сообщения и ссылка на цитируемое сообщение хранятся вместе в зашифрованном тексте.
 * Обычное сообщение — просто текст. Ответ — JSON вида {"nx":1,"text":"...","reply":{"id","name","text"}}.
 * Так не нужно менять базу данных.
 */
object MessagePayload {
    data class Reply(val id: String, val name: String, val text: String)
    data class Parsed(val text: String, val reply: Reply?)

    private const val PREFIX = "{\"nx\":1"

    fun wrap(text: String, reply: Reply?): String {
        if (reply == null) return text
        val r = JSONObject()
            .put("id", reply.id)
            .put("name", reply.name)
            .put("text", reply.text)
        return JSONObject()
            .put("nx", 1)
            .put("text", text)
            .put("reply", r)
            .toString()
    }

    fun parse(payload: String): Parsed {
        if (!payload.startsWith(PREFIX)) return Parsed(payload, null)
        return try {
            val o = JSONObject(payload)
            val r = o.optJSONObject("reply")
            Parsed(
                o.optString("text", ""),
                r?.let { Reply(it.optString("id", ""), it.optString("name", ""), it.optString("text", "")) }
            )
        } catch (_: Exception) {
            Parsed(payload, null)
        }
    }
}

/** Время сообщений по часам телефона и подписи дат («Сегодня», «Вчера», «12 декабря»). */
object TimeFormat {
    private val months = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    private fun parse(iso: String): ZonedDateTime? {
        return try {
            OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
        } catch (_: Exception) {
            try {
                Instant.parse(iso).atZone(ZoneId.systemDefault())
            } catch (_: Exception) {
                null
            }
        }
    }

    fun time(iso: String): String {
        val z = parse(iso)
        if (z != null) return "%02d:%02d".format(z.hour, z.minute)
        val t = iso.indexOf('T')
        return if (t != -1 && iso.length >= t + 6) iso.substring(t + 1, t + 6) else ""
    }

    /** Для списка чатов: сегодня — время, раньше — дата. */
    fun listTime(iso: String): String {
        val z = parse(iso) ?: return time(iso)
        return if (z.toLocalDate() == LocalDate.now()) time(iso)
        else "%02d.%02d".format(z.dayOfMonth, z.monthValue)
    }

    fun dateLabel(iso: String): String {
        val z = parse(iso) ?: return ""
        val d = z.toLocalDate()
        val today = LocalDate.now()
        return when {
            d == today -> "Сегодня"
            d == today.minusDays(1) -> "Вчера"
            d.year == today.year -> "${d.dayOfMonth} ${months[d.monthValue - 1]}"
            else -> "${d.dayOfMonth} ${months[d.monthValue - 1]} ${d.year}"
        }
    }
}
