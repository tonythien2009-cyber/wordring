package com.example.wordring

class Player(val name: String, val isBot: Boolean) {
    var words = 0
    var mistakes = 0
    var out = false
}

enum class Phase { PICK, TYPE }

object Game {
    val players = mutableListOf<Player>()
    var maxMistakes = 3
    var online = false
    var current = 0
    var pendingTyper = 0
    var phase = Phase.TYPE
    var offered: List<String> = emptyList()
    var requiredPrefix: String? = null
    var lastWord: String? = null
    val used = HashSet<String>()
    val history = mutableListOf<String>()
    var finished = false
    var message = ""

    fun start(list: List<Player>, limit: Int, onlineMode: Boolean) {
        players.clear()
        players.addAll(list)
        maxMistakes = limit
        online = onlineMode
        used.clear()
        history.clear()
        lastWord = null
        requiredPrefix = null
        finished = false
        message = ""
        current = players.indices.random()
        pendingTyper = current
        offered = offeredFor(null)
        phase = Phase.PICK
        history.add("${players[current].name} được chọn ngẫu nhiên để mở đầu.")
    }

    // 4 lựa chọn: tối đa 2 đuôi của từ trước (1 đến 4 chữ), phần còn lại là chữ cái ngẫu nhiên
    fun offeredFor(last: String?): List<String> {
        val out = LinkedHashSet<String>()
        if (last != null) {
            val endings = (1..minOf(4, last.length)).map { last.takeLast(it) }.shuffled()
            endings.take(2).forEach { out.add(it) }
        }
        for (c in "bcdefghilmnoprstwa".toList().shuffled()) {
            if (out.size >= 4) break
            out.add(c.toString())
        }
        return out.toList().shuffled()
    }

    fun activePlayer(): Player = players[current]

    fun alive(): List<Int> = players.indices.filter { !players[it].out }

    private fun nextAlive(from: Int): Int {
        var i = from
        repeat(players.size) {
            i = (i + 1) % players.size
            if (!players[i].out) return i
        }
        return from
    }

    fun chooseLetter(s: String) {
        if (phase != Phase.PICK) return
        requiredPrefix = s.lowercase()
        current = pendingTyper
        phase = Phase.TYPE
        history.add("${players[current].name} viết từ bắt đầu bằng \"${s.uppercase()}\".")
    }

    // full là từ đầy đủ (phần cho sẵn + phần người chơi gõ)
    fun ruleError(full: String): String? {
        val w = full.trim().lowercase()
        if (w.contains(' ')) return "không được có dấu cách"
        if (!Regex("[a-z]{2,}").matches(w)) return "chỉ nhập chữ cái tiếng Anh, tối thiểu 2 chữ"
        val pre = requiredPrefix ?: ""
        if (!w.startsWith(pre)) return "phải bắt đầu bằng \"${pre.uppercase()}\""
        if (w.length <= pre.length) return "phải nhập thêm chữ sau \"${pre.uppercase()}\""
        if (used.contains(w)) return "\"$w\" đã được dùng"
        return null
    }

    fun accept(full: String) {
        val w = full.trim().lowercase()
        val p = players[current]
        p.words++
        used.add(w)
        lastWord = w
        requiredPrefix = w.last().toString()
        history.add("${p.name}: $w")
        if (alive().size <= 1) {
            finished = true
            return
        }
        current = nextAlive(current)
        phase = Phase.TYPE
    }

    fun reject(reason: String) {
        val p = players[current]
        p.mistakes++
        if (p.mistakes > maxMistakes) p.out = true
        history.add("${p.name} sai ($reason)" + (if (p.out) " - bị loại" else ""))
        if (alive().size <= 1) {
            finished = true
            return
        }
        val chooser = if (!p.out) current else nextAlive(current)
        pendingTyper = nextAlive(chooser)
        current = chooser
        requiredPrefix = null
        offered = offeredFor(lastWord)
        phase = Phase.PICK
        history.add("${players[chooser].name} chọn chữ cho ${players[pendingTyper].name}.")
    }
}
