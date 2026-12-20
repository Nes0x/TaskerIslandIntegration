package pl.nes0x.taskerislandintegration

import org.junit.Assert.*
import org.junit.Test

class ConfigurationJsonTest {
    @Test fun storageAndExportKeepDifferentMetadataAndPreserveNestedTypes() {
        val source = ConfigurationJson.parse(
            """json:{"key":"desk","merge":true,"priority":3,"exp_title":null,"exp_pages":[{"exp_rows":[{"label":"A","value":"%test"}]}]}""",
        )
        val fields = ConfigurationJson.fields(source) + ("_exp" to "1830000000000")
        assertEquals("", fields["exp_title"])
        assertEquals(listOf(fields), ConfigurationJson.restore(ConfigurationJson.stored(listOf(fields))))
        val exported = ConfigurationJson.encode(fields + ("token" to "test-only"), source)
        assertFalse(exported.has("token"))
        assertFalse(exported.has("_exp"))
        assertEquals(true, exported.get("merge"))
        assertTrue(exported.get("priority") is Number)
        assertEquals("", exported.getString("exp_title"))
        val page = exported.getJSONArray("exp_pages").getJSONObject(0)
        assertEquals("%test", page.getJSONArray("exp_rows").getJSONObject(0).getString("value"))
    }

    @Test fun quotedValuesSurviveAllListFormatsAndLegacyButtonsStillWork() {
        val text = "Zażółć \"a;b=c\"\n\\%name"
        val button = SurfaceButton(text, "id@literal", "callback+collapse", text)
        assertEquals(listOf(button), SurfaceButton.parse(SurfaceButton.encode(listOf(button))))
        val rows = ConfigurationJson.rows(listOf(BuilderRow(text, text)))
        assertEquals(listOf(text to text), pairs(rows, "label", "value"))
        assertEquals(SurfaceButton("Done", "ok", "callback+remove"), SurfaceButton.parse("Done=ok@remove").single())
    }

    @Test fun editedArraysStayArraysAndStringListsRemainStrings() {
        val source = ConfigurationJson.parse("""{"compact_cells":[],"exp_rows":"[]"}""")
        val edited = """[{"text":"ready"}]"""
        ConfigurationJson.update(source, "compact_cells", edited)
        ConfigurationJson.update(source, "exp_rows", edited)
        assertEquals("ready", source.getJSONArray("compact_cells").getJSONObject(0).getString("text"))
        assertEquals(edited, source.getString("exp_rows"))
    }
}
