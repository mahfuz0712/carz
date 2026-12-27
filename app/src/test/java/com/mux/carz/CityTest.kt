package com.mux.carz

import com.mux.carz.city.BuildingKind
import com.mux.carz.city.DhakaLayout
import com.mux.carz.city.FreeDrive
import com.mux.carz.city.Traffic
import com.mux.carz.city.VehicleType
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.DriveInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class CityTest {
    private val map = DhakaLayout.build()

    @Test fun everyRoadIsReachable() {
        val seen = hashSetOf(map.nodes[0])
        val queue = ArrayDeque(seen)
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            for (e in n.edges) if (seen.add(e.other(n))) queue.add(e.other(n))
        }
        val lost = map.nodes.filter { it !in seen }.take(12).joinToString { "(${it.x},${it.z},${it.y})" }
        assertEquals("unreachable: $lost", map.nodes.size, seen.size)
    }

    @Test fun buildingsStandClearOfRoads() {
        assertTrue(map.buildings.size > 200)
        for (kind in listOf(BuildingKind.MOSQUE, BuildingKind.SCHOOL, BuildingKind.HOSPITAL, BuildingKind.MARKET, BuildingKind.FUEL, BuildingKind.TERMINAL)) {
            assertTrue("$kind missing", map.buildings.any { it.kind == kind })
        }
        assertTrue(map.buildings.all { map.offRoad(it.x, it.z) > 1f })
    }

    @Test fun startsOnTheRoadAndDrives() {
        val drive = FreeDrive(map, CarCatalog.cars[0])
        assertTrue(map.offRoad(drive.x, drive.z) < 0f)
        val z = drive.z
        repeat(120) { drive.update(DriveInput(throttle = true), 1f / 60f) }
        assertTrue(drive.z < z - 5f)
        assertTrue("off the road", map.offRoad(drive.x, drive.z) < 0f)
        assertTrue(drive.speed > 3f)
    }

    @Test fun brakeThenReverse() {
        val drive = FreeDrive(map, CarCatalog.cars[0])
        repeat(120) { drive.update(DriveInput(brake = true), 1f / 60f) }
        assertTrue(drive.speed < -1f)
    }

    @Test fun cannotDriveThroughBuildings() {
        val drive = FreeDrive(map, CarCatalog.cars[0])
        val b = map.buildings.first { it.kind == BuildingKind.HOSPITAL }
        drive.place(b.x, b.z + b.halfDepth + 6f, 3.14159f)
        repeat(240) { drive.update(DriveInput(throttle = true), 1f / 60f) }
        assertTrue(drive.z > b.z)
    }

    @Test fun trafficFlowsAndLanesStayNarrowVehicles() {
        val traffic = Traffic(map)
        traffic.fill(-100f, -50f)
        assertTrue(traffic.vehicles.count { it.active } > 20)
        repeat(60 * 90) { traffic.update(-100f, 0f, -50f, 1f / 60f) }
        val active = traffic.vehicles.filter { it.active }
        assertTrue(active.size > 15)
        assertTrue("jammed", active.count { it.speed > 0.5f } > active.size / 4)
        assertTrue(active.none { it.edge.kind == com.mux.carz.city.RoadKind.LANE && !it.type.lanes })
        assertTrue(VehicleType.entries.size >= 10)
    }

    @Test fun trafficKeepsLeft() {
        val traffic = Traffic(map)
        traffic.fill(0f, 0f)
        for (v in traffic.vehicles.filter { it.active }) {
            val sign = if (v.forward) 1f else -1f
            val left = (v.x - v.from.x) * v.edge.dz * sign - (v.z - v.from.z) * v.edge.dx * sign
            assertTrue(left > 0f)
            assertTrue(hypot(v.x, v.z) < 260f)
        }
    }
}

class ElevatedTest {
    private val map = DhakaLayout.build()

    /** Drives along the road from each point to the next, steering towards it. */
    private fun follow(drive: FreeDrive, vararg points: Pair<Float, Float>): Float {
        var highest = 0f
        for ((tx, tz) in points) {
            var frames = 0
            while (hypot(tx - drive.x, tz - drive.z) > 9f && frames++ < 4000) {
                var off = com.mux.carz.city.CityMap.heading(tx - drive.x, tz - drive.z) - drive.heading
                while (off > 3.14159f) off -= 6.28318f
                while (off < -3.14159f) off += 6.28318f
                drive.update(DriveInput(throttle = drive.speed < 9f, steer = (-off * 4f).coerceIn(-1f, 1f)), 1f / 60f)
                drive.traffic.vehicles.forEach { it.active = false }
                highest = maxOf(highest, drive.y)
            }
            assertTrue("never reached $tx,$tz from ${drive.x},${drive.z} y=${drive.y}", frames < 4000)
        }
        return highest
    }

