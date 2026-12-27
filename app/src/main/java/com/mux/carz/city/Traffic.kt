package com.mux.carz.city

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Sizes in metres, speeds in m/s. [weight] sets how common each is. */
enum class VehicleType(
    val length: Float, val width: Float, val topSpeed: Float, val acceleration: Float, val weight: Int,
    val lanes: Boolean, val horn: Float
) {
    BUS(10f, 2.6f, 12f, 2f, 11, false, 0.55f),
    CNG(2.7f, 1.4f, 10f, 2.6f, 20, true, 1.25f),
    RICKSHAW(2.4f, 1.2f, 3.4f, 1.2f, 18, true, 2.1f),
    MOTORBIKE(2f, 0.8f, 16f, 4.5f, 14, true, 1.6f),
    CAR(4.2f, 1.8f, 17f, 3f, 16, true, 1f),
    SUV(4.6f, 2f, 17f, 2.8f, 6, true, 0.95f),
    PICKUP(5f, 2f, 14f, 2.4f, 5, false, 0.85f),
    TRUCK(8.5f, 2.5f, 10f, 1.4f, 5, false, 0.45f),
    COVERED_VAN(7f, 2.4f, 11f, 1.7f, 4, false, 0.6f),
    AMBULANCE(5f, 2f, 19f, 3.5f, 1, false, 1.4f)
}

class Vehicle {
    var active = false
    var type = VehicleType.CAR
    var color = 0
    lateinit var edge: Edge
    /** True when driving from the edge's a to its b. */
    var forward = true
    var along = 0f
    var speed = 0f
    var pace = 1f
    var x = 0f
    var y = 0f
    var z = 0f
    var heading = 0f
    /** Seconds left standing at a bus stop or catching passengers. */
    var waiting = 0f
    var sinceStop = 0f
    var blocked = 0f

    val from: Node get() = if (forward) edge.a else edge.b
    val to: Node get() = if (forward) edge.b else edge.a
}

/**
 * Left-hand traffic on the road graph. A fixed pool of vehicles is recycled around the player,
 * so the cost does not grow with the size of the map.
 */
class Traffic(private val map: CityMap, private val random: Random = Random(7), poolSize: Int = 60) {
    val vehicles = List(poolSize) { Vehicle() }
    var time = 0f
        private set
    /** Set when someone near the player sounds a horn; the value is its pitch. */
    var horn = 0f

    private val totalWeight = VehicleType.entries.sumOf { it.weight }
    private var spawnTimer = 0f
    private var hornQuiet = 2f
    private var local: List<Edge> = emptyList()
    private var localTimer = 0f

    /** True when the approach along [edge] into [node] has a green light. */
    fun green(node: Node, edge: Edge): Boolean {
        if (!node.signal || edge.deck) return true
        val eastWest = abs(edge.dx) > abs(edge.dz)
        val phase = (time + node.id * 3f).mod(PHASE * 2f)
        return if (eastWest) phase < PHASE - 1f else phase >= PHASE && phase < PHASE * 2f - 1f
    }

    fun fill(px: Float, pz: Float) {
        local = map.edgeGrid.around(px, pz, DESPAWN).toList()
        for (i in 0 until vehicles.size * 8) spawn(px, pz, MIN_START)
    }

    fun update(px: Float, py: Float, pz: Float, dt: Float) {
        time += dt
        hornQuiet -= dt
        spawnTimer -= dt
        localTimer -= dt
        if (localTimer <= 0f) {
            localTimer = 1f
            local = map.edgeGrid.around(px, pz, DESPAWN).toList()
        }
        if (spawnTimer <= 0f) {
            spawnTimer = 0.1f
            for (i in 0 until 8) spawn(px, pz, SPAWN_NEAR)
        }
        for (v in vehicles) {
            if (!v.active) continue
            if (hypot(v.x - px, v.z - pz) > DESPAWN + 20f) {
                v.active = false
                continue
            }
            drive(v, px, py, pz, dt)
        }
    }

    private fun lane(v: Vehicle): Float {
        val w = v.edge.kind.width
        return when (v.edge.kind) {
            // Slow traffic keeps to the kerb, faster vehicles pass it on the inside.
            RoadKind.MAIN -> if (v.type.topSpeed < 12.5f) w * 0.36f else w * 0.15f
            RoadKind.STREET -> if (v.type.topSpeed < 5f) w * 0.37f else w * 0.24f
            else -> w * 0.24f
        }
    }

