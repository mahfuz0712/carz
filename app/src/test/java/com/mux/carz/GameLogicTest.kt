package com.mux.carz

import com.mux.carz.core.FixedStepClock
import com.mux.carz.game.Car
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.CollisionSystem
import com.mux.carz.game.DriveInput
import com.mux.carz.game.Race
import com.mux.carz.game.RaceEvent
import com.mux.carz.game.RacePhase
import com.mux.carz.game.Scoring
import com.mux.carz.game.TrackCatalog
import com.mux.carz.game.VehiclePhysics
import org.junit.Assert.assertEquals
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
    private val track = TrackCatalog.tracks.first()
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
    private fun race() = Race(TrackCatalog.tracks.first(), CarCatalog.cars.first())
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

    /** A simple autopilot completes all laps, which proves every track can be finished. */
    @Test fun everyTrackCanBeFinished() {
        for (track in TrackCatalog.tracks) {
            val race = Race(track, CarCatalog.cars.first())
            var steps = 0
            while (race.phase != RacePhase.FINISHED && steps++ < 60 * 600) {
                val car = race.player
                val steer = (-car.x / 1.5f + track.curveAt(car.distance) * 0.15f).coerceIn(-1f, 1f)
                race.update(DriveInput(steer = steer, throttle = true), DT)
            }
            assertEquals(track.name, RacePhase.FINISHED, race.phase)
            assertNotNull(race.result)
            assertNotNull(race.bestLap)
            assertTrue(race.position in 1..Race.OPPONENTS + 1)
        }
    }
}

class ScoringTest {
    private val track = TrackCatalog.tracks.first()

    @Test fun betterPlaceAndCleanDrivingScoreMore() {
        val win = Scoring.score(1, 100f, 0, track)
        assertTrue(win.total > Scoring.score(3, 100f, 0, track).total)
        assertTrue(win.total > Scoring.score(1, 100f, 5, track).total)
        assertTrue(win.total > Scoring.score(1, 130f, 0, track).total)
    }

    @Test fun bonusesNeverGoNegative() {
        val slow = Scoring.score(6, 10_000f, 99, track)
        assertEquals(0, slow.time)
        assertEquals(0, slow.clean)
        assertEquals(800, slow.total)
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
    @Test fun heldControlsBecomeDriveInput() {
        val layout = com.mux.carz.core.TouchLayout(2000f, 1000f, autoThrottle = false)
        val gas = layout.zones.getValue(com.mux.carz.core.Control.GAS)
        assertEquals(com.mux.carz.core.Control.GAS, layout.hit(gas.cx, gas.cy))
        val input = layout.input(setOf(com.mux.carz.core.Control.LEFT, com.mux.carz.core.Control.GAS))
        assertEquals(-1f, input.steer, 0f)
        assertTrue(input.throttle && !input.brake)
    }

    @Test fun controlsNeverOverlapOnSmallOrWideScreens() {
        for ((w, h) in listOf(1280f to 720f, 2400f to 1080f, 1920f to 1200f)) {
            for (auto in listOf(true, false)) {
                val zones = com.mux.carz.core.TouchLayout(w, h, auto).zones.values.toList()
                for (i in zones.indices) for (j in i + 1 until zones.size) {
                    val a = zones[i]; val b = zones[j]
                    assertTrue(a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top)
                }
            }
        }
    }
}
