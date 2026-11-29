package com.example.core.firebase

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StorageService(
    private val context: Context
) {
    private val storage = Firebase.storage

    suspend fun uploadProductLookbookImage(
        imageUri: Uri,
        sellerUid: String
    ): Result<String> {
        return try {
            require(sellerUid.matches(SAFE_UID_REGEX)) {
                "ID penjual tidak valid untuk mengunggah foto."
            }
            val resolver = context.contentResolver
            val mimeType = resolver.getType(imageUri)?.lowercase()
            if (mimeType != null && mimeType !in ALLOWED_IMAGE_MIME_TYPES) {
                return Result.failure(
                    IllegalArgumentException("Format gambar harus JPG, PNG, atau WEBP.")
                )
            }
            val fileSizeBytes = queryFileSizeBytes(imageUri)
            if (fileSizeBytes != null && fileSizeBytes > MAX_IMAGE_BYTES) {
                return Result.failure(
                    IllegalArgumentException("Ukuran gambar maksimal 5 MB agar katalog tetap ringan.")
                )
            }
            val extension = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val fileName = "lookbook_${UUID.randomUUID().toString().replace("-", "").take(12)}.$extension"
            val ref = storage.reference
                .child("products")
                .child(sellerUid)
                .child(fileName)
            ref.putFile(imageUri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Storage upload failed: ${e.message}", e)
            Result.failure(
                IllegalStateException(
                    "Unggah ke Firebase Storage gagal (${e.localizedMessage ?: "cek konfigurasi Storage Rules di Firebase Console"}). " +
                        "Anda tetap dapat menggunakan URL gambar HTTPS atau galeri kurasi bawaan.",
                    e
                )
            )
        }
    }

    private fun queryFileSizeBytes(uri: Uri): Long? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIdx >= 0 && cursor.moveToFirst() && !cursor.isNull(sizeIdx)) {
                cursor.getLong(sizeIdx)
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val TAG = "StorageService"
        const val MAX_IMAGE_BYTES = 5L * 1024L * 1024L
        val SAFE_UID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        val ALLOWED_IMAGE_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    }
}
