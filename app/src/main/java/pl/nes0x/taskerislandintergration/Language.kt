package pl.nes0x.taskerislandintergration

import java.util.Locale
import kotlin.properties.ReadOnlyProperty

// Android sets the process locale when the system or app language changes.
private val polish get() = Locale.getDefault().language == "pl"

internal fun tr(pl: String, en: String): String = if (polish) pl else en

// Schema and templates are also used outside Compose, including by the receiver.
internal fun <T> localized(build: () -> T): ReadOnlyProperty<Any?, T> {
    val pl = lazy(build)
    val en = lazy(build)
    return ReadOnlyProperty { _, _ -> if (polish) pl.value else en.value }
}