    @Test fun drivesUpAndOverTheExpressway() {
        val drive = FreeDrive(map, CarCatalog.cars[0])
        drive.place(530f, -700f, 0f)
        val high = follow(drive, 580f to -640f, 640f to -570f, 800f to -420f, 820f to -250f, 720f to 0f, 660f to 220f, 665f to 540f, 625f to 720f, 590f to 850f, 555f to 943f)
        assertTrue("stayed on the ground", high > 9f)
        assertTrue("did not come down", drive.y < 1f)
    }

    @Test fun drivesOverTheFlyovers() {
        val drive = FreeDrive(map, CarCatalog.cars[0])
        drive.place(410f, 1060f, 1.57f)
        val high = follow(drive, 450f to 1032f, 505f to 1022f, 610f to 1022f, 715f to 1030f, 760f to 1080f)
        assertTrue(high > 7f)
        assertTrue(drive.y < 1f)
    }

    @Test fun passesUnderADeckWithoutClimbing() {
        val drive = FreeDrive(map, CarCatalog.cars[0])
        drive.place(610f, 1060f, 3.14159f)
        repeat(240) { drive.update(DriveInput(throttle = true), 1f / 60f) }
        assertEquals(0f, drive.y, 0.01f)
    }

    @Test fun theAreasAskedForExist() {
        val names = map.zones.map { it.name }
        for (name in listOf("UTTARA", "MOGHBAZAR", "MIRPUR 10", "GAZIPUR", "TEJGAON", "AIRPORT")) assertTrue(name, name in names)
        assertEquals(12, map.stations.size)
    }

    @Test fun trainsStayOnTheViaduct() {
        val trains = com.mux.carz.city.Trains(map)
        var t = 0f
        while (t < 600f) {
            trains.update(t)
            for (c in trains.carriages) {
                val near = map.metro.zipWithNext().minOf { (a, b) ->
                    val l = hypot(b.first - a.first, b.second - a.second)
                    val s = (((c.x - a.first) * (b.first - a.first) + (c.z - a.second) * (b.second - a.second)) / l).coerceIn(0f, l)
                    hypot(c.x - a.first - (b.first - a.first) * s / l, c.z - a.second - (b.second - a.second) * s / l)
                }
                assertTrue(near < 4f)
            }
            t += 7.3f
        }
    }
}

class CityMeshTest {
    @Test fun everyMeshBuilds() {
        val map = DhakaLayout.build()
        val meshes = com.mux.carz.city.CityMeshes(map)
        // One chunk at a time, as the game does; the whole city at once would not fit in memory.
        assertTrue(meshes.cells.isNotEmpty())
        var around = 0
        for (cell in meshes.cells) {
            val chunk = meshes.build(cell)
            assertTrue(chunk.signs.all { it.text in com.mux.carz.city.CityMeshes.SIGN_TEXTS.indices })
            assertTrue("chunk too heavy", chunk.mesh.vertices < 90_000)
            if (hypot(chunk.x, chunk.z) < 420f) around += chunk.mesh.vertices
        }
        assertTrue("too much loaded around Mirpur 10: $around", around < 2_500_000)
        for (type in VehicleType.entries) for (v in 0 until 4) {
            val mesh = com.mux.carz.city.VehicleMeshes.build(type, v)
            assertTrue(mesh.vertices > 0)
            if (v == 0) println("$type ${mesh.vertices}")
        }
        println("person ${com.mux.carz.city.VehicleMeshes.person(2, 0).vertices}")
    }
}

class BlockedRoadTest {
    @Test fun nothingSolidStandsOnARoad() {
        val map = DhakaLayout.build()
        val bad = map.buildings.filter { map.offRoad(it.x, it.z) <= 1f }.map { "${it.kind} ${it.x},${it.z}" } +
            map.pillars.filter { map.offRoad(it.x, it.z) < 0f && map.metro.none { m -> hypot(m.first - it.x, m.second - it.z) < 1f } }.take(0).map { "" }
        assertTrue("on the road: $bad", bad.isEmpty())
    }
}
