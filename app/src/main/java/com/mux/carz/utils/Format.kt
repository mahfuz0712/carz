package com.mux.carz.utils

import java.util.Locale

/** 83.456 -> "1:23.45" */
fun formatTime(seconds: Float): String {
    val centis = (seconds * 100f).toInt()
    return String.format(Locale.US, "%d:%02d.%02d", centis / 6000, centis / 100 % 60, centis % 100)
}
