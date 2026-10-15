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

 enum class AccountScreen { LOGIN, REGISTER, COMPLETE, PROFILE }
data class AccountState(val screen: AccountScreen = AccountScreen.LOGIN, val busy: Boolean = false, val name: String = "", val email: String = "", val message: String = "")

class AccountViewModel : ViewModel() {
    private val repo = AccountRepository()
    private val mutable = MutableLiveData(AccountState())
    val state: LiveData<AccountState> = mutable
    private val current get() = mutable.value!!

    init { if (repo.signedIn) run { loadProfile() } }

    fun switchScreen() {
        if (current.busy || repo.signedIn) return
        mutable.value = AccountState(screen = if (current.screen == AccountScreen.LOGIN) AccountScreen.REGISTER else AccountScreen.LOGIN)
    }
    fun submit(name: String, email: String, password: String) {
        if (current.busy) return
        val screen = current.screen
        if (screen != AccountScreen.LOGIN && !AccountValidation.validName(name)) {
            message("Escribe un nombre de entre 1 y 100 caracteres."); return
        }
        if (screen == AccountScreen.LOGIN || screen == AccountScreen.REGISTER) {
            if (!AccountValidation.validEmail(email)) { message("Revisa el correo electrónico."); return }
            if (password.isEmpty() || (screen == AccountScreen.REGISTER && !AccountValidation.validPassword(password))) {
                message("Escribe una contraseña de al menos 6 caracteres para registrarte."); return
            }
        }
        run {
            when (screen) {
                AccountScreen.REGISTER -> { repo.register(name.trim(), email.trim(), password); loadProfile(name.trim()) }
                AccountScreen.LOGIN -> { repo.login(email.trim(), password); loadProfile() }
                AccountScreen.COMPLETE -> { loadProfile(name.trim()) }
                AccountScreen.PROFILE -> {
                    val saved = repo.rename(name.trim())
                    mutable.value = current.copy(name = saved, message = "Nombre actualizado.")
                }
            }
        }
    }
    private suspend fun loadProfile(newName: String? = null) {
        repo.authorize()
        val stored = repo.profile() ?: newName?.let { repo.createProfile(it) }
        mutable.value = AccountState(
            screen = if (stored == null) AccountScreen.COMPLETE else AccountScreen.PROFILE,
            busy = true, name = stored ?: repo.suggestedName, email = repo.email,
            message = if (stored == null) "Tu cuenta está creada. Guarda tu nombre para completar el perfil." else "",
        )
    }
    fun recover(email: String) {
        if (current.busy) return
        if (!AccountValidation.validEmail(email)) { message("Escribe tu correo para recuperar la contraseña."); return }
        run { repo.recover(email.trim()); message("Si el correo corresponde a una cuenta, recibirás instrucciones de recuperación.") }
    }
    fun logout() {
        if (current.busy) return
        repo.logout(); mutable.value = AccountState()
    }
    private fun message(text: String) { mutable.value = current.copy(message = text) }
    private fun run(block: suspend () -> Unit) {
        mutable.value = current.copy(busy = true, message = "")
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val pending = repo.signedIn && current.screen != AccountScreen.PROFILE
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
        is FirebaseNetworkException, is java.io.IOException -> "No hay conexión. Revisa internet y vuelve a intentarlo."
        is ProfileAccessException -> "No pudimos guardar o consultar el perfil. Vuelve a intentarlo; si persiste, revisa la configuración de acceso."
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Ese correo ya tiene cuenta. Inicia sesión o recupera tu contraseña."
            "ERROR_WEAK_PASSWORD" -> "La contraseña no cumple los requisitos de seguridad."
            "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera antes de volver a intentar."
            else -> "No pudimos acceder. Revisa el correo y la contraseña."
        }
        else -> "No se completó la operación. Vuelve a intentarlo."
    }
}
