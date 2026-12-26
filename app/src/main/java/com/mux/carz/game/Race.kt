package com.mux.carz.game

import kotlin.math.ceil

enum class RacePhase { COUNTDOWN, RACING, FINISHED }

enum class RaceEvent { COUNT, GO, CRASH, LAP, FINISH }

class Race(val level: Level, playerSpec: CarSpec) {
    val track: Track = level.track
    val player = Car(playerSpec, isPlayer = true)
    private val drivers: List<AiDriver> = buildDrivers()
    val cars: List<Car> = listOf(player) + drivers.map { it.car }

    var phase = RacePhase.COUNTDOWN
        private set
    var paused = false
        private set
    var countdown = COUNTDOWN_SECONDS
        private set
    var time = 0f
        private set
    var collisions = 0
        private set
    var bestLap: Float? = null
        private set
    var result: ScoreBreakdown? = null
        private set

    private var lapStartedAt = 0f
    private var driven = 0f
    private var lapsDone = 0
    private var touching = emptySet<Car>()
    // The first beep ("3") is queued up front; "2" and "1" follow from update().
    private val events = arrayListOf(RaceEvent.COUNT)

    /** Lap number shown to the player, starting at 1. */
    val lap: Int get() = (lapsDone + 1).coerceAtMost(track.laps)

    private val finishDistance = track.length * track.laps

    val position: Int get() = 1 + cars.count { it !== player && isAhead(it, player) }

    private fun isAhead(a: Car, b: Car): Boolean {
        val at = a.finishTime
        val bt = b.finishTime
        return when {
            at != null && bt != null -> at < bt
            at != null -> true
            bt != null -> false
            else -> a.distance > b.distance
        }
    }

    fun pause() {
        if (phase != RacePhase.FINISHED) paused = true
    }

    fun resume() {
        paused = false
    }

    /** Seconds of real driving since the last call; these are what earn coins. */
    fun collectDriving(): Float {
        val seconds = driven
        driven = 0f
        return seconds
    }

    fun drainEvents(): List<RaceEvent> {
        if (events.isEmpty()) return emptyList()
        val copy = events.toList()
        events.clear()
        return copy
    }

    fun update(input: DriveInput, dt: Float) {
        if (paused) return
        when (phase) {
            RacePhase.COUNTDOWN -> {
                val before = ceil(countdown).toInt()
                countdown -= dt
                if (countdown <= 0f) {
                    countdown = 0f
                    phase = RacePhase.RACING
                    events += RaceEvent.GO
                } else if (ceil(countdown).toInt() != before) {
                    events += RaceEvent.COUNT
                }
            }
            RacePhase.RACING -> race(input, dt)
            // Rivals keep rolling behind the results panel.
            RacePhase.FINISHED -> race(DriveInput(), dt)
        }
    }

    private fun race(input: DriveInput, dt: Float) {
        time += dt
        // A parked car earns nothing.
        if (phase == RacePhase.RACING && player.speed >= MIN_EARNING_SPEED) driven += dt
        VehiclePhysics.step(player, input, track.curveAt(player.distance), dt)
        for (driver in drivers) {
            val choice = driver.decide(track, cars, player.distance)
            VehiclePhysics.step(driver.car, choice, track.curveAt(driver.car.distance), dt)
        }
        resolveCollisions()

        for (car in cars) {
            if (car.finishTime == null && car.distance >= finishDistance) car.finishTime = time
        }
        trackPlayerLaps()
    }

    private fun resolveCollisions() {
        val hit = HashSet<Car>()
        for (i in cars.indices) {
            for (j in i + 1 until cars.size) {
                if (CollisionSystem.resolve(cars[i], cars[j], track)) {
                    if (cars[i].isPlayer) hit += cars[j]
                }
            }
        }
        // Count each contact once, not once per frame.
        if (phase == RacePhase.RACING && hit.any { it !in touching }) {
            collisions++
            events += RaceEvent.CRASH
        }
        touching = hit
    }

    private fun trackPlayerLaps() {
        if (phase != RacePhase.RACING) return
        if (player.distance < track.length * (lapsDone + 1)) return
        val lapTime = time - lapStartedAt
        bestLap = minOf(bestLap ?: lapTime, lapTime)
        lapStartedAt = time
        lapsDone++
        if (lapsDone >= track.laps) {
            phase = RacePhase.FINISHED
            result = Scoring.score(position, time, collisions, track)
            events += RaceEvent.FINISH
        } else {
            events += RaceEvent.LAP
        }
    }

    private fun buildDrivers(): List<AiDriver> {
        val looks = CarCatalog.cars.filter { it.unlockLevel <= level.number + 4 }.takeLast(OPPONENTS + 1)
            .filter { it.id != player.spec.id }
        val lanes = floatArrayOf(-3.5f, 3.5f, 0f, -3.5f, 3.5f)
        return List(OPPONENTS) { i ->
            // Rival speed follows the level, not the showroom model they are driving.
            val spec = looks[i % looks.size].copy(
                topSpeed = level.rivalSpeed,
                acceleration = 15f + level.number * 0.2f,
                braking = 32f,
                handling = 12f,
                nitroBoost = 1.2f
            )
            val car = Car(spec, isPlayer = false)
            car.distance = 10f + i * 9f
            car.x = lanes[i]
            AiDriver(car, skill = 0.86f + i * 0.022f, homeLane = lanes[i])
        }
    }

    companion object {
        const val OPPONENTS = 5
        const val MIN_EARNING_SPEED = 10f
        const val COUNTDOWN_SECONDS = 3f
    }
}
