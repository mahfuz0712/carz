package com.mux.carz.rendering

import com.mux.carz.game.District

/** Colours and props of each district. Kept in rendering so game rules stay free of looks. */
class DistrictStyle(
    val skyTop: Int,
    val skyBottom: Int,
    val tower: Int,
    val window: Int,
    val neon: IntArray,
    val buildings: Boolean = true,
    val lanterns: Boolean = false,
    val rain: Boolean = false
) {
    companion object {
        private fun c(v: Long) = v.toInt()

        fun of(district: District): DistrictStyle = when (district) {
            District.MARKET -> DistrictStyle(
                c(0xFF05030A), c(0xFF2A1028), c(0xFF100A14), c(0xFFFFB45A),
                intArrayOf(c(0xFFFF3D5A), c(0xFF19E3FF), c(0xFFFF3D8B), c(0xFFFFB000)), lanterns = true
            )
            District.HARBOR -> DistrictStyle(
                c(0xFF04101F), c(0xFF1C5478), c(0xFF07182A), c(0xFF8FD8FF),
                intArrayOf(c(0xFF19E3FF), c(0xFF2F7BFF), c(0xFFFF5252)), buildings = false
            )
            District.DOWNTOWN -> DistrictStyle(
                c(0xFF000206), c(0xFF06284A), c(0xFF050D18), c(0xFF6FDcFF),
                intArrayOf(c(0xFF19E3FF), c(0xFF2F7BFF), c(0xFFFF3D8B), c(0xFFD6F8FF))
            )
            District.OUTSKIRTS -> DistrictStyle(
                c(0xFF1A0803), c(0xFF7A3412), c(0xFF140A06), c(0xFFFFC46B),
                intArrayOf(c(0xFFFF8A33), c(0xFFFFB000), c(0xFFFF5252))
            )
            District.RAIN -> DistrictStyle(
                c(0xFF02080C), c(0xFF0D2A36), c(0xFF060E13), c(0xFF9FE8FF),
                intArrayOf(c(0xFF19E3FF), c(0xFFFF3D5A), c(0xFF38FFC0)), lanterns = true, rain = true
            )
        }
    }
}
