package com.example.aplicacionesmoviles.system

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.*
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.*
import com.example.aplicacionesmoviles.ui.MainActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.hamcrest.Matchers.*
import org.json.JSONArray
import org.junit.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/** Recorridos de sistema por la interfaz, con Firebase y Supabase reales.
 * Solo se simula la respuesta del selector externo de fotografías. */
@RunWith(AndroidJUnit4::class)
class Sprint2SystemTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val campaign = "qa-sistema-${UUID.randomUUID()}"
    private val email = "$campaign@example.com"
    private val password = "Qa2!${UUID.randomUUID()}"
    private var isolatedApp: FirebaseApp? = null
    private lateinit var auth: FirebaseAuth
    private lateinit var accounts: AccountRepository
    private var originalUser: FirebaseUser? = null
    private var sessionChanged = false
    private var intentsStarted = false
    private var scenario: ActivityScenario<MainActivity>? = null
    private var photo: File? = null
    private var wifi: String? = null
    private var mobile: String? = null
    private val title get() = "QA objeto ${campaign.takeLast(8)}"

    /** Crea una cuenta desechable y conserva la sesión anterior del teléfono. */
    @Before fun preparar(): Unit = runBlocking {
        assumeTrue("Habilita runRemoteSystem=true para crear datos temporales",
            InstrumentationRegistry.getArguments().getString("runRemoteSystem") == "true")
        originalUser = FirebaseAuth.getInstance().currentUser
        isolatedApp = FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, campaign)
        auth = FirebaseAuth.getInstance(isolatedApp!!)
        accounts = AccountRepository(auth)
        accounts.register("QA Sistema", email, password)
        accounts.authorize()
        accounts.createProfile("QA Sistema", "")
        FirebaseAuth.getInstance().signOut()
        sessionChanged = true
        Intents.init()
        intentsStarted = true
        photo = File(context.cacheDir, "$campaign.jpg").also { file ->
            val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.BLUE)
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            } finally { bitmap.recycle() }
        }
        Intents.intending(hasAction(Intent.ACTION_GET_CONTENT)).respondWith(
            ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(photo))))
    }

    /** Restaura conectividad y sesión; elimina exclusivamente la cuenta temporal y sus datos. */
    @After fun limpiar(): Unit = runBlocking {
        restaurarRed()
        // Cierra también el formulario si una aserción falló antes de volver a Inicio.
        instrumentation.runOnMainSync {
            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).toList()
                .forEach { it.finish() }
        }
        scenario?.close()
        if (intentsStarted) Intents.release()
        try {
            if (sessionChanged) {
                FirebaseAuth.getInstance().signOut()
                originalUser?.let { FirebaseAuth.getInstance().updateCurrentUser(it).await() }
            }
        } finally {
            try {
                if (::auth.isInitialized && auth.currentUser?.email == email) {
                    accounts.deleteAccount(password)
                    assertNull("La cuenta temporal debe quedar eliminada", auth.currentUser)
                }
            } finally { isolatedApp?.delete(); photo?.delete() }
        }
    }

    /** Espera una condición observable dejando trabajar al hilo de interfaz y las solicitudes reales. */
    private fun esperar(matcher: Matcher<View>, timeout: Long = 60000) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun getDescription() = "Esperar condición de interfaz: $matcher"
            override fun perform(controller: UiController, root: View) {
                fun contains(view: View): Boolean = matcher.matches(view) ||
                    (view is ViewGroup && (0 until view.childCount).any { contains(view.getChildAt(it)) })
                val end = SystemClock.uptimeMillis() + timeout
                do {
                    if (contains(root)) return
                    controller.loopMainThreadForAtLeast(100)
                } while (SystemClock.uptimeMillis() < end)
                throw AssertionError("No se cumplió la condición de interfaz: $matcher")
            }
        })
    }

    /** Ingresa mediante los controles visibles, sin llamar al login del repositorio. */
    private fun ingresar() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.btnIngresar)).perform(click())
        onView(withId(R.id.etCorreo)).perform(scrollTo(), replaceText(email), closeSoftKeyboard())
        onView(withId(R.id.etPassword)).perform(scrollTo(), replaceText(password), closeSoftKeyboard())
        onView(withId(R.id.btnLogin)).perform(scrollTo(), click())
        esperar(allOf(withId(R.id.btnPerdi), isEnabled(), isDisplayed()))
        onView(withId(R.id.tvSaludo)).check(matches(withText(containsString("QA Sistema"))))
    }

    /** Completa el formulario, usa los catálogos reales y entrega un JPEG al selector externo. */
    private fun formulario(found: Boolean = false) {
        onView(withId(if (found) R.id.btnEncontre else R.id.btnPerdi)).perform(scrollTo(), click())
        esperar(allOf(withId(R.id.pubNombre), isEnabled()))
        onView(withId(R.id.pubNombre)).perform(scrollTo(), replaceText(title), closeSoftKeyboard())
        onView(withId(R.id.pubDescripcion)).perform(scrollTo(), replaceText("Objeto ficticio para prueba de sistema automatizada."), closeSoftKeyboard())
        onView(withId(R.id.pubCategoria)).perform(scrollTo(), click())
        onData(anything()).atPosition(1).perform(click())
        onView(withId(R.id.pubEstacion)).perform(scrollTo(), click(), replaceText("Villa El Salvador"))
        onView(withText("Villa El Salvador")).inRoot(androidx.test.espresso.matcher.RootMatchers.isPlatformPopup()).perform(click())
        onView(withId(R.id.pubEstacion)).perform(closeSoftKeyboard())
        onView(withId(R.id.pubSeleccionarImagen)).perform(scrollTo(), click())
        esperar(allOf(withId(R.id.pubPublicar), isEnabled()))
        onView(withId(R.id.pubProtocolo)).perform(scrollTo(), click())
    }

    /** Exige confirmación visible y presencia del reporte en Inicio después del guardado. */
    private fun publicar(code: String) {
        onView(withId(R.id.pubPublicar)).perform(scrollTo(), click())
        // El diálogo es una ventana nueva: se espera desde el hilo de instrumentación.
        val end = SystemClock.uptimeMillis() + 60000
        while (true) {
            try { onView(withText(R.string.pub_saved_title)).check(matches(isDisplayed())); break }
            catch (e: androidx.test.espresso.NoMatchingViewException) {
                if (SystemClock.uptimeMillis() > end) throw e
                SystemClock.sleep(200)
            }
        }
        captura("${code}_confirmacion")
        onView(withText(R.string.pub_back_home)).perform(click())
        esperar(withText(title))
        onView(withText(title)).perform(scrollTo()).check(matches(isDisplayed()))
        captura("${code}_inicio")
    }

    /** Guarda evidencia real en la carpeta que Gradle extrae antes de finalizar la ejecución. */
    private fun captura(name: String) {
        val exported = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val base = exported?.let { File(it) } ?: context.getExternalFilesDir(null)!!
        val dir = File(base, "evidencias-sistema").apply { check(mkdirs() || isDirectory) }
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try { File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        finally { bitmap.recycle() }
    }

    /** S01 - Bienvenida → Ingresar → Inicio **/
    @Test fun S01_sprint1_ingresarHastaInicio() {
        ingresar()
        captura("S01_inicio_autenticado")
    }

    /** S02 - Perdí → completar formulario y foto → publicar → Inicio **/
    @Test fun S02_sprint2_publicarPerdidaDesdeInterfaz() {
        ingresar(); formulario(); publicar("S02")
    }

    /** S03 — Encontré → completar formulario y foto → publicar → Inicio **/
    @Test fun S03_sprint2_publicarHallazgoDesdeInterfaz() {
        ingresar(); formulario(true); publicar("S03")
    }

    /** S04 Prepara tres reportes conocidos: estaciones 1 y 2 cercanas; estación 5 fuera de alcance. */
    @Test fun S04_sprint2_filtrarReportes(): Unit = runBlocking {
        val repo = PublicationRepository(SupabaseClient(auth))
        val category = repo.catalogs().categories.first().id
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val names = listOf("$title perdido", "$title encontrado", "$title lejano")
        listOf(1, 2, 5).forEachIndexed { index, station ->
            repo.publish(PublicationInput(UUID.randomUUID().toString(),
                if (index == 1) "ENCONTRADO" else "PERDIDO", names[index],
                "Registro ficticio para comprobar filtros de Inicio.", category, station, date), photo!!.readBytes())
        }
        ingresar(); esperar(withText(names[0]))
        names.forEach { onView(withText(it)).check(matches(isDescendantOfA(withId(R.id.homePublicationCards)))) }
        fun filtro(id: Int, present: List<String>, absent: List<String>, evidence: String) {
            onView(withId(id)).perform(scrollTo(), click())
            present.forEach { onView(withText(it)).check(matches(isDescendantOfA(withId(R.id.homePublicationCards)))) }
            absent.forEach { onView(withText(it)).check(doesNotExist()) }
            onView(withText(present.first())).perform(scrollTo())
            captura(evidence)
        }
        filtro(R.id.chipPerdidos, listOf(names[0], names[2]), listOf(names[1]), "S04_perdidos")
        filtro(R.id.chipEncontrados, listOf(names[1]), listOf(names[0], names[2]), "S04_encontrados")
        onView(withId(R.id.spinnerEstaciones)).perform(scrollTo(), click())
        onData(anything()).atPosition(1).perform(click())
        filtro(R.id.chipCerca, names.take(2), listOf(names[2]), "S04_cercanos")
        filtro(R.id.chipTodos, names, emptyList(), "S04_todos")
    }

    /** S05 - Comprueba error visible sin conexión y reintento del mismo formulario sin duplicación. */
    @Test fun S05_sprint2_recuperarseDePerdidaDeInternet(): Unit = runBlocking {
        ingresar(); formulario()
        wifi = shell("settings get global wifi_on").trim()
        mobile = shell("settings get global mobile_data").trim()
        try {
            shell("svc wifi disable"); shell("svc data disable")
            SystemClock.sleep(2000)
            onView(withId(R.id.pubPublicar)).perform(scrollTo(), click())
            esperar(allOf(withText(R.string.pub_error_connection), isDisplayed()))
            onView(withText(R.string.pub_saved_title)).check(doesNotExist())
            captura("S05_error_sin_internet")
            onView(withId(R.id.pubNombre)).check(matches(withText(title)))
            onView(withId(R.id.pubProtocolo)).check(matches(isChecked()))
        } finally { restaurarRed() }
        // Espera la recuperación real de la conectividad antes del segundo clic.
        val end = SystemClock.uptimeMillis() + 45000
        while (true) {
            try { PublicationRepository(SupabaseClient(auth)).catalogs(); break }
            catch (e: Exception) { if (SystemClock.uptimeMillis() > end) throw e; SystemClock.sleep(1000) }
        }
        publicar("S05")
        val rows = JSONArray(SupabaseClient(auth).json("GET", "/rest/v1/publicaciones?autor_uid=eq.${auth.currentUser!!.uid}&select=id,estado"))
        assertEquals("El reintento debe dejar un único reporte", 1, rows.length())
        assertEquals("ACTIVA", rows.getJSONObject(0).getString("estado"))
    }

    private fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    /** Siempre restaura los valores originales, incluso ante una aserción fallida. */
    private fun restaurarRed() {
        wifi?.let { shell("svc wifi ${if (it == "1" || it == "2") "enable" else "disable"}") }
        mobile?.let { shell("svc data ${if (it == "1") "enable" else "disable"}") }
        wifi = null; mobile = null
    }
}
