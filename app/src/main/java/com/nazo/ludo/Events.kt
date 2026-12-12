package com.nazo.ludo

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.util.Calendar

const val EV_ARR_MAX = 7
const val EV_PZ_MAX = 30
const val EV_ADS_TEST_MODE = true // set to false when real ads (AdMob) are connected

val EV_ACH = listOf(
    "g10" to "Play 10 games", "g50" to "Play 50 games", "w5" to "Win 5 games", "w25" to "Win 25 games",
    "l5" to "Reach level 5", "l10" to "Reach level 10", "o6" to "Own 6 items")

// ---------- Small helpers ----------
fun MainActivity.evp() = getSharedPreferences("nazo_events", Context.MODE_PRIVATE)
fun MainActivity.evInt(k: String, d: Int = 0) = evp().getInt(k, d)
fun MainActivity.evPut(k: String, v: Int) = evp().edit().putInt(k, v).apply()
fun evBar(v: Int, max: Int, n: Int = 10): String { val f = v * n / max; return "▰".repeat(f) + "▱".repeat(n - f) }
fun evText(c: Int, g: Int) = listOfNotNull(if (c > 0) "🪙 $c" else null, if (g > 0) "💎 $g" else null).joinToString(" + ")
fun evWeekend(): Boolean { val d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK); return d == Calendar.SATURDAY || d == Calendar.SUNDAY }

fun MainActivity.evCard(title: String, sub: String, color: Int, f: () -> Unit) = Button(this).apply {
    text = "$title\n$sub"; textSize = 16f; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundColor(color)
    gravity = Gravity.CENTER_VERTICAL or Gravity.START; setPadding(dp(16), 0, dp(16), 0)
    setOnClickListener { f() }
    layoutParams = LinearLayout.LayoutParams(-1, dp(72)).apply { topMargin = dp(10) }
}

// ---------- Call this when a game ends (won = true if the player won) ----------
fun MainActivity.eventsGameDone(won: Boolean) {
    evPut("arr", minOf(EV_ARR_MAX, evInt("arr") + 1))
    evPut("pz", minOf(EV_PZ_MAX, evInt("pz") + (if (won) 2 else 1)))
    evPut("games", evInt("games") + 1)
    if (won) evPut("wins", evInt("wins") + 1)
}

// ---------- The Events page ----------
fun MainActivity.eventsPage(p: LinearLayout) {
    resetTasks()
    head(p, "Events 🎁")
    p.addView(evCard("🏆 Hall of Fame", "Your record and season rewards", 0xFF8E5B00.toInt()) { evHall() })
    if (evWeekend()) p.addView(evCard("🔥 Weekend event", "Mystery Box rewards are DOUBLE!", 0xFFC0392B.toInt()) { evMystery() })

    val pz = evInt("pz")
    p.addView(evCard("🧩 Puzzle event", "$pz/$EV_PZ_MAX ${evBar(pz, EV_PZ_MAX)}${if (pz >= EV_PZ_MAX) "  🔴 Claim!" else ""}", 0xFF3949AB.toInt()) { evPuzzle() })
    p.addView(evCard("👑 VIP Subscription", "Extra rewards, avatar frame, no ads", 0xFFB8860B.toInt()) { evVip() })

    val doneT = (0 until 5).count { tasks[it] >= TASKS[it].second }
    val readyT = (0 until 5).any { tasks[it] >= TASKS[it].second && !claimed[it] }
    p.addView(evCard("📋 Daily Tasks", "$doneT/5 done${if (readyT) "  🔴 Claim!" else ""}", 0xFF8E44AD.toInt()) { tasksDialog() })

    val a = evInt("arr")
    p.addView(evCard("🧰 Arrival Chest", "$a/$EV_ARR_MAX games ${evBar(a, EV_ARR_MAX, 7)}${if (a >= EV_ARR_MAX) "  🔴 Open!" else ""}", 0xFF1E88E5.toInt()) { evArrival() })

    p.addView(evCard("🗓️ Daily Reward", if (canClaim()) "🔴 Ready! Day ${nextDay()}" else "Streak: $streak/7 days", 0xFFD99A00.toInt()) { daily() })

    val lvReady = lv - evInt("lvc", 1) > 0
    p.addView(evCard("🏅 Level Reward", if (lvReady) "🔴 Rewards ready!" else "Level $lv: reach level ${lv + 1} for the next one", 0xFF2E7D32.toInt()) { evLevel() })

    p.addView(label("More 🎉"))
    p.addView(evCard("🎡 Lucky Spin", if (spinDay != dayStr()) "🔴 1 free spin!" else "Next free spin tomorrow", 0xFF00897B.toInt()) { spin() })
    val mbFree = evp().getString("mb", "") != dayStr()
    p.addView(evCard("🎁 Mystery Box", if (mbFree) "🔴 Free box today!" else "Extra box: 💎 5", 0xFFD35400.toInt()) { evMystery() })
    p.addView(evCard("🏅 Achievements", "Complete goals for 💎 diamonds", 0xFF6D4C41.toInt()) { evAchievements() })
    p.addView(evCard("📺 Watch Ad", "Free 🪙 300 (${evInt("ads")}/5 today)", 0xFF455A64.toInt()) { evAd() })
    p.addView(evCard("🤝 Invite Friends", "Share your code with friends", 0xFFAD1457.toInt()) { evInvite() })
}

