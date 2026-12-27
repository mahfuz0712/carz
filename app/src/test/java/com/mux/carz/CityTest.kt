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
        assertEquals(map.nodes.size, seen.size)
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
        repeat(60 * 90) { traffic.update(-100f, -50f, 0f, 1f / 60f) }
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

class CityMeshTest {
    @Test fun everyMeshBuilds() {
        val meshes = com.mux.carz.city.CityMeshes(DhakaLayout.build())
        assertTrue(meshes.chunks.isNotEmpty())
        assertTrue(meshes.chunks.all { c -> c.signs.all { it.text in com.mux.carz.city.CityMeshes.SIGN_TEXTS.indices } })
        for (type in VehicleType.entries) for (v in 0 until 4) {
            assertTrue(com.mux.carz.city.VehicleMeshes.build(type, v).vertices > 0)
        }
    }
}
