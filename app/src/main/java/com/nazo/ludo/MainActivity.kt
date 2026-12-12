package com.nazo.ludo

import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

val COLORS = intArrayOf(0xFFD7263D.toInt(), 0xFF1B998B.toInt(), 0xFFF2B705.toInt(), 0xFF2E6FDE.toInt())
val NAMES = arrayOf("Red", "Green", "Yellow", "Blue")
val START = intArrayOf(0, 13, 26, 39)
val SAFE = setOf(0, 8, 13, 21, 26, 34, 39, 47)
val PATH: List<IntArray> = ("6,1 6,2 6,3 6,4 6,5 5,6 4,6 3,6 2,6 1,6 0,6 0,7 0,8 1,8 2,8 3,8 4,8 5,8 " +
        "6,9 6,10 6,11 6,12 6,13 6,14 7,14 8,14 8,13 8,12 8,11 8,10 8,9 9,8 10,8 11,8 12,8 13,8 14,8 " +
        "14,7 14,6 13,6 12,6 11,6 10,6 9,6 8,5 8,4 8,3 8,2 8,1 8,0 7,0 6,0")
    .split(" ").map { s -> s.split(",").map { it.toInt() }.toIntArray() }
val HOME = arrayOf(
    (1..5).map { intArrayOf(7, it) }, (1..5).map { intArrayOf(it, 7) },
    (13 downTo 9).map { intArrayOf(7, it) }, (13 downTo 9).map { intArrayOf(it, 7) })
val BASE = arrayOf(intArrayOf(2, 2), intArrayOf(2, 11), intArrayOf(11, 11), intArrayOf(11, 2))
val REWARDS = arrayOf(300 to 0, 500 to 0, 0 to 5, 800 to 0, 1000 to 0, 1500 to 0, 3000 to 10) // coins to diamonds
fun rText(i: Int) = REWARDS[i].let { (c, g) -> listOfNotNull(if (c > 0) "🪙 $c" else null, if (g > 0) "💎 $g" else null).joinToString(" + ") }
val MODES = arrayOf("Classic" to "normal rules", "Quick" to "tokens start out, 2 home wins", "Master" to "capture before going home")
val FEES = intArrayOf(500, 1000, 2000, 5000, 10000)
val MUL = intArrayOf(1, 2, 3, 5, 8)
val TASKS = arrayOf("Play 3 games" to 3, "Win 1 game" to 1, "Capture 3 tokens" to 3, "Roll a 6 five times" to 5, "Get 4 tokens home" to 4)
data class Item(val id: String, val name: String, val icon: String, val price: Int, val gem: Boolean)
val ITEMS = listOf(
    Item("d0", "Classic dice", "🎲", 0, false), Item("d1", "Fire dice", "🔥", 2000, false),
    Item("d2", "Ice dice", "❄️", 3000, false), Item("d3", "Royal dice", "👑", 30, true),
    Item("d4", "Lightning dice", "⚡", 4000, false), Item("d5", "Rainbow dice", "🌈", 60, true),
    Item("t0", "Classic tokens", "", 0, false), Item("t1", "Star tokens", "⭐", 2500, false),
    Item("t2", "Heart tokens", "❤️", 4000, false), Item("t3", "Ball tokens", "⚽", 40, true),
    Item("b0", "Emerald board", "🌿", 0, false), Item("b1", "Night board", "🌙", 3000, false),
    Item("b2", "Desert board", "🏜️", 5000, false), Item("b3", "Rose board", "🌹", 50, true))
val THEME_BG = mapOf("b0" to 0xFF12403C.toInt(), "b1" to 0xFF1B2440.toInt(), "b2" to 0xFF7A5A2E.toInt(), "b3" to 0xFF6B2A45.toInt())
fun icon(id: String) = ITEMS.firstOrNull { it.id == id }?.icon ?: ""
val BG = 0xFF12403C.toInt()
val CREAM = 0xFFFBF8F2.toInt()

fun dayStr(offset: Int = 0): String {
    val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, offset)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
}

class MainActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("nazo", MODE_PRIVATE) }
    var gems = 0; var lv = 1; var xp = 0; var last = ""; var streak = 0; var coins = 0
    var owned = mutableSetOf("d0", "t0", "b0"); var diceSkin = "d0"; var tokSkin = "t0"; var theme = "b0"
    var spinDay = ""; var taskDay = ""; var tasks = IntArray(5); var claimed = BooleanArray(6)
    val ui = Handler(Looper.getMainLooper())
    lateinit var statsText: TextView
    lateinit var xpBar: ProgressBar

    override fun onCreate(b: Bundle?) { super.onCreate(b); load(); showHome() }
        // ---------- New home with bottom menu ----------
    var tab = 2
    fun showHome() {
        val root = screen().apply { setPadding(0, dp(40), 0, 0) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), 0) }
        header(top); root.addView(top)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(8)) }
        root.addView(ScrollView(this).apply { addView(page) }, LinearLayout.LayoutParams(-1, 0, 1f))
        when (tab) { 0 -> eventsPage(page); 1 -> hubPage(page); 2 -> battlePage(page); 3 -> chatPage(page); else -> profilePage(page) }
        val nav = LinearLayout(this).apply { setBackgroundColor(0xFF0B2A27.toInt()) }
        listOf("🎁\nEvents", "🛍️\nGame Hub", "⚔️\nBattle", "💬\nChat", "👤\nSocial").forEachIndexed { i, s ->
            nav.addView(Button(this).apply {
                text = s; textSize = 12f; isAllCaps = false
                setTextColor(if (i == tab) 0xFFF2B705.toInt() else Color.WHITE)
                setBackgroundColor(if (i == tab) 0xFF1E5A54.toInt() else 0)
                setOnClickListener { tab = i; showHome() }
            }, LinearLayout.LayoutParams(0, dp(72), 1f))
        }
        root.addView(nav)
        setContentView(root)
        if (tab == 2 && canClaim()) daily()
    }
    fun head(p: LinearLayout, s: String) = p.addView(label(s))
    fun battlePage(p: LinearLayout) {
        head(p, "Battle ⚔️")
        p.addView(btn("2 & 4 Players 🎲", 0xFFE0A100.toInt()) { showModes() })
        p.addView(btn("Private & Local 👥", COLORS[3]) {
            AlertDialog.Builder(this).setTitle("Play on one phone")
                .setItems(arrayOf("2 players", "4 players")) { _, w -> showGame(if (w == 0) "2" else "4") }.show()
        })
        p.addView(row(btn("Team", 0xFF7E57C2.toInt()) { soon() }, btn("Tournament", COLORS[1]) { soon() }, btn("VIP Room", COLORS[0]) { soon() }))
    }
    fun oldEventsPage(p: LinearLayout) {
        head(p, "Events 🎁")
        p.addView(btn(if (canClaim()) "Daily reward 🎁 (ready!)" else "Daily reward 🎁", 0xFFD99A00.toInt()) { daily() })
        p.addView(btn(if (spinDay != dayStr()) "Lucky spin 🎡 (free!)" else "Lucky spin 🎡", 0xFF00897B.toInt()) { spin() })
        head(p, "Daily tasks 📋")
        resetTasks()
        TASKS.forEachIndexed { i, (name, goal) ->
            val done = tasks[i] >= goal
            p.addView(btn("$name   ${tasks[i]}/$goal   ${if (claimed[i]) "✓" else if (done) "Claim 🪙 200" else "🪙 200"}",
                if (done && !claimed[i]) COLORS[1] else 0xFF2A5B56.toInt()) {
                if (done && !claimed[i]) { claimed[i] = true; coins += 200; save(); toast("+200 🪙"); showHome() }
            })
        }
        val all = claimed.take(5).all { it }
        p.addView(btn(if (claimed[5]) "All done ✓" else "Complete all: 💎 10", if (all && !claimed[5]) 0xFFD99A00.toInt() else 0xFF2A5B56.toInt()) {
            if (all && !claimed[5]) { claimed[5] = true; gems += 10; save(); toast("+10 💎"); showHome() }
        })
    }
    fun hubPage(p: LinearLayout) {
        head(p, "Game Hub 🛍️")
        p.addView(btn("Store: dice, tokens, boards", 0xFFE67E22.toInt()) { showStore() })
        p.addView(btn("Ludo 🎲", COLORS[1]) { tab = 2; showHome() })
        p.addView(btn("More games: coming soon", 0xFF2A5B56.toInt()) { soon() })
    }
    fun chatPage(p: LinearLayout) {
        head(p, "Chat 💬")
        p.addView(TextView(this).apply {
            text = "Chat rooms and voice need online accounts. They will come after the login step."
            textSize = 16f; setTextColor(Color.WHITE); setPadding(0, dp(12), 0, 0)
        })
    }
    fun profilePage(p: LinearLayout) {
        val name = prefs.getString("name", "Player") ?: "Player"
        head(p, "👤 $name")
        p.addView(TextView(this).apply {
            text = "Level $lv\n🪙 $coins coins\n💎 $gems diamonds\nItems owned: ${owned.size}"
            textSize = 18f; setTextColor(Color.WHITE); setPadding(0, dp(8), 0, 0)
        })
        p.addView(btn("Change name ✏️", COLORS[3]) {
            val input = EditText(this).apply { setText(name) }
            AlertDialog.Builder(this).setTitle("Your name").setView(input)
                .setPositiveButton("Save") { _, _ -> prefs.edit().putString("name", input.text.toString().take(16)).apply(); showHome() }
                .setNegativeButton("Cancel", null).show()
        })
        p.addView(btn("Friends: coming with online play", 0xFF2A5B56.toInt()) { soon() })
    }

    // ---------- Save data: diamonds, level, XP, daily streak ----------
    fun load() = prefs.run {
        gems = getInt("g", 0); lv = getInt("lv", 1); xp = getInt("xp", 0)
        last = getString("last", "") ?: ""; streak = getInt("s", 0); coins = getInt("c", 2000); spinDay = getString("sp", "") ?: ""
        owned = (getStringSet("own", null) ?: setOf("d0", "t0", "b0")).toMutableSet()
        diceSkin = getString("dice", "d0") ?: "d0"; tokSkin = getString("tok", "t0") ?: "t0"; theme = getString("theme", "b0") ?: "b0"
        taskDay = getString("td", "") ?: ""
        tasks = (getString("tp", null) ?: "0,0,0,0,0").split(",").map { it.toInt() }.toIntArray()
        claimed = (getString("tc", null) ?: "000000").map { it == '1' }.toBooleanArray()
    }
    fun save() = prefs.edit().putInt("g", gems).putInt("lv", lv).putInt("xp", xp)
        .putString("last", last).putInt("s", streak).putInt("c", coins).putString("sp", spinDay).putStringSet("own", owned.toSet())
        .putString("dice", diceSkin).putString("tok", tokSkin).putString("theme", theme).putString("td", taskDay)
        .putString("tp", tasks.joinToString(",")).putString("tc", claimed.joinToString("") { if (it) "1" else "0" }).apply()
    fun resetTasks() { if (taskDay != dayStr()) { taskDay = dayStr(); tasks = IntArray(5); claimed = BooleanArray(6); save() } }
    fun task(i: Int, n: Int = 1) { resetTasks(); tasks[i] = minOf(TASKS[i].second, tasks[i] + n); save() }
    fun need() = lv * 100
    fun gain(x: Int) {
        xp += x
        while (xp >= need()) { xp -= need(); lv++; gems += 50; coins += 500; toast("Level $lv! +50 💎 +500 🪙") }
        save(); refresh()
    }
    fun canClaim() = last != dayStr()
    fun nextDay() = if (last == dayStr(-1)) streak % 7 + 1 else 1
    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    fun refresh() {
        if (!::statsText.isInitialized) return
        statsText.text = "🪙 $coins    💎 $gems    Level $lv"; xpBar.max = need(); xpBar.progress = xp
    }

    // ---------- UI helpers ----------
    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun btn(t: String, color: Int, f: () -> Unit) = Button(this).apply {
        text = t; textSize = 18f; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundColor(color)
        setOnClickListener { f() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(10) }
    }
    fun screen() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setBackgroundColor(THEME_BG[theme] ?: BG)
        setPadding(dp(20), dp(44), dp(20), dp(24)); gravity = Gravity.CENTER_HORIZONTAL
    }
    fun header(root: LinearLayout) {
        root.addView(TextView(this).apply {
            text = "Nazo"; textSize = 40f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        })
        statsText = TextView(this).apply { textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        root.addView(statsText)
        xpBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        root.addView(xpBar, LinearLayout.LayoutParams(-1, dp(14)).apply { topMargin = dp(6) })
        refresh()
    }

    // ----------fun showHome ----------
        fun oldHome() {
        val root = screen().apply { gravity = Gravity.CENTER }
        header(root)
        root.addView(btn("2 & 4 Players 🎲", 0xFFE0A100.toInt()) { showModes() })
        root.addView(btn("Private & Local 👥", COLORS[3]) {
            AlertDialog.Builder(this).setTitle("Play on one phone")
                .setItems(arrayOf("2 players", "4 players")) { _, w -> showGame(if (w == 0) "2" else "4") }.show()
        })
        root.addView(row(btn("Team", 0xFF7E57C2.toInt()) { soon() }, btn("Tournament", COLORS[1]) { soon() }, btn("VIP", COLORS[0]) { soon() }))
        root.addView(row(btn(if (canClaim()) "Reward 🎁!" else "Reward 🎁", 0xFFD99A00.toInt()) { daily() }, btn("Tasks 📋", 0xFF8E44AD.toInt()) { tasksDialog() }))
        root.addView(row(btn("Store 🛍️", 0xFFE67E22.toInt()) { showStore() }, btn(if (spinDay != dayStr()) "Spin 🎡!" else "Spin 🎡", 0xFF00897B.toInt()) { spin() }))
        setContentView(root)
        if (canClaim()) daily()
    }

    fun daily() {
        val c = canClaim(); val n = if (c) nextDay() else streak
        val lines = REWARDS.indices.joinToString("\n") { i ->
            val mark = when { i + 1 < n || (!c && i + 1 == n) -> "✅"; i + 1 == n -> "👉"; else -> "▫️" }
            "$mark  Day ${i + 1}${if (i == 6) " Chest 🎁" else ""}:  ${rText(i)}"
        }
        val d = AlertDialog.Builder(this).setTitle("Daily reward").setMessage(lines).setNegativeButton("Close", null)
        if (c) d.setPositiveButton("Collect") { _, _ ->
            streak = n; last = dayStr(); coins += REWARDS[n - 1].first; gems += REWARDS[n - 1].second; save()
            toast("+${rText(n - 1)}"); showHome()
        } else d.setPositiveButton("Come back tomorrow", null)
        d.show()
    }

    fun soon() = toast("Coming soon with online play")
    fun row(vararg v: View) = LinearLayout(this).apply {
        v.forEach { addView(it, LinearLayout.LayoutParams(0, dp(64), 1f).apply { setMargins(dp(3), dp(8), dp(3), 0) }) }
    }
    fun label(s: String) = TextView(this).apply { text = s; textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(14), 0, 0) }

    // ---------- Lucky spin (free once a day) ----------
    fun spin() {
        if (spinDay == dayStr()) { toast("Next free spin tomorrow"); return }
        val p = arrayOf(200 to 0, 500 to 0, 1000 to 0, 0 to 3, 0 to 10, 2000 to 0).random()
        spinDay = dayStr(); coins += p.first; gems += p.second; save()
        val won = if (p.first > 0) "🪙 ${p.first}" else "💎 ${p.second}"
        showHome()
        AlertDialog.Builder(this).setTitle("Lucky spin 🎡").setMessage("You won $won!").setPositiveButton("Nice", null).show()
    }

    // ---------- Match setup: 1v1 / 4 players, mode, entry fee ----------
    fun showModes(two: Boolean = true, gm: Int = 0, f: Int = 0) {
        val root = screen(); header(root)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun sel(on: Boolean) = if (on) 0xFF1E88E5.toInt() else 0xFF2A5B56.toInt()
        list.addView(row(btn("1 vs 1", sel(two)) { showModes(true, gm, f) }, btn("4 Players", sel(!two)) { showModes(false, gm, f) }))
        list.addView(label("Select mode"))
        MODES.forEachIndexed { i, (n, d) -> list.addView(btn("$n: $d", sel(i == gm)) { showModes(two, i, f) }) }
        list.addView(label("Entry fee"))
        list.addView(row(btn("−", 0xFFD99A00.toInt()) { showModes(two, gm, maxOf(0, f - 1)) },
            btn("🪙 ${FEES[f]}  EXP ×${MUL[f]}", 0xFF2A5B56.toInt()) {},
            btn("+", 0xFFD99A00.toInt()) { showModes(two, gm, minOf(FEES.size - 1, f + 1)) }))
        list.addView(TextView(this).apply { text = "Win to get 🪙 ${FEES[f] * (if (two) 2 else 4)}"; textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) })
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(btn("Start", 0xFFE0A100.toInt()) {
            if (coins < FEES[f]) toast("Not enough coins") else { coins -= FEES[f]; save(); showGame(if (two) "bot2" else "bot", FEES[f], MUL[f], gm) }
        })
        root.addView(btn("Back", 0xFF2A5B56.toInt()) { showHome() })
        setContentView(root)
    }

    // ---------- Daily tasks ----------
    fun tasksDialog() {
        resetTasks()
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
        lateinit var dlg: AlertDialog
        TASKS.forEachIndexed { i, (name, goal) ->
            val done = tasks[i] >= goal
            box.addView(btn("$name  ${tasks[i]}/$goal  ${if (claimed[i]) "✓" else "🪙 200"}", if (done && !claimed[i]) COLORS[1] else 0xFF7F8C8D.toInt()) {
                if (done && !claimed[i]) { claimed[i] = true; coins += 200; save(); refresh(); toast("+200 🪙"); dlg.dismiss(); tasksDialog() }
            })
        }
        val all = claimed.take(5).all { it }
        box.addView(btn(if (claimed[5]) "All done ✓" else "Complete all: 💎 10", if (all && !claimed[5]) 0xFFD99A00.toInt() else 0xFF7F8C8D.toInt()) {
            if (all && !claimed[5]) { claimed[5] = true; gems += 10; save(); refresh(); toast("+10 💎"); dlg.dismiss(); tasksDialog() }
        })
        dlg = AlertDialog.Builder(this).setTitle("Daily tasks").setView(box).setNegativeButton("Close", null).show()
    }

    // ---------- Store: dice, tokens, boards ----------
    fun equipped(p: Char) = when (p) { 'd' -> diceSkin; 't' -> tokSkin; else -> theme }
    fun showStore() {
        val root = screen(); header(root)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf("d" to "Dice", "t" to "Tokens", "b" to "Boards").forEach { (p, title) ->
            list.addView(TextView(this).apply { text = title; textSize = 22f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, 0) })
            ITEMS.filter { it.id.startsWith(p) }.forEach { item ->
                val inUse = equipped(item.id[0]) == item.id
                val tag = when { inUse -> "✓ In use"; item.id in owned -> "Use"; item.gem -> "💎 ${item.price}"; else -> "🪙 ${item.price}" }
                list.addView(btn("${item.icon} ${item.name}    $tag", if (inUse) COLORS[1] else 0xFF2A5B56.toInt()) { buy(item) })
            }
        }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        root.addView(btn("Back to home", 0xFF2A5B56.toInt()) { showHome() })
        setContentView(root)
    }
    fun buy(item: Item) {
        if (item.id !in owned) {
            if ((if (item.gem) gems else coins) < item.price) { toast("Not enough ${if (item.gem) "diamonds" else "coins"}"); return }
            if (item.gem) gems -= item.price else coins -= item.price
            owned.add(item.id); toast("Bought ${item.name}!")
        }
        when (item.id[0]) { 'd' -> diceSkin = item.id; 't' -> tokSkin = item.id; else -> theme = item.id }
        save(); showStore()
    }

    // ---------- Game screen ----------
    fun showGame(mode: String, fee: Int = 0, mul: Int = 1, gm: Int = 0) {
        val root = screen()
        header(root)
        val board = LudoView(this)
        val msg = TextView(this).apply { textSize = 17f; setTextColor(Color.WHITE); setPadding(dp(14), 0, 0, 0) }
        val dice = Button(this).apply { textSize = 26f; text = icon(diceSkin); setTextColor(Color.WHITE) }
        root.addView(board, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(12) })
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(dice, LinearLayout.LayoutParams(dp(84), dp(84)))
            addView(msg, LinearLayout.LayoutParams(0, -2, 1f))
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        root.addView(btn("Back to home", 0xFF2A5B56.toInt()) { ui.removeCallbacksAndMessages(null); showHome() })
        setContentView(root)
        val g = Game(mode, board, dice, msg, fee, mul, gm); board.game = g; g.begin()
    }

    inner class Game(mode: String, val view: LudoView, val dice: Button, val msg: TextView, val fee: Int, val mul: Int, val gm: Int) {
        val pl = if (mode == "2" || mode == "bot2") intArrayOf(0, 2) else intArrayOf(0, 1, 2, 3)
        val bot = BooleanArray(4) { it > 0 && mode.startsWith("bot") }
        val caps = IntArray(4)
        val t = Array(4) { IntArray(4) { if (gm == 1) 0 else -1 } }   // -1 = in base, 0..50 = track, 51..55 = home lane, 56 = finished
        var turn = 0; var die = 0; var phase = "roll"; var sixes = 0; var over = false
        val cur: Int get() = pl[turn]

        fun begin() {
            dice.setOnClickListener { if (!bot[cur]) roll() }
            say(if (bot[1]) "You are Red. Tap the dice." else "Red’s turn. Tap the dice."); update()
        }
        fun say(s: String) { msg.text = s }
        fun update() {
            dice.setBackgroundColor(COLORS[cur]); dice.isEnabled = phase == "roll" && !bot[cur] && !over; view.invalidate()
        }
        fun movable(c: Int, d: Int) = (0..3).filter { val p = t[c][it]; if (p < 0) d == 6 else p + d <= 56 && !(gm == 2 && caps[c] == 0 && p <= 50 && p + d > 50) }
        fun hits(c: Int, np: Int): List<IntArray> {
            if (np > 50) return emptyList()
            val x = (START[c] + np) % 52
            if (x in SAFE) return emptyList()
            val h = mutableListOf<IntArray>()
            for (o in pl) if (o != c) for (i in 0..3) {
                val p = t[o][i]; if (p in 0..50 && (START[o] + p) % 52 == x) h.add(intArrayOf(o, i))
            }
            return h
        }
        fun roll() {
            if (phase != "roll" || over) return
            val c = cur; die = Random.nextInt(1, 7); rollDiceAnim(dice, die, diceSkin)
            if (die == 6 && !bot[c]) task(3)
            sixes = if (die == 6) sixes + 1 else 0
            if (sixes == 3) { say("${NAMES[c]} rolled three 6s. Turn skipped."); phase = "wait"; update(); ui.postDelayed({ next(false) }, 1100); return }
            val m = movable(c, die)
            if (m.isEmpty()) { say("${NAMES[c]} rolled $die. No move."); phase = "wait"; update(); ui.postDelayed({ next(false) }, 1000); return }
            phase = "move"
            if (bot[c] || m.size == 1 || m.all { t[c][it] == t[c][m[0]] }) {
                say("${NAMES[c]} rolled $die."); update()
                ui.postDelayed({ move(c, if (bot[c]) pick(c, m) else m[0]) }, if (bot[c]) 650L else 450L); return
            }
            say("${NAMES[c]} rolled $die. Tap a highlighted token."); update()
        }
        // Computer player: capture > finish > leave base > safe square > furthest
        fun pick(c: Int, m: List<Int>) = m.maxByOrNull { i ->
            val p = t[c][i]; val np = if (p < 0) 0 else p + die; var s = np / 10.0
            if (hits(c, np).isNotEmpty()) s += 100; if (np == 56) s += 60; if (p < 0) s += 40
            if (np <= 50 && (START[c] + np) % 52 in SAFE) s += 15; s
        }!!
        fun move(c: Int, i: Int) {
            if (phase != "move") return; phase = "wait"
            val p = t[c][i]; val np = if (p < 0) 0 else p + die; var extra = die == 6
            val h = hits(c, np); h.forEach { t[it[0]][it[1]] = -1 }; if (h.isNotEmpty()) extra = true; caps[c] += h.size
            t[c][i] = np; if (np == 56) extra = true
            if (!bot[c]) { if (h.isNotEmpty()) { gain(10); task(2, h.size) }; if (np == 56) { gain(20); task(4) } }
            if (t[c].count { it == 56 } >= (if (gm == 1) 2 else 4)) {
                over = true
                task(0); eventsGameDone(!bot[c])
                if (!bot[c]) { coins += if (bot[1]) fee * pl.size else 100; task(1); gain(if (bot[1]) 100 * mul else 50) }
                else if (bot[1]) gain(20 * mul)
                say("${NAMES[c]} wins! 🎉"); update(); return
            }
            if (h.isNotEmpty()) say("${NAMES[c]} captured ${NAMES[h[0][0]]}!") else if (np == 56) say("${NAMES[c]} got a token home!")
            update(); ui.postDelayed({ next(extra) }, if (h.isNotEmpty()) 700L else 250L)
        }
        fun next(extra: Boolean) {
            if (!extra) { turn = (turn + 1) % pl.size; sixes = 0 }
            phase = "roll"; if (!bot[cur]) say("${NAMES[cur]}’s turn. Tap the dice."); update()
            if (bot[cur]) ui.postDelayed({ roll() }, 600)
        }
        fun where(c: Int, i: Int): IntArray? {
            val p = t[c][i]
            return when {
                p < 0 -> intArrayOf(BASE[c][0] + i / 2, BASE[c][1] + i % 2)
                p <= 50 -> PATH[(START[c] + p) % 52]
                p <= 55 -> HOME[c][p - 51]
                else -> null
            }
        }
        fun tap(r: Int, col: Int) {
            if (phase != "move" || bot[cur]) return
            movable(cur, die).firstOrNull { val w = where(cur, it); w != null && w[0] == r && w[1] == col }?.let { move(cur, it) }
        }
    }
}

