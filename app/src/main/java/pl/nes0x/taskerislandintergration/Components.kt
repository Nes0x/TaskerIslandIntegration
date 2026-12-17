package pl.nes0x.taskerislandintergration

import pl.nes0x.taskerislandintegration.*

// Android, Tasker and Essentials persist fully qualified component names across upgrades.
// Keep these entry points in the published package even though the namespace is corrected.
class MainActivity : MainActivityBase()
class HostLaunchActivity : HostLaunchActivityBase()
class TaskerIslandIntegrationService : TaskerIslandIntegrationServiceBase()
class UpdateJobService : UpdateJobServiceBase()
class PluginReceiver : PluginReceiverBase()
class SendReceiver : SendReceiverBase()

class EditIslandAction : PluginEditor(TaskerBlock.IslandAction)
class EditIslandQuery : PluginEditor(TaskerBlock.IslandQuery)
class EditJson : PluginEditor(TaskerBlock.Json)
class EditAnyEvent : PluginEditor(TaskerBlock.AnyEvent)
class EditInstalledState : PluginEditor(TaskerBlock.InstalledState)
class EditConnectedState : PluginEditor(TaskerBlock.ConnectedState)
class EditForkState : PluginEditor(TaskerBlock.ForkState)
class EditActiveState : PluginEditor(TaskerBlock.ActiveState)
