package com.mux.carz

import com.mux.carz.game.EnvironmentType
import com.mux.carz.game.Scene
import com.mux.carz.game.TimeOfDay
import com.mux.carz.rendering.EnvironmentStyle
import org.junit.Assert.assertNotEquals
import com.mux.carz.core.FixedStepClock
import com.mux.carz.game.Car
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.CollisionSystem
import com.mux.carz.game.DriveInput
import com.mux.carz.game.Race
import com.mux.carz.game.RaceEvent
import com.mux.carz.game.RacePhase
import com.mux.carz.game.Scoring
import com.mux.carz.game.Levels
import com.mux.carz.game.Progress
import com.mux.carz.core.Control
import com.mux.carz.core.ControlMode
import com.mux.carz.core.ControlState
import com.mux.carz.core.PadButton
import com.mux.carz.game.VehiclePhysics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private const val DT = 1f / 60f

class VehiclePhysicsTest {
    private fun car() = Car(CarCatalog.cars.first(), isPlayer = true)

    private fun drive(car: Car, input: DriveInput, seconds: Float, curve: Float = 0f) {
        repeat((seconds / DT).toInt()) { VehiclePhysics.step(car, input, curve, DT) }
    }

    @Test fun throttleAcceleratesUpToTopSpeed() {
        val car = car()
        drive(car, DriveInput(throttle = true), 2f)
        assertTrue(car.speed > 20f)
        drive(car, DriveInput(throttle = true), 60f)
        assertTrue(car.speed <= car.spec.topSpeed + 0.01f)
        assertTrue(car.speed > car.spec.topSpeed * 0.95f)
    }

    @Test fun brakingStopsFasterThanCoastingAndNeverReverses() {
        val braking = car().apply { speed = 50f }
        val coasting = car().apply { speed = 50f }
        drive(braking, DriveInput(brake = true), 1f)
        drive(coasting, DriveInput(), 1f)
        assertTrue(braking.speed < coasting.speed)
        drive(braking, DriveInput(brake = true), 10f)
        assertEquals(0f, braking.speed, 0.001f)
    }

    @Test fun steeringMovesOnlyARollingCar() {
        val parked = car()
        drive(parked, DriveInput(steer = 1f), 1f)
        assertEquals(0f, parked.x, 0.001f)
        val rolling = car().apply { speed = 30f }
        drive(rolling, DriveInput(steer = 1f, throttle = true), 0.3f)
        assertTrue(rolling.x > 1f)
    }

    @Test fun bendPushesCarToTheOutside() {
        val car = car().apply { speed = 60f }
        drive(car, DriveInput(throttle = true), 0.5f, curve = 4f)
        assertTrue(car.x < 0f)
    }

    @Test fun offRoadIsSlow() {
        val car = car().apply { speed = 60f; x = 8f }
        drive(car, DriveInput(throttle = true), 3f)
        assertTrue(car.speed < 40f)
    }

    @Test fun nitroDrainsAndExceedsTopSpeed() {
        val car = car().apply { speed = spec.topSpeed }
        drive(car, DriveInput(throttle = true, nitro = true), 2f)
        assertTrue(car.speed > car.spec.topSpeed)
        assertTrue(car.nitro < 0.5f)
    }

    @Test fun gearsRiseWithSpeed() {
        assertEquals(1, VehiclePhysics.gear(0f, 80f))
        assertEquals(6, VehiclePhysics.gear(80f, 80f))
        assertEquals(6, VehiclePhysics.gear(95f, 80f))
    }
}

class CollisionTest {
    private val track = Levels.get(1).track
    private fun car(distance: Float, x: Float, speed: Float) =
        Car(CarCatalog.cars.first(), isPlayer = false).also { it.distance = distance; it.x = x; it.speed = speed }

    @Test fun rearEndSlowsTheFollower() {
        val rear = car(100f, 0f, 60f)
        val front = car(104f, 0f, 40f)
        assertTrue(CollisionSystem.resolve(rear, front, track))
        assertTrue(rear.speed < 40f)
        assertTrue(front.speed > 40f)
    }

    @Test fun sideContactPushesApart() {
        val a = car(100f, 0f, 50f)
        val b = car(100.2f, 1.8f, 50f)
        assertTrue(CollisionSystem.resolve(a, b, track))
        assertTrue(abs(b.x - a.x) >= CollisionSystem.CAR_WIDTH - 0.001f)
    }

    @Test fun distantCarsDoNotCollide() {
        assertTrue(!CollisionSystem.resolve(car(0f, 0f, 1f), car(30f, 0f, 1f), track))
    }

    @Test fun lappedCarsStillCollide() {
        assertTrue(CollisionSystem.overlaps(car(1f, 0f, 1f), car(track.length + 2f, 0f, 1f), track))
    }
}

class RaceTest {
    private fun race() = Race(Levels.get(1), CarCatalog.cars.first())
    private fun Race.run(input: DriveInput, seconds: Float) {
        repeat((seconds / DT).toInt()) { update(input, DT) }
    }

