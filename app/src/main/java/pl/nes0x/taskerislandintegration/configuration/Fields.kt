package pl.nes0x.taskerislandintegration.configuration

internal const val ITEM_KEY_LIMIT = 40
internal const val SHORT_TEXT_LIMIT = 32
internal const val LONG_TEXT_LIMIT = 120
internal const val TRAILING_TEXT_LIMIT = 16
internal const val OPTION_TITLE_LIMIT = 48
internal val PANEL_HEIGHT_DP = 80..640
internal val ATTACHMENT_HEIGHT_DP = 40..240
internal val BEAT_MS = 250f..2000f
internal const val MAX_REQUEST_CHARS = 400_000
internal const val MAX_REQUEST_FIELDS = 64
internal val entryLimits = mapOf("item" to 6, "brief" to 4, "attach" to 1, "option" to 12)

internal fun targetKey(raw: IslandConfiguration): String = raw.stringValue("key").ifBlank { "default" }.take(ITEM_KEY_LIMIT)

// Keep the two directions of editor and wire aliases in sync.
private val titleAliases = mapOf("title" to "text")
private val briefAliases = titleAliases + ("page_height" to "exp_height")
private fun aliases(mode: String) = when (mode) {
    "brief" -> briefAliases
    "option" -> titleAliases
    else -> emptyMap()
}

internal fun builderAliasTarget(mode: String, key: String) = aliases(mode).entries.firstOrNull { it.value == key }?.key
internal fun builderLegacyAlias(mode: String, key: String) = aliases(mode)[key]

internal fun IslandConfiguration.fieldValueOrAlias(mode: String, key: String): String =
    stringValue(key).ifBlank { builderLegacyAlias(mode, key)?.let { stringValue(it) }.orEmpty() }

internal val taskerVariable = Regex("%[A-Za-z][A-Za-z0-9_]*")
internal fun String.dynamic() = taskerVariable.containsMatchIn(this)

internal fun briefCardShape(value: String): String =
    if (value.trim().equals("square", ignoreCase = true)) "square" else "wide"

internal fun IslandConfiguration.hasValue(key: String) = stringValue(key).isNotBlank()
internal fun IslandConfiguration.canBeEnabled(key: String) = booleanValue(key) || stringValue(key).dynamic()
