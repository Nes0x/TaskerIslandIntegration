package pl.nes0x.taskerislandintegration.storage

import android.content.Context
import androidx.core.content.edit
import java.util.UUID
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.requestDocument
import pl.nes0x.taskerislandintegration.configuration.validation.ListValidator
import pl.nes0x.taskerislandintegration.configuration.validation.configurationMode

internal data class Project(val identifier: String, val name: String, val mode: String, val json: String)

internal class BuilderLibrary(context: Context) {
    private val context = context
    private val preferences = context.getSharedPreferences("builder_projects", Context.MODE_PRIVATE)

    fun list(): List<Project> = preferences.all.mapNotNull { (identifier, value) ->
        runCatching {
            val jsonObject = ConfigurationJson.readDocument(value as String)
            Project(identifier, jsonObject.getString("name"), jsonObject.getString("mode"), jsonObject.getString("json"))
        }.getOrNull()
    }.sortedBy { it.name.lowercase() }

    fun save(name: String, mode: String, json: String, identifier: String = UUID.randomUUID().toString()): String {
        require(name.isNotBlank())
        val document = requestDocument(context, json)
        val configuration = ConfigurationJson.fields(document)
        require(configurationMode(context, configuration) == mode)
        ListValidator.checkLists(configuration)
        val record = ConfigurationJson.document(
            "name" to name.trim(), "mode" to mode, "json" to ConfigurationJson.publicDocument(document),
        )
        preferences.edit { putString(identifier, record) }
        return identifier
    }

    fun delete(identifier: String) = preferences.edit { remove(identifier) }
}
