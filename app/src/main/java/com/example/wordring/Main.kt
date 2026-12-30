package com.example.wordring

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random

class MainActivity : Activity() {
    private val BG = Color.parseColor("#1B1830")
    private val KEYBAR = Color.parseColor("#120F22")
    private val CARD = Color.parseColor("#2A2547")
    private val ACCENT = Color.parseColor("#8B6CFF")
    private val HEAD = Color.parseColor("#C9B8FF")
    private val GREEN = Color.parseColor("#3DDC84")
    private val RED = Color.parseColor("#E5484D")
    private val KEY_BG = Color.parseColor("#F4F4F8")
    private val KEY_TXT = Color.parseColor("#1B1830")
    private val MUTED = Color.parseColor("#B9B3D9")

    private val handler = Handler(Looper.getMainLooper())
    private val botRunner = Runnable { botTurn() }
    private var busy = false
    private var typed = ""
    private var inputBox: LinearLayout? = null

    private var setupMode = 0
    private var setupCount = 2
    private var draftLimit = 3
    private val draftNames = mutableListOf("", "", "", "")
    private val nameFields = mutableListOf<EditText>()
    private var limitField: EditText? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        render()
    }

    override fun onPause() {
        handler.removeCallbacks(botRunner)
        super.onPause()
    }

    private fun render() {
        handler.removeCallbacks(botRunner)
        val content: View
        val angle: Float
        if (Game.players.isEmpty()) {
            saveSetup()
            angle = 0f
            content = setupView()
        } else if (Game.finished) {
            angle = 0f
            content = resultView()
        } else {
            angle = seatAngle(Game.current)
            content = gameView()
        }
        showStage(content, angle)
        if (!busy && !Game.finished && Game.players.isNotEmpty() && Game.activePlayer().isBot) {
            handler.postDelayed(botRunner, 900)
        }
    }

    // Góc xoay theo chỗ ngồi. 2 người: 0 và 180. 3 người: 0, 90, 270. 4 người: 0, 90, 180, 270.
    private fun seatAngle(i: Int): Float {
        val angles = when (Game.players.size) {
            2 -> listOf(0f, 180f)
            3 -> listOf(0f, 90f, 270f)
            else -> listOf(0f, 90f, 180f, 270f)
        }
        return angles[i % angles.size]
    }

    // Đặt toàn bộ màn hình vào khung, rồi xoay. Với 90 hoặc 270 đổi chiều rộng và cao cho khớp màn hình xoay
    private fun showStage(content: View, angle: Float) {
        val frame = FrameLayout(this)
        frame.setBackgroundColor(BG)
        frame.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        content.rotation = angle
        if (angle == 90f || angle == 270f) {
            frame.post {
                val w = frame.width
                val h = frame.height
                content.layoutParams = FrameLayout.LayoutParams(h, w, Gravity.CENTER)
                content.rotation = angle
                content.requestLayout()
            }
        }
        setContentView(frame)
    }

    private fun page(root: LinearLayout): View {
        val sv = ScrollView(this)
        sv.setBackgroundColor(BG)
        sv.addView(root)
        return sv
    }

    // ==================== Màn hình cài đặt ====================

    private fun saveSetup() {
        nameFields.forEachIndexed { i, e -> if (i < draftNames.size) draftNames[i] = e.text.toString() }
        limitField?.text?.toString()?.toIntOrNull()?.let { draftLimit = it }
    }

    private fun setupView(): View {
        nameFields.clear()
        limitField = null
        val root = column()
        root.addView(text("WordRing", 28f, true, HEAD))
        root.addView(text("Nối từ tiếng Anh", 16f, false, MUTED))

        root.addView(text("Chế độ chơi", 17f, true))
        val modes = hrow()
        listOf("Cùng máy", "Bot offline", "Bot online").forEachIndexed { i, s ->
            modes.addView(sized(pill(s, setupMode == i) {
                saveSetup()
                setupMode = i
                render()
            }, -2, -2, 1f))
        }
        root.addView(modes)

        root.addView(text(if (setupMode == 0) "Số người chơi (2 đến 4)" else "Tổng số người (bạn + bot)", 17f, true))
        val counts = hrow()
        listOf(2, 3, 4).forEach { n ->
            counts.addView(sized(pill("$n", setupCount == n) {
                saveSetup()
                setupCount = n
                render()
            }, -2, -2, 1f))
        }
        root.addView(counts)

        root.addView(text(if (setupMode == 0) "Tên người chơi" else "Tên của bạn", 17f, true))
        val humans = if (setupMode == 0) setupCount else 1
        for (i in 0 until humans) {
            val e = edit("Tên người ${i + 1}", draftNames[i], false)
            nameFields.add(e)
            root.addView(e)
        }

        root.addView(text("Số lỗi tối đa (vượt quá là bị loại)", 17f, true))
        val lim = edit("Số lỗi tối đa", draftLimit.toString(), true)
        limitField = lim
        root.addView(lim)

        root.addView(text(
            "Luật: người đầu tiên được chọn ngẫu nhiên, chọn 1 trong 4 lựa chọn (chữ hoặc đuôi) để tự viết từ mở đầu. " +
                "Ví dụ chữ cho sẵn là X, gõ BOX thì từ là XBOX. Từ sau phải bắt đầu bằng chữ cuối của từ trước. " +
                "Không lặp từ, không dấu cách. Ai viết sai sẽ mất lượt và được chọn 1 lựa chọn cho người kế tiếp. " +
                "Bàn phím xoay theo chỗ ngồi của người đang chơi.",
            14f, false, MUTED
        ))
        root.addView(button("Bắt đầu") { startGame() })
        return page(root)
    }

    private fun startGame() {
        saveSetup()
        val humans = if (setupMode == 0) {
            (0 until setupCount).map { i -> draftNames[i].trim().ifEmpty { "Người ${i + 1}" } }
        } else {
            listOf(draftNames[0].trim().ifEmpty { "Bạn" })
        }
        if (humans.distinct().size != humans.size) {
            toast("Tên người chơi không được trùng nhau")
            return
        }
        val list = mutableListOf<Player>()
        humans.forEach { list.add(Player(it, false)) }
        if (setupMode != 0) {
            for (k in 1 until setupCount) list.add(Player("Bot $k", true))
        }
        Thread { WordCheck.loadBundled(applicationContext) }.start()
        Game.start(list, draftLimit.coerceIn(0, 20), setupMode == 2)
        typed = ""
        busy = false
        render()
    }

    // ==================== Màn hình chơi ====================

    private fun gameView(): View {
        nameFields.clear()
        limitField = null
        val p = Game.activePlayer()
        val humanTurn = !p.isBot

        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.setBackgroundColor(BG)

        val scroll = ScrollView(this)
        val c = column()
        c.addView(text("Lượt: ${p.name}${if (p.isBot) " (bot)" else ""}", 22f, true, HEAD))
        if (Game.message.isNotEmpty()) c.addView(text(Game.message, 15f, false, MUTED))

        if (Game.phase == Phase.PICK) {
            val target = Game.players[Game.pendingTyper]
            val forWho = if (Game.pendingTyper == Game.current) "để tự bắt đầu" else "cho ${target.name} bắt đầu"
            c.addView(text("Chọn một lựa chọn $forWho:", 17f, true))
            if (humanTurn) {
                val row = hrow()
                Game.offered.forEach { s ->
                    row.addView(chip(s.uppercase(), if (s.length > 1) 17f else 28f, ACCENT, Color.WHITE) {
                        typed = ""
                        Game.chooseLetter(s)
                        render()
                    })
                }
                c.addView(row)
            } else {
                c.addView(text("${p.name} đang chọn...", 15f, false, MUTED))
            }
        } else {
            Game.lastWord?.let { c.addView(text("Từ trước: $it", 15f, false, MUTED)) }
            c.addView(text("Viết từ bắt đầu bằng:", 17f, true))
            val row = hrow()
            row.addView(chip((Game.requiredPrefix ?: "?").uppercase(), 22f, ACCENT, Color.WHITE, null))
            c.addView(row)
        }

        c.addView(text("Điểm (tối đa ${Game.maxMistakes} lỗi)", 17f, true).apply { setPadding(0, dp(14), 0, dp(4)) })
        Game.players.forEachIndexed { i, pl ->
            val tag = when {
                pl.out -> " • đã bị loại"
                i == Game.current -> " • đang chơi"
                else -> ""
            }
            val color = if (pl.out) MUTED else Color.WHITE
            c.addView(text("${pl.name}: ${pl.words} từ đúng, ${pl.mistakes} lỗi$tag", 15f, i == Game.current, color))
        }

        c.addView(text("Lịch sử", 17f, true).apply { setPadding(0, dp(14), 0, dp(4)) })
        Game.history.takeLast(30).reversed().forEach { c.addView(text(it, 14f, false, MUTED)) }
        c.addView(button("Kết thúc ván", RED) {
            Game.finished = true
            render()
        })
        scroll.addView(c)
        outer.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setBackgroundColor(KEYBAR)
        panel.setPadding(dp(6), dp(8), dp(6), dp(6))
        inputBox = null
        if (Game.phase == Phase.TYPE && humanTurn && !busy) {
            panel.addView(inputArea())
            panel.addView(keyboard())
        } else {
            val msg = when {
                busy -> "Đang kiểm tra từ..."
                Game.phase == Phase.TYPE && !humanTurn -> "${p.name} đang nghĩ từ..."
                else -> ""
            }
            panel.addView(text(msg, 15f, false, MUTED).apply { gravity = Gravity.CENTER })
        }
        outer.addView(panel)
        return outer
    }

    private fun inputArea(): HorizontalScrollView {
        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        val box = hrow()
        box.gravity = Gravity.CENTER
        fillInput(box)
        inputBox = box
        hs.addView(box)
        return hs
    }

    // Chữ cho sẵn (ô tím) rồi đến chữ người chơi gõ (ô trắng)
    private fun fillInput(box: LinearLayout) {
        box.removeAllViews()
        val pre = Game.requiredPrefix.orEmpty()
        if (pre.isEmpty() && typed.isEmpty()) {
            box.addView(text("Nhập từ bằng bàn phím bên dưới", 14f, false, MUTED))
            return
        }
        pre.forEach { ch ->
            box.addView(sized(tile(ch.uppercaseChar().toString(), 20f, ACCENT, Color.WHITE), 40, 46))
        }
        typed.forEach { ch ->
            box.addView(sized(tile(ch.uppercaseChar().toString(), 20f, KEY_BG, KEY_TXT), 40, 46))
        }
    }

    private fun keyboard(): LinearLayout {
        val kb = LinearLayout(this)
        kb.orientation = LinearLayout.VERTICAL
        listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").forEachIndexed { idx, letters ->
            val r = hrow()
            letters.forEach { ch ->
                r.addView(keyView(ch.toString(), KEY_BG, 1f, 20f) {
                    if (typed.length < 15) {
                        typed += ch
                        inputBox?.let { fillInput(it) }
                    }
                })
            }
            if (idx == 1) r.addView(keyView("back", RED, 1.6f, 15f) { backspace() })
            if (idx == 2) r.addView(keyView("enter", GREEN, 1.8f, 15f) { submit() })
            kb.addView(r)
        }
        return kb
    }

    private fun keyView(label: String, bg: Int, weight: Float, size: Float, onClick: () -> Unit): TextView {
        val fg = if (bg == KEY_BG) KEY_TXT else Color.WHITE
        return sized(tile(label, size, bg, fg, onClick), -2, 46, weight)
    }

    private fun backspace() {
        if (typed.isNotEmpty()) {
            typed = typed.dropLast(1)
            inputBox?.let { fillInput(it) }
        }
    }

    private fun submit() {
        if (busy || Game.finished) return
        if (Game.phase != Phase.TYPE || Game.activePlayer().isBot) return
        val part = typed.trim().lowercase()
        if (part.isEmpty()) return
        val full = (Game.requiredPrefix ?: "") + part
        typed = ""
        val who = Game.activePlayer().name

        val ruleErr = Game.ruleError(full)
        if (ruleErr != null) {
            Game.reject(ruleErr)
            Game.message = "$who sai: $ruleErr"
            render()
            return
        }

        busy = true
        Game.message = "Đang kiểm tra \"$full\"..."
        render()
        Thread {
            val res = WordCheck.check(applicationContext, full)
            runOnUiThread {
                busy = false
                if (res.first) {
                    Game.accept(full)
                    Game.message = "$who: \"$full\" đúng."
                } else {
                    Game.reject(res.second)
                    Game.message = "$who sai: \"$full\" - ${res.second}"
                }
                render()
            }
        }.start()
    }

    // ==================== Lượt của bot ====================

    private fun botTurn() {
        if (busy || Game.finished || Game.players.isEmpty()) return
        val p = Game.activePlayer()
        if (!p.isBot) return

        if (Game.phase == Phase.PICK) {
            Game.chooseLetter(Game.offered.random())
            Game.message = "${p.name} đã chọn."
            render()
            return
        }

        busy = true
        Game.message = "${p.name} đang tìm từ..."
        render()
        val prefix = Game.requiredPrefix
        val used = HashSet(Game.used)
        val online = Game.online
        Thread {
            val word = if (Random.nextInt(100) < 8) null
            else Bot.findWord(applicationContext, prefix, online, used)
            runOnUiThread {
                busy = false
                if (word != null) {
                    Game.accept(word)
                    Game.message = "${p.name}: \"$word\""
                } else {
                    Game.reject("bot không tìm được từ phù hợp")
                    Game.message = "${p.name} sai: không tìm được từ phù hợp."
                }
                render()
            }
        }.start()
    }

    // ==================== Màn hình kết thúc ====================

    private fun resultView(): View {
        nameFields.clear()
        limitField = null
        inputBox = null
        val root = column()
        root.addView(text("Kết thúc ván", 26f, true, HEAD))
        val alive = Game.players.filter { !it.out }
        if (alive.size == 1) root.addView(text("Người thắng: ${alive[0].name}", 20f, true, GREEN))
        Game.players.sortedByDescending { it.words }.forEach { pl ->
            root.addView(text("${pl.name}: ${pl.words} từ đúng, ${pl.mistakes} lỗi"))
        }
        root.addView(text("Lịch sử", 17f, true))
        Game.history.forEach { root.addView(text(it, 14f, false, MUTED)) }
        root.addView(button("Chơi ván mới") {
            Game.players.clear()
            typed = ""
            busy = false
            render()
        })
        return page(root)
    }

    // ==================== Hàm vẽ giao diện ====================

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    private fun column(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(18), dp(16), dp(18), dp(12))
        return l
    }

    private fun hrow(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        return l
    }

    private fun text(s: String, size: Float = 16f, bold: Boolean = false, color: Int = Color.WHITE): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, dp(4), 0, dp(4))
        return t
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radius).toFloat()
        return g
    }

    private fun tile(label: String, size: Float, bg: Int, fg: Int, onClick: (() -> Unit)? = null): TextView {
        val t = TextView(this)
        t.text = label
        t.textSize = size
        t.setTypeface(null, Typeface.BOLD)
        t.setTextColor(fg)
        t.gravity = Gravity.CENTER
        t.background = rounded(bg, 10)
        if (onClick != null) t.setOnClickListener { onClick() }
        return t
    }

    // Ô lựa chọn có chiều rộng tối thiểu 64dp, co giãn theo độ dài (dùng cho đuôi nhiều chữ)
    private fun chip(label: String, size: Float, bg: Int, fg: Int, onClick: (() -> Unit)?): TextView {
        val t = tile(label, size, bg, fg, onClick)
        t.minWidth = dp(64)
        t.minHeight = dp(64)
        t.setPadding(dp(10), 0, dp(10), 0)
        return sized(t, -2, 64)
    }

    // w, h tính bằng dp; âm nghĩa là WRAP_CONTENT. weight > 0 thì chia đều theo hàng
    private fun sized(v: TextView, w: Int = -2, h: Int = -2, weight: Float = 0f): TextView {
        val width = when {
            weight > 0f -> 0
            w < 0 -> ViewGroup.LayoutParams.WRAP_CONTENT
            else -> dp(w)
        }
        val height = if (h < 0) ViewGroup.LayoutParams.WRAP_CONTENT else dp(h)
        val lp = LinearLayout.LayoutParams(width, height, weight)
        lp.setMargins(dp(3), dp(3), dp(3), dp(3))
        v.layoutParams = lp
        return v
    }

    private fun pill(label: String, selected: Boolean, onClick: () -> Unit): TextView {
        val t = tile(label, 16f, if (selected) ACCENT else CARD, Color.WHITE, onClick)
        t.setPadding(dp(8), dp(12), dp(8), dp(12))
        return t
    }

    private fun button(label: String, color: Int = ACCENT, onClick: () -> Unit): TextView {
        val t = tile(label, 17f, color, Color.WHITE, onClick)
        t.setPadding(dp(12), dp(14), dp(12), dp(14))
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, dp(8), 0, dp(8))
        t.layoutParams = lp
        return t
    }

    private fun edit(hint: String, value: String, number: Boolean): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(MUTED)
        e.background = rounded(CARD, 10)
        e.setPadding(dp(12), dp(10), dp(12), dp(10))
        if (number) e.inputType = InputType.TYPE_CLASS_NUMBER
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, dp(6), 0, dp(6))
        e.layoutParams = lp
        return e
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}
