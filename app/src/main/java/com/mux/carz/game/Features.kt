package com.mux.carz.game

/** Things placed on or beside the road. The layout is the same every time a track is driven. */
enum class FeatureKind {
    /** A wooden kicker that throws a fast car into the air. */
    RAMP,
    /** A canister that refills nitro. */
    NITRO,
    /** Loose things on the verge that fly apart when driven through. */
    CRATE, CONE, BARREL
}

/** [distance] is metres along the lap, [x] metres right of the road centre. */
class Feature(val kind: FeatureKind, val distance: Float, val x: Float) {
    val smashable: Boolean get() = kind == FeatureKind.CRATE || kind == FeatureKind.CONE || kind == FeatureKind.BARREL
}
