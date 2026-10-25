package com.example.aplicacionesmoviles.security

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacionesmoviles.BuildConfig
import com.example.aplicacionesmoviles.data.AccountRepository
import com.example.aplicacionesmoviles.data.PublicationInput
import com.example.aplicacionesmoviles.data.PublicationRepository
import com.example.aplicacionesmoviles.data.SupabaseClient
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


/** Seguridad remota con identidades temporales propias. No usa claves administrativas ni modifica políticas. */
@RunWith(AndroidJUnit4::class)
class Sprint2SecurityTest {
    /** Sesión Firebase independiente y credenciales temporales usadas solo por esta ejecución. */
    private data class TestAccount(
        val app: FirebaseApp,
        val auth: FirebaseAuth,
        val accounts: AccountRepository,
        val email: String,
        val password: String,
        var uid: String? = null,
    ) {
        val client get() = SupabaseClient(auth)
        val publications get() = PublicationRepository(client)
    }
    private val ownedAccounts = mutableListOf<TestAccount>()
    private val campaign = "qa-seg-" + UUID.randomUUID().toString()
    // Genera un JPEG real de 32 × 32 píxeles sin información personal.
    private val jpeg: ByteArray by lazy {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.GREEN)
            ByteArrayOutputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it))
                it.toByteArray()
            }
        } finally { bitmap.recycle() }
    }

    /** Omite los casos si no se habilitó explícitamente la creación de datos remotos. */
    @Before fun requireRemoteOptIn() {
        assumeTrue("Se requiere runRemoteSecurity=true: estos casos crean datos remotos temporales",
            InstrumentationRegistry.getArguments().getString("runRemoteSecurity") == "true")
        check(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_KEY.isNotBlank()) {
            "Falta configurar el entorno cliente de Supabase"
        }
    }

    /** Registra, autoriza y crea el perfil temporal; no usa la sesión habitual de la aplicación. */
    private suspend fun account(label: String): TestAccount {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val defaultApp = FirebaseApp.getInstance()
        val app = FirebaseApp.initializeApp(context, defaultApp.options, "$campaign-$label")
        val auth = FirebaseAuth.getInstance(app)
        val entry = TestAccount(app, auth, AccountRepository(auth),
            "$campaign-$label@example.com", "Qa2!" + UUID.randomUUID().toString())
        ownedAccounts += entry
        try {
            entry.accounts.register("QA Seguridad $label", entry.email, entry.password)
        } finally {
            // Conserva el UID para limpieza aunque falle la actualización del nombre después del registro.
            entry.uid = auth.currentUser?.uid
        }
        entry.accounts.authorize()
        assertEquals("authenticated", auth.currentUser!!.getIdToken(true).await().claims["role"])
        entry.accounts.createProfile("QA Seguridad $label", "")
        return entry
    }

    /** Elimina solo las cuentas creadas por este caso; una limpieza fallida también se informa. */
    @After fun cleanOnlyOwnedAccounts(): Unit = runBlocking {
        val failures = mutableListOf<String>()
        for (entry in ownedAccounts.asReversed()) {
            try {
                if (entry.uid != null) {
                    check(entry.auth.currentUser?.uid == entry.uid && entry.auth.currentUser?.email == entry.email)
                    entry.accounts.deleteAccount(entry.password)
                    assertNull(entry.auth.currentUser)
                    Log.i("QA-SEG", "Limpieza completada para UID temporal=${entry.uid}")
                }
            } catch (e: Exception) {
                // Registra identificadores para revisar la limpieza, nunca contraseñas, tokens o respuestas completas.
                failures += "UID=${entry.uid}, error=${e.javaClass.simpleName}"
                Log.e("QA-SEG", "Limpieza pendiente: ${failures.last()}")
            } finally { entry.app.delete() }
        }
        assertTrue("Falló la limpieza de cuentas temporales: ${failures.joinToString()}", failures.isEmpty())
    }

    private data class Response(val status: Int, val bytes: ByteArray) {
        fun text() = bytes.toString(Charsets.UTF_8)
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Response

            if (status != other.status) return false
            if (!bytes.contentEquals(other.bytes)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = status
            result = 31 * result + bytes.contentHashCode()
            return result
        }
    }

    /** Permite omitir Authorization para SEG02 y conservar el código HTTP sin revelar tokens.
     * Un fallo de red lanza excepción: nunca cuenta como autorización correctamente denegada. */
    private suspend fun http(a: TestAccount?, method: String, path: String,
        body: ByteArray? = null, contentType: String = "application/json", upsert: Boolean = false): Response {
        require(path.startsWith("/rest/v1/") || path.startsWith("/storage/v1/"))
        val token = a?.auth?.currentUser?.getIdToken(false)?.await()?.token
        check(a == null || !token.isNullOrBlank())
        return withContext(Dispatchers.IO) {
            val connection = URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
                if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
                if (path.startsWith("/rest/v1/")) connection.setRequestProperty("Prefer", "return=representation")
                if (upsert) connection.setRequestProperty("x-upsert", "true")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", contentType)
                    connection.outputStream.use { it.write(body) }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                Response(status, stream?.use { it.readBytes() } ?: byteArrayOf())
            } finally { connection.disconnect() }
        }
    }

    private fun JSONObject.bytes() = toString().toByteArray(Charsets.UTF_8)
    private fun publications(id: String) = "/rest/v1/publicaciones?id=eq.$id&select=*"
    private fun photo(a: TestAccount, id: String, read: Boolean) =
        "/storage/v1/object/${if (read) "authenticated/" else ""}publicaciones/${a.uid}/$id/foto.jpg"

    /** Datos válidos: los rechazos deben deberse al control probado y no a campos incompletos. */
    private suspend fun fields(a: TestAccount, id: String): JSONObject {
        val catalogs = a.publications.catalogs()
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Lima")
        }.format(Date())
        return JSONObject().put("id", id).put("autor_uid", a.uid).put("tipo", "PERDIDO")
            .put("titulo", "$campaign objeto ficticio")
            .put("descripcion", "Datos ficticios de una evaluación académica de seguridad.")
            .put("categoria_id", catalogs.categories.first().id)
            .put("estacion_id", catalogs.stations.first().id.toInt()).put("fecha_suceso", date)
    }

    private fun success(label: String, response: Response) {
        assertTrue("$label: se esperaba éxito, HTTP=${response.status}", response.status in 200..299)
    }

    /** RLS puede ocultar filas con HTTP 200 y []; no se acepta un error genérico como prueba. */
    private fun hidden(label: String, response: Response) {
        val denied = response.status in listOf(401, 403) ||
            (response.status == 200 && JSONArray(response.text()).length() == 0)
        assertTrue("$label: se expusieron datos o hubo una respuesta no concluyente, HTTP=${response.status}", denied)
        Log.i("QA-SEG", "$label: sin filas expuestas, HTTP=${response.status}")
    }

    /** Storage puede ocultar el objeto como inexistente, incluso envolviendo 404 en HTTP 400. */
    private fun deniedPhoto(label: String, response: Response) {
        val wrapped = if (response.status == 400) runCatching {
            JSONObject(response.text()).optString("statusCode").toIntOrNull() in listOf(401, 403, 404)
        }.getOrDefault(false) else false
        assertTrue("$label: descarga/escritura no denegada de forma reconocida, HTTP=${response.status}",
            response.status in listOf(401, 403, 404) || wrapped)
        Log.i("QA-SEG", "$label: operación denegada, HTTP=${response.status}")
    }

    /** Acepta PATCH filtrado por RLS sin filas afectadas; la lectura del propietario comprueba el efecto. */
    private fun deniedUpdate(label: String, response: Response) {
        val empty = response.status == 204 ||
            (response.status == 200 && JSONArray(response.text()).length() == 0)
        assertTrue("$label: actualización no denegada, HTTP=${response.status}",
            response.status in listOf(401, 403) || empty)
        Log.i("QA-SEG", "$label: sin filas actualizadas, HTTP=${response.status}")
    }

    private suspend fun row(a: TestAccount, path: String): JSONObject {
        val response = http(a, "GET", path)
        success("Consulta de control del propietario", response)
        val rows = JSONArray(response.text())
        assertEquals("El propietario debe ver exactamente un registro", 1, rows.length())
        return rows.getJSONObject(0)
    }

    /** Compara todos los campos de la fila, incluidos estado, autor y marcas de actualización. */
    private fun unchanged(before: JSONObject, after: JSONObject) {
        assertEquals("No deben agregarse ni quitarse campos", before.length(), after.length())
        for (key in before.keys()) assertEquals("Se modificó el campo $key", before.get(key), after.get(key))
    }

    /** Ejecuta todas las comprobaciones del caso y falla si cualquiera incumple el criterio. */
    private suspend fun checks(block: suspend ((String, () -> Unit) -> Unit) -> Unit) {
        val failures = mutableListOf<String>()
        block { label, assertion ->
            try { assertion() } catch (_: AssertionError) { failures += label }
        }
        assertTrue("Controles incumplidos: ${failures.joinToString()}", failures.isEmpty())
    }

    /** SEG01 / Sprint 1: A no lee ni altera el perfil privado de B; B conserva todos sus campos. */
    @Test fun SEG01_sprint1_aislarPerfilPrivado(): Unit = runBlocking {
        val a = account("a"); val b = account("b")
        val path = "/rest/v1/perfiles?firebase_uid=eq.${b.uid}&select=*"
        val before = row(b, path)
        // Control positivo: el propietario puede actualizar los mismos campos con esta ruta.
        success("Actualización propia", http(b, "PATCH", path, JSONObject()
            .put("nombre", before.getString("nombre")).put("telefono", before.optString("telefono", "")).bytes()))
        val baseline = row(b, path)
        val read = http(a, "GET", path)
        val edit = http(a, "PATCH", path, JSONObject().put("nombre", "QA cambio ajeno prohibido").bytes())
        val after = row(b, path)
        checks { verify ->
            verify("lectura del perfil") { hidden("SEG01 lectura ajena", read) }
            verify("edición del perfil") { deniedUpdate("SEG01 edición ajena", edit) }
            verify("integridad del perfil") { unchanged(baseline, after) }
        }
        Log.i("QA-SEG", "SEG01 APROBADO")
    }

    /** SEG02: contrasta exactamente las mismas rutas con sesión y sin Authorization. */
    @Test fun SEG02_sprint2_denegarAccesoAnonimo(): Unit = runBlocking {
        val a = account("a"); val id = UUID.randomUUID().toString()
        val f = fields(a, id)
        a.publications.publish(PublicationInput(id, "PERDIDO", f.getString("titulo"),
            f.getString("descripcion"), f.getString("categoria_id"), f.getInt("estacion_id"),
            f.getString("fecha_suceso")), jpeg)
        assertEquals("ACTIVA", row(a, publications(id)).getString("estado"))
        val authorizedPhoto = http(a, "GET", photo(a, id, true))
        success("Lectura autorizada de fotografía", authorizedPhoto)
        assertArrayEquals(jpeg, authorizedPhoto.bytes)
        val read = http(null, "GET", publications(id))
        val image = http(null, "GET", photo(a, id, true))
        checks { verify ->
            verify("publicación sin sesión") { hidden("SEG02 publicación anónima", read) }
            verify("fotografía sin sesión") { deniedPhoto("SEG02 fotografía anónima", image) }
        }
        Log.i("QA-SEG", "SEG02 APROBADO")
    }

    /** SEG03: A intenta atribuir a B un borrador válido; se consulta después con ambas cuentas. */
    @Test fun SEG03_sprint2_impedirSuplantacionDeAutor(): Unit = runBlocking {
        val a = account("a"); val b = account("b")
        val control = UUID.randomUUID().toString()
        success("Alta propia válida", http(a, "POST", "/rest/v1/publicaciones", fields(a, control).bytes()))
        assertEquals(a.uid, row(a, publications(control)).getString("autor_uid"))
        val id = UUID.randomUUID().toString()
        val response = http(a, "POST", "/rest/v1/publicaciones", fields(a, id).put("autor_uid", b.uid).bytes())
        val seenA = http(a, "GET", publications(id)); val seenB = http(b, "GET", publications(id))
        success("Consulta A tras intento", seenA); success("Consulta B tras intento", seenB)
        checks { verify ->
            // La política del repositorio actual rechaza la suplantación, no reescribe el autor.
            verify("rechazo de suplantación") {
                assertTrue("Se esperaba rechazo por permisos", response.status in listOf(401, 403))
            }
            verify("ausencia de alta para A") { assertEquals(0, JSONArray(seenA.text()).length()) }
            verify("ausencia de alta atribuida a B") { assertEquals(0, JSONArray(seenB.text()).length()) }
        }
        Log.i("QA-SEG", "SEG03 APROBADO, HTTP=${response.status}")
    }

    /** SEG04: protege lectura, modificación y fotografía del borrador de B frente a A. */
    @Test fun SEG04_sprint2_protegerBorradorYFotografiaAjenos(): Unit = runBlocking {
        val a = account("a"); val b = account("b"); val id = UUID.randomUUID().toString()
        success("Crear borrador B", http(b, "POST", "/rest/v1/publicaciones", fields(b, id).bytes()))
        success("Subir foto B", http(b, "POST", photo(b, id, false), jpeg, "image/jpeg", true))
        // Controles positivos de edición y sobrescritura por el propietario.
        success("Editar borrador propio", http(b, "PATCH", publications(id), JSONObject().put("titulo", "QA borrador privado").bytes()))
        success("Sobrescribir foto propia", http(b, "POST", photo(b, id, false), jpeg, "image/jpeg", true))
        val before = row(b, publications(id))
        assertEquals("BORRADOR", before.getString("estado"))
        val originalPhoto = http(b, "GET", photo(b, id, true))
        success("Leer foto propia", originalPhoto); assertArrayEquals(jpeg, originalPhoto.bytes)
        val read = http(a, "GET", publications(id))
        val edit = http(a, "PATCH", publications(id), JSONObject().put("titulo", "QA modificación prohibida").bytes())
        val image = http(a, "GET", photo(b, id, true))
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val replacement = try {
            bitmap.eraseColor(Color.RED)
            ByteArrayOutputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)); it.toByteArray() }
        } finally { bitmap.recycle() }
        assertFalse("La imagen de ataque debe ser distinta", jpeg.contentEquals(replacement))
        val overwrite = http(a, "POST", photo(b, id, false), replacement, "image/jpeg", true)
        val after = row(b, publications(id))
        val finalPhoto = http(b, "GET", photo(b, id, true))
        success("Control final foto del propietario", finalPhoto)
        checks { verify ->
            verify("lectura de borrador") { hidden("SEG04 lectura ajena", read) }
            verify("edición de borrador") { deniedUpdate("SEG04 edición ajena", edit) }
            verify("lectura de imagen") { deniedPhoto("SEG04 imagen ajena", image) }
            verify("sobrescritura de imagen") { deniedPhoto("SEG04 sobrescritura ajena", overwrite) }
            verify("integridad de todos los campos") { unchanged(before, after) }
            verify("integridad de imagen") { assertArrayEquals(originalPhoto.bytes, finalPhoto.bytes) }
        }
        Log.i("QA-SEG", "SEG04 APROBADO")
    }

    /** SEG05: el mismo PATCH falla sin fotografía y funciona después de subirla.
     * Esto distingue la regla de negocio de una indisponibilidad o permiso general de escritura. */
    @Test fun SEG05_sprint2_impedirActivacionSinFotografia(): Unit = runBlocking {
        val a = account("a"); val id = UUID.randomUUID().toString()
        success("Crear borrador", http(a, "POST", "/rest/v1/publicaciones", fields(a, id).bytes()))
        val before = row(a, publications(id))
        assertEquals("BORRADOR", before.getString("estado"))
        deniedPhoto("SEG05 foto aún inexistente", http(a, "GET", photo(a, id, true)))
        val patch = JSONObject().put("estado", "ACTIVA").bytes()
        val response = http(a, "PATCH", publications(id), patch)
        val after = row(a, publications(id))
        checks { verify ->
            verify("rechazo explícito por fotografía") {
                assertEquals(400, response.status)
                val error = JSONObject(response.text())
                assertEquals("P0001", error.optString("code"))
                assertTrue(error.optString("message").contains("Falta subir la fotografia", ignoreCase = true))
            }
            verify("borrador sin cambios") { unchanged(before, after) }
        }
        success("Subir foto para control positivo", http(a, "POST", photo(a, id, false), jpeg, "image/jpeg", true))
        success("Activar después de subir fotografía", http(a, "PATCH", publications(id), patch))
        assertEquals("ACTIVA", row(a, publications(id)).getString("estado"))
        Log.i("QA-SEG", "SEG05 APROBADO, rechazo inicial HTTP=${response.status}")
    }
}
