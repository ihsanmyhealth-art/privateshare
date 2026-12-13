package com.example.easyshareclone.model

import android.net.Uri

enum class TransferDirection {
    SENT,
    RECEIVED
}

enum class TransferStatus {
    PENDING,
    TRANSFERRING,
    COMPLETED,
    FAILED
}

data class PickedFileItem(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String
)

data class TransferRecord(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val direction: TransferDirection,
    val status: TransferStatus,
    val progressFraction: Float = 0f,
    val peerName: String = "Nearby Device",
    val savedLocation: String? = null,
    val errorMessage: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class DiscoveredPeer(
    val deviceName: String,
    val deviceAddress: String,
    val statusText: String
)
