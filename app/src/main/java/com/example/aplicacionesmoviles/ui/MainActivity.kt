package com.example.aplicacionesmoviles.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val model = ViewModelProvider(this)[AccountViewModel::class.java]
        val name = findViewById<EditText>(R.id.etNombre)
        val email = findViewById<EditText>(R.id.etCorreo)
        val password = findViewById<EditText>(R.id.etPassword)
        val primary = findViewById<Button>(R.id.btnPrimary)
        val switch = findViewById<Button>(R.id.btnSwitch)
        val recovery = findViewById<Button>(R.id.btnRecover)
        val logout = findViewById<Button>(R.id.btnLogout)
        var previous: AccountState? = null
        primary.setOnClickListener { model.submit(name.text.toString(), email.text.toString(), password.text.toString()) }
        switch.setOnClickListener { model.switchScreen() }
        recovery.setOnClickListener { model.recover(email.text.toString()) }
        logout.setOnClickListener { model.logout() }
        model.state.observe(this) { state ->
            val login = state.screen == AccountScreen.LOGIN
            val register = state.screen == AccountScreen.REGISTER
            val profile = state.screen == AccountScreen.PROFILE
            val unauthenticated = login || register
            name.visibility = if (login) View.GONE else View.VISIBLE
            email.visibility = if (unauthenticated) View.VISIBLE else View.GONE
            password.visibility = email.visibility
            switch.visibility = email.visibility
            recovery.visibility = if (login) View.VISIBLE else View.GONE
            logout.visibility = if (unauthenticated) View.GONE else View.VISIBLE
            if (previous?.screen != state.screen) {
                password.text.clear()
                name.setText(state.name)
                if (unauthenticated) email.text.clear()
            } else if (previous?.name != state.name) name.setText(state.name)
            findViewById<TextView>(R.id.txtTitulo).setText(when (state.screen) {
                AccountScreen.LOGIN -> R.string.login_titulo
                AccountScreen.REGISTER -> R.string.registro_titulo
                AccountScreen.COMPLETE -> R.string.completar_titulo
                AccountScreen.PROFILE -> R.string.perfil_titulo
            })
            primary.setText(when (state.screen) {
                AccountScreen.LOGIN -> R.string.ingresar
                AccountScreen.REGISTER -> R.string.registro_accion
                AccountScreen.COMPLETE -> R.string.completar
                AccountScreen.PROFILE -> R.string.guardar
            })
            switch.setText(if (login) R.string.ir_registro else R.string.ir_login)
            findViewById<TextView>(R.id.txtIdentidad).text = when {
                profile -> getString(R.string.saludo, state.name) + "\n" + state.email
                !unauthenticated -> state.email
                else -> ""
            }
            findViewById<TextView>(R.id.txtEstado).text = state.message
            findViewById<View>(R.id.progress).visibility = if (state.busy) View.VISIBLE else View.GONE
            listOf(primary, switch, recovery, logout, name, email, password).forEach { it.isEnabled = !state.busy }
            previous = state
        }
    }
}
