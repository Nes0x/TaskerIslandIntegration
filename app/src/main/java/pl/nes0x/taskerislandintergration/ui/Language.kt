package pl.nes0x.taskerislandintergration

import java.util.Locale
import kotlin.properties.ReadOnlyProperty

// Android sets the process locale when the system or app language changes.
private val polish get() = Locale.getDefault().language == "pl"

internal fun localizedText(polishText: String, englishText: String): String = if (polish) polishText else englishText

// Schema and templates are also used outside Compose, including by the receiver.
internal fun <T> localized(build: () -> T): ReadOnlyProperty<Any?, T> {
    val polishText = lazy(build)
    val englishText = lazy(build)
    return ReadOnlyProperty { _, _ -> if (polish) polishText.value else englishText.value }
}
