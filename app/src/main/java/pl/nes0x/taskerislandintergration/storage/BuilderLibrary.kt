package pl.nes0x.taskerislandintergration

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.util.UUID

internal data class Project(val id: String, val name: String, val mode: String, val json: String)

internal class BuilderLibrary(context: Context) {
    private val prefs = context.getSharedPreferences("builder_projects", Context.MODE_PRIVATE)

    fun list(): List<Project> = prefs.all.mapNotNull { (id, value) ->
        runCatching {
            val obj = JSONObject(value as String)
            Project(id, obj.getString("name"), obj.getString("mode"), obj.getString("json"))
        }.getOrNull()
    }.sortedBy { it.name.lowercase() }

    fun save(name: String, mode: String, json: String, id: String = UUID.randomUUID().toString()): String {
        require(name.isNotBlank())
        val spec = jsonToSpec(json)
        require(BuilderJson.mode(spec) == mode)
        BuilderJson.checkLists(spec)
        val record = JSONObject().put("name", name.trim()).put("mode", mode)
            .put("json", JSONObject(json).apply { remove("token") }.toString())
        prefs.edit { putString(id, record.toString()) }
        return id
    }

    fun delete(id: String) = prefs.edit { remove(id) }
}
