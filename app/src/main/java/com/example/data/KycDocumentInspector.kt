package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.IncomeProofDocType
import com.example.domain.IncomeProofDocument
import com.example.domain.KycValidationEngine
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zero-permission Android ContentResolver inspector for income proof documents selected via
 * ActivityResultContracts.OpenDocument (SAF) or ActivityResultContracts.PickVisualMedia (Photo Picker).
 * Streams file bytes to compute a genuine SHA-256 integrity hash and validates file size (<= 10 MB).
 */
object KycDocumentInspector {

    suspend fun inspectSelectedUri(
        context: Context,
        uri: Uri,
        docType: IncomeProofDocType,
        referenceNumber: String
    ): Result<IncomeProofDocument> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = "${docType.code.lowercase()}_document"
            var reportedSize = -1L

            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        val queried = cursor.getString(nameIdx)
                        if (!queried.isNullOrBlank()) displayName = queried
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            if (reportedSize > KycValidationEngine.MAX_DOCUMENT_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("Document exceeds 10 MB limit (${KycValidationEngine.formatFileSize(reportedSize)}).")
                )
            }

            val mimeType = (resolver.getType(uri) ?: "application/octet-stream").take(80)
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > KycValidationEngine.MAX_DOCUMENT_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Document exceeds 10 MB limit.")
                        )
                    }
                    digest.update(buffer, 0, read)
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Unable to read the selected document stream.")
            )

            val sha256Hex = digest.digest().joinToString("") { "%02x".format(it) }
            val finalSize = if (totalBytes > 0L) totalBytes else reportedSize.coerceAtLeast(0L)
            val cleanRef = referenceNumber.trim().take(64).ifBlank {
                "DOC-${UUID.randomUUID().toString().take(8).uppercase()}"
            }
            val docId = "KYCDOC_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"

            Result.success(
                IncomeProofDocument(
                    docId = docId,
                    docType = docType.code,
                    fileName = displayName.trim().take(140),
                    mimeType = mimeType,
                    fileSizeBytes = finalSize,
                    sha256Digest = sha256Hex,
                    referenceNumber = cleanRef,
                    verifiedStatus = "ATTACHED",
                    uploadedAtEpochMs = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
