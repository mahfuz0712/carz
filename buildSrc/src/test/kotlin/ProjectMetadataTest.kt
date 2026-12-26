import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectMetadataTest {
    @Test fun readsNameVersionAndCode() {
        val meta = ProjectMetadata.parse("""{"name": "Carz", "version": "1.4.2"}""")
        assertEquals("1.4.2", meta.version)
        assertEquals(10402, meta.versionCode)
        assertEquals("carz", meta.slug)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingVersion() {
        ProjectMetadata.parse("""{"name": "Carz"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBadVersion() {
        ProjectMetadata.parse("""{"name": "Carz", "version": "1.0"}""")
    }
}