// ---------- Board drawing --------
// ---------- Board drawing ----------
class LudoView(ctx: Context) : View(ctx) {
    var game: MainActivity.Game? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(w: Int, h: Int) {
        val s = minOf(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); setMeasuredDimension(s, s)
    }

    override fun onDraw(cv: Canvas) {
        val g = game ?: return
        val cs = width / 15f
        fun fill(color: Int) { paint.style = Paint.Style.FILL; paint.color = color }
        fun cell(r: Int, c: Int, color: Int) {
            fill(color); cv.drawRect(c * cs, r * cs, (c + 1) * cs, (r + 1) * cs, paint)
            paint.style = Paint.Style.STROKE; paint.color = 0xFFCFC6B4.toInt(); paint.strokeWidth = 1f
            cv.drawRect(c * cs, r * cs, (c + 1) * cs, (r + 1) * cs, paint)
        }
        fill(CREAM); cv.drawRect(0f, 0f, width.toFloat(), width.toFloat(), paint)
        arrayOf(intArrayOf(0, 0), intArrayOf(0, 9), intArrayOf(9, 9), intArrayOf(9, 0)).forEachIndexed { k, (r, c) ->
            fill(COLORS[k]); cv.drawRect(c * cs, r * cs, (c + 6) * cs, (r + 6) * cs, paint)
            fill(CREAM); cv.drawRect((c + 1) * cs, (r + 1) * cs, (c + 5) * cs, (r + 5) * cs, paint)
        }
        PATH.forEachIndexed { i, (r, c) ->
            val s = START.indexOf(i)
            cell(r, c, if (s >= 0) COLORS[s] else CREAM)
            if (i in SAFE && s < 0) {
                fill(0xFF9A907C.toInt()); paint.textSize = cs * 0.7f; paint.textAlign = Paint.Align.CENTER
                cv.drawText("★", (c + .5f) * cs, (r + .75f) * cs, paint)
            }
        }
        HOME.forEachIndexed { k, h -> h.forEach { (r, c) -> cell(r, c, COLORS[k]) } }
        val a = 6 * cs; val b = 9 * cs; val m = 7.5f * cs
        arrayOf(floatArrayOf(a, a, b, a), floatArrayOf(b, a, b, b), floatArrayOf(b, b, a, b), floatArrayOf(a, b, a, a))
            .forEachIndexed { k, f ->
                fill(COLORS[(k + 1) % 4])
                cv.drawPath(Path().apply { moveTo(f[0], f[1]); lineTo(f[2], f[3]); lineTo(m, m); close() }, paint)
            }
        val mv = if (g.phase == "move" && !g.bot[g.cur]) g.movable(g.cur, g.die) else emptyList()
        val count = HashMap<Int, Int>()
        for (c in g.pl) for (i in 0..3) {
            val w = g.where(c, i) ?: continue
            val key = w[0] * 15 + w[1]; val n = count.getOrDefault(key, 0); count[key] = n + 1
            val x = (w[1] + .5f) * cs + n * cs * .12f; val y = (w[0] + .5f) * cs - n * cs * .12f
            val glow = c == g.cur && i in mv
            val rad = cs * (if (glow) .46f else .36f)
            fill(Color.WHITE); cv.drawCircle(x, y, rad, paint)
            fill(COLORS[c]); cv.drawCircle(x, y, rad * .78f, paint)
            val ic = icon((context as MainActivity).tokSkin)
            if (ic.isNotEmpty()) { fill(Color.WHITE); paint.textSize = rad * 1.1f; paint.textAlign = Paint.Align.CENTER; cv.drawText(ic, x, y + rad * .38f, paint) }
            if (glow) { paint.style = Paint.Style.STROKE; paint.color = Color.BLACK; paint.strokeWidth = cs * .08f; cv.drawCircle(x, y, rad, paint) }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) { val cs = width / 15f; game?.tap((e.y / cs).toInt(), (e.x / cs).toInt()) }
        return true
    }
}
