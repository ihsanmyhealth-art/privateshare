package com.example.easyshareclone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.easyshareclone.model.DiscoveredPeer
import com.example.easyshareclone.model.PickedFileItem
import com.example.easyshareclone.model.TransferDirection
import com.example.easyshareclone.model.TransferRecord
import com.example.easyshareclone.model.TransferStatus
import com.example.easyshareclone.transfer.FileStorageHelper
import com.example.easyshareclone.transfer.LocalSocketTransferEngine
import com.example.easyshareclone.transfer.WifiDirectController
import com.example.easyshareclone.ui.EasyShareScreen
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {

    private var statusBanner by mutableStateOf("Ready for local peer-to-peer transfer")
    private var groupOwnerIp by mutableStateOf<String?>(null)
    private var targetHostIp by mutableStateOf("")
    private var selectedFile by mutableStateOf<PickedFileItem?>(null)
    private var peers by mutableStateOf<List<DiscoveredPeer>>(emptyList())
    private var history by mutableStateOf<List<TransferRecord>>(emptyList())
    private var isBusy by mutableStateOf(false)

    private lateinit var wifiDirectController: WifiDirectController

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        wifiDirectController.discoverPeers()
    }

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            selectedFile = FileStorageHelper.queryPickedFile(this, uri)
            statusBanner = "Selected ${selectedFile?.displayName}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wifiDirectController = WifiDirectController(
            context = this,
            onPeersChanged = { updatedPeers -> peers = updatedPeers },
            onConnectionInfo = { info ->
                if (info != null && info.groupFormed) {
                    val ownerAddress = info.groupOwnerAddress?.hostAddress
                    groupOwnerIp = ownerAddress
                    if (!info.isGroupOwner && !ownerAddress.isNullOrBlank()) {
                        targetHostIp = ownerAddress
                    }
                    statusBanner = if (info.isGroupOwner) {
                        "Connected as Group Owner (${ownerAddress ?: "local"})"
                    } else {
                        "Connected to Group Owner (${ownerAddress ?: "local"})"
                    }
                }
            },
            onStatusMessage = { msg -> statusBanner = msg }
        )
        wifiDirectController.register()

        setContent {
            EasyShareScreen(
                statusBanner = statusBanner,
                groupOwnerIp = groupOwnerIp,
                targetHostIp = targetHostIp,
                onTargetHostIpChange = { targetHostIp = it },
                selectedFile = selectedFile,
                peers = peers,
                history = history,
                isBusy = isBusy,
                onRequestPermissionsAndScan = { ensureScanPermissionsAndDiscover() },
                onPrepareReceiver = { startReceiverSession() },
                onPickFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                onConnectPeer = { address -> wifiDirectController.connectToPeer(address) },
                onSendFile = { sendSelectedFile() }
            )
        }
    }

    override fun onDestroy() {
        wifiDirectController.unregister()
        super.onDestroy()
    }

    private fun ensureScanPermissionsAndDiscover() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            wifiDirectController.discoverPeers()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun startReceiverSession() {
        if (isBusy) return
        wifiDirectController.createGroup()
        isBusy = true
        statusBanner = "Listening for incoming file on port ${FileStorageHelper.TRANSFER_PORT}..."

        val transferId = UUID.randomUUID().toString()
        val initialRecord = TransferRecord(
            id = transferId,
            fileName = "Incoming file...",
            sizeBytes = 0L,
            direction = TransferDirection.RECEIVED,
            status = TransferStatus.TRANSFERRING,
            progressFraction = 0f
        )
        history = listOf(initialRecord) + history

        lifecycleScope.launch {
            try {
                val savedPath = LocalSocketTransferEngine.receiveSingleFile(
                    context = this@MainActivity,
                    onFileHeader = { name, size ->
                        statusBanner = "Receiving $name..."
                        updateRecord(transferId) {
                            it.copy(fileName = name, sizeBytes = size)
                        }
                    },
                    onProgress = { fraction ->
                        updateRecord(transferId) {
                            it.copy(progressFraction = fraction)
                        }
                    }
                )
                updateRecord(transferId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        progressFraction = 1f,
                        savedLocation = savedPath
                    )
                }
                statusBanner = "Received file saved to $savedPath"
            } catch (e: Exception) {
                updateRecord(transferId) {
                    it.copy(
                        status = TransferStatus.FAILED,
                        errorMessage = e.message ?: "Receive failed"
                    )
                }
                statusBanner = "Receive stopped: ${e.message ?: "timed out or cancelled"}"
            } finally {
                isBusy = false
            }
        }
    }

    private fun sendSelectedFile() {
        val fileItem = selectedFile ?: return
        val host = targetHostIp.trim()
        if (host.isEmpty() || isBusy) return

        isBusy = true
        val transferId = UUID.randomUUID().toString()
        val record = TransferRecord(
            id = transferId,
            fileName = fileItem.displayName,
            sizeBytes = fileItem.sizeBytes,
            direction = TransferDirection.SENT,
            status = TransferStatus.TRANSFERRING,
            progressFraction = 0f,
            peerName = host
        )
        history = listOf(record) + history
        statusBanner = "Sending ${fileItem.displayName} to $host..."

        lifecycleScope.launch {
            try {
                LocalSocketTransferEngine.sendFile(
                    context = this@MainActivity,
                    hostIp = host,
                    fileItem = fileItem,
                    onProgress = { fraction ->
                        updateRecord(transferId) {
                            it.copy(progressFraction = fraction)
                        }
                    }
                )
                updateRecord(transferId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        progressFraction = 1f
                    )
                }
                statusBanner = "Sent ${fileItem.displayName}"
            } catch (e: Exception) {
                updateRecord(transferId) {
                    it.copy(
                        status = TransferStatus.FAILED,
                        errorMessage = e.message ?: "Send failed"
                    )
                }
                statusBanner = "Send failed: ${e.message ?: "connection error"}"
            } finally {
                isBusy = false
            }
        }
    }

    private fun updateRecord(id: String, transform: (TransferRecord) -> TransferRecord) {
        history = history.map { if (it.id == id) transform(it) else it }
    }
}
