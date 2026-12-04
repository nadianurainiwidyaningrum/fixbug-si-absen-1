
@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.si_absen.ui.Pegawai

import androidx.compose.ui.graphics.asImageBitmap
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.example.si_absen.data.SessionManager
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.AttendanceQueueDbHelper
import com.example.si_absen.ui.data.AttendanceSyncWorker
import com.example.si_absen.ui.data.PresensiPending
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.coroutines.resume

private const val PILIHAN_LAINNYA = "Lainnya"

// =====================================================
// WARNA TEXT FIELD MENGIKUTI SIABSEN THEME
// =====================================================

@Composable
private fun warnaKolomAbsen() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,

    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,

    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,

    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,

    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    disabledBorderColor = MaterialTheme.colorScheme.outline,

    focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,

    focusedTrailingIconColor = MaterialTheme.colorScheme.primary,
    unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,

    cursorColor = MaterialTheme.colorScheme.primary
)

private data class LokasiKegiatan(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float
)

// =====================================================
// DAFTAR TUPOKSI BERDASARKAN JABATAN
// =====================================================

private fun daftarTupoksiPegawai(jabatan: String): List<String> {
    val j = jabatan.lowercase().replace(Regex("[^a-z0-9]"), "")

    return when {
        j.contains("carik") -> listOf(
            "Mengoordinasikan administrasi pemerintahan kalurahan.",
            "Mengoordinasikan tugas Kepala Urusan dan Kepala Seksi.",
            "Mengendalikan tertib administrasi dan tata naskah dinas.",
            "Mengoordinasikan penyusunan perencanaan dan pelaporan.",
            "Mengoordinasikan administrasi pelayanan masyarakat.",
            "Melaksanakan pembinaan dan pengawasan internal pamong.",
            "Melaporkan pelaksanaan tugas kepada Lurah."
        )

        j.contains("kaurtatalaksana") ||
                j.contains("kepalaurusantatalaksana") -> listOf(
            "Mengelola administrasi surat masuk dan surat keluar.",
            "Melaksanakan pengarsipan dan pengelolaan dokumen.",
            "Mengelola administrasi kepegawaian.",
            "Mengelola inventarisasi dan administrasi aset kalurahan.",
            "Mengelola perlengkapan dan kebutuhan kantor.",
            "Memelihara sarana dan prasarana kantor.",
            "Menyiapkan kebutuhan rapat dan kegiatan pemerintahan.",
            "Mengelola pelayanan informasi dan kehumasan.",
            "Melaksanakan administrasi perjalanan dinas.",
            "Melaksanakan pelayanan umum dan administrasi perkantoran."
        )

        j.contains("kaurdanarta") ||
                j.contains("kepalaurusandanarta") -> listOf(
            "Mengelola administrasi keuangan kalurahan.",
            "Mengadministrasikan penerimaan dan pengeluaran keuangan.",
            "Melaksanakan verifikasi administrasi keuangan.",
            "Melaksanakan penatausahaan keuangan.",
            "Mengoordinasikan administrasi pemungutan PBB.",
            "Menyiapkan dokumen pertanggungjawaban keuangan.",
            "Menyusun laporan keuangan kalurahan.",
            "Menjaga kelengkapan bukti transaksi keuangan."
        )

        j.contains("kaurpangripta") ||
                j.contains("kepalaurusanpangripta") -> listOf(
            "Mengoordinasikan penyusunan RPJMKal.",
            "Mengoordinasikan penyusunan RKP Kalurahan.",
            "Menyiapkan bahan penyusunan APBKal.",
            "Menginventarisasi dan mengolah data pembangunan.",
            "Mengelola data dan profil kalurahan.",
            "Melaksanakan monitoring dan evaluasi program.",
            "Menyusun laporan pelaksanaan program dan kegiatan.",
            "Menyiapkan bahan laporan pemerintahan kalurahan."
        )

        j.contains("jagabaya") ||
                j.contains("kepalaseksikeamanan") -> listOf(
            "Melaksanakan administrasi pemerintahan kalurahan.",
            "Menyiapkan rancangan regulasi kalurahan.",
            "Melaksanakan administrasi pertanahan.",
            "Membina ketenteraman dan ketertiban masyarakat.",
            "Melaksanakan perlindungan masyarakat.",
            "Melaksanakan penataan dan pengelolaan wilayah.",
            "Menyiapkan administrasi pemilihan Lurah dan Pamong.",
            "Membina lembaga kemasyarakatan kalurahan.",
            "Melaksanakan pembinaan penanganan bencana.",
            "Memantau batas wilayah kalurahan dan padukuhan."
        )

        j.contains("uluulu") ||
                j.contains("kepalaseksikemakmuran") -> listOf(
            "Mengoordinasikan pembangunan sarana dan prasarana.",
            "Melaksanakan pembangunan bidang pendidikan dan kesehatan.",
            "Menyiapkan musyawarah perencanaan pembangunan.",
            "Melaksanakan pembangunan sarana pemerintahan.",
            "Melaksanakan pembangunan jalan dan sarana pengairan.",
            "Melaksanakan pembinaan lingkungan hidup.",
            "Membina usaha pertanian, perikanan, dan peternakan.",
            "Membina perdagangan, koperasi, dan UMKM.",
            "Membina Lembaga Pemberdayaan Masyarakat Kalurahan.",
            "Membina pengelolaan pasar kalurahan dan BUMKal.",
            "Melaksanakan monitoring pembangunan."
        )

        j.contains("kamituwa") ||
                j.contains("kepalaseksisosial") -> listOf(
            "Melaksanakan pembinaan partisipasi masyarakat.",
            "Membina sosial budaya dan keagamaan.",
            "Membina pendidikan, pemuda, dan olahraga.",
            "Membina kesehatan dan keluarga berencana.",
            "Memberdayakan keluarga dan perlindungan anak.",
            "Membina kegiatan sosial dan penanganan kemiskinan.",
            "Melaksanakan pembinaan ketenagakerjaan.",
            "Membina kegiatan budaya dan pariwisata.",
            "Melaksanakan urusan keistimewaan bidang kebudayaan.",
            "Mengoordinasikan kegiatan sosial kemasyarakatan."
        )

        else -> emptyList()
    }
}

