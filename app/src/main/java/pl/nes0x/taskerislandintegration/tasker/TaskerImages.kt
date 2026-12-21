package pl.nes0x.taskerislandintegration.tasker

import pl.nes0x.taskerislandintegration.configuration.CheckedImages
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.checkEmbeddedImages
import pl.nes0x.taskerislandintegration.configuration.embeddedImageFields
import pl.nes0x.taskerislandintegration.configuration.exceedsEmbeddedImageLimit
import pl.nes0x.taskerislandintegration.configuration.imageContainers
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.stringValue

internal fun checkTaskerEditorImages(block: TaskerBlock, configuration: IslandConfiguration): CheckedImages {
    if (block == TaskerBlock.IslandAction) return checkEmbeddedImages(configuration)
    if (block != TaskerBlock.Json) return CheckedImages(configuration, false)
    val raw = configuration.stringValue("json")
    if (!raw.exceedsEmbeddedImageLimit() || raw.length > ConfigurationJson.MAX_DOCUMENT_CHARS) return CheckedImages(configuration, false)
    val json = runCatching { ConfigurationJson.parse(raw) }.getOrNull() ?: return CheckedImages(configuration, false)
    val checked = checkEmbeddedImages(parseConfiguration(json))
    if (!checked.omitted) return CheckedImages(configuration, false)
    checked.configuration.forEach { (key, value) ->
        if (key in embeddedImageFields || key in imageContainers) ConfigurationJson.update(json, key, value)
    }
    return CheckedImages(configuration + ("json" to json.toString()), true)
}
