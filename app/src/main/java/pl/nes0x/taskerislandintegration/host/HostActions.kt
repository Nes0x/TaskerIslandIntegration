package pl.nes0x.taskerislandintegration.host

import com.sameerasw.island.sdk.IslandAction
import com.sameerasw.island.sdk.IslandActionType
import pl.nes0x.islandkit.cards.configuration.Gesture
import pl.nes0x.islandkit.cards.configuration.CardActionKind
import pl.nes0x.islandkit.cards.configuration.Gestures

private fun shouldIgnore(actionTokens: List<String>) =
    actionTokens.all { it == CardActionKind.IGNORE.token }

/** Akcja wykonywana przez samego hosta, bez udziału naszego kodu (niezawodna, bez limitów). */
private fun nativeAction(token: String, key: String): IslandAction? {
    val normalizedToken = token.lowercase()
    return when {
        normalizedToken == CardActionKind.DEFAULT.token -> IslandAction(IslandActionType.NONE)
        normalizedToken == CardActionKind.COLLAPSE.token -> IslandAction(IslandActionType.COLLAPSE)
        normalizedToken == CardActionKind.EXPAND.token -> IslandAction(IslandActionType.EXPAND_ITEM, key)
        normalizedToken.startsWith(CardActionKind.EXPAND_TARGET.token) -> IslandAction(IslandActionType.EXPAND_ITEM, token.substringAfter(":"))
        else -> null
    }
}

private fun ignoredAction(key: String) = IslandAction(IslandActionType.CALLBACK, "${CardActionKind.IGNORE.token}:$key")

/** Akcja, którą oddajemy hostowi dla pigułki/linii. */
fun Gestures.hostAction(actionList: String, key: String, gesture: Gesture, allowOpen: Boolean = false): IslandAction {
    val actionTokens = tokens(actionList, allowOpen)
    if (shouldIgnore(actionTokens)) return ignoredAction(key)
    if (actionTokens.size == 1) nativeAction(actionTokens[0], key)?.let { return it }
    return IslandAction(IslandActionType.CALLBACK, "${gesture.wire}:$key")
}
