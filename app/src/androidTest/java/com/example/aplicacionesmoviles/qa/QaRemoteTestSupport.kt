package com.example.aplicacionesmoviles.qa

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacionesmoviles.BuildConfig
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

/** Infraestructura común de QA. Crea solo cuentas y datos temporales identificables. */
abstract class QaRemoteTestSupport {
    protected data class QaAccount(
        val app: FirebaseApp,
        val auth: FirebaseAuth,
        val accounts: AccountRepository,
        val email: String,
        val password: String,
        var uid: String? = null,
    ) {
        val client get() = SupabaseClient(auth)
        val publications get() = PublicationRepository(client)
        val reports get() = ReportsRepository(client)
        val search get() = SearchRepository(client)
        val messaging get() = MessagingRepository(client)
    }

    protected data class HttpResult(val status: Int, val body: String)
    protected val campaign = "qa-s3-s6-${UUID.randomUUID()}"
    private val owned = mutableListOf<QaAccount>()

    protected val jpeg: ByteArray by lazy {
        val bitmap = Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.rgb(49,184,75))
            ByteArrayOutputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG,85,it)); it.toByteArray() }
        } finally { bitmap.recycle() }
    }

    @Before fun requireRemoteQa() {
        assumeTrue("Ejecuta con runRemoteQa=true: la suite crea cuentas y datos temporales",
            InstrumentationRegistry.getArguments().getString("runRemoteQa") == "true")
        check(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_KEY.isNotBlank())
    }

    protected suspend fun account(label: String): QaAccount {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = FirebaseApp.initializeApp(context,FirebaseApp.getInstance().options,"$campaign-$label")
        val auth = FirebaseAuth.getInstance(app)
        val entry = QaAccount(app,auth,AccountRepository(auth),"$campaign-$label@example.com","Qa6!${UUID.randomUUID()}")
        owned += entry
        try { entry.accounts.register("QA $label",entry.email,entry.password) }
        finally { entry.uid = auth.currentUser?.uid }
        entry.accounts.authorize()
        entry.accounts.createProfile("QA $label","")
        assertNotNull(entry.uid)
        return entry
    }

    protected fun date(offsetDays: Int = 0): String = Calendar.getInstance(TimeZone.getTimeZone("America/Lima")).run {
        add(Calendar.DAY_OF_MONTH,offsetDays)
        SimpleDateFormat("yyyy-MM-dd",Locale.US).apply { timeZone = TimeZone.getTimeZone("America/Lima") }.format(time)
    }

    protected suspend fun input(
        account: QaAccount,
        type: String,
        title: String = "$campaign $type",
        category: String? = null,
        station: Int? = null,
        eventDate: String = date(),
    ): PublicationInput {
        val catalogs = account.publications.catalogs()
        return PublicationInput(UUID.randomUUID().toString(),type,title,
            "Registro temporal automatizado de la campaña QA de los sprints tres a seis.",
            category ?: catalogs.categories.first().id,station ?: catalogs.stations.first().id.toInt(),eventDate)
    }

    protected suspend fun publish(account: QaAccount, value: PublicationInput? = null): PublicationInput {
        val actual = value ?: input(account,"PERDIDO")
        account.publications.publish(actual,jpeg)
        val rows = JSONArray(account.client.json("GET","/rest/v1/publicaciones?id=eq.${actual.id}&select=id,estado"))
        assertEquals(1,rows.length()); assertEquals("ACTIVA",rows.getJSONObject(0).getString("estado"))
        return actual
    }

    protected suspend fun detail(account: QaAccount,id: String) = account.reports.detail(id)

    protected suspend fun draft(account: QaAccount,type: String = "PERDIDO", title: String = "$campaign borrador"): PublicationInput {
        val value = input(account,type,title)
        account.client.json("POST","/rest/v1/publicaciones",JSONObject()
            .put("id",value.id).put("autor_uid",account.uid).put("tipo",value.type).put("titulo",value.title)
            .put("descripcion",value.description).put("categoria_id",value.categoryId).put("estacion_id",value.stationId)
            // La API no concede INSERT sobre `estado`: PostgreSQL debe aplicar el valor predeterminado BORRADOR.
            .put("fecha_suceso",value.date))
        return value
    }

    /**
     * Una operación protegida puede responder con un error 4xx o esconder el recurso mediante 2xx + [].
     * Nunca acepta una respuesta exitosa con filas, porque eso revelaría o modificaría el objeto ajeno.
     */
    protected fun assertDeniedOrEmpty(operation: String,result: HttpResult) {
        if(result.status in 400..499) return
        assertTrue("$operation devolvió un estado inesperado: ${result.status}",result.status in 200..299)
        val rows=try { JSONArray(result.body) }
        catch(_: Exception) {
            fail("$operation no fue denegada y tampoco devolvió una lista vacía (HTTP ${result.status})")
            return
        }
        assertEquals("$operation expuso o modificó un registro ajeno",0,rows.length())
    }

    protected suspend fun raw(
        account: QaAccount?,method: String,path: String,body: JSONObject? = null,
        diagnosticLabel: String = "$method $path",
    ): HttpResult = withContext(Dispatchers.IO) {
        val connection = URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection
        val started=System.nanoTime()
        try {
            // Las funciones remotas pueden tener arranque en frío; un timeout sigue siendo fallo, pero 60 s evita falsos negativos.
            connection.requestMethod=method; connection.connectTimeout=15000; connection.readTimeout=60000
            connection.setRequestProperty("apikey",BuildConfig.SUPABASE_KEY)
            account?.auth?.currentUser?.getIdToken(false)?.await()?.token?.let { connection.setRequestProperty("Authorization","Bearer $it") }
            if (body != null) {
                connection.doOutput=true; connection.setRequestProperty("Content-Type","application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status=connection.responseCode
            val stream=if(status in 200..299) connection.inputStream else connection.errorStream
            HttpResult(status,stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch(e: SocketTimeoutException) {
            val elapsed=(System.nanoTime()-started)/1_000_000
            throw AssertionError("Timeout remoto tras ${elapsed} ms en $diagnosticLabel ($method $path)",e)
        } finally { connection.disconnect() }
    }

    @After fun cleanQaAccounts(): Unit = runBlocking {
        val failures=mutableListOf<String>()
        for(entry in owned.asReversed()) {
            try {
                if(entry.uid!=null && entry.auth.currentUser?.uid==entry.uid) entry.accounts.deleteAccount(entry.password)
            } catch(e: Exception) {
                failures += "${entry.uid}:${e.javaClass.simpleName}"
                Log.e("QA-S3-S6","Limpieza pendiente ${failures.last()}")
            } finally { entry.app.delete() }
        }
        assertTrue("No se limpiaron todas las cuentas QA: ${failures.joinToString()}",failures.isEmpty())
    }
}
