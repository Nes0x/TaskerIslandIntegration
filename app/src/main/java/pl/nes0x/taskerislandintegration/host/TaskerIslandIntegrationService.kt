package pl.nes0x.taskerislandintegration.host

import android.view.MotionEvent
import androidx.compose.runtime.Composable
import com.sameerasw.island.sdk.*
import com.sameerasw.island.sdk.compose.ComposeIslandProviderService
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.surface.SurfaceBody

abstract class TaskerIslandIntegrationServiceBase : ComposeIslandProviderService() {

    override fun onAttached(host: IslandHostHandle, info: HostInfo) {
        IslandBridge.attach(applicationContext, host, info) {
            HostGrantStore(applicationContext).isAuthorized(info.hostPackage)
        }
    }

    override fun onInfoChanged(info: HostInfo) {
        IslandBridge.updateHostInfo(info)
    }

    override fun onHostDetached() {
        super.onHostDetached()
        IslandBridge.detach()
    }

    override fun onDestroy() {
        IslandBridge.detach()
        super.onDestroy()
    }

    override fun hasExpandedContent(itemKey: String) = IslandBridge.connected && IslandBridge.surfaceConfiguration(itemKey) != null

    @Composable
    override fun ExpandedContent(itemKey: String) {
        if (!IslandBridge.connected) return
        IslandBridge.version // subskrypcja: odśwież widok po każdej zmianie danych
        val (kind, configuration) = IslandBridge.surfaceConfiguration(itemKey) ?: return
        SurfaceBody(itemKey, kind, configuration, hostInfoState.value)
    }

    /**
     * KLUCZOWE dla zasady "nic nie otwiera aplikacji". Host przesyła do nas tapy w widoku rozwiniętym
     * jako syntetyczne DOWN/UP i, jeśli w ciągu ~350 ms nie dostanie od providera ŻADNEGO żądania
     * (peek/expand/collapse/keep_alive...), uznaje tap za "nieobsłużony" i sam otwiera aplikację providera.
     * Samo zdarzenie do Taskera (broadcast) nie jest żądaniem do hosta, więc bez tego przycisk typu
     * `done` albo tap w tło otwierał TaskerIslandIntegration. keep_alive jest niegroźny: tylko odkłada auto-zwinięcie.
     */
    override fun onSurfaceTouch(itemKey: String, event: MotionEvent) {
        val isPointerDown = event.actionMasked == MotionEvent.ACTION_DOWN
        if (isPointerDown) mainExecutor.execute { IslandBridge.keepAlive(itemKey) }
        super.onSurfaceTouch(itemKey, event)
    }

    /** Przełącznik z ustawień providera w Essentials (IslandOptionPayload). */
    override fun onOptionChanged(key: String, checked: Boolean) {
        IslandBridge.optionChanged(applicationContext, key, checked)
    }

    /** Wszystkie akcje CALLBACK z pigułki/linii lądują tutaj: "<gest>:<key>" albo "ignore:<key>". */
    override fun onAction(itemKey: String, actionId: String) {
        val wire = actionId.substringBefore(':')
        if (wire == "ignore") return
        IslandBridge.dispatch(applicationContext, wire, actionId.substringAfter(':', itemKey))
    }
}