    @Test fun countdownHoldsCarsThenStarts() {
        val race = race()
        race.run(DriveInput(throttle = true), 2.9f)
        assertEquals(RacePhase.COUNTDOWN, race.phase)
        assertEquals(0f, race.player.distance, 0.001f)
        race.run(DriveInput(throttle = true), 0.3f)
        assertEquals(RacePhase.RACING, race.phase)
        assertTrue(RaceEvent.GO in race.drainEvents())
    }

    @Test fun pauseFreezesAndResumeContinues() {
        val race = race()
        race.run(DriveInput(throttle = true), 5f)
        val distance = race.player.distance
        race.pause()
        race.run(DriveInput(throttle = true), 2f)
        assertEquals(distance, race.player.distance, 0f)
        race.resume()
        race.run(DriveInput(throttle = true), 1f)
        assertTrue(race.player.distance > distance)
    }

    private fun finish(race: Race) {
        var steps = 0
        while (race.phase != RacePhase.FINISHED && steps++ < 60 * 600) {
            val car = race.player
            // Steer round a slower car ahead, as a player would.
            val blocker = race.cars.firstOrNull {
                it !== car && race.track.gap(car.distance, it.distance) in 0f..30f && abs(it.x - car.x) < 2.6f
            }
            val lane = when {
                blocker == null -> car.x.coerceIn(-3f, 3f)
                blocker.x > 0f -> blocker.x - 3.4f
                else -> blocker.x + 3.4f
            }
            val steer = ((lane - car.x) + race.track.curveAt(car.distance) * 0.15f).coerceIn(-1f, 1f)
            race.update(DriveInput(steer = steer, throttle = true, nitro = true), DT)
        }
    }

    /** Proves every level can be passed with the best car open at that level. */
    @Test fun everyLevelCanBePassed() {
        for (level in Levels.all) {
            val race = Race(level, CarCatalog.cars.last { it.unlockLevel <= level.number })
            finish(race)
            assertEquals(level.name, RacePhase.FINISHED, race.phase)
            assertTrue("${level.number} finished P${race.position}", race.position <= Levels.PASS_POSITION)
        }
    }

    /** Coins must never be a wall: the free car can pass the early levels. */
    @Test fun starterCarPassesEarlyLevels() {
        for (number in 1..8) {
            val race = Race(Levels.get(number), CarCatalog.cars.first())
            finish(race)
            assertTrue("$number finished P${race.position}", race.position <= Levels.PASS_POSITION)
        }
    }

    @Test fun onlyRealDrivingEarnsTime() {
        val race = race()
        race.run(DriveInput(), 10f)
        assertEquals(0f, race.collectDriving(), 0f)
        race.run(DriveInput(throttle = true), 5f)
        assertTrue(race.collectDriving() > 3f)
        assertEquals(0f, race.collectDriving(), 0f)
    }
}

class ProgressTest {
    @Test fun oneCoinPerFullMinute() {
        var progress = Progress().drive(59f)
        assertEquals(0, progress.coins)
        progress = progress.drive(1.5f)
        assertEquals(1, progress.coins)
        assertEquals(3, progress.drive(120f).coins)
    }

    @Test fun buyingNeedsBothLevelAndCoins() {
        val car = CarCatalog.byId("kite")
        assertEquals(Progress(coins = 100), Progress(coins = 100).buy(car))
        assertEquals(0, Progress(coins = car.price, unlockedLevel = car.unlockLevel).buy(car).coins)
        val poor = Progress(coins = car.price - 1, unlockedLevel = car.unlockLevel)
        assertEquals(poor, poor.buy(car))
    }

    @Test fun passingUnlocksTheNextLevel() {
        assertEquals(1, Progress().complete(1, 4).unlockedLevel)
        val won = Progress().complete(1, 1)
        assertEquals(2, won.unlockedLevel)
        assertEquals(3, won.complete(1, 3).stars[1])
    }
}

class ControlStateTest {
    @Test fun onlyTheChosenModeSteers() {
        val state = ControlState(ControlMode.GYRO)
        state.touch = setOf(Control.LEFT)
        state.tiltSteer = 0.5f
        assertEquals(0.5f, state.input().steer, 0f)
        state.mode = ControlMode.BUTTONS
        assertEquals(-1f, state.input().steer, 0f)
        state.mode = ControlMode.GAMEPAD
        state.pad += PadButton.GAS
        state.pad += PadButton.RIGHT
        assertEquals(1f, state.input().steer, 0f)
        assertTrue(state.input().throttle)
    }

    @Test fun tiltFlipsWithTheLandscapeSide() {
        assertTrue(ControlState.tiltSteer(9f, 3f, 1, 1f) > 0f)
        assertTrue(ControlState.tiltSteer(-9f, 3f, 3, 1f) < 0f)
        assertEquals(0f, ControlState.tiltSteer(9f, 0.2f, 1, 1f), 0f)
    }
}

class ScoringTest {
    private val track = Levels.get(1).track

