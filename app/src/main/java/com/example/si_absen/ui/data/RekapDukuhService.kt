
package com.example.si_absen.ui.data

import android.content.Context
import com.example.si_absen.data.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object RekapDukuhService {

    private const val REKAP_DUKUH_URL =
        "http://192.168.1.4/si_absen_api/rekap_dukuh.php"

    suspend fun getRekapDukuh(
        context: Context,
        bulan: String
    ): RekapDukuhResponse = withContext(Dispatchers.IO) {

        if (!bulan.matches(Regex("^\\d{4}-\\d{2}$"))) {
            throw Exception("Format periode rekap tidak valid.")
        }

        val token = SessionManager.getToken(context)

        if (token.isBlank()) {
            throw Exception("Sesi login tidak ditemukan. Silakan login kembali.")
        }

        val periode = URLEncoder.encode(bulan, "UTF-8")
        val connection = URL("$REKAP_DUKUH_URL?bulan=$periode")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            val responseCode = connection.responseCode

            val responseText = (
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    )?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: throw Exception("Server tidak memberikan respons.")

            val json = try {
                JSONObject(responseText)
            } catch (_: Exception) {
                throw Exception("Respons server bukan JSON yang valid.")
            }

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil rekap kehadiran Dukuh."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data rekap tidak ditemukan.")

            val ringkasanJson = data.optJSONObject("ringkasan")
                ?: throw Exception("Ringkasan rekap tidak ditemukan.")

            val ringkasan = RekapDukuhRingkasanApi(
                bulan = ringkasanJson.optString("bulan", bulan),
                labelBulan = ringkasanJson.optString(
                    "label_bulan",
                    bulan
                ),
                jumlahHariHadir = ringkasanJson.optInt(
                    "jumlah_hari_hadir",
                    0
                ),
                jumlahKegiatan = ringkasanJson.optInt(
                    "jumlah_kegiatan",
                    0
                )
            )

            val array = data.optJSONArray("riwayat")
                ?: org.json.JSONArray()

            val daftarRiwayat = mutableListOf<RiwayatRekapDukuhApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                daftarRiwayat.add(
                    RiwayatRekapDukuhApi(
                        tanggal = item.optString("tanggal", ""),
                        jamMasuk = if (item.isNull("jam_masuk")) {
                            ""
                        } else {
                            item.optString("jam_masuk", "")
                        },
                        jamPulang = if (item.isNull("jam_pulang")) {
                            ""
                        } else {
                            item.optString("jam_pulang", "")
                        },
                        jumlahKegiatan = item.optInt(
                            "jumlah_kegiatan",
                            0
                        ),
                        status = item.optString("status", "")
                    )
                )
            }

            RekapDukuhResponse(
                ringkasan = ringkasan,
                riwayat = daftarRiwayat
            )

        } finally {
            connection.disconnect()
        }
    }
}
