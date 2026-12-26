package com.mux.carz.rendering

/**
 * Everything beside the road for one kind of place. The renderer calls these from the far end
 * towards the camera.
 */
interface RoadsideScenery {
    /** The distant view standing on the horizon; [scroll] follows the bends. */
    fun backdrop(brush: Brush, style: EnvironmentStyle, view: RoadView, scroll: Float)

    /** Large things set back from the road: buildings, houses. Drawn with the ground. */
    fun structures(brush: Brush, style: EnvironmentStyle, view: RoadView, n: Int)

    /** Things close to or over the road: trees, lamps, signs. Drawn over all structures. */
    fun props(brush: Brush, style: EnvironmentStyle, view: RoadView, n: Int)
}
