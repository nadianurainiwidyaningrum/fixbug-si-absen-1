package com.example.siabsen.ui.data


data class LoginResponse(
    val success: Boolean,
    val message: String,
    val data: LoginData?
)

data class LoginData(
    val userId: String,
    val nik: String,
    val namaLengkap: String,
    val role: String,
    val token: String,
    val expiresAt: String
)
