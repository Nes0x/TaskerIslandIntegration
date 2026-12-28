package pl.nes0x.taskerislandintegration.events

import pl.nes0x.taskerislandintegration.tasker.TaskerEventFilter

internal typealias IslandEventFilter = TaskerEventFilter

// Keep reading old values, but never offer retired callbacks for a new profile.
internal val essentialsEvents = IslandEventFilter.entries.filterNot {
    it == IslandEventFilter.Dismiss || it == IslandEventFilter.Timeout
}
