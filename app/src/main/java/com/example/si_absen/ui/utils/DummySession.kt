
package com.example.si_absen.ui.utils

object DummySession {

    var userId: Int = 0

    var nama: String = ""

    var username: String = ""

    var role: String = ""

    var isLoggedIn: Boolean = false

    fun setSession(
        id: Int,
        namaLengkap: String,
        nik: String,
        roleUser: String
    ) {
        userId = id
        nama = namaLengkap
        username = nik
        role = roleUser.lowercase()
        isLoggedIn = true
    }

    fun clearSession() {
        userId = 0
        nama = ""
        username = ""
        role = ""
        isLoggedIn = false
    }
}
