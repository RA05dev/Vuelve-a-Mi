package com.example.aplicacionesmoviles.ui

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val model = ViewModelProvider(this)[AccountViewModel::class.java]
        var displayed: AccountScreen? = null
        fun text(id: Int) = findViewById<EditText?>(id)?.text?.toString().orEmpty()
        fun click(id: Int, action: () -> Unit) { findViewById<View?>(id)?.setOnClickListener { action() } }
        fun label(id: Int, value: String) { findViewById<TextView?>(id)?.text = value }
        fun enable(view: View, enabled: Boolean) {
            if (view.isClickable || view is EditText) view.isEnabled = enabled
            if (view is ViewGroup) for (i in 0 until view.childCount) enable(view.getChildAt(i), enabled)
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (displayed == AccountScreen.WELCOME) finish() else model.back()
            }
        })
        model.state.observe(this) { state ->
            if (displayed != state.screen) {
                displayed = state.screen
                setContentView(when (state.screen) {
                    AccountScreen.WELCOME -> R.layout.activity_main
                    AccountScreen.LOGIN -> R.layout.activity_login
                    AccountScreen.REGISTER, AccountScreen.COMPLETE -> R.layout.activity_registro
                    AccountScreen.RECOVER -> R.layout.activity_recuperar
                    AccountScreen.PROFILE -> R.layout.activity_perfil
                    AccountScreen.EDIT -> R.layout.activity_editar_perfil
                })
                click(R.id.btnIngresar) { model.navigate(AccountScreen.LOGIN) }
                click(R.id.txtRegistro) { model.navigate(AccountScreen.REGISTER) }
                click(R.id.btnGoRegister) { model.navigate(AccountScreen.REGISTER) }
                click(R.id.txtIrLogin) { model.navigate(AccountScreen.LOGIN) }
                click(R.id.txtRecuperar) { model.navigate(AccountScreen.RECOVER) }
                click(R.id.txtVolverLogin) { model.back() }
                click(R.id.btnLogin) { model.submit("", text(R.id.etCorreo), text(R.id.etPassword)) }
                click(R.id.btnRegister) { model.submit(text(R.id.etNombre), text(R.id.etCorreo), text(R.id.etPassword), text(R.id.etTelefono)) }
                click(R.id.btnRecuperar) { model.recover(text(R.id.etCorreoRecuperar)) }
                click(R.id.btnEditarPerfil) { model.navigate(AccountScreen.EDIT) }
                click(R.id.btnOpTelefono) { model.navigate(AccountScreen.EDIT) }
                click(R.id.btnOpSeguridad) { model.navigate(AccountScreen.RECOVER) }
                click(R.id.btnVolver) { model.back() }
                click(R.id.btnVolverEditar) { model.back() }
                click(R.id.btnLogout) { model.logout() }
                click(R.id.btnGuardarPerfil) { model.submit(text(R.id.editNombre), state.email, "", text(R.id.editTelefono)) }
                if (state.screen == AccountScreen.EDIT) {
                    label(R.id.editNombre, state.name); label(R.id.editCorreo, state.email); label(R.id.editTelefono, state.phone)
                }
                if (state.screen == AccountScreen.RECOVER) label(R.id.etCorreoRecuperar, state.email)
                if (state.screen == AccountScreen.COMPLETE) {
                    label(R.id.etNombre, state.name); label(R.id.etTelefono, state.phone)
                    findViewById<View>(R.id.etCorreo).visibility = View.GONE
                    findViewById<View>(R.id.etPassword).visibility = View.GONE
                    label(R.id.txtTituloRegistro, "Completa tu perfil")
                    label(R.id.btnRegister, "Guardar perfil")
                    label(R.id.txtIrLogin, "Cerrar sesión")
                    click(R.id.txtIrLogin) { model.logout() }
                }
            }
            enable(findViewById(android.R.id.content), !state.busy)
            findViewById<View?>(R.id.editCorreo)?.isEnabled = false
            findViewById<View?>(R.id.switchAlertas)?.isEnabled = false
            label(R.id.txtNombrePerfil, state.name)
            label(R.id.txtCorreoPerfil, state.email)
            label(R.id.txtTelefonoPerfil, state.phone.ifBlank { "Sin teléfono registrado" })
            label(R.id.txtVerificacion, if (state.verified) "Correo verificado" else "Correo sin verificar")
            label(R.id.txtEstado, state.message)
            findViewById<View?>(R.id.progress)?.visibility = if (state.busy) View.VISIBLE else View.GONE
        }
    }
}