    @Test fun betterPlaceAndCleanDrivingScoreMore() {
        val par = track.length * track.laps / 50f
        val quick = par - 20f
        val win = Scoring.score(1, quick, 0, track)
        assertTrue(win.total > Scoring.score(3, quick, 0, track).total)
        assertTrue(win.total > Scoring.score(1, quick, 5, track).total)
        assertTrue(win.total > Scoring.score(1, quick + 10f, 0, track).total)
    }

    @Test fun bonusesNeverGoNegative() {
        val slow = Scoring.score(6, 10_000f, 99, track)
        assertEquals(0, slow.time)
        assertEquals(0, slow.clean)
        assertEquals(800, slow.total) // level 1 has a multiplier of 1
    }
}

class FixedStepClockTest {
    @Test fun producesStepsAndCapsStalls() {
        val clock = FixedStepClock()
        assertEquals(1, clock.advance(1f / 60f))
        assertEquals(2, clock.advance(1f / 30f))
        assertEquals(5, clock.advance(3f))
    }
}

class TouchLayoutTest {
    @Test fun controlsNeverOverlapOnSmallOrWideScreens() {
        for ((w, h) in listOf(1280f to 720f, 2400f to 1080f, 1920f to 1200f)) {
            for (mode in ControlMode.entries) for (auto in listOf(true, false)) {
                val zones = com.mux.carz.core.TouchLayout(w, h, auto, mode).zones.values.toList()
                for (i in zones.indices) for (j in i + 1 until zones.size) {
                    val a = zones[i]; val b = zones[j]
                    assertTrue(a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top)
                }
            }
        }
    }
}

class EnvironmentTest {
    @Test
    fun everyPlaceAndTimeHasItsOwnLook() {
        val styles = EnvironmentType.entries.flatMap { place ->
            TimeOfDay.entries.map { time -> EnvironmentStyle.of(Scene(place, time)) to Scene(place, time) }
        }
        for ((style, scene) in styles) assertEquals(scene, style.scene)
        assertEquals(4, styles.map { it.first }.distinct().size)
    }

    @Test
    fun nightDarkensColours() {
        val night = EnvironmentStyle.of(Scene(time = TimeOfDay.NIGHT)).light
        val day = EnvironmentStyle.of(Scene(time = TimeOfDay.DAY)).light
        assertEquals(-1, day.apply(-1))
        assertNotEquals(-1, night.apply(-1))
    }
}

class VersionTest {
    @Test fun onlyHigherVersionsAreUpdates() {
        assertTrue(com.mux.carz.utils.Version.isNewer("1.0.2", "1.0.1"))
        assertTrue(com.mux.carz.utils.Version.isNewer("1.0.10", "1.0.9"))
        assertTrue(com.mux.carz.utils.Version.isNewer("v2.0", "1.9.9"))
        assertFalse(com.mux.carz.utils.Version.isNewer("1.0.1", "1.0.1"))
        assertFalse(com.mux.carz.utils.Version.isNewer("1.0", "1.0.0"))
        assertFalse(com.mux.carz.utils.Version.isNewer("nightly", "1.0.1"))
    }
}

class TrackFeatureTest {
    private val track = Levels.get(1).track

    @Test fun hillsCloseTheLoopAndFeaturesAreOnTheTrack() {
        assertEquals(track.heightAt(0f), track.heightAt(track.length), 0.05f)
        assertTrue(track.features.isNotEmpty())
        assertTrue(track.features.all { it.distance in 0f..track.length && abs(it.x) < VehiclePhysics.BARRIER })
    }

    @Test fun jumpLandsAgain() {
        val car = Car(CarCatalog.cars[0], isPlayer = true).apply { speed = 40f }
        VehiclePhysics.jump(car)
        var highest = 0f
        repeat(120) {
            VehiclePhysics.step(car, DriveInput(throttle = true), 0f, 1f / 60f)
            highest = maxOf(highest, car.air)
        }
        assertTrue(highest > 0.5f)
        assertEquals(0f, car.air, 0.001f)
    }
}

class RampTest {
    @Test fun rampsWorkAtAnySpeedAndOffCentre() {
        for (speed in floatArrayOf(20f, 60f, 130f, 400f)) for (offset in floatArrayOf(-2.6f, 0f, 2.6f)) {
            val race = Race(Levels.get(1), CarCatalog.cars.first())
            race.update(DriveInput(), Race.COUNTDOWN_SECONDS + 0.1f)
            val ramp = race.track.features.first { it.kind == com.mux.carz.game.FeatureKind.RAMP }
            race.player.distance = ramp.distance - 20f
            race.player.x = ramp.x + offset
            race.update(DriveInput(), 1f / 60f)
            var jumped = false
            repeat(400) {
                race.player.speed = speed
                race.player.x = ramp.x + offset
                race.update(DriveInput(throttle = true), 1f / 60f)
                if (race.player.airborne && race.player.distance < ramp.distance + 40f) jumped = true
            }
            assertTrue("speed $speed offset $offset", jumped)
        }
    }
}
