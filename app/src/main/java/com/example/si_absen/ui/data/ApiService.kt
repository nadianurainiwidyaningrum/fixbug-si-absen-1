
package com.example.si_absen.ui.data


import java.util.TimeZone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.Settings
import com.example.si_absen.data.LoginData
import com.example.si_absen.data.LoginResponse
import com.example.si_absen.data.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

// =====================================================
// MODEL UMUM
// =====================================================

data class AttendanceResponse(
    val success: Boolean,
    val message: String,
    val data: JSONObject?
)

data class ProfilPegawaiResponse(
    val nik: String,
    val namaLengkap: String,
    val jabatan: String,
    val nomorWhatsapp: String,
    val email: String
)

data class JadwalKerjaApi(
    val hari: String,
    val jamMasuk: String,
    val jamPulang: String,
    val keterangan: String
)

data class NotifikasiApi(
    val id: String,
    val judul: String,
    val pesan: String,
    val tanggal: String,
    val waktu: String,
    val tipe: String,
    val sudahDibaca: Boolean
)

// =====================================================
// MODEL PENGATURAN SISTEM
// =====================================================

data class PengaturanSistemApi(
    val batasPerangkat: Int = 2,
    val jamMasuk: String = "08:00",
    val jamMasukPegawai: String = "08:00",
    val jamMasukDukuh: String = "fleksibel",
    val jamPulang: String = "16:00",
    val jamPulangJumat: String = "15:00",
    val masaSesiTidakAktif: Int = 7,
    val notifikasiAktif: Boolean = true,
    val offlineSyncAktif: Boolean = true,
    val radiusAbsensiMeter: Int = 25,
    val toleransiMenit: Int = 15,
    val validasiGps: Boolean = true,
    val wajibFoto: Boolean = true
)

data class DetailPengaturanSistemApi(
    val kunci: String,
    val nilai: String,
    val keterangan: String,
    val updatedAt: String
)

data class PengaturanSistemResponse(
    val pengaturan: PengaturanSistemApi,
    val detail: List<DetailPengaturanSistemApi>
)

// =====================================================
// MODEL DASHBOARD ADMIN
// =====================================================

data class DashboardAdminResponse(
    val userId: String,
    val nik: String,
    val namaLengkap: String,
    val totalPegawai: Int,
    val totalDukuh: Int,
    val hadirHariIni: Int,
    val tanggal: String
)

// =====================================================
// MODEL PEGAWAI
// =====================================================

data class PegawaiApi(
    val id: String,
    val nik: String,
    val namaLengkap: String,
    val nomorWhatsapp: String,
    val email: String,
    val jabatan: String,
    val wilayah: String,
    val alamat: String,
    val status: String,
    val createdAt: String
)

data class DataPegawaiResponse(
    val total: Int,
    val jumlahDitemukan: Int,
    val pegawai: List<PegawaiApi>
)

data class DetailPegawaiApi(
    val id: String,
    val nik: String,
    val namaLengkap: String,
    val nomorWhatsapp: String,
    val email: String,
    val jabatan: String,
    val wilayah: String,
    val alamat: String,
    val status: String,
    val createdAt: String
)

data class RiwayatAbsensiPegawaiApi(
    val id: String,
    val jenisAbsensi: String,
    val kategoriKegiatan: String,
    val tanggal: String,
    val waktuAbsensi: String,
    val keterangan: String,
    val statusVerifikasi: String,
    val catatanAdmin: String
)

data class DetailPegawaiResponse(
    val pegawai: DetailPegawaiApi,
    val totalRiwayat: Int,
    val riwayat: List<RiwayatAbsensiPegawaiApi>
)

data class DashboardDukuhRingkasanApi(
    val bulan: String,
    val labelBulan: String,
    val jumlahHariHadir: Int,
    val jumlahKegiatan: Int
)

data class DashboardDukuhAbsensiHariIniApi(
    val tanggal: String,
    val status: String,
    val jamMasuk: String?,
    val jamPulang: String?
)

data class DashboardDukuhKegiatanApi(
    val id: String,
    val tanggal: String,
    val waktu: String,
    val waktuAbsensi: String,
    val namaKegiatan: String,
    val kategoriKegiatan: String,
    val keterangan: String,
    val fotoPath: String,
    val latitude: String,
    val longitude: String,
    val statusVerifikasi: String
)

data class DashboardDukuhResponse(
    val profil: DashboardDukuhProfilApi,
    val ringkasan: DashboardDukuhRingkasanApi,
    val absensiHariIni: DashboardDukuhAbsensiHariIniApi,
    val kegiatanTerakhir: List<DashboardDukuhKegiatanApi>,
    val jumlahKegiatanTerakhir: Int
)
// =====================================================
// MODEL DUKUH
// =====================================================

data class DukuhApi(
    val id: String,
    val nik: String,
    val namaLengkap: String,
    val nomorWhatsapp: String,
    val jabatan: String,
    val wilayah: String,
    val alamat: String,
    val status: String,
    val createdAt: String
)

data class DataDukuhResponse(
    val total: Int,
    val jumlahDitemukan: Int,
    val dukuh: List<DukuhApi>
)

data class DetailDukuhApi(
    val id: String,
    val nik: String,
    val namaLengkap: String,
    val nomorWhatsapp: String,
    val jabatan: String,
    val wilayah: String,
    val alamat: String,
    val status: String,
    val createdAt: String
)

data class RiwayatAbsensiDukuhApi(
    val id: String,
    val jenisAbsensi: String,
    val kategoriKegiatan: String,
    val tanggal: String,
    val waktuAbsensi: String,
    val keterangan: String,
    val statusVerifikasi: String,
    val catatanAdmin: String
)

data class DetailDukuhResponse(
    val dukuh: DetailDukuhApi,
    val totalRiwayat: Int,
    val riwayat: List<RiwayatAbsensiDukuhApi>
)


// =====================================================
// MODEL LAPORAN ADMIN
// =====================================================

data class RingkasanLaporanApi(
    val totalPegawai: Int,
    val totalDukuh: Int,
    val totalKehadiran: Int,
    val totalMasuk: Int,
    val totalPulang: Int,
    val totalKegiatan: Int
)

data class LaporanAbsensiApi(
    val id: String,
    val userId: String,
    val nik: String,
    val namaLengkap: String,
    val jabatan: String,
    val wilayah: String,
    val roleId: Int,
    val namaRole: String,
    val jenisAbsensi: String,
    val kategoriKegiatan: String,
    val tanggal: String,
    val waktuAbsensi: String,
    val keterangan: String,
    val fotoPath: String,
    val latitude: String,
    val longitude: String,
    val akurasiLokasi: String,
    val jarakMeter: String,
    val statusVerifikasi: String,
    val catatanAdmin: String,
    val createdAt: String
)

data class LaporanAdminResponse(
    val periode: String,
    val tanggalMulai: String,
    val tanggalAkhir: String,
    val jenisLaporan: String,
    val userId: String?,
    val ringkasan: RingkasanLaporanApi,
    val totalData: Int,
    val laporan: List<LaporanAbsensiApi>
)

// =====================================================
// MODEL MONITORING LOKASI ADMIN
// =====================================================

data class MonitoringLokasiApi(
    val userId: String,
    val nik: String,
    val namaLengkap: String,
    val jabatan: String,
    val absensiId: String,
    val jenisAbsensi: String,
    val waktuAbsensi: String,
    val latitude: String,
    val longitude: String,
    val akurasiLokasi: String,
    val jarakMeter: Double?,
    val statusLokasi: String
)

data class RingkasanMonitoringLokasiApi(
    val totalPengguna: Int,
    val dalamRadius: Int,
    val luarRadius: Int,
    val belumAdaLokasi: Int
)

data class MonitoringLokasiResponse(
    val ringkasan: RingkasanMonitoringLokasiApi,
    val radiusPegawaiMeter: Int,
    val lokasi: List<MonitoringLokasiApi>
)

// =====================================================
// MODEL PENGUMUMAN ADMIN
// =====================================================

data class PengumumanApi(
    val id: String,
    val adminId: String,
    val judul: String,
    val isi: String,
    val prioritas: String,
    val tanggalMulai: String,
    val tanggalSelesai: String,
    val status: String,
    val createdAt: String
)

data class PengumumanResponse(
    val total: Int,
    val pengumuman: List<PengumumanApi>
)

// =====================================================
// MODEL MONITORING ABSENSI ADMIN
// =====================================================

data class RiwayatMonitoringAbsensiApi(
    val id: String,
    val jenisAbsensi: String,
    val kategoriKegiatan: String,
    val tanggal: String,
    val waktuAbsensi: String,
    val keterangan: String,
    val fotoPath: String,
    val latitude: String,
    val longitude: String,
    val akurasiLokasi: String,
    val jarakMeter: String,
    val statusVerifikasi: String,
    val catatanAdmin: String
)

data class MonitoringAbsensiApi(
    val userId: String,
    val nik: String,
    val namaLengkap: String,
    val jabatan: String,
    val wilayah: String,
    val statusPengguna: String,
    val role: String,
    val jamMasuk: String,
    val jamPulang: String,
    val jamKegiatanTerakhir: String,
    val jumlahHariHadir: Int,
    val jumlahPulang: Int,
    val jumlahKegiatan: Int,
    val statusVerifikasiMasuk: String,
    val statusAbsensi: String,
    val riwayatAbsensi: List<RiwayatMonitoringAbsensiApi> = emptyList()
)

data class RingkasanMonitoringApi(
    val totalPengguna: Int,
    val totalPegawai: Int,
    val totalDukuh: Int,
    val hadir: Int,
    val belumHadir: Int
)

data class MonitoringAbsensiResponse(
    val bulan: String,
    val labelBulan: String,
    val ringkasan: RingkasanMonitoringApi,
    val jumlahDitemukan: Int,
    val monitoring: List<MonitoringAbsensiApi>
)

