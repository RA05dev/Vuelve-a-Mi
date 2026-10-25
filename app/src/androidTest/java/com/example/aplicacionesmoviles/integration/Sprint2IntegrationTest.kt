package com.example.aplicacionesmoviles.integration

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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


/** Integración remota real, solo mediante consentimiento explícito. No utiliza simulaciones (mocks) ni claves de administrador. */
@RunWith(AndroidJUnit4::class)
class Sprint2IntegrationTest {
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
    private val campaign = "qa-s2-" + UUID.randomUUID().toString()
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
        assumeTrue("Se requiere runRemoteIntegration=true: estos casos crean datos remotos temporales",
            InstrumentationRegistry.getArguments().getString("runRemoteIntegration") == "true")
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
            entry.accounts.register("QA Sprint2 $label", entry.email, entry.password)
        } finally {
            // Conserva el UID para limpieza aunque falle la actualización del nombre después del registro.
            entry.uid = auth.currentUser?.uid
        }
        entry.accounts.authorize()
        assertEquals("authenticated", auth.currentUser!!.getIdToken(true).await().claims["role"])
        entry.accounts.createProfile("QA Sprint2 $label", "")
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
                    Log.i("QA-S2", "Limpieza completada para UID temporal=${entry.uid}")
                }
            } catch (e: Exception) {
                // Registra identificadores para revisar la limpieza, nunca contraseñas, tokens o respuestas completas.
                failures += "UID=${entry.uid}, error=${e.javaClass.simpleName}"
                Log.e("QA-S2", "Limpieza pendiente: ${failures.last()}")
            } finally { entry.app.delete() }
        }
        assertTrue("Falló la limpieza de cuentas temporales: ${failures.joinToString()}", failures.isEmpty())
    }

    /** Obtiene catálogos reales y prepara datos únicos con fecha de Lima y prefijo de pruebas. */
    private suspend fun input(a: TestAccount, type: String): PublicationInput {
        val catalogs = a.publications.catalogs()
        assertTrue("Las categorías deben existir", catalogs.categories.isNotEmpty())
        assertTrue("Las estaciones deben existir", catalogs.stations.isNotEmpty())
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Lima")
        }.format(Date())
        return PublicationInput(UUID.randomUUID().toString(), type, "$campaign $type",
            "Registro temporal de integración, no corresponde a un objeto real.",
            catalogs.categories.first().id, catalogs.stations.first().id.toInt(), date)
    }

    /** Consulta un UUID y exige exactamente un registro visible para la cuenta indicada. */
    private suspend fun row(a: TestAccount, id: String): JSONObject {
        val rows = JSONArray(a.client.json("GET", "/rest/v1/publicaciones?id=eq.$id&select=*"))
        assertEquals("Debe existir exactamente una publicación para UUID=$id", 1, rows.length())
        return rows.getJSONObject(0)
    }

    /** Verifica estado, autor, campos y ruta de imagen contra la entrada enviada al servidor. */
    private suspend fun assertActive(a: TestAccount, value: PublicationInput): JSONObject {
        val record = row(a, value.id)
        assertEquals("ACTIVA", record.getString("estado"))
        assertEquals(a.uid, record.getString("autor_uid"))
        assertEquals(value.type, record.getString("tipo"))
        assertEquals(value.title, record.getString("titulo"))
        assertEquals(value.description, record.getString("descripcion"))
        assertEquals(value.categoryId, record.getString("categoria_id"))
        assertEquals(value.stationId, record.getInt("estacion_id"))
        assertEquals(value.date, record.getString("fecha_suceso"))
        assertEquals("${a.uid}/${value.id}/foto.jpg", record.getString("foto_path"))
        assertPhoto(a.publications.photo(record.getString("foto_path")))
        return record
    }

    /** Compara bytes subidos y descargados y comprueba que Android pueda decodificar el JPEG. */
    private fun assertPhoto(downloaded: ByteArray) {
        assertArrayEquals("La imagen almacenada debe coincidir con la imagen subida.", jpeg, downloaded)
        val bitmap = BitmapFactory.decodeByteArray(downloaded, 0, downloaded.size)
        assertNotNull("La imagen debe ser un archivo JPEG descodificable.", bitmap)
        bitmap!!.recycle()
    }

    // PRUEBA INTEGRACION I01 -  Identidad y perfil
    @Test fun I01_sprint1_firebaseIdentityAndProfile(): Unit = runBlocking {
        val a = account("a")
        val originalUid = a.uid
        a.accounts.logout()
        a.accounts.login(a.email, a.password)
        a.accounts.authorize()
        assertEquals(originalUid, a.auth.currentUser!!.uid)
        assertEquals("authenticated", a.auth.currentUser!!.getIdToken(true).await().claims["role"])
        val first = a.accounts.profile()
        assertNotNull(first)
        assertEquals("QA Sprint2 a", first!!.name)
        assertEquals(first, a.accounts.createProfile("QA Sprint2 a", ""))
        val rows = JSONArray(a.client.json("GET", "/rest/v1/perfiles?firebase_uid=eq.$originalUid&select=firebase_uid"))
        assertEquals(1, rows.length())
        assertEquals(originalUid, rows.getJSONObject(0).getString("firebase_uid"))
        Log.i("QA-S2", "I01 PASS identity and idempotent profile")
    }

    // PRUEBA INTEGRACION I02 - Publicación de pérdida con imagen
    /** Publica PERDIDO y verifica que los datos y el JPEG queden persistidos en Supabase. */
    @Test fun I02_sprint2_publicarPerdidaConFotografia(): Unit = runBlocking {
        val a = account("a")
        val value = input(a, "PERDIDO")
        a.publications.publish(value, jpeg)
        assertActive(a, value)
        Log.i("QA-S2", "I02 APROBADO publicación=${value.id}")
    }

    // PRUEBA INTEGRACION I03 - Publicación de hallazgo con imagen
    /** Publica ENCONTRADO y contrasta todos sus campos y fotografía descargada. */
    @Test fun I03_sprint2_publicarHallazgoConFotografia(): Unit = runBlocking {
        val a = account("a")
        val value = input(a, "ENCONTRADO")
        a.publications.publish(value, jpeg)
        assertActive(a, value)
        Log.i("QA-S2", "I03 APROBADO publicación=${value.id}")
    }

    // PRUEBA INTEGRACION I04 - Consulta desde otra cuenta
    /** A publica; B consulta Inicio y descarga la imagen con su propia sesión autenticada. */
    @Test fun I04_sprint2_consultarPublicacionDesdeOtraCuenta(): Unit = runBlocking {
        val a = account("a")
        val value = input(a, "PERDIDO")
        a.publications.publish(value, jpeg)
        val record = assertActive(a, value)
        val b = account("b")
        assertNotEquals(a.uid, b.uid)
        val visible = b.publications.recent().single { it.id == value.id }
        assertEquals(value.title, visible.title)
        assertEquals(value.type, visible.type)
        assertEquals(record.getString("foto_path"), visible.photoPath)
        assertPhoto(b.publications.photo(visible.photoPath))
        Log.i("QA-S2", "I04 APROBADO segunda cuenta consulta publicación=${value.id}")
    }

    // PRUEBA INTEGRACION I05 - Reintento idempotente
    /** Reanuda un borrador y repite el guardado; exige un solo UUID y la misma fecha de creación. */
    @Test fun I05_sprint2_reintentarBorradorSinDuplicados(): Unit = runBlocking {
        val a = account("a")
        val value = input(a, "PERDIDO")
        // Punto de interrupción preparado: el servidor tiene un borrador, sin foto ni activación.
        a.client.json("POST", "/rest/v1/publicaciones", JSONObject()
            .put("id", value.id).put("autor_uid", a.uid).put("tipo", value.type)
            .put("titulo", value.title).put("descripcion", value.description)
            .put("categoria_id", value.categoryId).put("estacion_id", value.stationId)
            .put("fecha_suceso", value.date))
        assertEquals("BORRADOR", row(a, value.id).getString("estado"))
        a.publications.publish(value, jpeg)
        val first = assertActive(a, value)
        a.publications.publish(value, jpeg)
        val second = assertActive(a, value)
        assertEquals(first.getString("created_at"), second.getString("created_at"))
        val all = JSONArray(a.client.json("GET", "/rest/v1/publicaciones?autor_uid=eq.${a.uid}&select=id"))
        assertEquals("El reintento no debe crear una segunda publicación", 1, all.length())
        assertEquals(value.id, all.getJSONObject(0).getString("id"))
        Log.i("QA-S2", "I05 APROBADO borrador reanudado y publicación única=${value.id}")
    }
}
