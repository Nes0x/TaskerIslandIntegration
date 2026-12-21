package pl.nes0x.taskerislandintegration.host

import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.briefCardShape

fun IslandConfiguration.surfaceKey(kind: String): String =
    surfaceKeyFor(kind, stringValue("key"), stringValue("shape"))

internal fun surfaceKeyFor(kind: String, key: String, shape: String = ""): String = when (kind) {
    "brief" -> com.sameerasw.island.sdk.IslandSurfaceKey.brief(key)
    "card" -> com.sameerasw.island.sdk.IslandSurfaceKey.card(
        key,
        briefCardShape(shape),
    )
    "attach" -> com.sameerasw.island.sdk.IslandSurfaceKey.attachment(key)
    else -> key
}
