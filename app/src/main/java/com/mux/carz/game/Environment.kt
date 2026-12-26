package com.mux.carz.game

/** Where a race is driven. A new place only needs an entry here, materials and a scenery painter. */
enum class EnvironmentType(val title: String) { CITY("CITY"), VILLAGE("VILLAGE") }

enum class TimeOfDay(val title: String) { DAY("DAY"), NIGHT("NIGHT") }

/** The player's choice before the start. It changes looks only, never the racing. */
data class Scene(
    val environment: EnvironmentType = EnvironmentType.CITY,
    val time: TimeOfDay = TimeOfDay.DAY
)
