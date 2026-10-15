package com.example.aplicacionesmoviles.ui

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacionesmoviles.data.AccountRepository
import com.example.aplicacionesmoviles.data.ProfileAccessException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class AccountScreen { WELCOME, LOGIN, REGISTER, RECOVER, COMPLETE, PROFILE, EDIT }
data class AccountState(val screen: AccountScreen = AccountScreen.WELCOME, val busy: Boolean = false, val name: String = "", val email: String = "", val phone: String = "", val verified: Boolean = false, val message: String = "")

class AccountViewModel : ViewModel() {
    private val repo = AccountRepository()
    private var profileReady = false
    private val mutable = MutableLiveData(AccountState())
    val state: LiveData<AccountState> = mutable
    private val current get() = mutable.value!!

    init { if (repo.signedIn) run { loadProfile() } }

    fun navigate(screen: AccountScreen) {
        if (current.busy) return
        val target = if (repo.signedIn && screen in listOf(AccountScreen.LOGIN, AccountScreen.REGISTER)) { if (profileReady) AccountScreen.PROFILE else AccountScreen.COMPLETE } else screen
        mutable.value = current.copy(screen = target, message = "")
    }
    fun back() {
        navigate(when (current.screen) {
            AccountScreen.EDIT -> AccountScreen.PROFILE
            AccountScreen.RECOVER -> if (repo.signedIn) AccountScreen.PROFILE else AccountScreen.LOGIN
            else -> AccountScreen.WELCOME
        })
    }
    fun submit(name: String, email: String, password: String, phone: String = "") {
        if (current.busy) return
        val screen = current.screen
        if (screen in listOf(AccountScreen.REGISTER, AccountScreen.COMPLETE, AccountScreen.EDIT) && !AccountValidation.validName(name)) {
            message("Escribe un nombre de entre 1 y 100 caracteres."); return
        }
        if (screen == AccountScreen.LOGIN || screen == AccountScreen.REGISTER) {
            if (!AccountValidation.validEmail(email)) { message("Revisa el correo electrónico."); return }
            if (password.isEmpty() || (screen == AccountScreen.REGISTER && !AccountValidation.validPassword(password))) {
                message("Escribe una contraseña de al menos 6 caracteres para registrarte."); return
            }
        }
        if (phone.length > 25 || !phone.matches(Regex("[+0-9 ()-]*"))) {
            message("Revisa el teléfono; usa números y, si corresponde, el prefijo del país."); return
        }
        run {
            when (screen) {
                AccountScreen.REGISTER -> { repo.register(name.trim(), email.trim(), password); loadProfile(name.trim(), phone.trim()) }
                AccountScreen.LOGIN -> { repo.login(email.trim(), password); loadProfile() }
                AccountScreen.COMPLETE -> { loadProfile(name.trim(), phone.trim()) }
                AccountScreen.EDIT -> {
                    val saved = repo.rename(name.trim(), phone.trim())
                    mutable.value = current.copy(screen = AccountScreen.PROFILE, name = saved.name, phone = saved.phone, message = "Perfil actualizado.")
                }
                else -> Unit
            }
        }
    }
    private suspend fun loadProfile(newName: String? = null, phone: String = "") {
        repo.authorize()
        val stored = repo.profile() ?: newName?.let { repo.createProfile(it, phone) }
        profileReady = stored != null
        mutable.value = AccountState(
            screen = if (stored == null) AccountScreen.COMPLETE else AccountScreen.PROFILE,
            busy = true, name = stored?.name ?: repo.suggestedName, phone = stored?.phone ?: phone, email = repo.email, verified = repo.verified,
            message = if (stored == null) "Tu cuenta está creada. Guarda tu nombre para completar el perfil." else "",
        )
    }
    fun recover(email: String) {
        if (current.busy) return
        if (!AccountValidation.validEmail(email)) { message("Escribe tu correo para recuperar la contraseña."); return }
        run { repo.recover(email.trim()); message("Solicitud aceptada. Si ese correo tiene cuenta, Firebase enviará un enlace. Revisa Spam y correo no deseado; este aviso no confirma la entrega.") }
    }
    fun logout() {
        if (current.busy) return
        repo.logout(); profileReady = false; mutable.value = AccountState()
    }
    private fun message(text: String) { mutable.value = current.copy(message = text) }
    private fun run(block: suspend () -> Unit) {
        mutable.value = current.copy(busy = true, message = "")
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val pending = repo.signedIn && current.screen in listOf(AccountScreen.WELCOME, AccountScreen.LOGIN, AccountScreen.REGISTER, AccountScreen.COMPLETE)
                mutable.value = current.copy(
                    screen = if (pending) AccountScreen.COMPLETE else current.screen,
                    email = repo.email,
                    name = if (pending) repo.suggestedName else current.name,
                    message = (if (pending) "Tu cuenta está creada; falta completar el acceso al perfil. " else "") + errorMessage(e),
                )
            } finally { mutable.value = current.copy(busy = false) }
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
