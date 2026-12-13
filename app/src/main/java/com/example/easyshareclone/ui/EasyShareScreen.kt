package com.example.easyshareclone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.easyshareclone.model.DiscoveredPeer
import com.example.easyshareclone.model.PickedFileItem
import com.example.easyshareclone.model.TransferDirection
import com.example.easyshareclone.model.TransferRecord
import com.example.easyshareclone.model.TransferStatus
import com.example.easyshareclone.transfer.FileStorageHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EasyShareScreen(
    statusBanner: String,
    groupOwnerIp: String?,
    targetHostIp: String,
    onTargetHostIpChange: (String) -> Unit,
    selectedFile: PickedFileItem?,
    peers: List<DiscoveredPeer>,
    history: List<TransferRecord>,
    isBusy: Boolean,
    onRequestPermissionsAndScan: () -> Unit,
    onPrepareReceiver: () -> Unit,
    onPickFile: () -> Unit,
    onConnectPeer: (String) -> Unit,
    onSendFile: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("EasyShare Local", fontWeight = FontWeight.Bold)
                        Text(
                            text = statusBanner,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Send, contentDescription = "Transfer") },
                    label = { Text("Transfer") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = "History") },
                    label = { Text("History (${history.size})") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> TransferTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                groupOwnerIp = groupOwnerIp,
                targetHostIp = targetHostIp,
                onTargetHostIpChange = onTargetHostIpChange,
                selectedFile = selectedFile,
                peers = peers,
                history = history,
                isBusy = isBusy,
                onRequestPermissionsAndScan = onRequestPermissionsAndScan,
                onPrepareReceiver = onPrepareReceiver,
                onPickFile = onPickFile,
                onConnectPeer = onConnectPeer,
                onSendFile = onSendFile
            )

            else -> HistoryTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                history = history
            )
        }
    }
}

@Composable
private fun TransferTab(
    modifier: Modifier,
    groupOwnerIp: String?,
    targetHostIp: String,
    onTargetHostIpChange: (String) -> Unit,
    selectedFile: PickedFileItem?,
    peers: List<DiscoveredPeer>,
    history: List<TransferRecord>,
    isBusy: Boolean,
    onRequestPermissionsAndScan: () -> Unit,
    onPrepareReceiver: () -> Unit,
    onPickFile: () -> Unit,
    onConnectPeer: (String) -> Unit,
    onSendFile: () -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "1. Local Peer Link (Wi-Fi Direct / LAN)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRequestPermissionsAndScan,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan Peers")
                        }
                        OutlinedButton(
                            onClick = onPrepareReceiver,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Receive Mode")
                        }
                    }

                    if (!groupOwnerIp.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Group Owner IP: $groupOwnerIp:${FileStorageHelper.TRANSFER_PORT}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = targetHostIp,
                        onValueChange = onTargetHostIpChange,
                        label = { Text("Receiver IP (auto-filled on Wi-Fi P2P or enter LAN IP)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (peers.isNotEmpty()) {
            item {
                Text(
                    "Nearby Wi-Fi Direct Devices",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(peers, key = { it.deviceAddress }) { peer ->
                Card {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Devices, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.deviceName, fontWeight = FontWeight.Medium)
                            Text(
                                "${peer.deviceAddress} • ${peer.statusText}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { onConnectPeer(peer.deviceAddress) },
                            label = { Text("Connect") }
                        )
                    }
                }
            }
        }

        item {
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "2. Choose & Send File",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onPickFile,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (selectedFile != null) "Change File (${selectedFile.displayName})"
                            else "Select File (Photo, Video, Doc, APK)"
                        )
                    }

                    if (selectedFile != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${selectedFile.displayName} (${FileStorageHelper.formatBytes(selectedFile.sizeBytes)})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onSendFile,
                            enabled = !isBusy && targetHostIp.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Send Over Local Socket")
                        }
                    }
                }
            }
        }

        val activeTransfers = history.filter { it.status == TransferStatus.TRANSFERRING }
        if (activeTransfers.isNotEmpty()) {
            item {
                Text(
                    "Active Transfers",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(activeTransfers, key = { it.id }) { record ->
                TransferRecordCard(record)
            }
        }
    }
}

@Composable
private fun HistoryTab(
    modifier: Modifier,
    history: List<TransferRecord>
) {
    if (history.isEmpty()) {
        Column(
            modifier = modifier.padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No file transfers yet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Sent and received files over local Wi-Fi / Wi-Fi Direct appear here.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(history, key = { it.id }) { record ->
            TransferRecordCard(record)
        }
    }
}

@Composable
private fun TransferRecordCard(record: TransferRecord) {
    Card {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (record.direction == TransferDirection.SENT) {
                        Icons.Default.ArrowUpward
                    } else {
                        Icons.Default.ArrowDownward
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = record.fileName,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = FileStorageHelper.formatBytes(record.sizeBytes),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(6.dp))

            if (record.status == TransferStatus.TRANSFERRING) {
                LinearProgressIndicator(
                    progress = { record.progressFraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Transferring... ${(record.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                val summary = when (record.status) {
                    TransferStatus.COMPLETED -> record.savedLocation?.let { "Saved to: $it" } ?: "Completed"
                    TransferStatus.FAILED -> "Failed: ${record.errorMessage ?: "Transfer error"}"
                    else -> record.status.name
                }
                Text(summary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
