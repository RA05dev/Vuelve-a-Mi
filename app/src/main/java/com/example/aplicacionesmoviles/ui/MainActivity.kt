package com.example.aplicacionesmoviles.ui

import android.text.Annotation
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import android.content.Intent
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.widget.ImageButton
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R

class MainActivity : BaseActivity() {
    private lateinit var accountModel: AccountViewModel
    private lateinit var publications: PublicationsViewModel
    private var homeController: HomeController? = null
    private var pendingSectionDestination: String? = null
    private val sectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.getStringExtra("destination")?.let { destination ->
                if (accountModel.state.value?.busy == true) pendingSectionDestination = destination
                else navigateSection(destination)
            }
        }
    }
    private fun navigateSection(destination: String) {
        when (destination) {
            "profile" -> accountModel.navigate(AccountScreen.PROFILE)
            "reports" -> openReports()
            "search" -> openSearch("")
        }
    }
    fun openSearch(text: String) {
        if (accountModel.state.value?.screen == AccountScreen.PROFILE) accountModel.navigate(AccountScreen.HOME)
        sectionLauncher.launch(Intent(this, BusquedaAvanzadaActivity::class.java).putExtra("textoInicial", text))
    }
    fun openMessages() {
        startActivity(Intent(this, MensajesActivity::class.java))
    }
    fun openReports(scope: String? = null, status: String? = null) {
        if (accountModel.state.value?.screen == AccountScreen.PROFILE) accountModel.navigate(AccountScreen.HOME)
        val intent = Intent(this, ReportesActivity::class.java).apply {
            if (scope != null) putExtra("reportsScope", scope)
            if (status != null) putExtra("reportsStatus", status)
        }
        sectionLauncher.launch(intent)
    }
    private val detailLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        publications.refresh()
    }
    fun openReportDetail(id: String) {
        detailLauncher.launch(Intent(this, ReporteDetalleActivity::class.java).putExtra("publicationId", id))
    }
    private val publicationLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) publications.refresh()
    }
    fun openPublication(type: String) {
        publicationLauncher.launch(Intent(this, PublicarActivity::class.java).putExtra("tipo", type))
    }
    private val photoPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) accountModel.uploadAvatar(contentResolver, uri)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val model = ViewModelProvider(this)[AccountViewModel::class.java]
        accountModel = model
        publications = ViewModelProvider(this)[PublicationsViewModel::class.java]
        var displayed: AccountScreen? = null
        fun text(id: Int) = findViewById<EditText?>(id)?.text?.toString().orEmpty()
        fun click(id: Int, action: () -> Unit) { findViewById<View?>(id)?.setOnClickListener { action() } }
        fun label(id: Int, value: String) { findViewById<TextView?>(id)?.text = value }
        fun enable(view: View, enabled: Boolean) {
            if (view.id == R.id.editCorreo || view.id == R.id.tilEditCorreo) return
            if (view.isClickable || view is EditText) view.isEnabled = enabled
            if (view is ViewGroup) for (i in 0 until view.childCount) enable(view.getChildAt(i), enabled)
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (model.state.value?.busy != true) {
                    if (displayed == AccountScreen.WELCOME || displayed == AccountScreen.HOME) finish() else model.back()
                }
            }
        })
        model.state.observe(this) { state ->
            if (pendingSectionDestination != null && !state.busy && state.screen == AccountScreen.HOME) {
                val destination = pendingSectionDestination!!
                pendingSectionDestination = null
                navigateSection(destination)
                if (destination == "profile") return@observe
            }
            if (displayed != state.screen) {
                displayed = state.screen
                setContentView(when (state.screen) {
                    AccountScreen.WELCOME -> R.layout.activity_main
                    AccountScreen.LOGIN -> R.layout.activity_login
                    AccountScreen.REGISTER, AccountScreen.COMPLETE -> R.layout.activity_registro
                    AccountScreen.RECOVER -> R.layout.activity_recuperar
                    AccountScreen.HOME -> R.layout.activity_inicio
                    AccountScreen.PROFILE -> R.layout.activity_perfil
                    AccountScreen.EDIT -> R.layout.activity_editar_perfil
                })
                homeController?.dispose()
                homeController = if (state.screen == AccountScreen.HOME) HomeController(this, model, publications).also {
                    it.renderFeed(publications.state.value!!)
                    publications.refresh()
                } else null
                if (state.screen == AccountScreen.PROFILE) {
                    findViewById<View>(R.id.navPerfil).isSelected = true
                    click(R.id.navHome) { model.navigate(AccountScreen.HOME) }
                    click(R.id.navBuscar) { openSearch("") }
                    click(R.id.navMisReportes) { openReports() }
                    click(R.id.navPerfil) { findViewById<android.widget.ScrollView>(R.id.profileScroll).smoothScrollTo(0, 0) }
                    click(R.id.cardPerfilPublicaciones) { openReports("MIAS", "ACTIVA") }
                    click(R.id.cardPerfilRecuperados) { openReports("MIAS", "RECUPERADA") }
                    model.refreshActivitySummary()
                }
                when (state.screen) {
                    AccountScreen.WELCOME -> accessLink(R.id.txtRegistro, R.string.welcome_registration_link, onHero = true)
                    AccountScreen.LOGIN -> accessLink(R.id.txtRegistro, R.string.ir_registro)
                    AccountScreen.REGISTER -> accessLink(R.id.txtIrLogin, R.string.ya_cuenta_texto)
                    AccountScreen.RECOVER -> accessLink(R.id.txtVolverLogin, R.string.volver_login)
                    else -> Unit
                }
                click(R.id.btnIngresar) { model.navigate(AccountScreen.LOGIN) }
                click(R.id.txtRegistro) { model.navigate(AccountScreen.REGISTER) }
                click(R.id.txtIrLogin) { model.navigate(AccountScreen.LOGIN) }
                click(R.id.txtRecuperar) { model.navigate(AccountScreen.RECOVER) }
                click(R.id.txtVolverLogin) { model.back() }
                click(R.id.btnLogin) { model.submit("", text(R.id.etCorreo), text(R.id.etPassword)) }
                click(R.id.btnRegister) { model.submit(text(R.id.etNombre), text(R.id.etCorreo), text(R.id.etPassword), text(R.id.etTelefono)) }
                click(R.id.btnRecuperar) { model.recover(text(R.id.etCorreoRecuperar)) }
                click(R.id.btnAccesibilidad) { startActivity(Intent(this, AccesibilidadActivity::class.java)) }
                click(R.id.btnAyuda) { startActivity(Intent(this, AyudaActivity::class.java)) }
                click(R.id.btnEditarPerfil) { model.navigate(AccountScreen.EDIT) }
                click(R.id.btnLogout) { model.logout() }
                val openVerificationDialog = {
                    MaterialAlertDialogBuilder(this).setTitle("Verificar correo")
                        .setMessage("Abre el enlace enviado a tu correo para verificarlo. Puedes actualizar el estado o solicitar otro enlace.")
                        .setPositiveButton("Actualizar estado") { _, _ -> model.checkVerification() }
                        .setNeutralButton("Reenviar enlace") { _, _ -> model.sendVerification() }
                        .setNegativeButton("Cancelar", null).show()
                }
                click(R.id.txtVerificacion) { openVerificationDialog() }
                click(R.id.rowVerificacion) { openVerificationDialog() }
                click(R.id.btnEditarPerfilVolver) { if (model.state.value?.busy != true) model.back() }
                click(R.id.btnGuardarPerfil) {
                    val old = text(R.id.editContraseña); val new = text(R.id.editContraseñaNueva)
                    model.submit(text(R.id.editNombre), state.email, "", text(R.id.editTelefono), old, new)
                    label(R.id.editContraseña, ""); label(R.id.editContraseñaNueva, "")
                }
                val openPhotoPicker = { photoPicker.launch("image/*") }
                click(R.id.imgEditarFoto) { openPhotoPicker() }
                click(R.id.btnEditarFotoCamara) { openPhotoPicker() }
                click(R.id.txtCambiarFoto) { openPhotoPicker() }
                findViewById<View?>(R.id.imgEditarFoto)?.contentDescription = getString(R.string.edit_profile_change_photo)
                click(R.id.btnEliminar) {
                    val passwordContainer = layoutInflater.inflate(R.layout.dialog_eliminar_cuenta, null)
                    val password = passwordContainer.findViewById<EditText>(R.id.deletePassword)
                    passwordToggle(password, passwordContainer.findViewById(R.id.btnVerDeletePassword))
                    MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_VuelveAMi_MaterialAlertDialog_Danger)
                        .setTitle("Eliminar cuenta")
                        .setMessage("Se eliminarán tu acceso, perfil y foto. Esta acción no se puede deshacer. Confirma tu contraseña.")
                        .setView(passwordContainer).setNegativeButton("Cancelar", null)
                        .setPositiveButton("Eliminar cuenta") { _, _ ->
                            val value = password.text.toString(); password.text.clear(); model.deleteAccount(value)
                        }.show()
                }
                val loginPassword = findViewById<EditText?>(R.id.etPassword)
                val loginPasswordButton = findViewById<ImageButton?>(R.id.btnVerPassword)
                if (loginPassword != null && loginPasswordButton != null) passwordToggle(loginPassword, loginPasswordButton)
                if (state.screen == AccountScreen.EDIT) {
                    label(R.id.editNombre, state.name)
                    label(R.id.editCorreo, state.email)
                    label(R.id.editTelefono, state.phone)
                    label(R.id.editContraseña, "")
                    label(R.id.editContraseñaNueva, "")
                    findViewById<EditText?>(R.id.editCorreo)?.keyListener = null
                    findViewById<com.google.android.material.textfield.TextInputLayout?>(R.id.tilEditCorreo)?.isEndIconCheckable = false
                }
                if (state.screen == AccountScreen.RECOVER) label(R.id.etCorreoRecuperar, state.email)
                if (state.screen == AccountScreen.COMPLETE) {
                    label(R.id.etNombre, state.name); label(R.id.etTelefono, state.phone)
                    findViewById<View>(R.id.etCorreo).visibility = View.GONE
                    findViewById<View>(R.id.passwordContainer).visibility = View.GONE
                    label(R.id.txtTituloRegistro, "Completa tu perfil")
                    label(R.id.btnRegister, "Guardar perfil")
                    label(R.id.txtIrLogin, "Cerrar sesión")
                    click(R.id.txtIrLogin) { model.logout() }
                }
            }
            enable(findViewById(android.R.id.content), !state.busy)
            for (id in listOf(R.id.imgPerfilGrande, R.id.imgEditarFoto)) {
                findViewById<ImageView?>(id)?.let { if (state.avatar != null) it.setImageBitmap(state.avatar) else it.setImageResource(R.drawable.foto_perfil) }
            }
            label(R.id.txtNombrePerfil, state.name)
            label(R.id.txtCorreoPerfil, state.email)
            label(R.id.txtTelefonoPerfil, state.phone.ifBlank { "Sin teléfono registrado" })
            findViewById<TextView?>(R.id.txtVerificacion)?.apply {
                text = getString(if (state.verified) R.string.profile_verified_email else R.string.profile_unverified_email)
                setTextColor(ContextCompat.getColor(this@MainActivity, if (state.verified) R.color.app_accent_text else R.color.app_warning_text))
            }
            findViewById<ImageView?>(R.id.imgVerificacion)?.apply {
                setImageResource(if (state.verified) R.drawable.ic_verified_check else R.drawable.ic_info_outline)
                imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, if (state.verified) R.color.app_accent_text else R.color.app_warning_text))
            }
            label(R.id.txtPerfilTotalPublicaciones, when {
                state.ownReportsCount != null -> state.ownReportsCount.toString()
                state.summaryLoading -> "…"
                else -> "—"
            })
            label(R.id.txtPerfilTotalRecuperados, when {
                state.ownRecoveredCount != null -> state.ownRecoveredCount.toString()
                state.summaryLoading -> "…"
                else -> "—"
            })
            homeController?.render(state)
            if (state.screen == AccountScreen.WELCOME) publications.reset()
            label(R.id.txtEstado, state.message)
            if (state.screen == AccountScreen.PROFILE || state.screen == AccountScreen.EDIT) {
                findViewById<View?>(R.id.txtEstado)?.visibility = if (state.message.isNotBlank()) View.VISIBLE else View.GONE
            }
            findViewById<View?>(R.id.progress)?.visibility = if (state.busy) View.VISIBLE else View.GONE
        }
        publications.state.observe(this) { state -> homeController?.renderFeed(state) }
        model.notice.observe(this) { text ->
            if (text != null) {
                model.noticeShown()
                Snackbar.make(findViewById(android.R.id.content), text, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::accountModel.isInitialized) {
            accountModel.refreshVerification()
            when (accountModel.state.value?.screen) {
                AccountScreen.HOME -> publications.refresh()
                AccountScreen.PROFILE -> accountModel.refreshActivitySummary()
                else -> Unit
            }
        }
    }

    override fun onDestroy() {
        homeController?.dispose()
        super.onDestroy()
    }

    /** XML marks the action; its color follows the shared semantic palette. */
    private fun accessLink(id: Int, resource: Int, onHero: Boolean = false) {
        val label = findViewById<TextView>(id)
        val text = SpannableString(getText(resource))
        val colorRes = if (onHero) R.color.app_on_primary else R.color.app_accent_text
        text.getSpans(0, text.length, Annotation::class.java).filter { it.key == "role" && it.value == "action" }.forEach {
            text.setSpan(ForegroundColorSpan(ContextCompat.getColor(this, colorRes)),
                text.getSpanStart(it), text.getSpanEnd(it), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        label.text = text
    }

    private fun passwordToggle(field: EditText, button: ImageButton) {
        field.isSaveEnabled = false
        field.transformationMethod = PasswordTransformationMethod.getInstance()
        var visible = false
        button.setOnClickListener {
            val start = field.selectionStart
            val end = field.selectionEnd
            visible = !visible
            field.transformationMethod = if (visible) null else PasswordTransformationMethod.getInstance()
            if (start >= 0 && end >= 0) field.setSelection(start, end)
            button.setImageResource(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility)
            button.contentDescription = getString(if (visible) R.string.ocultar_contrasena else R.string.mostrar_contrasena)
        }
    }
}
