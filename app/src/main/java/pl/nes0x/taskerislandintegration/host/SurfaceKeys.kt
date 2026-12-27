package pl.nes0x.taskerislandintegration.host

import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.briefCardShape

fun IslandConfiguration.surfaceKey(kind: String): String =
    surfaceKeyFor(kind, stringValue("key"), stringValue("shape"))

internal fun surfaceKeyFor(kind: String, key: String, shape: String = ""): String = when (kind) {
    CardKind.BRIEF.wire -> com.sameerasw.island.sdk.IslandSurfaceKey.brief(key)
    "card" -> com.sameerasw.island.sdk.IslandSurfaceKey.card(
        key,
        briefCardShape(shape),
    )
    CardKind.ATTACH.wire -> com.sameerasw.island.sdk.IslandSurfaceKey.attachment(key)
    else -> key
}
