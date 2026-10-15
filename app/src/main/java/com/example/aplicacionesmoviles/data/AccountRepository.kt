package com.example.aplicacionesmoviles.data

import com.example.aplicacionesmoviles.BuildConfig
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AccountProfile(val name: String, val phone: String)

class DeletionPendingException : Exception()

class ProfileAccessException(val status: Int) : Exception()

class AccountRepository(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {
    val verified get() = auth.currentUser?.isEmailVerified == true
    val signedIn get() = auth.currentUser != null
    val email get() = auth.currentUser?.email.orEmpty()
    val suggestedName get() = auth.currentUser?.displayName.orEmpty()

    suspend fun register(name: String, email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password).await()
        auth.currentUser!!.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build()).await()
    }
    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password).await()
    }
    suspend fun sendVerification() {
        val user = auth.currentUser ?: error("No session")
        auth.setLanguageCode("es")
        user.sendEmailVerification().await()
    }
    suspend fun refreshVerified(): Boolean {
        val user = auth.currentUser ?: error("No session")
        user.reload().await()
        user.getIdToken(true).await()
        check(auth.currentUser?.uid == user.uid)
        return auth.currentUser?.isEmailVerified == true
    }
    suspend fun recover(email: String) { auth.setLanguageCode("es"); auth.sendPasswordResetEmail(email).await() }
    fun logout() { auth.signOut() }

    suspend fun authorize() {
        val user = auth.currentUser ?: error("No session")
        val token = user.getIdToken(false).await().token ?: error("No token")
        request("POST", "/functions/v1/firebase-access", token, JSONObject())
        user.getIdToken(true).await()
        val fresh = user.getIdToken(false).await().token!!
        if (JSONObject(request("GET", "/functions/v1/delete-account", fresh)).optBoolean("pending")) throw DeletionPendingException()
    }

    suspend fun changePassword(current: String, replacement: String) {
        val user = auth.currentUser ?: error("No session")
        user.reauthenticate(EmailAuthProvider.getCredential(email, current)).await()
        user.updatePassword(replacement).await()
    }
    suspend fun deleteAccount(password: String) {
        val user = auth.currentUser ?: error("No session")
        user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
        val token = user.getIdToken(true).await().token!!
        request("POST", "/functions/v1/delete-account", token, JSONObject())
        auth.signOut()
    }
    suspend fun avatar(bytes: ByteArray? = null): ByteArray? {
        val (uid, token) = identity()
        return withContext(Dispatchers.IO) {
            val conn = URL(BuildConfig.SUPABASE_URL + "/storage/v1/object/" +
                (if (bytes == null) "authenticated/" else "") + "avatars/$uid/avatar.jpg").openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000; conn.readTimeout = 15000; conn.instanceFollowRedirects = false
                conn.setRequestProperty("Authorization", "Bearer $token")
                conn.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
                if (bytes != null) {
                    require(bytes.size <= 1048576)
                    conn.requestMethod = "POST"; conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "image/jpeg")
                    conn.setRequestProperty("x-upsert", "true")
                    conn.outputStream.use { it.write(bytes) }
                }
                val status = conn.responseCode
                if (status !in 200..299) {
                    val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (bytes == null && (status == 404 || (status == 400 && runCatching { JSONObject(body).optString("statusCode") == "404" }.getOrDefault(false)))) return@withContext null
                    throw ProfileAccessException(status)
                }
                if (bytes != null) bytes else conn.inputStream.use { it.readBytes() }
            } finally { conn.disconnect() }
        }
    }

    private suspend fun identity(): Pair<String, String> {
        val user = auth.currentUser ?: error("No session")
        return user.uid to (user.getIdToken(false).await().token ?: error("No token"))
    }
    suspend fun profile(): AccountProfile? {
        val (uid, token) = identity()
        val rows = JSONArray(request("GET", "/rest/v1/perfiles?firebase_uid=eq.${URLEncoder.encode(uid, "UTF-8")}&select=nombre,telefono", token))
        return if (rows.length() == 0) null else AccountProfile(rows.getJSONObject(0).getString("nombre"), rows.getJSONObject(0).optString("telefono", ""))
    }
    suspend fun createProfile(name: String, phone: String): AccountProfile {
        val (uid, token) = identity()
        try {
            request("POST", "/rest/v1/perfiles", token, JSONObject().put("firebase_uid", uid).put("nombre", name).put("telefono", phone))
        } catch (e: ProfileAccessException) {
            if (e.status != 409) throw e
            // A previous response may have been lost: read the existing profile.
        }
        return profile() ?: throw ProfileAccessException(503)
    }
    suspend fun rename(name: String, phone: String): AccountProfile {
        val (uid, token) = identity()
        request("PATCH", "/rest/v1/perfiles?firebase_uid=eq.${URLEncoder.encode(uid, "UTF-8")}", token, JSONObject().put("nombre", name).put("telefono", phone))
        return profile() ?: throw ProfileAccessException(503)
    }

    private suspend fun request(method: String, path: String, token: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        check(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_KEY.isNotBlank())
        val connection = URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            if (status !in 200..299) throw ProfileAccessException(status)
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }
}
