package com.example.easyshareclone.transfer

import android.content.Context
import com.example.easyshareclone.model.PickedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Simple framing protocol over local TCP socket (Wi-Fi Direct group owner or same local Wi-Fi):
 * 1. UTF file name
 * 2. Long file size in bytes
 * 3. Raw file bytes
 */
object LocalSocketTransferEngine {

    suspend fun sendFile(
        context: Context,
        hostIp: String,
        port: Int = FileStorageHelper.TRANSFER_PORT,
        fileItem: PickedFileItem,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val rawInput = context.contentResolver.openInputStream(fileItem.uri)
            ?: throw IOException("Unable to open selected file: ${fileItem.displayName}")

        Socket().use { socket ->
            socket.connect(InetSocketAddress(hostIp, port), 10_000)
            socket.soTimeout = 30_000

            BufferedInputStream(rawInput).use { bis ->
                DataOutputStream(BufferedOutputStream(socket.getOutputStream())).use { dos ->
                    dos.writeUTF(fileItem.displayName)
                    dos.writeLong(fileItem.sizeBytes)

                    val buffer = ByteArray(64 * 1024)
                    var sentBytes = 0L
                    var lastFraction = -1f

                    while (true) {
                        val read = bis.read(buffer)
                        if (read <= 0) break
                        dos.write(buffer, 0, read)
                        sentBytes += read

                        if (fileItem.sizeBytes > 0L) {
                            val fraction = (sentBytes.toFloat() / fileItem.sizeBytes.toFloat()).coerceIn(0f, 1f)
                            if (kotlin.math.abs(fraction - lastFraction) >= 0.01f || fraction >= 1f) {
                                lastFraction = fraction
                                onProgress(fraction)
                            }
                        }
                    }
                    dos.flush()
                    onProgress(1f)
                }
            }
        }
    }

    suspend fun receiveSingleFile(
        context: Context,
        port: Int = FileStorageHelper.TRANSFER_PORT,
        onFileHeader: (fileName: String, fileSize: Long) -> Unit,
        onProgress: (Float) -> Unit
    ): String = withContext(Dispatchers.IO) {
        ServerSocket().use { serverSocket ->
            serverSocket.reuseAddress = true
            serverSocket.bind(InetSocketAddress(port))
            serverSocket.soTimeout = 120_000

            serverSocket.accept().use { clientSocket ->
                clientSocket.soTimeout = 30_000
                val dis = DataInputStream(BufferedInputStream(clientSocket.getInputStream()))
                val fileName = dis.readUTF()
                val fileSize = dis.readLong()

                onFileHeader(fileName, fileSize)

                FileStorageHelper.saveIncomingStream(
                    context = context,
                    fileName = fileName,
                    expectedSize = fileSize,
                    inputStream = dis,
                    onProgress = onProgress
                )
            }
        }
    }
}
