package com.mux.carz.game

import kotlin.random.Random

/** Groups of five levels. The scenery is chosen separately, see [Scene]. */
enum class Cup(val title: String) {
    ROOKIE("ROOKIE CUP"),
    STREET("STREET CUP"),
    PRO("PRO CUP"),
    EXPERT("EXPERT CUP"),
    CHAMPION("CHAMPION CUP")
}

data class Level(
    val number: Int,
    val cup: Cup,
    val track: Track,
    val rivalSpeed: Float
) {
    val name: String get() = "${cup.title} ${(number - 1) % Levels.PER_CUP + 1}"
}

/** 25 circuits. Each road is generated from its level number, so it is the same on every phone. */
object Levels {
    const val PER_CUP = 5

    /** Finishing this place or better opens the next level. */
    const val PASS_POSITION = 3

    val all: List<Level> by lazy { List(Cup.entries.size * PER_CUP) { build(it + 1) } }

    fun get(number: Int): Level = all[(number - 1).coerceIn(0, all.lastIndex)]

    private fun build(number: Int): Level {
        val random = Random(number * 7919)
        val cup = Cup.entries[(number - 1) / PER_CUP]
        val sharpest = 1.8f + number * 0.15f
        val sections = ArrayList<Section>()
        sections += Section(300, 0f)
        var side = if (random.nextBoolean()) 1f else -1f
        repeat(4 + number / 6) {
            val curve = side * (sharpest * (0.55f + random.nextFloat() * 0.45f))
            sections += Section(150 + random.nextInt(4) * 50, curve)
            sections += Section(100 + random.nextInt(4) * 50, 0f)
            if (random.nextFloat() < 0.7f) side = -side
        }
        val laps = if (number <= 10) 2 else 3
        val track = Track("level$number", cup.title, 1f + (number - 1) * 0.04f, laps, sections)
        return Level(number, cup, track, rivalSpeed = 61f + (number - 1) * 0.85f)
    }
}
