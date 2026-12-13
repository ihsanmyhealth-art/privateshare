package com.example.easyshareclone.transfer

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import com.example.easyshareclone.model.DiscoveredPeer

class WifiDirectController(
    private val context: Context,
    private val onPeersChanged: (List<DiscoveredPeer>) -> Unit,
    private val onConnectionInfo: (WifiP2pInfo?) -> Unit,
    private val onStatusMessage: (String) -> Unit
) {
    private val manager: WifiP2pManager? by lazy {
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    }

    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null
    private val peers = mutableListOf<WifiP2pDevice>()

    fun register() {
        val p2pManager = manager ?: run {
            onStatusMessage("Wi-Fi Direct not supported on this device")
            return
        }
        channel = p2pManager.initialize(context, Looper.getMainLooper(), null)

        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }

        val br = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                        val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                        if (state != WifiP2pManager.WIFI_P2P_STATE_ENABLED) {
                            onStatusMessage("Turn on Wi-Fi to use peer-to-peer transfer")
                        }
                    }

                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                        val ch = channel ?: return
                        p2pManager.requestPeers(ch) { deviceList ->
                            peers.clear()
                            peers.addAll(deviceList.deviceList)
                            onPeersChanged(
                                peers.map { dev ->
                                    DiscoveredPeer(
                                        deviceName = dev.deviceName.ifBlank { "Android Peer" },
                                        deviceAddress = dev.deviceAddress,
                                        statusText = peerStatusLabel(dev.status)
                                    )
                                }
                            )
                        }
                    }

                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                        val ch = channel ?: return
                        p2pManager.requestConnectionInfo(ch) { info ->
                            onConnectionInfo(info)
                        }
                    }
                }
            }
        }

        receiver = br
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(br, intentFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(br, intentFilter)
        }
    }

    fun unregister() {
        receiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        receiver = null
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers() {
        val p2pManager = manager ?: return
        val ch = channel ?: return
        onStatusMessage("Scanning for nearby devices...")
        p2pManager.discoverPeers(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                onStatusMessage("Discovery active")
            }

            override fun onFailure(reason: Int) {
                onStatusMessage("Peer scan failed (code $reason). Check Wi-Fi & permissions.")
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(deviceAddress: String) {
        val p2pManager = manager ?: return
        val ch = channel ?: return
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
        }
        onStatusMessage("Sending connection request...")
        p2pManager.connect(ch, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                onStatusMessage("Pairing initiated")
            }

            override fun onFailure(reason: Int) {
                onStatusMessage("Connection failed (code $reason)")
            }
        })
    }

    fun createGroup() {
        val p2pManager = manager ?: return
        val ch = channel ?: return
        @SuppressLint("MissingPermission")
        p2pManager.createGroup(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                onStatusMessage("Local direct group ready for incoming files")
            }

            override fun onFailure(reason: Int) {
                onStatusMessage("Could not start local group (code $reason)")
            }
        })
    }

    private fun peerStatusLabel(status: Int): String = when (status) {
        WifiP2pDevice.AVAILABLE -> "Available"
        WifiP2pDevice.INVITED -> "Invited"
        WifiP2pDevice.CONNECTED -> "Connected"
        WifiP2pDevice.FAILED -> "Failed"
        WifiP2pDevice.UNAVAILABLE -> "Unavailable"
        else -> "Nearby"
    }
}