    private fun drive(v: Vehicle, px: Float, py: Float, pz: Float, dt: Float) {
        var limit = min(v.type.topSpeed, v.edge.kind.speed * 1.15f) * v.pace
        val remaining = v.edge.length - v.along
        if (!green(v.to, v.edge) && remaining < 22f) {
            limit = min(limit, ((remaining - v.type.length / 2f - STOP_LINE) * 0.8f).coerceAtLeast(0f))
        }
        // The vehicle ahead: anything in a narrow cone in front, at the same level.
        val fx = sin(v.heading)
        val fz = cos(v.heading)
        fun clearance(ox: Float, oy: Float, oz: Float, halfLength: Float, halfWidth: Float) {
            val dx = ox - v.x
            val dz = oz - v.z
            val ahead = dx * fx + dz * fz
            if (ahead <= 0f || ahead > 24f || abs(oy - v.y) > 2.5f) return
            if (abs(dx * fz - dz * fx) > (v.type.width / 2f + halfWidth) * 0.9f) return
            val gap = ahead - v.type.length / 2f - halfLength - 1.2f
            limit = min(limit, (gap * 0.9f).coerceAtLeast(0f))
        }
        for (o in vehicles) if (o !== v && o.active) clearance(o.x, o.y, o.z, o.type.length / 2f, o.type.width / 2f)
        val free = limit
        clearance(px, py, pz, 2.1f, 1f)
        val heldByPlayer = limit < free

        if (v.waiting > 0f) {
            v.waiting -= dt
            limit = 0f
        } else if (v.type == VehicleType.BUS && !v.edge.deck) {
            v.sinceStop += dt
            val stop = map.busStops.any { it.first === v.edge && abs(it.second - v.along) < 3f }
            // Dhaka buses also stop wherever there might be a passenger.
            if (v.sinceStop > 12f && (stop || random.nextFloat() < dt * 0.02f)) {
                v.waiting = 3f + random.nextFloat() * 4f
                v.sinceStop = 0f
            }
        }

        v.speed = if (v.speed < limit) min(limit, v.speed + v.type.acceleration * dt)
        else maxOf(limit, v.speed - BRAKING * dt)
        v.along += v.speed * dt

        // Impatient drivers lean on the horn.
        v.blocked = if (v.speed < 0.5f && v.waiting <= 0f) v.blocked + dt else 0f
        val near = hypot(v.x - px, v.z - pz) < 30f
        if (near && hornQuiet <= 0f && (heldByPlayer && v.blocked > 0.6f || random.nextFloat() < dt * 0.015f)) {
            horn = v.type.horn
            hornQuiet = 0.8f + random.nextFloat() * 2f
        }
        // Never stay jammed for good: an unseen, long-stuck vehicle is recycled.
        if (v.blocked > 25f && !near) v.active = false

        while (v.along >= v.edge.length) {
            v.along -= v.edge.length
            turn(v)
        }
        place(v, dt)
    }

    private fun allowed(type: VehicleType, edge: Edge) = when (edge.kind) {
        RoadKind.LANE -> type.lanes
        RoadKind.FLYOVER -> type != VehicleType.RICKSHAW
        // Three-wheelers and motorbikes are kept off the expressway.
        RoadKind.EXPRESS -> type != VehicleType.RICKSHAW && type != VehicleType.CNG && type != VehicleType.MOTORBIKE
        else -> true
    }

    private fun turn(v: Vehicle) {
        val node = v.to
        var total = 0
        fun score(e: Edge): Int = when {
            e === v.edge || !allowed(v.type, e) -> 0
            v.type == VehicleType.RICKSHAW && e.kind == RoadKind.MAIN -> 1
            v.type == VehicleType.RICKSHAW -> 6
            e.kind == RoadKind.MAIN || e.kind == RoadKind.EXPRESS -> 4
            else -> 2
        }
        for (e in node.edges) total += score(e)
        var next = v.edge
        if (total > 0) {
            var pick = random.nextInt(total)
            for (e in node.edges) {
                pick -= score(e)
                if (pick < 0) {
                    next = e
                    break
                }
            }
        }
        v.forward = next.a === node
        v.edge = next
    }

    private fun place(v: Vehicle, dt: Float) {
        val sign = if (v.forward) 1f else -1f
        val dx = v.edge.dx * sign
        val dz = v.edge.dz * sign
        val off = lane(v)
        // Left of travel is (dz, -dx).
        val tx = v.from.x + dx * v.along + dz * off
        val tz = v.from.z + dz * v.along - dx * off
        val blend = if (dt <= 0f) 1f else min(1f, dt * 5f)
        v.x += (tx - v.x) * blend
        v.z += (tz - v.z) * blend
        v.y = v.edge.yAt(if (v.forward) v.along.coerceIn(0f, v.edge.length) else (v.edge.length - v.along).coerceIn(0f, v.edge.length))
        var turn = CityMap.heading(dx, dz) - v.heading
        while (turn > PI) turn -= PI * 2f
        while (turn < -PI) turn += PI * 2f
        v.heading += turn * blend
    }

    private fun spawn(px: Float, pz: Float, minDistance: Float) {
        if (local.isEmpty()) return
        val v = vehicles.firstOrNull { !it.active } ?: return
        val edge = local[random.nextInt(local.size)]
        var pick = random.nextInt(totalWeight)
        val type = VehicleType.entries.first { pick -= it.weight; pick < 0 }
        if (!allowed(type, edge)) return
        // Main roads are busy, back lanes quiet.
        if (edge.kind == RoadKind.LANE && random.nextInt(4) != 0) return
        if (edge.kind == RoadKind.STREET && random.nextInt(3) == 0) return
        val along = random.nextFloat() * edge.length
        val x = edge.a.x + edge.dx * along
        val z = edge.a.z + edge.dz * along
        val distance = hypot(x - px, z - pz)
        if (distance < minDistance || distance > DESPAWN) return
        if (vehicles.any { it.active && hypot(it.x - x, it.z - z) < 11f }) return
        v.active = true
        v.type = type
        v.color = random.nextInt(4)
        v.edge = edge
        v.forward = random.nextBoolean()
        v.along = if (v.forward) along else edge.length - along
        v.pace = 0.8f + random.nextFloat() * 0.35f
        v.speed = 0f
        v.waiting = 0f
        v.sinceStop = random.nextFloat() * 12f
        v.blocked = 0f
        v.heading = CityMap.heading(edge.dx, edge.dz) + if (v.forward) 0f else PI
        place(v, 0f)
    }

    private companion object {
        const val PHASE = 9f
        const val STOP_LINE = 8f
        const val BRAKING = 9f
        const val MIN_START = 16f
        const val SPAWN_NEAR = 80f
        const val DESPAWN = 180f
        const val PI = 3.14159265f
    }
}
