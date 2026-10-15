package com.example.aplicacionesmoviles.data

import com.example.aplicacionesmoviles.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class SupabaseException(val status: Int) : Exception()

/** Firebase supplies the identity; only the publishable Supabase key is shipped in Android. */
class SupabaseClient(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {
    val uid get() = auth.currentUser?.uid ?: error("No session")
    suspend fun json(method: String, path: String, body: JSONObject? = null): String =
        request(method, path, body?.toString()?.toByteArray(Charsets.UTF_8), "application/json").toString(Charsets.UTF_8)

    suspend fun request(method: String, path: String, body: ByteArray? = null, contentType: String = "application/json", upsert: Boolean = false): ByteArray = withContext(Dispatchers.IO) {
        require(path.startsWith("/rest/v1/") || path.startsWith("/storage/v1/"))
        check(BuildConfig.SUPABASE_URL.startsWith("https://"))
        val user = auth.currentUser ?: error("No session")
        val token = user.getIdToken(false).await().token ?: error("No token")
        val connection = URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            if (upsert) connection.setRequestProperty("x-upsert", "true")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            if (status !in 200..299) throw SupabaseException(status)
            connection.inputStream.use { it.readBytes() }
        } finally { connection.disconnect() }
    }
}