data class KegiatanDusunApi(
    val id: Int,
    val namaKegiatan: String,
    val tanggalKegiatan: String,
    val lokasi: String,
    val latitude: Double?,
    val longitude: Double?,
    val deskripsi: String,
    val fotoPath: String,
    val status: String
)


data class DashboardDukuhProfilApi(
    val userId: String,
    val nik: String,
    val namaLengkap: String,
    val nomorWhatsapp: String,
    val email: String,
    val jabatan: String,
    val wilayah: String,
    val alamat: String,
    val fotoProfil: String,
    val roleId: Int,
    val role: String,
    val status: String
)


// =====================================================
// API SERVICE
// =====================================================

object ApiService {

    private const val BASE_URL = "http://192.168.1.4/si_absen_api/"

    private const val PENGUMUMAN_URL =
        BASE_URL + "pengumuman.php"
    private const val DETAIL_KEGIATAN_URL = BASE_URL + "detail_kegiatan.php"
    private const val LOGIN_URL = BASE_URL + "login.php"
    private const val ABSEN_MASUK_URL = BASE_URL + "absensi_masuk_perbaikan.php"
    private const val ABSEN_PULANG_URL = BASE_URL + "absensi_pulang.php"
    private const val ABSEN_KEGIATAN_URL = BASE_URL + "absensi_kegiatan.php"
    private const val RIWAYAT_PEGAWAI_URL = BASE_URL + "riwayat_pegawaidukuh.php"
    private const val PROFIL_PEGAWAI_URL = BASE_URL + "profil_alluser.php"
    private const val PROFIL_DUKUH_URL =
        BASE_URL + "profil_alluser.php"
    private const val UPDATE_PROFIL_PEGAWAI_URL = BASE_URL + "update_profil_pegawai.php"
    private const val JADWAL_KERJA_URL = BASE_URL + "jadwal_kerja.php"
    private const val NOTIFIKASI_URL = BASE_URL + "notifikasi_pegawai.php"
    private const val UPDATE_NOTIFIKASI_URL = BASE_URL + "tandai_notifikasi_dibaca.php"
    private const val LOGOUT_URL = BASE_URL + "logout.php"
    private const val DASHBOARD_ADMIN_URL = BASE_URL + "dashboard_admin.php"
    private const val DATA_PEGAWAI_URL = BASE_URL + "data_pegawai.php"
    private const val TAMBAH_PEGAWAI_URL = BASE_URL + "tambah_pegawai.php"
    private const val DETAIL_PEGAWAI_URL = BASE_URL + "detail_pegawai.php"
    private const val DATA_DUKUH_URL = BASE_URL + "data_dukuh.php"
    private const val TAMBAH_DUKUH_URL = BASE_URL + "tambah_pegawai.php"
    private const val DETAIL_DUKUH_URL = BASE_URL + "detail_dukuh.php"
    private const val LAPORAN_ADMIN_URL = BASE_URL + "laporan.php"
    private const val LOG_AKTIVITAS_ADMIN_URL = BASE_URL + "log_aktivitas.php"
    private const val MONITORING_ABSENSI_URL = BASE_URL + "monitoring_absensi.php"
    private const val MONITORING_LOKASI_URL = BASE_URL + "monitoring_lokasi.php"
    private const val DASHBOARD_DUKUH_URL =
        BASE_URL + "dashboard_dukuh.php"
    private const val TAMBAH_KEGIATAN_DUSUN_URL =
        BASE_URL + "tambah_kegiatan_dusun.php"
    private const val DAFTAR_KEGIATAN_DUSUN_URL =
        BASE_URL + "daftar_kegiatan_dusun.php"
    // Endpoint Pengaturan Sistem
    private const val PENGATURAN_SISTEM_URL =
        BASE_URL + "pengaturan_sistem.php"
    private const val UBAH_AKUN_URL = BASE_URL + "ubah_akun.php"
// HELER WAKTU
    private fun waktuPresensiSekarang(): String {
        return SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.getDefault()
        ).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    }

    // =====================================================
    // HELPER TOKEN
    // =====================================================

    private fun getTokenWajib(context: Context): String {
        val token = SessionManager.getToken(context)

        if (token.isBlank()) {
            throw Exception(
                "Sesi login tidak ditemukan. Silakan login kembali."
            )
        }

        return token
    }

    // =====================================================
    // HELPER RESPONS SERVER
    // =====================================================


    private fun bacaRespons(
        connection: HttpURLConnection
    ): JSONObject {

        val statusCode = connection.responseCode

        val responseStream = if (statusCode in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val responseText = responseStream
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?.trim()
            ?: throw Exception(
                "Server tidak memberikan respons. Kode HTTP: $statusCode"
            )

        // Periksa apakah respons kosong
        if (responseText.isBlank()) {
            throw Exception(
                "Respons server kosong. Kode HTTP: $statusCode"
            )
        }

        // Periksa apakah respons benar-benar JSON
        if (!responseText.startsWith("{")) {

            val cuplikanError = responseText
                .replace(Regex("<[^>]*>"), " ")
                .replace(Regex("\\s+"), " ")
                .take(500)

            throw Exception(
                "Respons server bukan JSON.\n" +
                        "Kode HTTP: $statusCode\n" +
                        "Isi respons: $cuplikanError"
            )
        }

        return try {
            JSONObject(responseText)
        } catch (e: Exception) {
            throw Exception(
                "Format JSON dari server tidak valid. " +
                        "Kode HTTP: $statusCode. " +
                        "Detail: ${e.message}"
            )
        }
    }


    private fun buatAttendanceResponse(
        json: JSONObject
    ): AttendanceResponse {
        return AttendanceResponse(
            success = json.optBoolean("success", false),
            message = json.optString(
                "message",
                "Tidak ada pesan dari server."
            ),
            data = json.optJSONObject("data")
        )
    }

    private fun nilaiString(
        json: JSONObject,
        key: String
    ): String {
        return json.optString(key, "")
            .takeUnless { it == "null" } ?: ""
    }

    // =====================================================
    // PENGATURAN SISTEM: AMBIL DATA DARI MYSQL
    // =====================================================

    suspend fun getPengaturanSistem(
        context: Context
    ): PengaturanSistemResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val connection =
            URL(PENGATURAN_SISTEM_URL).openConnection() as HttpURLConnection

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

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil pengaturan sistem."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data pengaturan sistem kosong.")

            val pengaturanJson = data.optJSONObject("pengaturan")
                ?: throw Exception("Pengaturan sistem tidak ditemukan.")

            val pengaturan = PengaturanSistemApi(
                batasPerangkat = pengaturanJson.optInt(
                    "batas_perangkat",
                    2
                ),
                jamMasuk = nilaiString(
                    pengaturanJson,
                    "jam_masuk"
                ).ifBlank { "08:00" },
                jamMasukPegawai = nilaiString(
                    pengaturanJson,
                    "jam_masuk_pegawai"
                ).ifBlank {
                    nilaiString(pengaturanJson, "jam_masuk")
                        .ifBlank { "08:00" }
                },
                jamMasukDukuh = nilaiString(
                    pengaturanJson,
                    "jam_masuk_dukuh"
                ).ifBlank { "fleksibel" },
                jamPulang = nilaiString(
                    pengaturanJson,
                    "jam_pulang"
                ).ifBlank { "16:00" },
                jamPulangJumat = nilaiString(
                    pengaturanJson,
                    "jam_pulang_jumat"
                ).ifBlank { "15:00" },
                masaSesiTidakAktif = pengaturanJson.optInt(
                    "masa_sesi_tidak_aktif",
                    7
                ),
                notifikasiAktif = pengaturanJson.optInt(
                    "notifikasi_aktif",
                    1
                ) == 1,
                offlineSyncAktif = pengaturanJson.optInt(
                    "offline_sync_aktif",
                    1
                ) == 1,
                radiusAbsensiMeter = pengaturanJson.optInt(
                    "radius_absensi_meter",
                    25
                ),
                toleransiMenit = pengaturanJson.optInt(
                    "toleransi_menit",
                    15
                ),
                validasiGps = pengaturanJson.optInt(
                    "validasi_gps",
                    1
                ) == 1,
                wajibFoto = pengaturanJson.optInt(
                    "wajib_foto",
                    1
                ) == 1
            )

            val detailArray = data.optJSONArray("detail")
                ?: org.json.JSONArray()

            val daftarDetail =
                mutableListOf<DetailPengaturanSistemApi>()

            for (i in 0 until detailArray.length()) {
                val item = detailArray.optJSONObject(i) ?: continue

                daftarDetail.add(
                    DetailPengaturanSistemApi(
                        kunci = nilaiString(item, "kunci"),
                        nilai = nilaiString(item, "nilai"),
                        keterangan = nilaiString(item, "keterangan"),
                        updatedAt = nilaiString(item, "updated_at")
                    )
                )
            }

            PengaturanSistemResponse(
                pengaturan = pengaturan,
                detail = daftarDetail
            )

        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // PENGATURAN SISTEM: SIMPAN KE MYSQL
    // =====================================================

    suspend fun simpanPengaturanSistem(
        context: Context,
        pengaturan: PengaturanSistemApi
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (pengaturan.radiusAbsensiMeter !in 1..5000) {
            throw Exception("Radius absensi harus 1 sampai 5000 meter.")
        }

        if (pengaturan.toleransiMenit !in 0..180) {
            throw Exception("Toleransi harus 0 sampai 180 menit.")
        }

        if (pengaturan.batasPerangkat !in 1..10) {
            throw Exception("Batas perangkat harus 1 sampai 10.")
        }

        if (pengaturan.masaSesiTidakAktif !in 1..365) {
            throw Exception("Masa sesi harus 1 sampai 365 hari.")
        }

        val formatJam = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

        if (!pengaturan.jamMasukPegawai.matches(formatJam)) {
            throw Exception("Format jam masuk Pegawai harus HH:mm.")
        }

        if (
            pengaturan.jamMasukDukuh != "fleksibel" &&
            !pengaturan.jamMasukDukuh.matches(formatJam)
        ) {
            throw Exception(
                "Jam masuk Dukuh harus HH:mm atau fleksibel."
            )
        }

        if (!pengaturan.jamPulang.matches(formatJam)) {
            throw Exception("Format jam pulang harus HH:mm.")
        }

        if (!pengaturan.jamPulangJumat.matches(formatJam)) {
            throw Exception("Format jam pulang Jumat harus HH:mm.")
        }

        val requestPengaturan = JSONObject().apply {
            put("radius_absensi_meter", pengaturan.radiusAbsensiMeter)
            put("jam_masuk_pegawai", pengaturan.jamMasukPegawai)
            put("jam_masuk_dukuh", pengaturan.jamMasukDukuh)
            put("jam_pulang", pengaturan.jamPulang)
            put("jam_pulang_jumat", pengaturan.jamPulangJumat)
            put("toleransi_menit", pengaturan.toleransiMenit)
            put("validasi_gps", if (pengaturan.validasiGps) 1 else 0)
            put("wajib_foto", if (pengaturan.wajibFoto) 1 else 0)
            put("notifikasi_aktif", if (pengaturan.notifikasiAktif) 1 else 0)
            put("offline_sync_aktif", if (pengaturan.offlineSyncAktif) 1 else 0)
            put("batas_perangkat", pengaturan.batasPerangkat)
            put("masa_sesi_tidak_aktif", pengaturan.masaSesiTidakAktif)
        }

        val requestJson = JSONObject().apply {
            put("pengaturan", requestPengaturan)
        }

        val connection =
            URL(PENGATURAN_SISTEM_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.outputStream.use { output ->
                output.write(
                    requestJson.toString().toByteArray(Charsets.UTF_8)
                )
                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // DASHBOARD ADMIN
    // =====================================================

    suspend fun getDashboardAdmin(
        context: Context
    ): DashboardAdminResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val connection =
            URL(DASHBOARD_ADMIN_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil data dashboard Admin."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data dashboard Admin kosong.")
            val admin = data.optJSONObject("admin")
                ?: throw Exception("Data profil Admin tidak ditemukan.")
            val statistik = data.optJSONObject("statistik")
                ?: throw Exception("Data statistik Admin tidak ditemukan.")

            DashboardAdminResponse(
                userId = admin.optString("user_id"),
                nik = admin.optString("nik"),
                namaLengkap = admin.optString("nama_lengkap"),
                totalPegawai = statistik.optInt("total_pegawai", 0),
                totalDukuh = statistik.optInt("total_dukuh", 0),
                hadirHariIni = statistik.optInt("hadir_hari_ini", 0),
                tanggal = data.optString("tanggal")
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN PEGAWAI: AMBIL DATA PEGAWAI
    // =====================================================

    suspend fun getDataPegawai(
        context: Context,
        search: String = ""
    ): DataPegawaiResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val urlString = if (search.isNotBlank()) {
            "$DATA_PEGAWAI_URL?search=${URLEncoder.encode(search.trim(), "UTF-8")}"
        } else {
            DATA_PEGAWAI_URL
        }

        val connection = URL(urlString).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil data Pegawai."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data Pegawai kosong.")
            val array = data.optJSONArray("pegawai")
                ?: throw Exception("Daftar Pegawai tidak ditemukan.")

            val daftar = mutableListOf<PegawaiApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                daftar.add(
                    PegawaiApi(
                        id = item.optString("id"),
                        nik = item.optString("nik"),
                        namaLengkap = item.optString("nama_lengkap"),
                        nomorWhatsapp = item.optString("nomor_whatsapp"),
                        email = item.optString("email"),
                        jabatan = item.optString("jabatan"),
                        wilayah = nilaiString(item, "wilayah"),
                        alamat = nilaiString(item, "alamat"),
                        status = item.optString("status"),
                        createdAt = item.optString("created_at")
                    )
                )
            }

            DataPegawaiResponse(
                total = data.optInt("total", 0),
                jumlahDitemukan = data.optInt("jumlah_ditemukan", daftar.size),
                pegawai = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN PEGAWAI: TAMBAH PEGAWAI
    // =====================================================

    suspend fun tambahPegawai(
        context: Context,
        nik: String,
        namaLengkap: String,
        nomorWhatsapp: String,
        email: String,
        jabatan: String,
        wilayah: String,
        alamat: String,
        password: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        if (nik.isBlank()) throw Exception("NIK wajib diisi.")
        if (namaLengkap.isBlank()) throw Exception("Nama lengkap wajib diisi.")
        if (jabatan.isBlank()) throw Exception("Jabatan wajib diisi.")
        if (nomorWhatsapp.isBlank()) throw Exception("Nomor WhatsApp wajib diisi.")
        if (password.isBlank()) throw Exception("Password wajib diisi.")

        val connection = URL(TAMBAH_PEGAWAI_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("nik", nik.trim())
                put("nama_lengkap", namaLengkap.trim())
                put("nomor_whatsapp", nomorWhatsapp.trim())
                put("email", email.trim())
                put("jabatan", jabatan.trim())
                put("wilayah", wilayah.trim())
                put("alamat", alamat.trim())
                put("password", password)
                put("jenis_akun", "pegawai")
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN PEGAWAI: DETAIL PEGAWAI
    // =====================================================

    suspend fun getDetailPegawai(
        context: Context,
        id: Int
    ): DetailPegawaiResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        if (id <= 0) throw Exception("ID Pegawai tidak valid.")

        val connection = URL(
            "$DETAIL_PEGAWAI_URL?id=${URLEncoder.encode(id.toString(), "UTF-8")}"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil detail Pegawai."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data detail Pegawai kosong.")
            val p = data.optJSONObject("pegawai")
                ?: throw Exception("Data Pegawai tidak ditemukan.")

            val pegawai = DetailPegawaiApi(
                id = p.optString("id"),
                nik = p.optString("nik"),
                namaLengkap = p.optString("nama_lengkap"),
                nomorWhatsapp = p.optString("nomor_whatsapp"),
                email = p.optString("email"),
                jabatan = p.optString("jabatan"),
                wilayah = nilaiString(p, "wilayah"),
                alamat = nilaiString(p, "alamat"),
                status = p.optString("status"),
                createdAt = p.optString("created_at")
            )

            val array = data.optJSONArray("riwayat") ?: org.json.JSONArray()
            val riwayat = mutableListOf<RiwayatAbsensiPegawaiApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                riwayat.add(
                    RiwayatAbsensiPegawaiApi(
                        id = item.optString("id"),
                        jenisAbsensi = item.optString("jenis_absensi"),
                        kategoriKegiatan = item.optString("kategori_kegiatan"),
                        tanggal = item.optString("tanggal"),
                        waktuAbsensi = item.optString("waktu_absensi"),
                        keterangan = item.optString("keterangan"),
                        statusVerifikasi = item.optString("status_verifikasi"),
                        catatanAdmin = item.optString("catatan_admin")
                    )
                )
            }

            DetailPegawaiResponse(
                pegawai = pegawai,
                totalRiwayat = data.optInt("total_riwayat", riwayat.size),
                riwayat = riwayat
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN DUKUH: AMBIL DATA DUKUH
    // =====================================================

    suspend fun getDataDukuh(
        context: Context,
        search: String = ""
    ): DataDukuhResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val urlString = if (search.isNotBlank()) {
            "$DATA_DUKUH_URL?search=${URLEncoder.encode(search.trim(), "UTF-8")}"
        } else {
            DATA_DUKUH_URL
        }

        val connection = URL(urlString).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil data Dukuh."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data Dukuh kosong.")
            val array = data.optJSONArray("dukuh")
                ?: throw Exception("Daftar Dukuh tidak ditemukan.")

            val daftar = mutableListOf<DukuhApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                daftar.add(
                    DukuhApi(
                        id = item.optString("id"),
                        nik = item.optString("nik"),
                        namaLengkap = item.optString("nama_lengkap"),
                        nomorWhatsapp = item.optString("nomor_whatsapp"),
                        jabatan = item.optString("jabatan"),
                        wilayah = item.optString("wilayah"),
                        alamat = item.optString("alamat"),
                        status = item.optString("status"),
                        createdAt = item.optString("created_at")
                    )
                )
            }

            DataDukuhResponse(
                total = data.optInt("total", 0),
                jumlahDitemukan = data.optInt("jumlah_ditemukan", daftar.size),
                dukuh = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN DUKUH: TAMBAH DUKUH
    // =====================================================

    suspend fun tambahDukuh(
        context: Context,
        nik: String,
        namaLengkap: String,
        nomorWhatsapp: String,
        wilayah: String,
        jabatan: String,
        alamat: String,
        password: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        if (nik.isBlank()) throw Exception("NIK wajib diisi.")
        if (namaLengkap.isBlank()) throw Exception("Nama lengkap wajib diisi.")
        if (wilayah.isBlank()) throw Exception("Wilayah wajib diisi.")
        if (password.isBlank()) throw Exception("Password wajib diisi.")

        val connection = URL(TAMBAH_DUKUH_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("jenis_akun", "dukuh")
                put("nik", nik.trim())
                put("nama_lengkap", namaLengkap.trim())
                put("nomor_whatsapp", nomorWhatsapp.trim())
                put("wilayah", wilayah.trim())
                put("jabatan", jabatan.trim())
                put("alamat", alamat.trim())
                put("password", password)
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN DUKUH: DETAIL DUKUH
    // =====================================================

    suspend fun getDetailDukuh(
        context: Context,
        id: Int
    ): DetailDukuhResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        if (id <= 0) throw Exception("ID Dukuh tidak valid.")

        val connection = URL(
            "$DETAIL_DUKUH_URL?id=${URLEncoder.encode(id.toString(), "UTF-8")}"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil detail Dukuh."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data detail Dukuh kosong.")
            val d = data.optJSONObject("dukuh")
                ?: throw Exception("Data Dukuh tidak ditemukan.")

            val dukuh = DetailDukuhApi(
                id = d.optString("id"),
                nik = d.optString("nik"),
                namaLengkap = d.optString("nama_lengkap"),
                nomorWhatsapp = d.optString("nomor_whatsapp"),
                jabatan = d.optString("jabatan"),
                wilayah = d.optString("wilayah"),
                alamat = d.optString("alamat"),
                status = d.optString("status"),
                createdAt = d.optString("created_at")
            )

            val array = data.optJSONArray("riwayat") ?: org.json.JSONArray()
            val riwayat = mutableListOf<RiwayatAbsensiDukuhApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                riwayat.add(
                    RiwayatAbsensiDukuhApi(
                        id = item.optString("id"),
                        jenisAbsensi = item.optString("jenis_absensi"),
                        kategoriKegiatan = item.optString("kategori_kegiatan"),
                        tanggal = item.optString("tanggal"),
                        waktuAbsensi = item.optString("waktu_absensi"),
                        keterangan = item.optString("keterangan"),
                        statusVerifikasi = item.optString("status_verifikasi"),
                        catatanAdmin = item.optString("catatan_admin")
                    )
                )
            }

            DetailDukuhResponse(
                dukuh = dukuh,
                totalRiwayat = data.optInt("total_riwayat", riwayat.size),
                riwayat = riwayat
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN: AMBIL LAPORAN ABSENSI
    // =====================================================

    suspend fun getLaporanAdmin(
        context: Context,
        periode: String,
        jenisLaporan: String = "semua_data",
        userId: String? = null
    ): LaporanAdminResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (!periode.matches(Regex("^\\d{4}-\\d{2}$"))) {
            throw Exception("Format periode harus YYYY-MM.")
        }

        val jenisValid = listOf(
            "semua_data", "semua_pegawai", "per_pegawai",
            "semua_dukuh", "per_dukuh"
        )

        if (jenisLaporan !in jenisValid) {
            throw Exception("Jenis laporan tidak valid.")
        }

        if (jenisLaporan in listOf("per_pegawai", "per_dukuh") && userId.isNullOrBlank()) {
            throw Exception("ID pengguna wajib dipilih.")
        }

        val parameter = StringBuilder().apply {
            append("?periode=${URLEncoder.encode(periode, "UTF-8")}")
            append("&jenis_laporan=${URLEncoder.encode(jenisLaporan, "UTF-8")}")
            if (!userId.isNullOrBlank()) {
                append("&user_id=${URLEncoder.encode(userId, "UTF-8")}")
            }
        }

        val connection = URL(
            LAPORAN_ADMIN_URL + parameter
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil laporan absensi."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data laporan kosong dari server.")
            val filter = data.optJSONObject("filter")
                ?: throw Exception("Informasi filter laporan tidak ditemukan.")
            val r = data.optJSONObject("ringkasan")
                ?: throw Exception("Ringkasan laporan tidak ditemukan.")

            val ringkasan = RingkasanLaporanApi(
                totalPegawai = r.optInt("total_pegawai", 0),
                totalDukuh = r.optInt("total_dukuh", 0),
                totalKehadiran = r.optInt("total_kehadiran", 0),
                totalMasuk = r.optInt("total_masuk", 0),
                totalPulang = r.optInt("total_pulang", 0),
                totalKegiatan = r.optInt("total_kegiatan", 0)
            )

            val array = data.optJSONArray("laporan") ?: org.json.JSONArray()
            val daftar = mutableListOf<LaporanAbsensiApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                daftar.add(
                    LaporanAbsensiApi(
                        id = nilaiString(item, "id"),
                        userId = nilaiString(item, "user_id"),
                        nik = nilaiString(item, "nik"),
                        namaLengkap = nilaiString(item, "nama_lengkap"),
                        jabatan = nilaiString(item, "jabatan"),
                        wilayah = nilaiString(item, "wilayah"),
                        roleId = item.optInt("role_id", 0),
                        namaRole = nilaiString(item, "nama_role"),
                        jenisAbsensi = nilaiString(item, "jenis_absensi"),
                        kategoriKegiatan = nilaiString(item, "kategori_kegiatan"),
                        tanggal = nilaiString(item, "tanggal"),
                        waktuAbsensi = nilaiString(item, "waktu_absensi"),
                        keterangan = nilaiString(item, "keterangan"),
                        fotoPath = nilaiString(item, "foto_path"),
                        latitude = nilaiString(item, "latitude"),
                        longitude = nilaiString(item, "longitude"),
                        akurasiLokasi = nilaiString(item, "akurasi_lokasi"),
                        jarakMeter = nilaiString(item, "jarak_meter"),
                        statusVerifikasi = nilaiString(item, "status_verifikasi"),
                        catatanAdmin = nilaiString(item, "catatan_admin"),
                        createdAt = nilaiString(item, "created_at")
                    )
                )
            }

            LaporanAdminResponse(
                periode = filter.optString("periode", periode),
                tanggalMulai = filter.optString("tanggal_mulai"),
                tanggalAkhir = filter.optString("tanggal_akhir"),
                jenisLaporan = filter.optString("jenis_laporan", jenisLaporan),
                userId = nilaiString(filter, "user_id")
                    .takeUnless { it.isBlank() || it == "null" },
                ringkasan = ringkasan,
                totalData = data.optInt("total_data", daftar.size),
                laporan = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // DETAIL KEGIATAN
    // =====================================================

    suspend fun getDetailKegiatan(
        context: Context,
        idAbsensi: String
    ): JSONObject = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val idEncoded = URLEncoder.encode(idAbsensi, "UTF-8")
        val connection = URL("$DETAIL_KEGIATAN_URL?id=$idEncoded")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil detail kegiatan."))
            }

            json.optJSONObject("data")
                ?: throw Exception("Data detail kegiatan kosong.")
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // DEVICE ID
    // =====================================================

    fun getDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        return "ANDROID_${androidId ?: "UNKNOWN"}"
    }

    // =====================================================
    // LOGIN
    // =====================================================

    suspend fun login(
        nik: String,
        password: String,
        deviceId: String
    ): LoginResponse = withContext(Dispatchers.IO) {

        val connection = URL(LOGIN_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("nik", nik)
                put("password", password)
                put("device_id", deviceId)
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
            }

            val json = bacaRespons(connection)
            val responseData = json.optJSONObject("data")

            val loginData = responseData?.let {
                LoginData(
                    userId = it.optString("user_id"),
                    nik = it.optString("nik"),
                    namaLengkap = it.optString("nama_lengkap"),
                    role = it.optString("role"),
                    token = it.optString("token"),
                    expiresAt = it.optString("expires_at")
                )
            }

            LoginResponse(
                success = json.optBoolean("success", false),
                message = json.optString("message", "Terjadi kesalahan."),
                data = loginData
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // MODEL LOG AKTIVITAS ADMIN
    // =====================================================

    data class LogAktivitasApi(
        val id: String,
        val userId: String,
        val nik: String,
        val namaLengkap: String,
        val jabatan: String?,
        val roleId: Int,
        val namaRole: String,
        val aktivitas: String,
        val detail: String?,
        val alamatIp: String?,
        val createdAt: String
    )

    data class LogAktivitasResponse(
        val totalData: Int,
        val limit: Int,
        val userId: String?,
        val logAktivitas: List<LogAktivitasApi>
    )

    // =====================================================
    // ADMIN: AMBIL LOG AKTIVITAS
    // =====================================================

    suspend fun getLogAktivitas(
        context: Context,
        limit: Int = 100,
        userId: String? = null
    ): LogAktivitasResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (limit !in 1..500) {
            throw Exception("Batas data log aktivitas harus 1 sampai 500.")
        }

        val parameter = StringBuilder().apply {
            append("?limit=$limit")
            if (!userId.isNullOrBlank()) {
                append("&user_id=${URLEncoder.encode(userId, "UTF-8")}")
            }
        }

        val connection = URL(
            LOG_AKTIVITAS_ADMIN_URL + parameter
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil log aktivitas Admin."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data log aktivitas kosong.")
            val filter = data.optJSONObject("filter")
            val array = data.optJSONArray("log_aktivitas")
                ?: org.json.JSONArray()

            val daftar = mutableListOf<LogAktivitasApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                daftar.add(
                    LogAktivitasApi(
                        id = nilaiString(item, "id"),
                        userId = nilaiString(item, "user_id"),
                        nik = nilaiString(item, "nik"),
                        namaLengkap = nilaiString(item, "nama_lengkap"),
                        jabatan = nilaiString(item, "jabatan")
                            .takeUnless { it.isBlank() },
                        roleId = item.optInt("role_id", 0),
                        namaRole = nilaiString(item, "nama_role"),
                        aktivitas = nilaiString(item, "aktivitas"),
                        detail = nilaiString(item, "detail")
                            .takeUnless { it.isBlank() },
                        alamatIp = nilaiString(item, "alamat_ip")
                            .takeUnless { it.isBlank() },
                        createdAt = nilaiString(item, "created_at")
                    )
                )
            }

            LogAktivitasResponse(
                totalData = data.optInt("total_data", daftar.size),
                limit = data.optInt("limit", limit),
                userId = filter?.let { nilaiString(it, "user_id") }
                    ?.takeUnless { it.isBlank() || it == "null" },
                logAktivitas = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN: MONITORING ABSENSI BULANAN
    // =====================================================

    suspend fun getMonitoringAbsensi(
        context: Context,
        bulan: String = "",
        search: String = ""
    ): MonitoringAbsensiResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (bulan.isNotBlank() && !bulan.matches(Regex("^\\d{4}-\\d{2}$"))) {
            throw Exception("Format bulan harus YYYY-MM.")
        }

        val parameter = StringBuilder()

        if (bulan.isNotBlank()) {
            parameter.append("?bulan=${URLEncoder.encode(bulan.trim(), "UTF-8")}")
        }

        if (search.isNotBlank()) {
            parameter.append(if (parameter.isEmpty()) "?" else "&")
            parameter.append("search=${URLEncoder.encode(search.trim(), "UTF-8")}")
        }

        val connection = URL(
            MONITORING_ABSENSI_URL + parameter
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil monitoring absensi."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data monitoring absensi kosong.")
            val r = data.optJSONObject("ringkasan")
                ?: throw Exception("Ringkasan monitoring tidak ditemukan.")

            val ringkasan = RingkasanMonitoringApi(
                totalPengguna = r.optInt("total_pengguna", 0),
                totalPegawai = r.optInt("total_pegawai", 0),
                totalDukuh = r.optInt("total_dukuh", 0),
                hadir = r.optInt("hadir", 0),
                belumHadir = r.optInt("belum_hadir", 0)
            )

            val array = data.optJSONArray("monitoring") ?: org.json.JSONArray()
            val daftar = mutableListOf<MonitoringAbsensiApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val riwayatArray = item.optJSONArray("riwayat_absensi")
                    ?: org.json.JSONArray()
                val riwayat = mutableListOf<RiwayatMonitoringAbsensiApi>()

                for (j in 0 until riwayatArray.length()) {
                    val riwayatItem = riwayatArray.optJSONObject(j) ?: continue
                    riwayat.add(
                        RiwayatMonitoringAbsensiApi(
                            id = nilaiString(riwayatItem, "id"),
                            jenisAbsensi = nilaiString(riwayatItem, "jenis_absensi"),
                            kategoriKegiatan = nilaiString(riwayatItem, "kategori_kegiatan"),
                            tanggal = nilaiString(riwayatItem, "tanggal"),
                            waktuAbsensi = nilaiString(riwayatItem, "waktu_absensi"),
                            keterangan = nilaiString(riwayatItem, "keterangan"),
                            fotoPath = nilaiString(riwayatItem, "foto_path"),
                            latitude = nilaiString(riwayatItem, "latitude"),
                            longitude = nilaiString(riwayatItem, "longitude"),
                            akurasiLokasi = nilaiString(riwayatItem, "akurasi_lokasi"),
                            jarakMeter = nilaiString(riwayatItem, "jarak_meter"),
                            statusVerifikasi = nilaiString(riwayatItem, "status_verifikasi"),
                            catatanAdmin = nilaiString(riwayatItem, "catatan_admin")
                        )
                    )
                }

                daftar.add(
                    MonitoringAbsensiApi(
                        userId = nilaiString(item, "user_id"),
                        nik = nilaiString(item, "nik"),
                        namaLengkap = nilaiString(item, "nama_lengkap"),
                        jabatan = nilaiString(item, "jabatan"),
                        wilayah = nilaiString(item, "wilayah"),
                        statusPengguna = nilaiString(item, "status_pengguna"),
                        role = nilaiString(item, "role"),
                        jamMasuk = nilaiString(item, "jam_masuk"),
                        jamPulang = nilaiString(item, "jam_pulang"),
                        jamKegiatanTerakhir = nilaiString(item, "jam_kegiatan_terakhir"),
                        jumlahHariHadir = item.optInt("jumlah_hari_hadir", 0),
                        jumlahPulang = item.optInt("jumlah_pulang", 0),
                        jumlahKegiatan = item.optInt("jumlah_kegiatan", 0),
                        statusVerifikasiMasuk = nilaiString(item, "status_verifikasi_masuk"),
                        statusAbsensi = nilaiString(item, "status_absensi"),
                        riwayatAbsensi = riwayat
                    )
                )
            }

            MonitoringAbsensiResponse(
                bulan = data.optString("bulan", bulan),
                labelBulan = data.optString("label_bulan", data.optString("bulan", bulan)),
                ringkasan = ringkasan,
                jumlahDitemukan = data.optInt("jumlah_ditemukan", daftar.size),
                monitoring = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
// ADMIN: NONAKTIFKAN AKUN PEGAWAI / DUKUH
// =====================================================

    suspend fun nonaktifkanPengguna(
        context: Context,
        userId: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (userId.isBlank()) {
            throw Exception("ID pengguna tidak valid.")
        }

        val connection = URL(
            BASE_URL + "nonaktifkan_pengguna.php"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            val requestJson = JSONObject().apply {
                put("user_id", userId.toIntOrNull()
                    ?: throw Exception("ID pengguna harus berupa angka."))
            }

            connection.outputStream.use { output ->
                output.write(
                    requestJson.toString().toByteArray(Charsets.UTF_8)
                )
                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // HELPER URL FOTO ABSENSI
    // =====================================================

    fun getFotoAbsensiUrl(fotoPath: String): String {
        val path = fotoPath.trim()

        if (path.isBlank() || path == "null") return ""

        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path
        }

        return BASE_URL + path.removePrefix("/")
    }

// =====================================================
// UBAH NAMA LENGKAP, NIK, DAN PASSWORD AKUN
// =====================================================

    suspend fun ubahAkun(
        context: Context,
        targetUserId: String? = null,
        namaLengkapBaru: String? = null,
        nikBaru: String? = null,
        passwordLama: String? = null,
        passwordBaru: String? = null
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        // =============================================
        // VALIDASI DATA
        // =============================================

        if (
            namaLengkapBaru.isNullOrBlank() &&
            nikBaru.isNullOrBlank() &&
            passwordBaru.isNullOrBlank()
        ) {
            throw Exception("Tidak ada perubahan akun yang dimasukkan.")
        }

        if (!namaLengkapBaru.isNullOrBlank()) {

            if (namaLengkapBaru.trim().length < 3) {
                throw Exception("Nama lengkap minimal 3 karakter.")
            }

            if (namaLengkapBaru.trim().length > 150) {
                throw Exception("Nama lengkap maksimal 150 karakter.")
            }
        }

        if (!nikBaru.isNullOrBlank()) {

            if (!nikBaru.matches(Regex("^\\d{16}$"))) {
                throw Exception("NIK harus terdiri dari 16 angka.")
            }
        }

        if (!passwordBaru.isNullOrBlank()) {

            if (passwordBaru.length < 8) {
                throw Exception("Password baru minimal 8 karakter.")
            }

            if (
                passwordLama.isNullOrBlank() &&
                targetUserId.isNullOrBlank()
            ) {
                throw Exception("Password lama wajib diisi.")
            }
        }

        // =============================================
        // SIAPKAN REQUEST JSON
        // =============================================

        val requestJson = JSONObject().apply {

            if (!targetUserId.isNullOrBlank()) {
                put("target_user_id", targetUserId)
            }

            if (!namaLengkapBaru.isNullOrBlank()) {
                put("nama_lengkap_baru", namaLengkapBaru.trim())
            }

            if (!nikBaru.isNullOrBlank()) {
                put("nik_baru", nikBaru.trim())
            }

            if (!passwordLama.isNullOrBlank()) {
                put("password_lama", passwordLama)
            }

            if (!passwordBaru.isNullOrBlank()) {
                put("password_baru", passwordBaru)
            }
        }

        // =============================================
        // KIRIM REQUEST KE SERVER
        // =============================================

        val connection =
            URL(UBAH_AKUN_URL).openConnection() as HttpURLConnection

        try {

            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.outputStream.use { output ->

                output.write(
                    requestJson.toString().toByteArray(Charsets.UTF_8)
                )

                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {

            connection.disconnect()
        }
    }
    //=====================================================
    // LOGOUT
    // =====================================================

    suspend fun logout(
        context: Context
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = SessionManager.getToken(context)

        if (token.isBlank()) {
            return@withContext AttendanceResponse(
                success = false,
                message = "Token sesi tidak ditemukan.",
                data = null
            )
        }

        val connection = URL(LOGOUT_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")

            connection.outputStream.use {
                it.write(JSONObject().toString().toByteArray(Charsets.UTF_8))
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // ADMIN: MONITORING LOKASI
    // =====================================================

    suspend fun getMonitoringLokasi(
        context: Context
    ): MonitoringLokasiResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val connection = URL(MONITORING_LOKASI_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil data monitoring lokasi."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data monitoring lokasi kosong.")
            val r = data.optJSONObject("ringkasan")
                ?: throw Exception("Ringkasan monitoring lokasi tidak ditemukan.")

            val ringkasan = RingkasanMonitoringLokasiApi(
                totalPengguna = r.optInt("total_pengguna", 0),
                dalamRadius = r.optInt("dalam_radius", 0),
                luarRadius = r.optInt("luar_radius", 0),
                belumAdaLokasi = r.optInt("belum_ada_lokasi", 0)
            )

            val array = data.optJSONArray("lokasi") ?: org.json.JSONArray()
            val daftar = mutableListOf<MonitoringLokasiApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val jarak = if (item.isNull("jarak_meter")) {
                    null
                } else {
                    item.optDouble("jarak_meter").takeIf { it.isFinite() }
                }

                daftar.add(
                    MonitoringLokasiApi(
                        userId = nilaiString(item, "user_id"),
                        nik = nilaiString(item, "nik"),
                        namaLengkap = nilaiString(item, "nama_lengkap"),
                        jabatan = nilaiString(item, "jabatan"),
                        absensiId = nilaiString(item, "absensi_id"),
                        jenisAbsensi = nilaiString(item, "jenis_absensi"),
                        waktuAbsensi = nilaiString(item, "waktu_absensi"),
                        latitude = nilaiString(item, "latitude"),
                        longitude = nilaiString(item, "longitude"),
                        akurasiLokasi = nilaiString(item, "akurasi_lokasi"),
                        jarakMeter = jarak,
                        statusLokasi = nilaiString(item, "status_lokasi")
                    )
                )
            }

            MonitoringLokasiResponse(
                ringkasan = ringkasan,
                radiusPegawaiMeter = data.optInt("radius_pegawai_meter", 25),
                lokasi = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // AMBIL PROFIL PEGAWAI
    // =====================================================

    suspend fun getProfilPegawai(
        context: Context
    ): ProfilPegawaiResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val connection = URL(PROFIL_PEGAWAI_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil profil pegawai."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data profil kosong.")

            ProfilPegawaiResponse(
                nik = data.optString("nik"),
                namaLengkap = data.optString("nama_lengkap"),
                jabatan = data.optString("jabatan"),
                nomorWhatsapp = data.optString("nomor_whatsapp"),
                email = data.optString("email")
            )
        } finally {
            connection.disconnect()
        }
    }


    // =====================================================
    // AMBIL PROFIL DUKUH DARI DATABASE
    // =====================================================

    suspend fun getProfilDukuh(
        context: Context
    ): ProfilDukuhApi = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val connection = URL(PROFIL_DUKUH_URL)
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

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil profil Dukuh."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data profil Dukuh kosong.")

            ProfilDukuhApi(
                id = nilaiString(data, "id"),
                nik = nilaiString(data, "nik"),
                namaLengkap = nilaiString(data, "nama_lengkap"),
                nomorWhatsapp = nilaiString(data, "nomor_whatsapp"),
                email = nilaiString(data, "email"),
                jabatan = nilaiString(data, "jabatan"),
                wilayah = nilaiString(data, "wilayah"),
                alamat = nilaiString(data, "alamat"),
                fotoProfil = nilaiString(data, "foto_profil"),
                status = nilaiString(data, "status"),
                namaRole = nilaiString(data, "nama_role")
            )

        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // UPDATE PROFIL PEGAWAI
    // =====================================================

    suspend fun updateProfilPegawai(
        context: Context,
        namaLengkap: String,
        nomorWhatsapp: String,
        email: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        if (namaLengkap.isBlank()) throw Exception("Nama lengkap wajib diisi.")

        val connection = URL(UPDATE_PROFIL_PEGAWAI_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("nama_lengkap", namaLengkap.trim())
                put("nomor_whatsapp", nomorWhatsapp.trim())
                put("email", email.trim())
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
// ADMIN: AMBIL DAFTAR PENGUMUMAN
// =====================================================

    suspend fun getPengumuman(
        context: Context
    ): PengumumanResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val connection = URL(PENGUMUMAN_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil data pengumuman."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data pengumuman kosong.")

            val array = data.optJSONArray("pengumuman")
                ?: org.json.JSONArray()

            val daftar = mutableListOf<PengumumanApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                daftar.add(
                    PengumumanApi(
                        id = nilaiString(item, "id"),
                        adminId = nilaiString(item, "admin_id"),
                        judul = nilaiString(item, "judul"),
                        isi = nilaiString(item, "isi"),
                        prioritas = nilaiString(item, "prioritas"),
                        tanggalMulai = nilaiString(item, "tanggal_mulai"),
                        tanggalSelesai = nilaiString(item, "tanggal_selesai"),
                        status = nilaiString(item, "status"),
                        createdAt = nilaiString(item, "created_at")
                    )
                )
            }

            PengumumanResponse(
                total = data.optInt("jumlah", daftar.size),
                pengumuman = daftar
            )
        } finally {
            connection.disconnect()
        }
    }

// =====================================================
// ADMIN: TAMBAH PENGUMUMAN
// =====================================================

    suspend fun tambahPengumuman(
        context: Context,
        judul: String,
        isi: String,
        prioritas: String,
        tanggalMulai: String?,
        tanggalSelesai: String?,
        status: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (judul.isBlank()) {
            throw Exception("Judul pengumuman wajib diisi.")
        }

        if (isi.isBlank()) {
            throw Exception("Isi pengumuman wajib diisi.")
        }

        if (prioritas !in listOf("normal", "penting", "sangat_penting")) {
            throw Exception("Prioritas pengumuman tidak valid.")
        }

        if (status !in listOf("aktif", "nonaktif")) {
            throw Exception("Status pengumuman tidak valid.")
        }

        val connection = URL(PENGUMUMAN_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("aksi", "tambah")
                put("judul", judul.trim())
                put("isi", isi.trim())
                put("prioritas", prioritas)
                put("tanggal_mulai", tanggalMulai?.takeIf { it.isNotBlank() })
                put("tanggal_selesai", tanggalSelesai?.takeIf { it.isNotBlank() })
                put("status", status)
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
                it.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

// =====================================================
// ADMIN: EDIT PENGUMUMAN
// =====================================================

    suspend fun editPengumuman(
        context: Context,
        id: String,
        judul: String,
        isi: String,
        prioritas: String,
        tanggalMulai: String?,
        tanggalSelesai: String?,
        status: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (id.isBlank()) {
            throw Exception("ID pengumuman tidak valid.")
        }

        if (judul.isBlank()) {
            throw Exception("Judul pengumuman wajib diisi.")
        }

        if (isi.isBlank()) {
            throw Exception("Isi pengumuman wajib diisi.")
        }

        if (prioritas !in listOf("normal", "penting", "sangat_penting")) {
            throw Exception("Prioritas pengumuman tidak valid.")
        }

        if (status !in listOf("aktif", "nonaktif")) {
            throw Exception("Status pengumuman tidak valid.")
        }

        val connection = URL(PENGUMUMAN_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("aksi", "edit")
                put("id", id)
                put("judul", judul.trim())
                put("isi", isi.trim())
                put("prioritas", prioritas)
                put("tanggal_mulai", tanggalMulai?.takeIf { it.isNotBlank() })
                put("tanggal_selesai", tanggalSelesai?.takeIf { it.isNotBlank() })
                put("status", status)
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
                it.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

// =====================================================
// ADMIN: HAPUS PENGUMUMAN
// =====================================================

    suspend fun hapusPengumuman(
        context: Context,
        id: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (id.isBlank()) {
            throw Exception("ID pengumuman tidak valid.")
        }

        val connection = URL(PENGUMUMAN_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("aksi", "hapus")
                put("id", id)
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
                it.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }

// =====================================================
// ADMIN: UBAH STATUS PENGUMUMAN
// =====================================================

    suspend fun ubahStatusPengumuman(
        context: Context,
        id: String,
        status: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (id.isBlank()) {
            throw Exception("ID pengumuman tidak valid.")
        }

        if (status !in listOf("aktif", "nonaktif")) {
            throw Exception("Status pengumuman tidak valid.")
        }

        val connection = URL(PENGUMUMAN_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty("Accept", "application/json")

            val requestJson = JSONObject().apply {
                put("aksi", "ubah_status")
                put("id", id)
                put("status", status)
            }

            connection.outputStream.use {
                it.write(requestJson.toString().toByteArray(Charsets.UTF_8))
                it.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))
        } finally {
            connection.disconnect()
        }
    }
    // =====================================================
    // AMBIL JADWAL KERJA
    // =====================================================

    suspend fun getJadwalKerja(
        context: Context
    ): List<JadwalKerjaApi> = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val connection = URL(JADWAL_KERJA_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil jadwal kerja."))
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data jadwal kerja kosong.")
            val array = data.optJSONArray("jadwal")
                ?: throw Exception("Daftar jadwal tidak ditemukan.")

            val daftar = mutableListOf<JadwalKerjaApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                daftar.add(
                    JadwalKerjaApi(
                        hari = item.optString("hari"),
                        jamMasuk = item.optString("jam_masuk"),
                        jamPulang = item.optString("jam_pulang"),
                        keterangan = item.optString("keterangan")
                    )
                )
            }

            if (daftar.isEmpty()) {
                throw Exception("Belum ada jadwal kerja yang tersedia.")
            }

            daftar
        } finally {
            connection.disconnect()
        }
    }
    // =====================================================
// AMBIL NOTIFIKASI PEGAWAI DAN DUKUH
// =====================================================

    suspend fun getNotifikasi(
        context: Context
    ): List<NotifikasiApi> = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val connection = URL(NOTIFIKASI_URL)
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

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil notifikasi."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data notifikasi kosong.")

            val array = data.optJSONArray("notifikasi")
                ?: org.json.JSONArray()

            val daftar = mutableListOf<NotifikasiApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                val statusDibaca = when (
                    val status = item.opt("sudah_dibaca")
                ) {
                    is Boolean -> status
                    is Number -> status.toInt() == 1
                    is String -> status == "1" ||
                            status.equals("true", ignoreCase = true)
                    else -> false
                }

                daftar.add(
                    NotifikasiApi(
                        id = nilaiString(item, "id"),
                        judul = nilaiString(item, "judul"),
                        pesan = nilaiString(item, "pesan"),
                        tanggal = nilaiString(item, "tanggal"),
                        waktu = nilaiString(item, "waktu"),
                        tipe = nilaiString(item, "tipe"),
                        sudahDibaca = statusDibaca
                    )
                )
            }

            daftar

        } finally {
            connection.disconnect()
        }
    }

// =====================================================
// TANDAI NOTIFIKASI SUDAH DIBACA
// =====================================================

    suspend fun tandaiNotifikasiDibaca(
        context: Context,
        idNotifikasi: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (idNotifikasi.isBlank()) {
            throw Exception("ID notifikasi tidak valid.")
        }

        val connection = URL(UPDATE_NOTIFIKASI_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            val requestJson = JSONObject().apply {
                put("notifikasi_id", idNotifikasi.trim())
            }

            connection.outputStream.use { output ->
                output.write(
                    requestJson.toString().toByteArray(Charsets.UTF_8)
                )
                output.flush()
            }

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal menandai notifikasi sebagai sudah dibaca."
                    )
                )
            }

            buatAttendanceResponse(json)

        } finally {
            connection.disconnect()
        }
    }

    // =====================================================
    // AMBIL RIWAYAT PEGAWAI
    // =====================================================

    suspend fun getRiwayatPegawai(
        context: Context,
        periode: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)
        val urlString = if (!periode.isNullOrBlank()) {
            "$RIWAYAT_PEGAWAI_URL?periode=${URLEncoder.encode(periode, "UTF-8")}"
        } else {
            RIWAYAT_PEGAWAI_URL
        }

        val connection = URL(urlString).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            val json = bacaRespons(connection)
            if (!json.optBoolean("success", false)) {
                throw Exception(json.optString("message", "Gagal mengambil riwayat kehadiran."))
            }

            json.optJSONObject("data")
                ?: throw Exception("Data riwayat kosong dari server.")
        } finally {
            connection.disconnect()
        }
    }


// =====================================================
// ABSEN MASUK
// Mendukung sinkronisasi offline
// =====================================================

    suspend fun uploadAbsenMasuk(
        context: Context,
        fotoFile: File,
        latitude: Double,
        longitude: Double,
        akurasiLokasi: Float,
        keterangan: String,
        syncKey: String = UUID.randomUUID().toString(),
        waktuPresensi: String = SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale("id", "ID")
        ).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    ): AttendanceResponse = uploadAttendance(
        context = context,
        endpoint = ABSEN_MASUK_URL,
        fotoFile = fotoFile,
        latitude = latitude,
        longitude = longitude,
        akurasiLokasi = akurasiLokasi,
        keterangan = keterangan,
        namaFoto = "foto_masuk.jpg",
        syncKey = syncKey,
        waktuPresensi = waktuPresensi
    )


// =====================================================
// ABSEN PULANG
// Mendukung sinkronisasi offline
// =====================================================

    suspend fun uploadAbsenPulang(
        context: Context,
        fotoFile: File,
        latitude: Double,
        longitude: Double,
        akurasiLokasi: Float,
        keterangan: String,
        syncKey: String = UUID.randomUUID().toString(),
        waktuPresensi: String = SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale("id", "ID")
        ).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    ): AttendanceResponse = uploadAttendance(
        context = context,
        endpoint = ABSEN_PULANG_URL,
        fotoFile = fotoFile,
        latitude = latitude,
        longitude = longitude,
        akurasiLokasi = akurasiLokasi,
        keterangan = keterangan,
        namaFoto = "foto_pulang.jpg",
        syncKey = syncKey,
        waktuPresensi = waktuPresensi
    )