// ---------- Hall of Fame (local stats only) ----------
fun MainActivity.evHall() {
    AlertDialog.Builder(this).setTitle("Hall of Fame 🏆")
        .setMessage("Your record\nLevel: $lv\nGames played: ${evInt("games")}\nWins: ${evInt("wins")}\n\nWorld leaderboard and season rewards need online accounts. They come later.")
        .setPositiveButton("OK", null).show()
}

// ---------- Puzzle event ----------
fun MainActivity.evPuzzle() {
    val pz = evInt("pz")
    val d = AlertDialog.Builder(this).setTitle("Puzzle event 🧩")
        .setMessage("Collect $EV_PZ_MAX pieces. Every game gives 1 piece and a win gives 2.\n\nPieces: $pz/$EV_PZ_MAX\nReward: 🪙 3000 + 💎 20")
        .setNegativeButton("Close", null)
    if (pz >= EV_PZ_MAX) d.setPositiveButton("Claim") { _, _ ->
        evPut("pz", 0); coins += 3000; gems += 20; save(); toast("+🪙 3000 + 💎 20"); showHome()
    }
    d.show()
}

// ---------- VIP (placeholder, payments need Google Play Billing) ----------
fun MainActivity.evVip() {
    AlertDialog.Builder(this).setTitle("VIP Subscription 👑")
        .setMessage("Planned VIP perks:\n• Extra 🪙 500 every day\n• Special avatar frame\n• No ads\n• Bigger rewards\n\nPayments need Google Play Billing. This is a placeholder for now.")
        .setPositiveButton("Subscribe") { _, _ -> toast("Payments coming soon") }
        .setNegativeButton("Close", null).show()
}

// ---------- Arrival Chest ----------
fun MainActivity.evArrival() {
    val a = evInt("arr")
    val d = AlertDialog.Builder(this).setTitle("Arrival Chest 🧰")
        .setMessage("Finish games to fill the chest.\n\nProgress: $a/$EV_ARR_MAX\nReward: 🪙 1000 + 💎 5")
        .setNegativeButton("Close", null)
    if (a >= EV_ARR_MAX) d.setPositiveButton("Open chest") { _, _ ->
        evPut("arr", 0); coins += 1000; gems += 5; save(); toast("+🪙 1000 + 💎 5"); showHome()
    }
    d.show()
}

// ---------- Level Reward (bonus for every level reached) ----------
fun MainActivity.evLevel() {
    val from = evInt("lvc", 1)
    var c = 0; var g = 0
    for (l in (from + 1)..lv) { c += l * 200; if (l % 5 == 0) g += 10 }
    val rc = c; val rg = g
    val d = AlertDialog.Builder(this).setTitle("Level Reward 🏅").setNegativeButton("Close", null)
    if (rc == 0 && rg == 0) {
        d.setMessage("You are level $lv.\nReach level ${lv + 1} to get 🪙 ${(lv + 1) * 200}.\nEvery 5th level also gives 💎 10.")
    } else {
        d.setMessage("Ready: ${evText(rc, rg)}")
        d.setPositiveButton("Claim") { _, _ ->
            evPut("lvc", lv); coins += rc; gems += rg; save(); toast("+${evText(rc, rg)}"); showHome()
        }
    }
    d.show()
}

