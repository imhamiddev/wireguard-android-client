package com.imhamiddev.wgclient

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.imhamiddev.wgclient.data.Store
import com.imhamiddev.wgclient.vpn.VpnController
import com.wireguard.android.backend.GoBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class WgApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var store: Store
        private set
    lateinit var vpn: VpnController
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        vpn = VpnController(this, store, appScope)
        applyTheme(store.themeMode)
        store.applyResets()
        // System "Always-on VPN" starts the service itself: connect the selected config when that happens.
        GoBackend.setAlwaysOnCallback { connectSelected() }
    }

    fun connectSelected() {
        val id = store.selectedId.value
        store.tunnels.value.firstOrNull { it.id == id }?.let { vpn.connect(it) }
    }

    companion object {
        fun applyTheme(mode: String) = AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
