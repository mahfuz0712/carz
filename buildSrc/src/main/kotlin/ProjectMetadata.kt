import groovy.json.JsonSlurper

/** Typed view of the root metadata.json, the only place the version is written. */
data class ProjectMetadata(val name: String, val version: String, val versionCode: Int) {
    /** Lower-case, dash-separated name used in APK file names. */
    val slug: String get() = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    companion object {
        private val SEMVER = Regex("""(\d{1,3})\.(\d{1,2})\.(\d{1,2})""")

        fun parse(json: String): ProjectMetadata {
            val root = JsonSlurper().parseText(json) as? Map<*, *>
                ?: throw IllegalArgumentException("metadata.json must be a JSON object")
            val name = (root["name"] as? String)?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("metadata.json: \"name\" is required")
            val version = root["version"] as? String
                ?: throw IllegalArgumentException("metadata.json: \"version\" must be a string")
            return ProjectMetadata(name, version, versionCode(version))
        }

        /** MAJOR*10000 + MINOR*100 + PATCH; minor and patch are limited to 99 so codes never collide. */
        fun versionCode(version: String): Int {
            val match = SEMVER.matchEntire(version)
                ?: throw IllegalArgumentException("Version \"$version\" must look like 1.2.3 (minor/patch 0-99)")
            val (major, minor, patch) = match.destructured
            val code = major.toInt() * 10_000 + minor.toInt() * 100 + patch.toInt()
            require(code > 0) { "Version 0.0.0 is not allowed" }
            return code
        }
    }
}
