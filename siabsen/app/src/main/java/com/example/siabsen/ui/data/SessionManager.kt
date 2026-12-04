package com.example.siabsen.ui.data


import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings.Global.putString
import android.view.Gravity.apply

object SessionManager {

    private const val PREF_NAME = "si_absen_session"

    private const val KEY_USER_ID = "user_id"
    private const val KEY_NIK = "nik"
    private const val KEY_NAMA = "nama_lengkap"
    private const val KEY_ROLE = "role"
    private const val KEY_TOKEN = "token"
    private const val KEY_EXPIRES_AT = "expires_at"

    private fun preferences(context: Context): SharedPreferences {
        return context.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )
    }

    fun saveSession(
        context: Context,
        data: LoginData
    ) {
        preferences(context).edit().apply {
            putString(KEY_USER_ID, data.userId)
            putString(KEY_NIK, data.nik)
            putString(KEY_NAMA, data.namaLengkap)
            putString(KEY_ROLE, data.role.trim().lowercase())
            putString(KEY_TOKEN, data.token)
            putString(KEY_EXPIRES_AT, data.expiresAt)
            apply()
        }
    }

    fun getUserId(context: Context): String {
        return preferences(context).getString(KEY_USER_ID, "") ?: ""
    }

    fun getNik(context: Context): String {
        return preferences(context).getString(KEY_NIK, "") ?: ""
    }

    fun getNama(context: Context): String {
        return preferences(context).getString(KEY_NAMA, "") ?: ""
    }

    fun getRole(context: Context): String {
        return preferences(context)
            .getString(KEY_ROLE, "") ?: ""
    }

    fun getToken(context: Context): String {
        return preferences(context).getString(KEY_TOKEN, "") ?: ""
    }

    fun getExpiresAt(context: Context): String {
        return preferences(context).getString(KEY_EXPIRES_AT, "") ?: ""
    }

    fun isLoggedIn(context: Context): Boolean {
        return getToken(context).isNotBlank()
    }

    fun clearSession(context: Context) {
        preferences(context).edit().clear().apply()
    }
}
