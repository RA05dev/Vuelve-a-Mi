package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import com.example.aplicacionesmoviles.data.DeletionPendingException
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacionesmoviles.data.AccountRepository
import com.example.aplicacionesmoviles.data.ProfileAccessException
import com.example.aplicacionesmoviles.data.ReportsRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class AccountScreen { WELCOME, LOGIN, REGISTER, RECOVER, COMPLETE, HOME, PROFILE, EDIT }
data class AccountState(
    val screen: AccountScreen = AccountScreen.WELCOME,
    val busy: Boolean = false,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val verified: Boolean = false,
    val avatar: Bitmap? = null,
    val message: String = "",
    val ownReportsCount: Long? = null,
    val ownRecoveredCount: Long? = null,
    val summaryLoading: Boolean = false,
)

class AccountViewModel : ViewModel() {
    private val repo = AccountRepository()
    private val reportsRepo = ReportsRepository()
    private var profileReady = false
    private var refreshingVerification = false
    private var lastVerificationSent = 0L
    private var summaryJob: Job? = null
    private val mutableNotice = MutableLiveData<String?>()
    val notice: LiveData<String?> = mutableNotice
    fun noticeShown() { mutableNotice.value = null }
    private val mutable = MutableLiveData(AccountState())
    val state: LiveData<AccountState> = mutable
    private val current get() = mutable.value!!

    init { if (repo.signedIn) run { loadProfile() } }