// =====================================================
// ABSEN KEGIATAN
// Mendukung Pegawai dan Dukuh
// Mendukung sinkronisasi offline
// =====================================================

    suspend fun uploadAbsenKegiatan(
        context: Context,
        fotoFile: File,
        latitude: Double,
        longitude: Double,
        akurasiLokasi: Float,
        tanggalKegiatan: String,
        namaKegiatan: String,
        kategoriKegiatan: String,
        keterangan: String,
        syncKey: String = UUID.randomUUID().toString(),
        waktuPresensi: String = SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale("id", "ID")
        ).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (!fotoFile.exists() || fotoFile.length() <= 0L) {
            throw Exception("File foto tidak ditemukan atau kosong.")
        }

        if (namaKegiatan.isBlank()) {
            throw Exception("Nama kegiatan wajib diisi.")
        }

        if (namaKegiatan.trim().length > 150) {
            throw Exception("Nama kegiatan maksimal 150 karakter.")
        }

        if (!tanggalKegiatan.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            throw Exception("Format tanggal kegiatan tidak valid.")
        }

        if (
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
        ) {
            throw Exception("Koordinat GPS tidak valid.")
        }

        if (!akurasiLokasi.isFinite() || akurasiLokasi < 0f) {
            throw Exception("Akurasi GPS tidak valid.")
        }

        if (!syncKey.matches(
                Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
            )
        ) {
            throw Exception("Kode sinkronisasi harus berupa UUID yang valid.")
        }

        if (waktuPresensi.isBlank()) {
            throw Exception("Waktu presensi tidak valid.")
        }

        val fotoUpload = kompresFoto(context, fotoFile)
        val boundary = "----SIABSEN${UUID.randomUUID()}"
        val connection = URL(ABSEN_KEGIATAN_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30000
            connection.readTimeout = 60000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.setRequestProperty(
                "Content-Type",
                "multipart/form-data; boundary=$boundary"
            )

            connection.outputStream.buffered().use { output ->

                fun tulisField(nama: String, nilai: String) {
                    output.write("--$boundary\r\n".toByteArray())

                    output.write(
                        "Content-Disposition: form-data; name=\"$nama\"\r\n\r\n"
                            .toByteArray()
                    )

                    output.write(nilai.toByteArray(Charsets.UTF_8))
                    output.write("\r\n".toByteArray())
                }

                // Data presensi dengan ID dan waktu asli.
                tulisField("sync_key", syncKey)
                tulisField("waktu_presensi", waktuPresensi)
                tulisField("tanggal_kegiatan", tanggalKegiatan)
                tulisField("nama_kegiatan", namaKegiatan.trim())
                tulisField("latitude", latitude.toString())
                tulisField("longitude", longitude.toString())
                tulisField("akurasi_lokasi", akurasiLokasi.toString())

                // Upload foto.
                output.write("--$boundary\r\n".toByteArray())

                output.write(
                    "Content-Disposition: form-data; name=\"foto\"; filename=\"foto_kegiatan.jpg\"\r\n"
                        .toByteArray()
                )

                output.write(
                    "Content-Type: image/jpeg\r\n\r\n".toByteArray()
                )

                BufferedInputStream(fotoUpload.inputStream()).use { input ->

                    val buffer = ByteArray(8192)

                    while (true) {
                        val jumlah = input.read(buffer)
                        if (jumlah == -1) break

                        output.write(buffer, 0, jumlah)
                    }
                }

                output.write("\r\n".toByteArray())
                output.write("--$boundary--\r\n".toByteArray())
                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {
            connection.disconnect()

            if (fotoUpload.absolutePath != fotoFile.absolutePath) {
                fotoUpload.delete()
            }
        }
    }


// =====================================================
// UPLOAD ABSEN MASUK DAN PULANG
// =====================================================

    private suspend fun uploadAttendance(
        context: Context,
        endpoint: String,
        fotoFile: File,
        latitude: Double,
        longitude: Double,
        akurasiLokasi: Float,
        keterangan: String,
        namaFoto: String,
        syncKey: String,
        waktuPresensi: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (!fotoFile.exists() || fotoFile.length() <= 0L) {
            throw Exception("File foto tidak ditemukan atau kosong.")
        }

        if (!syncKey.matches(
                Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
            )
        ) {
            throw Exception("Kode sinkronisasi harus berupa UUID yang valid.")
        }

        if (waktuPresensi.isBlank()) {
            throw Exception("Waktu presensi tidak valid.")
        }

        if (
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
        ) {
            throw Exception("Koordinat GPS tidak valid.")
        }

        if (!akurasiLokasi.isFinite() || akurasiLokasi < 0f) {
            throw Exception("Akurasi GPS tidak valid.")
        }

        val fotoUpload = kompresFoto(context, fotoFile)
        val boundary = "----SIABSEN${UUID.randomUUID()}"
        val connection = URL(endpoint).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30000
            connection.readTimeout = 60000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.setRequestProperty(
                "Content-Type",
                "multipart/form-data; boundary=$boundary"
            )

            connection.outputStream.buffered().use { output ->

                fun tulisField(nama: String, nilai: String) {
                    output.write("--$boundary\r\n".toByteArray())

                    output.write(
                        "Content-Disposition: form-data; name=\"$nama\"\r\n\r\n"
                            .toByteArray()
                    )

                    output.write(nilai.toByteArray(Charsets.UTF_8))
                    output.write("\r\n".toByteArray())
                }

                // Data presensi dengan ID dan waktu asli.
                tulisField("sync_key", syncKey)
                tulisField("waktu_presensi", waktuPresensi)
                tulisField("latitude", latitude.toString())
                tulisField("longitude", longitude.toString())
                tulisField("akurasi_lokasi", akurasiLokasi.toString())
                tulisField("keterangan", keterangan.trim())

                // Upload foto.
                output.write("--$boundary\r\n".toByteArray())

                output.write(
                    "Content-Disposition: form-data; name=\"foto\"; filename=\"$namaFoto\"\r\n"
                        .toByteArray()
                )

                output.write(
                    "Content-Type: image/jpeg\r\n\r\n".toByteArray()
                )

                BufferedInputStream(fotoUpload.inputStream()).use { input ->

                    val buffer = ByteArray(8192)

                    while (true) {
                        val jumlah = input.read(buffer)
                        if (jumlah == -1) break

                        output.write(buffer, 0, jumlah)
                    }
                }

                output.write("\r\n".toByteArray())
                output.write("--$boundary--\r\n".toByteArray())
                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {
            connection.disconnect()

            if (fotoUpload.absolutePath != fotoFile.absolutePath) {
                fotoUpload.delete()
            }
        }
    }


    // =====================================================
    // KOMPRES FOTO
    // =====================================================

    private fun kompresFoto(
        context: Context,
        sumber: File
    ): File {

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        BitmapFactory.decodeFile(sumber.absolutePath, bounds)

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw Exception("Foto tidak dapat dibaca.")
        }

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > 1600 ||
            bounds.outHeight / sampleSize > 1600
        ) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }

        val bitmap = BitmapFactory.decodeFile(
            sumber.absolutePath,
            options
        ) ?: throw Exception("Gagal memproses foto.")

        val fileHasil = File.createTempFile(
            "foto_upload_",
            ".jpg",
            context.cacheDir
        )

        try {
            FileOutputStream(fileHasil).use { output ->
                val berhasil = bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    80,
                    output
                )

                if (!berhasil) {
                    throw Exception("Gagal mengompres foto.")
                }
                output.flush()
            }
        } catch (e: Exception) {
            fileHasil.delete()
            throw e
        } finally {
            bitmap.recycle()
        }

        if (fileHasil.length() > 5L * 1024L * 1024L) {
            fileHasil.delete()
            throw Exception("Ukuran foto masih melebihi 5 MB.")
        }

        return fileHasil
    }



