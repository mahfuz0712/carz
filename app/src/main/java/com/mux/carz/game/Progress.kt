package com.mux.carz.game

/**
 * Everything the player has earned. Pure and immutable; the store only saves it.
 * One gold coin is paid for every full minute of driving.
 */
data class Progress(
    val coins: Int = 0,
    val drivingSeconds: Float = 0f,
    val owned: Set<String> = setOf(CarCatalog.cars.first().id),
    val unlockedLevel: Int = 1,
    val stars: Map<Int, Int> = emptyMap()
) {
    fun drive(seconds: Float): Progress {
        val total = drivingSeconds + seconds.coerceAtLeast(0f)
        val earned = (total / SECONDS_PER_COIN).toInt()
        return copy(coins = coins + earned, drivingSeconds = total - earned * SECONDS_PER_COIN)
    }

    fun isUnlocked(car: CarSpec): Boolean = unlockedLevel >= car.unlockLevel

    fun canBuy(car: CarSpec): Boolean = car.id !in owned && isUnlocked(car) && coins >= car.price

    fun buy(car: CarSpec): Progress =
        if (canBuy(car)) copy(coins = coins - car.price, owned = owned + car.id) else this

    fun complete(level: Int, position: Int): Progress {
        if (position > Levels.PASS_POSITION) return this
        val earned = Levels.PASS_POSITION + 1 - position
        return copy(
            stars = stars + (level to maxOf(earned, stars[level] ?: 0)),
            unlockedLevel = maxOf(unlockedLevel, (level + 1).coerceAtMost(Levels.all.size))
        )
    }

    companion object {
        const val SECONDS_PER_COIN = 60f
    }
}
