package pl.nes0x.taskerislandintegration.events

import pl.nes0x.taskerislandintegration.tasker.TaskerEventBuffer

internal fun PendingEvents() = TaskerEventBuffer.onAndroid(capacity = 128)
