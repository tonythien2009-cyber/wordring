package com.example.wordring

import android.content.Context
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object WordCheck {
    @Volatile
    private var bundled: Set<String>? = null

    fun loadBundled(ctx: Context): Set<String> {
        bundled?.let { return it }
        synchronized(this) {
            bundled?.let { return it }
            val set: Set<String> = try {
                ctx.assets.open("words.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toHashSet()
                }
            } catch (e: Exception) {
                emptySet()
            }
            bundled = set
            return set
        }
    }

    // Trả về (đúng hay sai, lý do). Gọi trên luồng nền.
    fun check(ctx: Context, raw: String): Pair<Boolean, String> {
        val w = raw.trim().lowercase()
        if (loadBundled(ctx).contains(w)) return Pair(true, "")

        val cache = ctx.getSharedPreferences("verified", Context.MODE_PRIVATE)
        if (cache.getStringSet("words", null)?.contains(w) == true) return Pair(true, "")

        val online: Boolean? = try {
            val conn = URL("https://api.dictionaryapi.dev/api/v2/entries/en/$w")
                .openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 6000
                conn.readTimeout = 6000
                when (conn.responseCode) {
                    200 -> true
                    404 -> false
                    else -> null
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            null
        }

        return when (online) {
            true -> {
                remember(ctx, w)
                Pair(true, "")
            }
            false -> Pair(false, "không có trong từ điển")
            null -> Pair(false, "không kiểm tra được (mất mạng hoặc lỗi) và từ chưa có trong danh sách")
        }
    }

    private fun remember(ctx: Context, w: String) {
        val p = ctx.getSharedPreferences("verified", Context.MODE_PRIVATE)
        val set = HashSet<String>(p.getStringSet("words", null) ?: emptySet())
        set.add(w)
        p.edit().putStringSet("words", set).apply()
    }
}

object Bot {
    // Tìm một từ bắt đầu bằng prefix (hoặc bất kỳ nếu prefix null), chưa dùng
    fun findWord(ctx: Context, prefix: String?, online: Boolean, used: Set<String>): String? {
        fun ok(w: String): Boolean =
            w.length >= 3 && w.all { it in 'a'..'z' } && !used.contains(w) &&
                (prefix == null || (w.startsWith(prefix) && w.length > prefix.length))

        if (online && prefix != null) {
            var tries = 0
            for (w in datamuse(prefix).shuffled()) {
                if (!ok(w)) continue
                if (tries++ >= 8) break
                if (WordCheck.check(ctx, w).first) return w
            }
        }
        return WordCheck.loadBundled(ctx).filter { ok(it) }.randomOrNull()
    }

    private fun datamuse(prefix: String): List<String> = try {
        val conn = URL("https://api.datamuse.com/words?sp=$prefix*&max=80")
            .openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            if (conn.responseCode != 200) {
                emptyList()
            } else {
                val arr = JSONArray(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                (0 until arr.length()).map { arr.getJSONObject(it).optString("word").lowercase() }
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        emptyList()
    }
}
