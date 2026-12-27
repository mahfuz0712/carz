package com.mux.carz.utils

/** Dot-separated version numbers such as 1.0.2. */
object Version {
    fun parse(text: String): List<Int>? {
        val parts = text.trim().removePrefix("v").split('.')
        return parts.map { it.toIntOrNull() ?: return null }.takeIf { it.isNotEmpty() }
    }

    /** True only when both are readable and [candidate] is higher than [current]. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parse(candidate) ?: return false
        val b = parse(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
