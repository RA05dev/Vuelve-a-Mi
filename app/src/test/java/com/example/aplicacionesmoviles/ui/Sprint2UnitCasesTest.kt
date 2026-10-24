package com.example.aplicacionesmoviles.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationCatalogs
import com.example.aplicacionesmoviles.data.PublicationImageProcessor
import com.example.aplicacionesmoviles.data.PublicationOption
import com.example.aplicacionesmoviles.data.PublicationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** U01-U05 from Plan_25_casos_Sprint_2.md. No network or real images. */
@OptIn(ExperimentalCoroutinesApi::class)
class Sprint2UnitCasesTest {
    @get:Rule val liveDataRule = InstantTaskExecutorRule()
    private val dispatcher = StandardTestDispatcher()
    private val photoBytes = byteArrayOf(1, 2, 3)
    private val resolver = mockk<ContentResolver>()
    private val uri = mockk<Uri>()
    private val preview = mockk<Bitmap>()

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        mockkObject(PublicationImageProcessor)
        coEvery { PublicationImageProcessor.jpeg(resolver, uri) } returns photoBytes
        every { PublicationImageProcessor.thumbnail(photoBytes) } returns preview
    }

    @After fun cleanUp() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private data class Fixture(val model: PublicationFormViewModel, val repo: PublicationRepository)

    private fun TestScope.form(withPhoto: Boolean = true): Fixture {
        val repo = mockk<PublicationRepository>()
        coEvery { repo.catalogs() } returns PublicationCatalogs(
            listOf(PublicationOption("cat-1", "Documentos")),
            listOf(PublicationOption("1", "Estación de prueba")),
        )
        coEvery { repo.publish(any(), any()) } returns Unit
        val model = PublicationFormViewModel(
            SavedStateHandle(mapOf("fecha" to "2026-10-24", "tipo" to "PERDIDO")),
            repo, dispatcher,
        )
        advanceUntilIdle()
        model.categoryId = "cat-1"
        model.stationId = "1"
        if (withPhoto) {
            model.selectPhoto(resolver, uri)
            advanceUntilIdle()
            assertSame(preview, model.state.value!!.photo)
        }
        assertFalse(model.busy)
        return Fixture(model, repo)
    }

    private fun assertRejected(f: Fixture, message: Int) {
        assertEquals(message, f.model.state.value!!.message)
        assertFalse(f.model.state.value!!.published)
        assertFalse(f.model.state.value!!.saving)
        coVerify(exactly = 0) { f.repo.publish(any(), any()) }
    }

    @Test fun U01_sprint1_emailValidation() {
        assertTrue(AccountValidation.validEmail("persona@example.com"))
        for (email in listOf("persona@", "dos personas@example.com", "")) {
            assertFalse("Debe rechazar: $email", AccountValidation.validEmail(email))
        }
    }

    @Test fun U02_sprint2_titleBoundariesAfterTrimming() = runTest(dispatcher) {
        for (length in listOf(2, 3, 100, 101)) {
            val f = form()
            f.model.publish("  " + "t".repeat(length) + "  ", "Descripción válida", true)
            advanceUntilIdle()
            if (length == 3 || length == 100) {
                assertTrue(f.model.state.value!!.published)
                coVerify(exactly = 1) {
                    f.repo.publish(match { it.title == "t".repeat(length) }, photoBytes)
                }
            } else assertRejected(f, R.string.pub_error_title)
        }
    }

    @Test fun U03_sprint2_descriptionBoundariesAfterTrimming() = runTest(dispatcher) {
        for (length in listOf(9, 10, 1500, 1501)) {
            val f = form()
            f.model.publish("Documento", "  " + "d".repeat(length) + "  ", true)
            advanceUntilIdle()
            if (length == 10 || length == 1500) {
                assertTrue(f.model.state.value!!.published)
                coVerify(exactly = 1) {
                    f.repo.publish(match { it.description == "d".repeat(length) }, photoBytes)
                }
            } else assertRejected(f, R.string.pub_error_description)
        }
    }

    @Test fun U04_sprint2_missingPhotoPreventsPublishing() = runTest(dispatcher) {
        val f = form(withPhoto = false)
        f.model.publish("Documento", "Descripción válida", true)
        advanceUntilIdle()
        assertRejected(f, R.string.pub_error_photo)
    }

    @Test fun U05_sprint2_protocolRequiredBeforePublishing() = runTest(dispatcher) {
        val rejected = form()
        rejected.model.publish("Documento", "Descripción válida", false)
        advanceUntilIdle()
        assertRejected(rejected, R.string.pub_error_protocol)

        val accepted = form()
        accepted.model.publish("Documento", "Descripción válida", true)
        advanceUntilIdle()
        assertTrue(accepted.model.state.value!!.published)
        assertFalse(accepted.model.state.value!!.saving)
        coVerify(exactly = 1) { accepted.repo.publish(any(), photoBytes) }
    }
}