// =====================================================
// DUKUH: TAMBAH KEGIATAN DUSUN
// =====================================================

    suspend fun tambahKegiatanDusun(
        context: Context,
        namaKegiatan: String,
        tanggalKegiatan: String,
        lokasi: String,
        deskripsi: String,
        latitude: Double?,
        longitude: Double?,
        fotoFile: File?
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        if (namaKegiatan.isBlank()) {
            throw Exception("Nama kegiatan wajib diisi.")
        }

        if (tanggalKegiatan.isBlank() ||
            !tanggalKegiatan.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))
        ) {
            throw Exception("Tanggal kegiatan tidak valid.")
        }

        if (deskripsi.isBlank()) {
            throw Exception("Deskripsi kegiatan wajib diisi.")
        }

        if (
            (latitude == null && longitude != null) ||
            (latitude != null && longitude == null)
        ) {
            throw Exception("Koordinat lokasi tidak lengkap.")
        }

        if (fotoFile != null) {
            if (!fotoFile.exists() || fotoFile.length() <= 0L) {
                throw Exception("File foto tidak ditemukan atau kosong.")
            }

            if (fotoFile.length() > 5 * 1024 * 1024) {
                throw Exception("Ukuran foto maksimal 5 MB.")
            }
        }

        val boundary = "----SiAbsen${UUID.randomUUID()}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        val connection =
            URL(TAMBAH_KEGIATAN_DUSUN_URL).openConnection()
                    as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            connection.setRequestProperty(
                "Content-Type",
                "multipart/form-data; boundary=$boundary"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.outputStream.use { output ->

                fun tulisField(
                    nama: String,
                    nilai: String
                ) {
                    output.write(
                        (
                                "$twoHyphens$boundary$lineEnd" +
                                        "Content-Disposition: form-data; name=\"$nama\"$lineEnd" +
                                        "Content-Type: text/plain; charset=UTF-8$lineEnd" +
                                        lineEnd
                                ).toByteArray(Charsets.UTF_8)
                    )

                    output.write(nilai.toByteArray(Charsets.UTF_8))
                    output.write(lineEnd.toByteArray(Charsets.UTF_8))
                }

                tulisField(
                    "nama_kegiatan",
                    namaKegiatan.trim()
                )

                tulisField(
                    "tanggal_kegiatan",
                    tanggalKegiatan.trim()
                )

                tulisField(
                    "lokasi",
                    lokasi.trim()
                )

                tulisField(
                    "deskripsi",
                    deskripsi.trim()
                )

                if (latitude != null && longitude != null) {
                    tulisField(
                        "latitude",
                        latitude.toString()
                    )

                    tulisField(
                        "longitude",
                        longitude.toString()
                    )
                }

                if (fotoFile != null) {
                    val mimeType = when (
                        fotoFile.extension.lowercase()
                    ) {
                        "png" -> "image/png"
                        "webp" -> "image/webp"
                        else -> "image/jpeg"
                    }

                    output.write(
                        (
                                "$twoHyphens$boundary$lineEnd" +
                                        "Content-Disposition: form-data; " +
                                        "name=\"foto\"; filename=\"${fotoFile.name}\"$lineEnd" +
                                        "Content-Type: $mimeType$lineEnd" +
                                        lineEnd
                                ).toByteArray(Charsets.UTF_8)
                    )

                    fotoFile.inputStream().use { input ->
                        input.copyTo(output)
                    }

                    output.write(lineEnd.toByteArray(Charsets.UTF_8))
                }

                output.write(
                    "$twoHyphens$boundary$twoHyphens$lineEnd"
                        .toByteArray(Charsets.UTF_8)
                )

                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {
            connection.disconnect()
        }
    }
    // =====================================================
// DUKUH: AMBIL DAFTAR KEGIATAN DUSUN
// =====================================================

    suspend fun getDaftarKegiatanDusun(
        context: Context
    ): List<KegiatanDusunApi> = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val connection = URL(DAFTAR_KEGIATAN_DUSUN_URL)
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

            val json = bacaRespons(connection)

            if (!json.optBoolean("success", false)) {
                throw Exception(
                    json.optString(
                        "message",
                        "Gagal mengambil daftar kegiatan dusun."
                    )
                )
            }

            val data = json.optJSONObject("data")
                ?: throw Exception("Data kegiatan dusun tidak ditemukan.")

            val array = data.optJSONArray("kegiatan")
                ?: org.json.JSONArray()

            val daftar = mutableListOf<KegiatanDusunApi>()

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                val latitude = if (item.isNull("latitude")) {
                    null
                } else {
                    item.optDouble("latitude").takeIf { it.isFinite() }
                }

                val longitude = if (item.isNull("longitude")) {
                    null
                } else {
                    item.optDouble("longitude").takeIf { it.isFinite() }
                }

                daftar.add(
                    KegiatanDusunApi(
                        id = item.optInt("id", 0),
                        namaKegiatan = nilaiString(
                            item,
                            "nama_kegiatan"
                        ),
                        tanggalKegiatan = nilaiString(
                            item,
                            "tanggal_kegiatan"
                        ),
                        lokasi = nilaiString(
                            item,
                            "lokasi"
                        ),
                        latitude = latitude,
                        longitude = longitude,
                        deskripsi = nilaiString(
                            item,
                            "deskripsi"
                        ),
                        fotoPath = nilaiString(
                            item,
                            "foto_path"
                        ),
                        status = nilaiString(
                            item,
                            "status"
                        )
                    )
                )
            }

            daftar

        } finally {
            connection.disconnect()
        }
    }
    // =====================================================
