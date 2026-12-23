package pl.nes0x.taskerislandintegration.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import pl.nes0x.taskerislandintegration.host.OpenActivityRequest
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

/**
 * Essentials closes its built-in Brief when handling OPEN_APP. It resolves this INFO
 * activity for the launch; only an explicit, permitted open forwards to the settings UI.
 */
abstract class HostLaunchActivityBase : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (OpenActivityRequest.consume() && IslandStore.allowOpen(this)) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

}
