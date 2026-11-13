package com.example.aplicacionesmoviles.qa

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aplicacionesmoviles.data.AccessibilityPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.junit.After
import org.junit.Before
import java.io.File

/** Sesión de interfaz y utilidades Espresso para S31-S62. */
abstract class QaSystemTestSupport : QaRemoteTestSupport() {
    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val context: Context get() = instrumentation.targetContext
    protected lateinit var primary: QaAccount
    private var originalUser: FirebaseUser? = null

    @Before fun prepareSystemSession(): Unit = runBlocking {
        originalUser=FirebaseAuth.getInstance().currentUser
        primary=account("system-primary")
        FirebaseAuth.getInstance().signOut()
        FirebaseAuth.getInstance().signInWithEmailAndPassword(primary.email,primary.password).await()
    }

    protected fun <T: Activity> launch(intent: Intent): ActivityScenario<T> = ActivityScenario.launch<T>(intent)

    protected fun waitFor(matcher: Matcher<View>, timeout: Long = 60000) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun getDescription()="Esperar condición QA: $matcher"
            override fun perform(controller: UiController,root: View) {
                fun contains(view: View): Boolean = matcher.matches(view) ||
                    (view is ViewGroup && (0 until view.childCount).any { contains(view.getChildAt(it)) })
                val end=SystemClock.uptimeMillis()+timeout
                do { if(contains(root)) return; controller.loopMainThreadForAtLeast(100) }
                while(SystemClock.uptimeMillis()<end)
                throw AssertionError("No se cumplió la condición: $matcher")
            }
        })
    }

    protected fun capture(name: String) {
        val exported=InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val base=exported?.let(::File) ?: context.getExternalFilesDir(null)!!
        val dir=File(base,"evidencias-qa-sprints-3-6").apply { check(mkdirs() || isDirectory) }
        val bitmap=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try { File(dir,"$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) } }
        finally { bitmap.recycle() }
    }

    @After fun restoreSystemSession(): Unit = runBlocking {
        instrumentation.runOnMainSync {
            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).toList().forEach { it.finish() }
        }
        AccessibilityPreferences.save(context,"SYSTEM","SYSTEM")
        FirebaseAuth.getInstance().signOut()
        originalUser?.let { FirebaseAuth.getInstance().updateCurrentUser(it).await() }
    }
}