// DUKUH: UPDATE NOMOR WHATSAPP DAN EMAIL
// =====================================================

    suspend fun updateProfilDukuh(
        context: Context,
        nomorWhatsapp: String,
        email: String
    ): AttendanceResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val nomor = nomorWhatsapp.trim()
        val emailBersih = email.trim()

        if (nomor.isBlank()) {
            throw Exception("Nomor WhatsApp wajib diisi.")
        }

        if (!nomor.matches(Regex("^[0-9+()\\-\\s]{8,20}$"))) {
            throw Exception("Format nomor WhatsApp tidak valid.")
        }

        if (
            emailBersih.isNotBlank() &&
            !android.util.Patterns.EMAIL_ADDRESS
                .matcher(emailBersih)
                .matches()
        ) {
            throw Exception("Format email tidak valid.")
        }

        val connection = URL(
            BASE_URL + "update_profil_dukuh.php"
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doInput = true
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            val requestJson = JSONObject().apply {
                put("nomor_whatsapp", nomor)
                put("email", emailBersih)
            }

            connection.outputStream.use { output ->
                output.write(
                    requestJson.toString().toByteArray(Charsets.UTF_8)
                )
                output.flush()
            }

            buatAttendanceResponse(bacaRespons(connection))

        } finally {
            connection.disconnect()
        }
    }

    suspend fun getDashboardDukuh(
        context: Context
    ): DashboardDukuhResponse = withContext(Dispatchers.IO) {

        val token = getTokenWajib(context)

        val connection = (URL(DASHBOARD_DUKUH_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }

        try {
            val response = bacaRespons(connection)

            if (!response.optBoolean("success", false)) {
                throw Exception(
                    response.optString(
                        "message",
                        "Gagal mengambil data dashboard Dukuh."
                    )
                )
            }

            val data = response.optJSONObject("data")
                ?: throw Exception("Data dashboard tidak ditemukan.")

            val profilJson = data.optJSONObject("profil")
                ?: throw Exception("Data profil Dukuh tidak ditemukan.")

            val ringkasanJson = data.optJSONObject("ringkasan")
                ?: throw Exception("Data ringkasan tidak ditemukan.")

            val absensiJson = data.optJSONObject("absensi_hari_ini")
                ?: throw Exception("Data absensi hari ini tidak ditemukan.")

            val profil = DashboardDukuhProfilApi(
                userId = profilJson.optString("user_id"),
                nik = profilJson.optString("nik"),
                namaLengkap = profilJson.optString("nama_lengkap"),
                nomorWhatsapp = profilJson.optString("nomor_whatsapp"),
                email = profilJson.optString("email"),
                jabatan = profilJson.optString("jabatan"),
                wilayah = profilJson.optString("wilayah"),
                alamat = profilJson.optString("alamat"),
                fotoProfil = profilJson.optString("foto_profil"),
                roleId = profilJson.optInt("role_id"),
                role = profilJson.optString("role"),
                status = profilJson.optString("status")
            )

            val ringkasan = DashboardDukuhRingkasanApi(
                bulan = ringkasanJson.optString("bulan"),
                labelBulan = ringkasanJson.optString("label_bulan"),
                jumlahHariHadir = ringkasanJson.optInt("jumlah_hari_hadir"),
                jumlahKegiatan = ringkasanJson.optInt("jumlah_kegiatan")
            )

            fun nullableString(json: JSONObject, key: String): String? {
                return if (json.isNull(key)) {
                    null
                } else {
                    json.optString(key).takeIf { it.isNotBlank() }
                }
            }

            val absensiHariIni = DashboardDukuhAbsensiHariIniApi(
                tanggal = absensiJson.optString("tanggal"),
                status = absensiJson.optString("status"),
                jamMasuk = nullableString(absensiJson, "jam_masuk"),
                jamPulang = nullableString(absensiJson, "jam_pulang")
            )

            val kegiatanArray = data.optJSONArray("kegiatan_terakhir")

            val kegiatanTerakhir = buildList {
                if (kegiatanArray != null) {
                    for (i in 0 until kegiatanArray.length()) {
                        val item = kegiatanArray.optJSONObject(i) ?: continue

                        add(
                            DashboardDukuhKegiatanApi(
                                id = item.optString("id"),
                                tanggal = item.optString("tanggal"),
                                waktu = item.optString("waktu"),
                                waktuAbsensi = item.optString("waktu_absensi"),
                                namaKegiatan = item.optString("nama_kegiatan"),
                                kategoriKegiatan = item.optString("kategori_kegiatan"),
                                keterangan = item.optString("keterangan"),
                                fotoPath = item.optString("foto_path"),
                                latitude = item.optString("latitude"),
                                longitude = item.optString("longitude"),
                                statusVerifikasi = item.optString("status_verifikasi")
                            )
                        )
                    }
                }
            }

            DashboardDukuhResponse(
                profil = profil,
                ringkasan = ringkasan,
                absensiHariIni = absensiHariIni,
                kegiatanTerakhir = kegiatanTerakhir,
                jumlahKegiatanTerakhir = data.optInt(
                    "jumlah_kegiatan_terakhir",
                    kegiatanTerakhir.size
                )
            )

        } finally {
            connection.disconnect()
        }
    }

}
