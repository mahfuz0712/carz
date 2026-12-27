package com.mux.carz.render3d

import com.mux.carz.city.CameraMode
import com.mux.carz.city.CityMap
import com.mux.carz.city.CityMeshes
import com.mux.carz.city.DhakaLayout
import com.mux.carz.city.FreeDrive
import com.mux.carz.city.People
import com.mux.carz.city.Trains
import com.mux.carz.game.CarSpec

/** One free drive. It outlives the GL surface, so leaving the app keeps your place. */
class DriveSession(val spec: CarSpec, val night: Boolean, val batterySaver: Boolean, camera: CameraMode) {
    val map: CityMap = DhakaLayout.build()
    val meshes = CityMeshes(map)
    val drive = FreeDrive(map, spec)
    val people = People(map)
    val trains = Trains(map)
    @Volatile var camera = camera
    @Volatile var paused = false
}