// =====================================================
// HALAMAN ABSEN KEGIATAN PEGAWAI
// =====================================================

@Composable
fun AbsenKegiatanScreen(navController: NavController? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val warna = MaterialTheme.colorScheme

    var jabatan by remember { mutableStateOf("") }
    var memuatProfil by remember { mutableStateOf(true) }
    var errorProfil by remember { mutableStateOf("") }

    var pilihanTupoksi by remember { mutableStateOf("") }
    var dropdownTerbuka by remember { mutableStateOf(false) }
    var namaKegiatan by remember { mutableStateOf("") }

    val daftarTupoksi = remember(jabatan) {
        daftarTupoksiPegawai(jabatan)
    }

    val lainnyaDipilih = pilihanTupoksi == PILIHAN_LAINNYA
    val pilihanValid = pilihanTupoksi.isNotBlank()

    // =====================================================
    // AMBIL PROFIL DAN JABATAN
    // =====================================================

    LaunchedEffect(Unit) {
        try {
            val profil = ApiService.getProfilPegawai(context)
            jabatan = profil.jabatan.trim()

            if (jabatan.isBlank()) {
                errorProfil = "Jabatan akun belum diisi. Hubungi Admin."
            } else if (daftarTupoksiPegawai(jabatan).isEmpty()) {
                errorProfil = "Daftar Tupoksi untuk jabatan ini belum tersedia."
            }
        } catch (e: Exception) {
            errorProfil = e.message ?: "Gagal mengambil data jabatan."
        } finally {
            memuatProfil = false
        }
    }

    // =====================================================
    // TANGGAL
    // =====================================================

    val formatterTanggal = remember {
        SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    val formatterApi = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    var tanggalMillis by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    var tampilDatePicker by remember { mutableStateOf(false) }

    val tanggalTampilan = remember(tanggalMillis) {
        formatterTanggal.format(Date(tanggalMillis))
    }

    val tanggalApi = remember(tanggalMillis) {
        formatterApi.format(Date(tanggalMillis))
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = tanggalMillis
    )

    // =====================================================
    // FOTO
    // =====================================================

    var fotoFile by remember { mutableStateOf<File?>(null) }
    var fotoBitmap by remember {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    // =====================================================
    // GPS DAN STATUS
    // =====================================================

    var lokasi by remember { mutableStateOf<LokasiKegiatan?>(null) }
    var mengambilLokasi by remember { mutableStateOf(false) }
    var menyimpan by remember { mutableStateOf(false) }

    var pesanError by remember { mutableStateOf("") }
    var pesanSukses by remember { mutableStateOf("") }

    // =====================================================
    // DATE PICKER
    // =====================================================

    if (tampilDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                tampilDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            tanggalMillis = it
                        }
                        tampilDatePicker = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = warna.primary
                    )
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        tampilDatePicker = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = warna.onSurfaceVariant
                    )
                ) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = warna.surface,
                    titleContentColor = warna.onSurface,
                    headlineContentColor = warna.onSurface,
                    weekdayContentColor = warna.onSurfaceVariant,
                    dayContentColor = warna.onSurface,
                    selectedDayContainerColor = warna.primary,
                    selectedDayContentColor = warna.onPrimary,
                    todayContentColor = warna.primary,
                    navigationContentColor = warna.onSurface
                )
            )
        }
    }

    // =====================================================
    // KAMERA
    // =====================================================

    val kameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val file = fotoFile

        if (
            result.resultCode == Activity.RESULT_OK &&
            file != null &&
            file.exists() &&
            file.length() > 0L
        ) {
            fotoBitmap = android.graphics.BitmapFactory.decodeFile(
                file.absolutePath
            )

            if (fotoBitmap == null) {
                file.delete()
                fotoFile = null
                pesanError = "Foto tidak dapat dibaca. Silakan ambil ulang."
            } else {
                pesanError = ""
            }
        } else {
            pesanError = "Foto belum berhasil diambil."
        }
    }

    fun bukaKamera() {
        try {
            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null

            val folder = File(context.cacheDir, "attendance")
            if (!folder.exists() && !folder.mkdirs()) {
                throw Exception("Folder foto gagal dibuat.")
            }

            val file = File.createTempFile("kegiatan_", ".jpg", folder)
            fotoFile = file

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                clipData = android.content.ClipData.newUri(
                    context.contentResolver,
                    "Foto Kegiatan",
                    uri
                )
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }

            kameraLauncher.launch(intent)
        } catch (e: Exception) {
            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null
            pesanError = "Tidak dapat membuka kamera: ${e.message}"
        }
    }

    // =====================================================
    // IZIN LOKASI
    // =====================================================

    val izinLokasiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        val diizinkan =
            hasil[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    hasil[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (diizinkan) {
            scope.launch {
                mengambilLokasi = true
                try {
                    lokasi = ambilLokasiKegiatan(context)
                    pesanError = ""
                } catch (e: Exception) {
                    pesanError = e.message ?: "Gagal mengambil lokasi GPS."
                } finally {
                    mengambilLokasi = false
                }
            }
        } else {
            pesanError = "Izin lokasi diperlukan untuk presensi."
        }
    }

    fun mintaLokasi() {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fine || coarse) {
            scope.launch {
                mengambilLokasi = true
                pesanError = ""

                try {
                    lokasi = ambilLokasiKegiatan(context)
                } catch (e: Exception) {
                    pesanError = e.message ?: "Gagal mengambil lokasi GPS."
                } finally {
                    mengambilLokasi = false
                }
            }
        } else {
            izinLokasiLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // =====================================================
    // SIMPAN KEGIATAN - ONLINE DAN OFFLINE
    // =====================================================

    fun simpanKegiatan() {
        if (!pilihanValid) {
            pesanError = "Pilih Tupoksi atau Lainnya terlebih dahulu."
            return
        }

        if (namaKegiatan.isBlank()) {
            pesanError = "Nama kegiatan wajib diisi."
            return
        }

        val fileFoto = fotoFile

        if (
            fileFoto == null ||
            !fileFoto.exists() ||
            fileFoto.length() <= 0L ||
            fotoBitmap == null
        ) {
            pesanError = "Silakan ambil foto terlebih dahulu."
            return
        }

        val dataLokasi = lokasi

        if (dataLokasi == null) {
            pesanError = "Lokasi GPS belum tersedia."
            return
        }

        if (menyimpan) return

        scope.launch {
            menyimpan = true
            pesanError = ""
            pesanSukses = ""

            try {
                val userId = SessionManager.getUserId(context)

                if (userId.isBlank()) {
                    throw Exception(
                        "Sesi pengguna tidak ditemukan. Silakan login kembali."
                    )
                }

                if (
                    !dataLokasi.accuracy.isFinite() ||
                    dataLokasi.accuracy < 0f
                ) {
                    throw Exception("Akurasi GPS tidak valid. Ambil lokasi ulang.")
                }

                val syncKey = UUID.randomUUID().toString()

                // Waktu dibuat sekali saat pengguna menekan Simpan.
                // Waktu ini tidak berubah meskipun sinkronisasi dilakukan nanti.
                val waktuPresensi = SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss",
                    Locale("id", "ID")
                ).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                }.format(Date())

                val namaKegiatanFinal = namaKegiatan.trim()

                suspend fun simpanKeAntreanOffline() {
                    pesanSukses = "Menyimpan kegiatan di perangkat..."

                    val item = PresensiPending(
                        syncKey = syncKey,
                        userId = userId,
                        jenisAbsensi = "kegiatan",
                        tanggal = tanggalApi,
                        waktuPresensi = waktuPresensi,
                        namaKegiatan = namaKegiatanFinal,
                        keterangan = "",
                        fotoPath = fileFoto.absolutePath,
                        latitude = dataLokasi.latitude,
                        longitude = dataLokasi.longitude,
                        akurasiLokasi = dataLokasi.accuracy.toDouble(),
                        jarakMeter = null,
                        status = "PENDING"
                    )

                    withContext(Dispatchers.IO) {
                        AttendanceQueueDbHelper(context).use { database ->
                            database.simpanPending(item)
                        }
                    }

                    // Jadwalkan sinkronisasi saat jaringan tersedia.
                    AttendanceSyncWorker.jadwalkan(context)

                    pesanSukses =
                        "Kegiatan tersimpan di perangkat dan menunggu sinkronisasi internet."

                    // Bersihkan tampilan setelah data berhasil masuk antrean.
                    fotoFile = null
                    fotoBitmap = null
                    namaKegiatan = ""
                    pilihanTupoksi = ""
                    lokasi = null
                }

                if (!jaringanTersediaKegiatan(context)) {
                    simpanKeAntreanOffline()
                    return@launch
                }

                pesanSukses = "Mengirim presensi kegiatan ke server..."

                try {
                    val response = ApiService.uploadAbsenKegiatan(
                        context = context,
                        fotoFile = fileFoto,
                        latitude = dataLokasi.latitude,
                        longitude = dataLokasi.longitude,
                        akurasiLokasi = dataLokasi.accuracy,
                        tanggalKegiatan = tanggalApi,
                        namaKegiatan = namaKegiatanFinal,
                        kategoriKegiatan = "",
                        keterangan = "",
                        syncKey = syncKey,
                        waktuPresensi = waktuPresensi
                    )

                    if (response.success) {
                        pesanSukses = response.message

                        fileFoto.delete()
                        fotoFile = null
                        fotoBitmap = null
                        namaKegiatan = ""
                        pilihanTupoksi = ""
                        lokasi = null
                    } else {
                        pesanError = response.message
                        pesanSukses = ""
                    }

                } catch (e: Exception) {
                    if (penyebabGangguanJaringanKegiatan(e)) {
                        simpanKeAntreanOffline()
                    } else {
                        throw e
                    }
                }

            } catch (e: Exception) {
                pesanError = e.message ?: "Gagal menyimpan kegiatan."
                pesanSukses = ""
            } finally {
                menyimpan = false
            }
        }
    }

    val siapSimpan =
        pilihanValid &&
                namaKegiatan.isNotBlank() &&
                fotoBitmap != null &&
                lokasi != null &&
                !menyimpan &&
                !mengambilLokasi &&
                !memuatProfil

    // =====================================================
    // TAMPILAN UTAMA
    // =====================================================

    Scaffold(
        containerColor = warna.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Absen Kegiatan",
                        fontWeight = FontWeight.Bold,
                        color = warna.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            navController?.popBackStack()
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = warna.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = warna.surface,
                    titleContentColor = warna.onSurface,
                    navigationIconContentColor = warna.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // HEADER

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = warna.surface
                ),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(warna.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = warna.onPrimaryContainer,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column {
                        Text(
                            "Presensi Kegiatan",
                            color = warna.onSurface,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(Modifier.height(3.dp))

                        Text(
                            "Catat kegiatan sesuai tugas dan jabatan Anda.",
                            color = warna.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // INFORMASI KEGIATAN

            KegiatanSection(
                icon = Icons.Default.Assignment,
                title = "Informasi Kegiatan"
            ) {
                OutlinedTextField(
                    value = tanggalTampilan,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tanggal Kegiatan") },
                    leadingIcon = {
                        Icon(Icons.Default.CalendarMonth, null)
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                datePickerState.selectedDateMillis = tanggalMillis
                                tampilDatePicker = true
                            }
                        ) {
                            Icon(Icons.Default.EditCalendar, null)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            datePickerState.selectedDateMillis = tanggalMillis
                            tampilDatePicker = true
                        },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = warnaKolomAbsen()
                )

                OutlinedTextField(
                    value = if (memuatProfil) "Memuat jabatan..." else jabatan,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("Jabatan") },
                    leadingIcon = {
                        Icon(Icons.Default.Badge, null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = warnaKolomAbsen()
                )

                if (errorProfil.isNotBlank()) {
                    Text(
                        errorProfil,
                        color = warna.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = dropdownTerbuka,
                    onExpandedChange = {
                        if (!memuatProfil && daftarTupoksi.isNotEmpty()) {
                            dropdownTerbuka = it
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = pilihanTupoksi,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Tupoksi") },
                        placeholder = {
                            Text("Pilih tugas yang dilaksanakan")
                        },
                        leadingIcon = {
                            Icon(Icons.Default.ListAlt, null)
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(
                                expanded = dropdownTerbuka
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        shape = RoundedCornerShape(12.dp),
                        colors = warnaKolomAbsen()
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownTerbuka,
                        onDismissRequest = {
                            dropdownTerbuka = false
                        },
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .background(warna.surface)
                    ) {
                        daftarTupoksi.forEach { tugas ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        tugas,
                                        color = warna.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                onClick = {
                                    pilihanTupoksi = tugas
                                    namaKegiatan = tugas
                                    dropdownTerbuka = false
                                    pesanError = ""
                                }
                            )
                        }

                        if (daftarTupoksi.isNotEmpty()) {
                            HorizontalDivider(color = warna.outline)

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        PILIHAN_LAINNYA,
                                        fontWeight = FontWeight.Bold,
                                        color = warna.primary
                                    )
                                },
                                onClick = {
                                    pilihanTupoksi = PILIHAN_LAINNYA
                                    namaKegiatan = ""
                                    dropdownTerbuka = false
                                    pesanError = ""
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = namaKegiatan,
                    onValueChange = {
                        namaKegiatan = it
                    },
                    enabled = pilihanValid,
                    readOnly = !lainnyaDipilih,
                    label = { Text("Nama Kegiatan") },
                    placeholder = {
                        Text(
                            if (lainnyaDipilih) {
                                "Masukkan nama kegiatan"
                            } else {
                                "Nama mengikuti Tupoksi yang dipilih"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.EditNote, null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 4,
                    colors = warnaKolomAbsen()
                )
            }

            // FOTO KEGIATAN

            KegiatanSection(
                icon = Icons.Default.CameraAlt,
                title = "Foto Kegiatan"
            ) {
                if (fotoBitmap != null) {
                    Image(
                        bitmap = fotoBitmap!!.asImageBitmap(),
                        contentDescription = "Foto kegiatan",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(125.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(warna.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.AddAPhoto,
                                contentDescription = null,
                                tint = warna.primary,
                                modifier = Modifier.size(34.dp)
                            )

                            Spacer(Modifier.height(6.dp))

                            Text(
                                "Belum ada foto kegiatan",
                                color = warna.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { bukaKamera() },
                    enabled = !menyimpan,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = warna.primary
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        warna.primary
                    )
                ) {
                    Icon(Icons.Default.CameraAlt, null)
                    Spacer(Modifier.width(8.dp))

                    Text(
                        if (fotoBitmap == null) "Ambil Foto"
                        else "Ambil Ulang Foto"
                    )
                }
            }

            // LOKASI GPS

            KegiatanSection(
                icon = Icons.Default.LocationOn,
                title = "Lokasi GPS"
            ) {
                Text(
                    "Lokasi kegiatan dapat direkam dari mana saja.",
                    color = warna.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )

                if (lokasi != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(warna.surfaceVariant)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KegiatanInfoRow(
                            label = "Latitude",
                            value = "%.6f".format(
                                Locale.US,
                                lokasi!!.latitude
                            )
                        )

                        KegiatanInfoRow(
                            label = "Longitude",
                            value = "%.6f".format(
                                Locale.US,
                                lokasi!!.longitude
                            )
                        )

                        KegiatanInfoRow(
                            label = "Akurasi",
                            value = "%.1f meter".format(
                                Locale.US,
                                lokasi!!.accuracy
                            )
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(warna.surfaceVariant)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = warna.onSurfaceVariant
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            "Lokasi belum diambil.",
                            style = MaterialTheme.typography.bodySmall,
                            color = warna.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = { mintaLokasi() },
                    enabled = !mengambilLokasi && !menyimpan,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = warna.primary,
                        disabledContentColor = warna.onSurfaceVariant
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (mengambilLokasi) warna.outline else warna.primary
                    )
                ) {
                    if (mengambilLokasi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = warna.primary
                        )
                    } else {
                        Icon(
                            if (lokasi == null) Icons.Default.MyLocation
                            else Icons.Default.Refresh,
                            null
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Text(
                        when {
                            mengambilLokasi -> "Mengambil lokasi..."
                            lokasi == null -> "Ambil Lokasi"
                            else -> "Perbarui Lokasi"
                        }
                    )
                }
            }

            // PESAN ERROR

            if (pesanError.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = warna.errorContainer
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = warna.onErrorContainer
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            pesanError,
                            color = warna.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // PESAN SUKSES / ANTREAN OFFLINE

            if (pesanSukses.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = warna.secondaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = warna.onSecondaryContainer
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            pesanSukses,
                            color = warna.onSecondaryContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // SIMPAN

            Button(
                onClick = { simpanKegiatan() },
                enabled = siapSimpan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = warna.primary,
                    contentColor = warna.onPrimary,
                    disabledContainerColor = warna.surfaceVariant,
                    disabledContentColor = warna.onSurfaceVariant
                )
            ) {
                if (menyimpan) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = warna.onPrimary
                    )
                } else {
                    Icon(Icons.Default.CheckCircle, null)
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    if (menyimpan) "Menyimpan..."
                    else "Simpan Kegiatan",
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

// =====================================================
// PEMERIKSAAN JARINGAN
// =====================================================

private fun jaringanTersediaKegiatan(context: Context): Boolean {
    val manager = context.getSystemService(
        Context.CONNECTIVITY_SERVICE
    ) as ConnectivityManager

    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false

    return capabilities.hasCapability(
        NetworkCapabilities.NET_CAPABILITY_INTERNET
    ) && capabilities.hasCapability(
        NetworkCapabilities.NET_CAPABILITY_VALIDATED
    )
}

// =====================================================
// DETEKSI GANGGUAN JARINGAN
// =====================================================

private fun penyebabGangguanJaringanKegiatan(error: Throwable): Boolean {
    var penyebab: Throwable? = error

    while (penyebab != null) {
        if (penyebab is IOException) {
            return true
        }

        penyebab = penyebab.cause
    }

    return false
}

// =====================================================
// KOMPONEN SECTION
// =====================================================

@Composable
private fun KegiatanSection(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val warna = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = warna.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(warna.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = warna.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                Text(
                    title,
                    color = warna.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            content()
        }
    }
}

// =====================================================
// BARIS INFORMASI GPS
// =====================================================

@Composable
private fun KegiatanInfoRow(
    label: String,
    value: String
) {
    val warna = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = warna.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.width(12.dp))

        Text(
            value,
            color = warna.onSurface,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

// =====================================================
// GPS
// =====================================================

private suspend fun ambilLokasiKegiatan(
    context: Context
): LokasiKegiatan = suspendCancellableCoroutine { continuation ->

    val manager = context.getSystemService(
        Context.LOCATION_SERVICE
    ) as LocationManager

    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!fine && !coarse) {
        continuation.resumeWith(
            Result.failure(Exception("Izin lokasi belum diberikan."))
        )
        return@suspendCancellableCoroutine
    }

    val handler = Handler(Looper.getMainLooper())
    var selesai = false

    lateinit var listener: LocationListener

    fun bersihkan() {
        try {
            manager.removeUpdates(listener)
        } catch (_: Exception) {
        }

        handler.removeCallbacksAndMessages(null)
    }

    listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (selesai || !location.hasAccuracy()) return

            selesai = true
            bersihkan()

            if (continuation.isActive) {
                continuation.resume(
                    LokasiKegiatan(
                        location.latitude,
                        location.longitude,
                        location.accuracy
                    )
                )
            }
        }

        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}

        @Deprecated("Deprecated in Android")
        override fun onStatusChanged(
            provider: String?,
            status: Int,
            extras: Bundle?
        ) {}
    }

    continuation.invokeOnCancellation {
        selesai = true
        bersihkan()
    }

    val providers = mutableListOf<String>()

    try {
        if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            providers.add(LocationManager.GPS_PROVIDER)
        }

        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            providers.add(LocationManager.NETWORK_PROVIDER)
        }
    } catch (_: Exception) {
        if (continuation.isActive) {
            continuation.resumeWith(
                Result.failure(Exception("Tidak dapat memeriksa GPS."))
            )
        }
        return@suspendCancellableCoroutine
    }

    if (providers.isEmpty()) {
        continuation.resumeWith(
            Result.failure(
                Exception("Aktifkan GPS atau layanan lokasi HP terlebih dahulu.")
            )
        )
        return@suspendCancellableCoroutine
    }

    try {
        providers.forEach { provider ->
            manager.requestLocationUpdates(
                provider,
                1000L,
                0f,
                listener,
                Looper.getMainLooper()
            )
        }

        handler.postDelayed({
            if (!selesai) {
                selesai = true
                bersihkan()

                if (continuation.isActive) {
                    continuation.resumeWith(
                        Result.failure(
                            Exception("Lokasi belum ditemukan. Coba ulangi.")
                        )
                    )
                }
            }
        }, 20000L)

    } catch (e: Exception) {
        selesai = true
        bersihkan()

        if (continuation.isActive) {
            continuation.resumeWith(
                Result.failure(
                    Exception("Gagal mengambil lokasi: ${e.message}")
                )
            )
        }
    }
}
