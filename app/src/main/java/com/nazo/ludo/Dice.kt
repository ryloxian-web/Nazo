package com.nazo.ludo

import android.widget.Button
import kotlin.random.Random

const val DICE_FACES = "⚀⚁⚂⚃⚄⚅"

// Dice face with dots (1 to 6)
fun MainActivity.diceText(n: Int, skin: String): String = DICE_FACES[n - 1].toString()

// Text color for each dice type
fun diceColor(skin: String): Int = when (skin) {
    "d1" -> 0xFFFFCC80.toInt()  // Fire: warm orange
    "d2" -> 0xFFE1F5FE.toInt()  // Ice: icy blue
    "d3" -> 0xFFFFF59D.toInt()  // Royal: gold
    "d4" -> 0xFFFFFF8D.toInt()  // Lightning: bright yellow
    else -> 0xFFFFFFFF.toInt()
}

// Every dice type rolls in its own way, then lands on the real number
fun MainActivity.rollDiceAnim(btn: Button, finalDie: Int, skin: String) {
    btn.textSize = 44f
    btn.setTextColor(diceColor(skin))
    btn.setShadowLayer(8f, 0f, 0f, 0xFF000000.toInt())
    val steps = when (skin) { "d1" -> 14; "d2" -> 10; "d3" -> 12; "d4" -> 16; "d5" -> 12; else -> 9 }
    val delay = when (skin) { "d1" -> 45L; "d2" -> 80L; "d4" -> 35L; else -> 65L }
    var step = 0
    val run = object : Runnable {
        override fun run() {
            if (step < steps) {
                // special dice flash their icon now and then
                btn.text = if (skin != "d0" && step % 3 == 2) icon(skin) else diceText(Random.nextInt(1, 7), skin)
                when (skin) {
                    "d1" -> { // Fire: fast shake and flicker
                        btn.rotation = if (step % 2 == 0) -15f else 15f
                        val s = 1f + (step % 3) * 0.1f; btn.scaleX = s; btn.scaleY = s
                    }
                    "d2" -> { // Ice: slow full spin
                        btn.rotation = step * 36f
                    }
                    "d3" -> { // Royal: bounce up and down with zoom
                        btn.translationY = if (step % 2 == 0) -dp(14).toFloat() else 0f
                        btn.scaleX = 1.2f; btn.scaleY = 1.2f
                    }
                    "d4" -> { // Lightning: fast jitter
                        btn.rotation = Random.nextInt(-25, 26).toFloat()
                        btn.translationX = Random.nextInt(-8, 9).toFloat()
                    }
                    "d5" -> { // Rainbow: spin and pulse
                        btn.rotation = step * 30f
                        val s = 1f + (step % 2) * 0.2f; btn.scaleX = s; btn.scaleY = s
                    }
                    else -> { // Classic: simple wobble
                        btn.rotation = (step % 2) * 24f - 12f
                        btn.scaleX = 1.15f; btn.scaleY = 1.15f
                    }
                }
                step++
                ui.postDelayed(this, delay)
            } else {
                btn.rotation = 0f; btn.scaleX = 1f; btn.scaleY = 1f
                btn.translationX = 0f; btn.translationY = 0f
                btn.text = diceText(finalDie, skin)
            }
        }
    }
    ui.post(run)
}
