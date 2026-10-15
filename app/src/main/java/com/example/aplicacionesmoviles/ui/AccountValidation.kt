package com.example.aplicacionesmoviles.ui

object AccountValidation {
    fun validName(value: String) = value.trim().length in 1..100
    fun validEmail(value: String) = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""").matches(value.trim())
    fun validPassword(value: String) = value.length >= 6
}