// ---------- Mystery Box (1 free per day, more for 5 diamonds, double on weekends) ----------
fun MainActivity.evMystery() {
    val free = evp().getString("mb", "") != dayStr()
    val m = if (evWeekend()) 2 else 1
    val msg = (if (free) "Your daily box is free!" else "Another box costs 💎 5.") + (if (m == 2) "\n🔥 Weekend: double rewards!" else "")
    AlertDialog.Builder(this).setTitle("Mystery Box 🎁").setMessage(msg)
        .setPositiveButton(if (free) "Open free" else "Open (💎 5)") { _, _ ->
            if (!free && gems < 5) {
                toast("Not enough diamonds")
            } else {
                if (free) { evp().edit().putString("mb", dayStr()).apply() } else { gems -= 5 }
                val r = listOf(200 to 0, 500 to 0, 1000 to 0, 0 to 2, 0 to 5, 1500 to 0).random()
                val c = r.first * m; val g = r.second * m
                coins += c; gems += g; save()
                toast("You got ${evText(c, g)}")
                showHome()
            }
        }
        .setNegativeButton("Close", null).show()
}

// ---------- Achievements ----------
fun MainActivity.evAchGoal(id: String) = when (id) { "g10" -> 10; "g50" -> 50; "w5" -> 5; "w25" -> 25; "l5" -> 5; "l10" -> 10; else -> 6 }
fun MainActivity.evAchValue(id: String) = when (id[0]) { 'g' -> evInt("games"); 'w' -> evInt("wins"); 'l' -> lv; else -> owned.size }

fun MainActivity.evAchievements() {
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
    val got = evp().getString("ach", "")!!.split(",").filter { it.isNotEmpty() }.toMutableSet()
    lateinit var dlg: AlertDialog
    EV_ACH.forEach { (id, name) ->
        val goal = evAchGoal(id); val v = minOf(goal, evAchValue(id))
        val done = v >= goal; val has = id in got
        box.addView(btn("$name  $v/$goal  ${if (has) "✓" else "💎 5"}", if (done && !has) COLORS[1] else 0xFF7F8C8D.toInt()) {
            if (done && !has) {
                got.add(id); evp().edit().putString("ach", got.joinToString(",")).apply()
                gems += 5; save(); refresh(); toast("+5 💎"); dlg.dismiss(); evAchievements()
            }
        })
    }
    dlg = AlertDialog.Builder(this).setTitle("Achievements 🏅")
        .setView(ScrollView(this).apply { addView(box) }).setNegativeButton("Close", null).show()
}

// ---------- Watch Ad (TEST MODE: fake 3 second ad until AdMob is connected) ----------
fun MainActivity.evAd() {
    val today = dayStr()
    if (evp().getString("adday", "") != today) evp().edit().putString("adday", today).putInt("ads", 0).apply()
    val n = evInt("ads")
    if (n >= 5) { toast("5/5 watched. Come back tomorrow"); return }
    if (!EV_ADS_TEST_MODE) { toast("Ads are not connected yet"); return }
    val dlg = AlertDialog.Builder(this).setTitle("Test ad 📺")
        .setMessage("Real ads need AdMob. This is a 3 second test.").setCancelable(false).show()
    ui.postDelayed({
        dlg.dismiss(); evPut("ads", n + 1); coins += 300; save(); refresh()
        toast("+300 🪙 (${n + 1}/5)"); showHome()
    }, 3000)
}

// ---------- Invite Friends (shares a code; rewards need a server later) ----------
fun MainActivity.evInvite() {
    val code = evp().getString("code", null) ?: run {
        val c = (1..6).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString("")
        evp().edit().putString("code", c).apply(); c
    }
    AlertDialog.Builder(this).setTitle("Invite Friends 🤝")
        .setMessage("Your code: $code\n\nShare it with friends. Rewards for both players need online accounts, so they come later.")
        .setPositiveButton("Share") { _, _ ->
            val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "Join me on Nazo Ludo! My code: $code") }
            startActivity(Intent.createChooser(i, "Invite friends"))
        }
        .setNegativeButton("Close", null).show()
}