    fun navigate(screen: AccountScreen) {
        if (current.busy) return
        val target = if (repo.signedIn && screen in listOf(AccountScreen.LOGIN, AccountScreen.REGISTER)) { if (profileReady) AccountScreen.HOME else AccountScreen.COMPLETE } else screen
        mutable.value = current.copy(screen = target, message = "")
        if (target == AccountScreen.PROFILE) refreshActivitySummary()
    }
    fun back() {
        navigate(when (current.screen) {
            AccountScreen.EDIT -> AccountScreen.PROFILE
            AccountScreen.PROFILE -> AccountScreen.HOME
            AccountScreen.RECOVER -> if (repo.signedIn && profileReady) AccountScreen.PROFILE else AccountScreen.LOGIN
            else -> if (repo.signedIn && profileReady) AccountScreen.HOME else AccountScreen.WELCOME
        })
    }
    fun submit(name: String, email: String, password: String, phone: String = "", oldPassword: String = "", newPassword: String = "") {
        if (current.busy) return
        val screen = current.screen
        if (screen in listOf(AccountScreen.REGISTER, AccountScreen.COMPLETE, AccountScreen.EDIT) && !AccountValidation.validName(name)) {
            inlineMessage("Escribe un nombre de entre 1 y 100 caracteres."); return
        }
        if (screen == AccountScreen.LOGIN || screen == AccountScreen.REGISTER) {
            if (!AccountValidation.validEmail(email)) {
                inlineMessage("El correo electrónico no tiene un formato válido o le falta el símbolo '@' (ej. usuario@dominio.com)."); return
            }
            if (password.isEmpty() || (screen == AccountScreen.REGISTER && !AccountValidation.validPassword(password))) {
                inlineMessage("Escribe una contraseña de al menos 6 caracteres para registrarte."); return
            }
        }
        if (phone.length > 25 || !phone.matches(Regex("[+0-9 ()-]*"))) {
            inlineMessage("Revisa el teléfono; usa números y, si corresponde, el prefijo del país."); return
        }
        if (screen == AccountScreen.EDIT && (oldPassword.isNotEmpty() || newPassword.isNotEmpty()) &&
            (oldPassword.isEmpty() || !AccountValidation.validPassword(newPassword))) {
            inlineMessage("Para cambiar la contraseña, escribe la actual y una nueva de al menos 6 caracteres."); return
        }
        run {
            when (screen) {
                AccountScreen.REGISTER -> {
                    repo.register(name.trim(), email.trim(), password)
                    val verificationMessage = try {
                        repo.sendVerification()
                        lastVerificationSent = android.os.SystemClock.elapsedRealtime()
                        "Te enviamos un enlace para verificar tu correo. Revisa también Spam y ábrelo para confirmar tu dirección."
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { "No pudimos enviar la verificación. Puedes reintentarlo tocando el estado del correo en Perfil. " + errorMessage(e) }
                    loadProfile(name.trim(), phone.trim())
                    popupMessage(listOf("Cuenta creada.", current.message, verificationMessage).filter { it.isNotBlank() }.joinToString(" "))
                }
                AccountScreen.LOGIN -> { repo.login(email.trim(), password); loadProfile() }
                AccountScreen.COMPLETE -> { loadProfile(name.trim(), phone.trim()) }
                AccountScreen.EDIT -> {
                    val saved = repo.rename(name.trim(), phone.trim())
                    mutable.value = current.copy(name = saved.name, phone = saved.phone)
                    if (newPassword.isNotEmpty()) {
                        try { repo.changePassword(oldPassword, newPassword) }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { inlineMessage("Nombre y teléfono guardados. No se cambió la contraseña: " + errorMessage(e)); return@run }
                    }
                    mutable.value = current.copy(screen = AccountScreen.PROFILE)
                    refreshActivitySummary()
                    popupMessage("Perfil actualizado.")
                }
                else -> Unit
            }
        }
    }
    private fun loadProfile(newName: String? = null, phone: String = "") {
        val initialName = newName ?: repo.suggestedName
        val initialDestination = if (newName != null) AccountScreen.COMPLETE else AccountScreen.HOME
        mutable.value = AccountState(
            screen = initialDestination,
            busy = false,
            name = initialName,
            phone = phone,
            email = repo.email,
            verified = repo.verified
        )

        viewModelScope.launch(Dispatchers.IO) {
            val stored = runCatching { repo.profile() ?: newName?.let { repo.createProfile(it, phone) } }.getOrNull()
            profileReady = stored != null
            withContext(Dispatchers.Main) {
                if (repo.signedIn) {
                    val dest = if (stored == null && initialName.isBlank()) AccountScreen.COMPLETE else AccountScreen.HOME
                    mutable.value = current.copy(
                        screen = if (current.screen == AccountScreen.PROFILE) AccountScreen.PROFILE else dest,
                        name = stored?.name ?: current.name,
                        phone = stored?.phone ?: current.phone
                    )
                    if (current.screen == AccountScreen.PROFILE) refreshActivitySummary()
                }
            }
            runCatching { repo.refreshVerified() }
            runCatching { repo.authorize() }
            runCatching {
                val bytes = repo.avatar()
                val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                withContext(Dispatchers.Main) {
                    if (repo.signedIn) {
                        mutable.value = current.copy(avatar = bmp)
                    }
                }
            }
        }
    }
    fun deleteAccount(password: String) {
        if (current.busy) return
        if (password.isEmpty()) { inlineMessage("Escribe tu contraseña para confirmar la eliminación."); return }
        run {
            try {
                summaryJob?.cancel()
                repo.deleteAccount(password); profileReady = false
                mutable.value = AccountState()
                popupMessage("Cuenta eliminada.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { inlineMessage("No se confirmó la eliminación. " + errorMessage(e) + " Puedes pulsar Eliminar cuenta para reintentar.") }
        }
    }
    fun uploadAvatar(resolver: ContentResolver, uri: Uri) {
        if (current.busy || current.screen != AccountScreen.EDIT || !repo.signedIn) return
        run {
            val bytes = withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid image" }
                var sample = 1
                while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
                val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: error("Invalid image")
                val orientation = runCatching {
                    resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                }.getOrNull()
                val matrix = Matrix().apply {
                    when (orientation) {
                        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                        ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                        ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                        ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                        ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                        ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
                        ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                    }
                }
                val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                try { ByteArrayOutputStream().use { out -> oriented.compress(Bitmap.CompressFormat.JPEG, 85, out); out.toByteArray() } }
                finally { if (oriented !== bitmap) oriented.recycle(); bitmap.recycle() }
            }
            repo.avatar(bytes)
            mutable.value = current.copy(avatar = BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
            popupMessage("Foto guardada.")
        }
    }
    fun sendVerification() {
        if (current.busy || !repo.signedIn) return
        val elapsed = android.os.SystemClock.elapsedRealtime() - lastVerificationSent
        if (lastVerificationSent != 0L && elapsed < 60_000) {
            inlineMessage("Espera un minuto entre solicitudes de verificación y revisa tu bandeja de correo."); return
        }
        run {
            val verified = repo.refreshVerified()
            mutable.value = current.copy(verified = verified)
            if (verified) {
                inlineMessage("Tu correo ya está verificado.")
            } else {
                repo.sendVerification()
                lastVerificationSent = android.os.SystemClock.elapsedRealtime()
                popupMessage("Enlace de verificación enviado. Revisa tu correo y Spam; abre el enlace y vuelve a la app.")
            }
        }
    }
    fun checkVerification() {
        if (current.busy || !repo.signedIn) return
        run {
            val verified = repo.refreshVerified()
            mutable.value = current.copy(verified = verified)
            inlineMessage(if (verified) "Correo verificado correctamente." else "Tu correo aún no está verificado. Abre el enlace recibido o solicita otro desde el estado del correo.")
        }
    }
    fun refreshVerification() {
        if (current.busy || refreshingVerification || !repo.signedIn || !profileReady) return
        val expectedEmail = current.email
        refreshingVerification = true
        viewModelScope.launch {
            try {
                val verified = repo.refreshVerified()
                if (repo.signedIn && current.email == expectedEmail && !current.busy) {
                    val changed = !current.verified && verified
                    mutable.value = current.copy(verified = verified)
                    if (changed) popupMessage("Correo verificado correctamente.")
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* A background refresh must not replace an operation's result. */ }
            finally { refreshingVerification = false }
        }
    }
    fun recover(email: String) {
        if (current.busy) return
        if (!AccountValidation.validEmail(email)) {
            inlineMessage("El correo electrónico no tiene un formato válido o le falta el símbolo '@' (ej. usuario@dominio.com)."); return
        }
        run {
            repo.recover(email.trim())
            inlineMessage("Solicitud aceptada. Si ese correo tiene cuenta, Firebase enviará un enlace. Revisa Spam y correo no deseado; este aviso no confirma la entrega.")
        }
    }
    fun refreshActivitySummary() {
        if (!repo.signedIn || !profileReady) return
        val expectedEmail = current.email
        summaryJob?.cancel()
        mutable.value = current.copy(summaryLoading = true)
        summaryJob = viewModelScope.launch {
            try {
                val (total, recovered) = coroutineScope {
                    val active = async { reportsRepo.page("MIAS", "ACTIVA", "TODOS").total }
                    val rec = async { reportsRepo.page("MIAS", "RECUPERADA", "TODOS").total }
                    val withdrawn = async { reportsRepo.page("MIAS", "RETIRADA", "TODOS").total }
                    val recoveredCount = rec.await()
                    (active.await() + recoveredCount + withdrawn.await()) to recoveredCount
                }
                if (repo.signedIn && current.email == expectedEmail) {
                    mutable.value = current.copy(
                        ownReportsCount = total,
                        ownRecoveredCount = recovered,
                        summaryLoading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (repo.signedIn && current.email == expectedEmail) {
                    mutable.value = current.copy(summaryLoading = false)
                }
            }
        }
    }
    fun logout() {
        if (current.busy) return
        summaryJob?.cancel()
        repo.logout(); profileReady = false; lastVerificationSent = 0L; mutable.value = AccountState()
    }
    private fun inlineMessage(text: String) {
        mutable.value = current.copy(message = text)
    }
    private fun popupMessage(text: String) {
        mutable.value = current.copy(message = "")
        mutableNotice.value = text
    }
    private fun run(block: suspend () -> Unit) {
        mutable.value = current.copy(busy = true, message = "")
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: DeletionPendingException) {
                profileReady = true
                mutable.value = current.copy(screen = AccountScreen.PROFILE, email = repo.email, message = "La eliminación quedó pendiente. Pulsa Eliminar cuenta para reintentar.")
            }
            catch (e: Exception) {
                val pending = repo.signedIn && current.screen in listOf(AccountScreen.WELCOME, AccountScreen.LOGIN, AccountScreen.REGISTER, AccountScreen.COMPLETE)
                mutable.value = current.copy(
                    screen = if (pending) AccountScreen.COMPLETE else current.screen,
                    email = repo.email,
                    name = if (pending) repo.suggestedName else current.name,
                    message = (if (pending) "Tu cuenta está creada; falta completar el acceso al perfil. " else "") + errorMessage(e),
                )
            } finally {
                mutable.value = current.copy(busy = false)
            }
        }
    }
    private fun errorMessage(e: Exception): String = when (e) {
        is com.google.firebase.FirebaseTooManyRequestsException -> "Demasiados intentos. Espera unos minutos antes de volver a solicitarlo."
        is FirebaseNetworkException, is java.io.IOException -> "No hay conexión. Revisa internet y vuelve a intentarlo."
        is ProfileAccessException -> "No pudimos guardar o consultar el perfil. Vuelve a intentarlo; si persiste, revisa la configuración de acceso."
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Ese correo ya tiene cuenta. Inicia sesión o recupera tu contraseña."
            "ERROR_WEAK_PASSWORD" -> "La contraseña no cumple los requisitos de seguridad."
            "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera antes de volver a intentar."
            else -> "No pudimos iniciar sesión. Revisa el correo y la contraseña. Si aún no tienes cuenta, selecciona Regístrate."
        }
        else -> "No se completó la operación. Vuelve a intentarlo."
    }
}
