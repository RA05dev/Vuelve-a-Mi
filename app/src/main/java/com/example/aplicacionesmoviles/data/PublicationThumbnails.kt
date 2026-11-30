package com.example.aplicacionesmoviles.data

import android.graphics.Bitmap
import android.util.LruCache
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Account-scoped, in-memory images shared by lists (400px) and detail/edit screens (up to 1600px). */
class PublicationThumbnails(
    private val repo: PublicationRepository = PublicationRepository(),
    private val maxSize: Int = 400,
) {
    private val images = object : LruCache<String, Bitmap>(if (maxSize > 400) 16 * 1024 else 8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val downloads = Semaphore(3)
    private var owner: String? = null
    fun clear() { images.evictAll(); owner = null }
    suspend fun get(path: String): Bitmap? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        if (owner != uid) { images.evictAll(); owner = uid }
        images.get(path)?.let { return it }
        return downloads.withPermit {
            images.get(path)?.let { return@withPermit it }
            val bytes = repo.photo(path)
            val bitmap = withContext(Dispatchers.Default) { PublicationImageProcessor.decode(bytes, maxSize) }
            if (uid != FirebaseAuth.getInstance().currentUser?.uid) return@withPermit null
            if (bitmap != null) images.put(path, bitmap)
            bitmap
        }
    }

    companion object {
        val shared = PublicationThumbnails()
        val sharedHd = PublicationThumbnails(maxSize = 1600)
        fun clearAll() {
            shared.clear()
            sharedHd.clear()
        }
    }
}
