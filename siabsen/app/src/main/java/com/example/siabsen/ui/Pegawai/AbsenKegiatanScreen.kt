
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.siabsen.ui.Pegawai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider

import androidx.navigation.NavController

import com.example.siabsen.ui.data.ApiService
import com.google.android.datatransport.Event

import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

import kotlin.coroutines.resume


private data class LokasiKegiatan(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float
)

private const val PILIHAN_LAINNYA = "Lainnya"

/*
|--------------------------------------------------------------------------
| DAFTAR TUPOKSI PEGAWAI
|--------------------------------------------------------------------------
| Daftar tugas disesuaikan berdasarkan jabatan Pegawai.
| Tupoksi Dukuh tetap menggunakan halaman tersendiri.
*/

private fun daftarTupoksiPegawai(jabatan: String): List<String> {

    val jabatanNormal = jabatan
        .lowercase()
        .replace(Regex("[^a-z0-9]"), "")

    return when {

        jabatanNormal.contains("carik") -> listOf(
            "Mengoordinasikan penyelenggaraan administrasi pemerintahan kalurahan.",
            "Mengoordinasikan pelaksanaan tugas seluruh Kepala Urusan dan Kepala Seksi.",
            "Mengendalikan tertib administrasi dan tata naskah dinas.",
            "Mengoordinasikan penyusunan perencanaan dan pelaporan pemerintahan.",
            "Mengoordinasikan pengelolaan administrasi keuangan bersama unsur terkait.",
            "Melaksanakan pembinaan dan pengawasan internal terhadap pelaksanaan tugas pamong.",
            "Mengoordinasikan pelaksanaan pelayanan administrasi kepada masyarakat.",
            "Melaporkan pelaksanaan tugas kepada Lurah."
        )

        jabatanNormal.contains("kaurtatalaksana") ||
                jabatanNormal.contains("kepalaurusantatalaksana") -> listOf(
            "Mengelola administrasi surat masuk dan surat keluar.",
            "Melaksanakan pengarsipan dan pengelolaan dokumen.",
            "Mengelola administrasi kepegawaian dan data pamong.",
            "Mengelola inventarisasi dan administrasi aset kalurahan.",
            "Mengelola perlengkapan dan kebutuhan kantor.",
            "Melaksanakan pemeliharaan sarana dan prasarana kantor.",
            "Menyiapkan kebutuhan rapat dan kegiatan pemerintahan.",
            "Mengelola pelayanan informasi dan kehumasan.",
            "Melaksanakan administrasi perjalanan dinas.",
            "Mengelola administrasi dan dokumen kependudukan sesuai kewenangan.",
            "Melaksanakan pelayanan umum dan administrasi perkantoran."
        )

        jabatanNormal.contains("kaurdanarta") ||
                jabatanNormal.contains("kepalaurusandanarta") -> listOf(
            "Melaksanakan pengelolaan administrasi keuangan kalurahan.",
            "Mengadministrasikan penerimaan dan pengeluaran keuangan.",
            "Melaksanakan verifikasi administrasi keuangan.",
            "Mengelola administrasi penghasilan Lurah, Pamong, BPKal, dan lembaga kalurahan lainnya.",
            "Melaksanakan penatausahaan keuangan sesuai ketentuan.",
            "Mengoordinasikan administrasi pemungutan Pajak Bumi dan Bangunan.",
            "Menyiapkan dokumen pertanggungjawaban keuangan.",
            "Menyusun laporan keuangan kalurahan.",
            "Menjaga ketertiban dan kelengkapan bukti transaksi keuangan."
        )

        jabatanNormal.contains("kaurpangripta") ||
                jabatanNormal.contains("kepalaurusanpangripta") -> listOf(
            "Mengoordinasikan penyusunan RPJMKal.",
            "Mengoordinasikan penyusunan RKP Kalurahan.",
            "Menyiapkan bahan penyusunan APBKal dan perubahan APBKal.",
            "Menginventarisasi dan mengolah data pembangunan.",
            "Mengelola data dan profil kalurahan.",
            "Melaksanakan monitoring dan evaluasi program kegiatan.",
            "Menyusun laporan pelaksanaan program dan kegiatan.",
            "Menyiapkan bahan laporan penyelenggaraan pemerintahan kalurahan.",
            "Mengoordinasikan kesesuaian perencanaan dengan pelaksanaan kegiatan."
        )

        jabatanNormal.contains("jagabaya") ||
                jabatanNormal.contains("kepalaseksikeamanan") -> listOf(
            "Melaksanakan administrasi pemerintahan kalurahan.",
            "Menyiapkan rancangan regulasi kalurahan.",
            "Melaksanakan administrasi pertanahan.",
            "Melaksanakan pembinaan ketenteraman dan ketertiban masyarakat.",
            "Melaksanakan perlindungan masyarakat.",
            "Melaksanakan penataan dan pengelolaan wilayah.",
            "Menyiapkan administrasi pemilihan Lurah dan pengisian Pamong.",
            "Membina lembaga kemasyarakatan kalurahan.",
            "Mengelola administrasi tanah kalurahan.",
            "Melaksanakan pembinaan penanganan bencana.",
            "Melaksanakan pemantauan batas wilayah kalurahan dan padukuhan.",
            "Mengoordinasikan pelaksanaan kegiatan pemilihan umum di tingkat kalurahan.",
            "Melaksanakan urusan keistimewaan bidang pertanahan dan tata ruang."
        )

        jabatanNormal.contains("uluulu") ||
                jabatanNormal.contains("kepalaseksikemakmuran") -> listOf(
            "Mengoordinasikan pembangunan sarana dan prasarana kalurahan.",
            "Melaksanakan pembangunan bidang pendidikan dan kesehatan sesuai kewenangan.",
            "Menyiapkan dan melaksanakan musyawarah perencanaan pembangunan kalurahan.",
            "Melaksanakan pembangunan gedung dan sarana prasarana pemerintahan.",
            "Melaksanakan pembangunan dan pemeliharaan jalan, jembatan, dan sarana pengairan.",
            "Melaksanakan pembinaan lingkungan hidup.",
            "Melaksanakan pembinaan usaha pertanian, perikanan, peternakan, dan perkebunan.",
            "Melaksanakan pembinaan usaha perdagangan, perindustrian, koperasi, dan UMKM.",
            "Melaksanakan pembinaan Lembaga Pemberdayaan Masyarakat Kalurahan.",
            "Melaksanakan pembinaan dan pengelolaan pasar kalurahan dan BUMKal.",
            "Melaksanakan monitoring pembangunan dan kegiatan pemberdayaan ekonomi masyarakat."
        )

        jabatanNormal.contains("kamituwa") ||
                jabatanNormal.contains("kepalaseksisosial") -> listOf(
            "Melaksanakan pembinaan partisipasi masyarakat.",
            "Melaksanakan pembinaan sosial budaya dan keagamaan.",
            "Melaksanakan pembinaan pendidikan, pemuda, dan olahraga.",
            "Melaksanakan pembinaan kesehatan dan keluarga berencana.",
            "Melaksanakan pemberdayaan keluarga, perempuan, dan perlindungan anak.",
            "Melaksanakan pembinaan kegiatan sosial dan penanganan kemiskinan.",
            "Melaksanakan pembinaan ketenagakerjaan.",
            "Melaksanakan pembinaan kegiatan budaya dan pariwisata.",
            "Melaksanakan pelayanan administrasi nikah, cerai, dan rujuk sesuai kewenangan.",
            "Melaksanakan urusan keistimewaan bidang kebudayaan.",
            "Mengoordinasikan kegiatan sosial kemasyarakatan di tingkat kalurahan."
        )

        else -> emptyList()
    }
}

@Composable
fun AbsenKegiatanScreen(
    navController: NavController? = null
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var namaKegiatan by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var kategoriKegiatan by remember { mutableStateOf("formal") }

    // PROFIL PEGAWAI

    var jabatanPegawai by remember { mutableStateOf("") }
    var sedangMemuatProfil by remember { mutableStateOf(true) }
    var errorProfil by remember { mutableStateOf("") }

    var pilihanTupoksi by remember { mutableStateOf("") }
    var dropdownTupoksiTerbuka by remember { mutableStateOf(false) }

    val daftarTupoksi = remember(jabatanPegawai) {
        daftarTupoksiPegawai(jabatanPegawai)
    }

    val pilihanTupoksiValid = pilihanTupoksi.isNotBlank()
    val lainnyaDipilih = pilihanTupoksi == PILIHAN_LAINNYA

    // AMBIL PROFIL DAN JABATAN PEGAWAI

    LaunchedEffect(Unit) {

        sedangMemuatProfil = true
        errorProfil = ""

        try {

            val profil = ApiService.getProfilPegawai(context)

            jabatanPegawai = profil.jabatan.trim()

            if (jabatanPegawai.isBlank()) {

                errorProfil = "Jabatan akun belum diisi. Silakan hubungi Admin."

            } else if (daftarTupoksiPegawai(jabatanPegawai).isEmpty()) {

                errorProfil = "Jabatan \"$jabatanPegawai\" belum memiliki daftar Tupoksi."
            }

        } catch (e: Exception) {

            errorProfil = e.message
                ?: "Gagal mengambil data jabatan Pegawai."

        } finally {

            sedangMemuatProfil = false
        }
    }

    // FORMAT TANGGAL

    val formatterTanggal = remember {
        SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
    }

    val formatterApi = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    var tanggalMillis by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    var showDatePicker by remember {
        mutableStateOf(false)
    }

    val tanggalTampilan = remember(tanggalMillis) {
        formatterTanggal.format(Date(tanggalMillis))
    }

    val tanggalKegiatanApi = remember(tanggalMillis) {
        formatterApi.format(Date(tanggalMillis))
    }

    // FOTO

    var fotoFile by remember {
        mutableStateOf<File?>(null)
    }

    var fotoBitmap by remember {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    // LOKASI

    var lokasi by remember {
        mutableStateOf<LokasiKegiatan?>(null)
    }

    var sedangAmbilLokasi by remember {
        mutableStateOf(false)
    }

    var sedangMenyimpan by remember {
        mutableStateOf(false)
    }

    var pesanError by remember {
        mutableStateOf("")
    }

    var pesanSukses by remember {
        mutableStateOf("")
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = tanggalMillis
    )

    // DATE PICKER

    if (showDatePicker) {

        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        datePickerState.selectedDateMillis?.let {
                            tanggalMillis = it
                        }

                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        showDatePicker = false
                    }
                ) {
                    Text("Batal")
                }
            }
        ) {

            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        "Pilih Tanggal Kegiatan",
                        modifier = Modifier.padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = 16.dp
                        )
                    )
                }
            )
        }
    }

    // GPS PERMISSION

    val locationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val granted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (granted) {

                scope.launch {

                    sedangAmbilLokasi = true
                    pesanError = ""

                    try {

                        lokasi = ambilLokasiKegiatan(context)

                    } catch (e: Exception) {

                        pesanError = e.message
                            ?: "Gagal mengambil lokasi GPS."

                    } finally {

                        sedangAmbilLokasi = false
                    }
                }

            } else {

                pesanError = "Izin lokasi diperlukan untuk presensi kegiatan."
            }
        }

    // KAMERA

    val cameraLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            val file = fotoFile

            if (
                result.resultCode == android.app.Activity.RESULT_OK &&
                file != null &&
                file.exists() &&
                file.length() > 0L
            ) {

                fotoBitmap = android.graphics.BitmapFactory.decodeFile(
                    file.absolutePath
                )

                pesanError = ""

            } else {

                pesanError = "Foto belum berhasil diambil."
            }
        }

    fun bukaKamera() {

        try {

            val folder = File(context.cacheDir, "attendance")

            if (!folder.exists()) {
                folder.mkdirs()
            }

            val file = File.createTempFile(
                "kegiatan_",
                ".jpg",
                folder
            )

            fotoFile = file

            val uri: Uri = FileProvider.getUriForFile(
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

            cameraLauncher.launch(intent)

        } catch (e: Exception) {

            pesanError = "Tidak dapat membuka kamera: ${e.message}"
        }
    }

    // AMBIL GPS

    fun mintaLokasi() {

        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {

            scope.launch {

                sedangAmbilLokasi = true
                pesanError = ""

                try {

                    lokasi = ambilLokasiKegiatan(context)

                } catch (e: Exception) {

                    pesanError = e.message
                        ?: "Gagal mengambil lokasi GPS."

                } finally {

                    sedangAmbilLokasi = false
                }
            }

        } else {

            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // SIMPAN ABSEN

    fun simpanKegiatan() {

        if (!pilihanTupoksiValid) {

            pesanError = "Silakan pilih Tupoksi atau Lainnya terlebih dahulu."
            return
        }

        if (namaKegiatan.isBlank()) {

            pesanError = "Nama kegiatan wajib diisi."
            return
        }

        if (keterangan.isBlank()) {

            pesanError = "Keterangan kegiatan wajib diisi."
            return
        }

        if (fotoFile == null || !fotoFile!!.exists()) {

            pesanError = "Silakan ambil foto kegiatan terlebih dahulu."
            return
        }

        if (lokasi == null) {

            pesanError = "Lokasi GPS belum tersedia."
            return
        }

        if (sedangMenyimpan) return

        scope.launch {

            sedangMenyimpan = true
            pesanError = ""
            pesanSukses = ""

            try {

                val dataLokasi = lokasi!!

                val response = ApiService.uploadAbsenKegiatan(
                    context = context,
                    fotoFile = fotoFile!!,
                    latitude = dataLokasi.latitude,
                    longitude = dataLokasi.longitude,
                    akurasiLokasi = dataLokasi.accuracy,
                    tanggalKegiatan = tanggalKegiatanApi,
                    namaKegiatan = namaKegiatan.trim(),
                    kategoriKegiatan = kategoriKegiatan,
                    keterangan = keterangan.trim()
                )

                if (response.success) {

                    pesanSukses = response.message

                    fotoFile?.delete()
                    fotoFile = null
                    fotoBitmap = null

                    namaKegiatan = ""
                    keterangan = ""
                    pilihanTupoksi = ""
                    kategoriKegiatan = "formal"
                    lokasi = null

                } else {

                    pesanError = response.message
                }

            } catch (e: Exception) {

                pesanError = e.message
                    ?: "Terjadi kesalahan saat menyimpan kegiatan."

            } finally {

                sedangMenyimpan = false
            }
        }
    }

    val siapSimpan =
        pilihanTupoksiValid &&
                namaKegiatan.isNotBlank() &&
                keterangan.isNotBlank() &&
                fotoFile != null &&
                fotoBitmap != null &&
                lokasi != null &&
                !sedangMenyimpan &&
                !sedangAmbilLokasi &&
                !sedangMemuatProfil

    // TAMPILAN

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        topBar = {

            TopAppBar(
                navigationIcon = {

                    IconButton(
                        onClick = {
                            navController?.popBackStack()
                        }
                    ) {

                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },

                title = {

                    Column {

                        Text(
                            "Absen Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            "Presensi kegiatan pegawai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }

    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {

            Spacer(Modifier.height(12.dp))

            // HEADER

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Surface(
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.15f
                        )
                    ) {

                        Box(contentAlignment = Alignment.Center) {

                            Icon(
                                Icons.Default.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(27.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(Modifier.weight(1f)) {

                        Text(
                            "Absensi Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )

                        Spacer(Modifier.height(4.dp))

                        Text(
                            "Catat kehadiran pada kegiatan yang sedang diikuti.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = 0.85f
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // INFORMASI KEGIATAN

            AbsenKegiatanSection(
                title = "Informasi Kegiatan",
                icon = Icons.Default.Description
            ) {

                // TANGGAL

                OutlinedTextField(
                    value = tanggalTampilan,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tanggal Kegiatan") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Event,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            datePickerState.selectedDateMillis = tanggalMillis
                            showDatePicker = true
                        },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(Modifier.height(14.dp))

                // KATEGORI

                Text(
                    "Kategori Kegiatan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    FilterChip(
                        selected = kategoriKegiatan == "formal",
                        onClick = {
                            kategoriKegiatan = "formal"
                        },
                        label = {
                            Text("Formal")
                        },
                        leadingIcon = if (kategoriKegiatan == "formal") {
                            {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null
                                )
                            }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )

                    FilterChip(
                        selected = kategoriKegiatan == "nonformal",
                        onClick = {
                            kategoriKegiatan = "nonformal"
                        },
                        label = {
                            Text("Nonformal")
                        },
                        leadingIcon = if (kategoriKegiatan == "nonformal") {
                            {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null
                                )
                            }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(16.dp))

                // JABATAN

                Text(
                    "Jabatan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(6.dp))

                when {

                    sedangMemuatProfil -> {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )

                            Spacer(Modifier.width(10.dp))

                            Text("Memuat jabatan Pegawai...")
                        }
                    }

                    else -> {

                        OutlinedTextField(
                            value = jabatanPegawai.ifBlank {
                                "Jabatan belum tersedia"
                            },
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                }

                if (errorProfil.isNotBlank() && !sedangMemuatProfil) {

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = errorProfil,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(Modifier.height(14.dp))

                // DROPDOWN TUPOKSI

                Text(
                    "Pilih Tugas / Tupoksi",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(6.dp))

                ExposedDropdownMenuBox(
                    expanded = dropdownTupoksiTerbuka,

                    onExpandedChange = { terbuka ->

                        if (
                            !sedangMemuatProfil &&
                            jabatanPegawai.isNotBlank()
                        ) {
                            dropdownTupoksiTerbuka = terbuka
                        }
                    },

                    modifier = Modifier.fillMaxWidth()

                ) {

                    OutlinedTextField(
                        value = pilihanTupoksi,
                        onValueChange = {},
                        readOnly = true,
                        enabled = !sedangMemuatProfil,

                        label = {
                            Text("Daftar Tupoksi")
                        },

                        placeholder = {

                            Text(
                                when {
                                    sedangMemuatProfil ->
                                        "Memuat daftar tugas..."

                                    errorProfil.isNotBlank() ->
                                        "Jabatan belum tersedia"

                                    else ->
                                        "Pilih tugas yang dilaksanakan"
                                }
                            )
                        },

                        trailingIcon = {

                            ExposedDropdownMenuDefaults.TrailingIcon(
                                expanded = dropdownTupoksiTerbuka
                            )
                        },

                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(
                                MenuAnchorType.PrimaryNotEditable,
                                enabled = !sedangMemuatProfil
                            ),

                        shape = RoundedCornerShape(12.dp)
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownTupoksiTerbuka,

                        onDismissRequest = {
                            dropdownTupoksiTerbuka = false
                        },

                        modifier = Modifier.heightIn(max = 360.dp)

                    ) {

                        daftarTupoksi.forEach { tugas ->

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        tugas,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },

                                onClick = {

                                    pilihanTupoksi = tugas
                                    namaKegiatan = tugas
                                    keterangan = tugas

                                    dropdownTupoksiTerbuka = false
                                    pesanError = ""
                                }
                            )
                        }

                        HorizontalDivider()

                        DropdownMenuItem(
                            text = {

                                Text(
                                    PILIHAN_LAINNYA,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },

                            onClick = {

                                pilihanTupoksi = PILIHAN_LAINNYA
                                namaKegiatan = ""
                                keterangan = ""

                                dropdownTupoksiTerbuka = false
                                pesanError = ""
                            }
                        )
                    }
                }

                if (pilihanTupoksiValid && !lainnyaDipilih) {

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Nama dan keterangan otomatis terisi dari Tupoksi. Keduanya tetap bisa kamu ubah sesuai kegiatan yang dilaksanakan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(14.dp))

                // NAMA KEGIATAN - BISA DIEDIT

                OutlinedTextField(
                    value = namaKegiatan,

                    onValueChange = {
                        namaKegiatan = it
                    },

                    // Sekarang Nama Kegiatan bisa diedit untuk semua pilihan.
                    readOnly = false,
                    enabled = pilihanTupoksiValid,

                    label = {
                        Text("Nama Kegiatan")
                    },

                    placeholder = {

                        Text(
                            if (lainnyaDipilih) {
                                "Contoh: Rapat Koordinasi"
                            } else {
                                "Pilih Tupoksi terlebih dahulu"
                            }
                        )
                    },

                    leadingIcon = {

                        Icon(
                            Icons.Default.Description,
                            contentDescription = null
                        )
                    },

                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 4
                )

                Spacer(Modifier.height(14.dp))

                // KETERANGAN - BISA DIEDIT

                OutlinedTextField(
                    value = keterangan,

                    onValueChange = {
                        keterangan = it
                    },

                    enabled = pilihanTupoksiValid,

                    label = {
                        Text("Keterangan Kegiatan")
                    },

                    placeholder = {

                        Text(
                            if (lainnyaDipilih) {
                                "Masukkan keterangan kegiatan"
                            } else {
                                "Masukkan atau ubah keterangan kegiatan"
                            }
                        )
                    },

                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            // DOKUMENTASI FOTO

            AbsenKegiatanSection(
                title = "Dokumentasi",
                icon = Icons.Default.CameraAlt
            ) {

                if (fotoBitmap != null) {

                    Image(
                        bitmap = fotoBitmap!!.asImageBitmap(),
                        contentDescription = "Foto kegiatan",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )

                } else {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(42.dp)
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                "Belum ada foto",
                                fontWeight = FontWeight.Medium
                            )

                            Text(
                                "Foto diperlukan sebagai bukti kegiatan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        bukaKamera()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {

                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        if (fotoBitmap == null) {
                            "Ambil Foto"
                        } else {
                            "Ambil Ulang Foto"
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // LOKASI ABSENSI

            AbsenKegiatanSection(
                title = "Lokasi Absensi",
                icon = Icons.Default.LocationOn
            ) {

                Text(
                    "Lokasi diambil otomatis dari GPS perangkat. Kegiatan dapat dicatat dari mana saja tanpa batas radius kantor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                if (lokasi == null) {

                    Text(
                        "Lokasi GPS belum diambil.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                } else {

                    LocationInfoRow(
                        "Latitude",
                        String.format(
                            Locale.US,
                            "%.6f",
                            lokasi!!.latitude
                        )
                    )

                    LocationInfoRow(
                        "Longitude",
                        String.format(
                            Locale.US,
                            "%.6f",
                            lokasi!!.longitude
                        )
                    )

                    LocationInfoRow(
                        "Akurasi GPS",
                        String.format(
                            Locale.US,
                            "%.1f meter",
                            lokasi!!.accuracy
                        )
                    )

                    val statusAkurasi = when {

                        lokasi!!.accuracy <= 20f ->
                            "Akurasi Baik"

                        lokasi!!.accuracy <= 50f ->
                            "Akurasi Cukup"

                        else ->
                            "Akurasi Lemah"
                    }

                    val warnaStatus = when {

                        lokasi!!.accuracy <= 20f ->
                            MaterialTheme.colorScheme.primaryContainer

                        lokasi!!.accuracy <= 50f ->
                            MaterialTheme.colorScheme.secondaryContainer

                        else ->
                            MaterialTheme.colorScheme.errorContainer
                    }

                    val warnaTeks = when {

                        lokasi!!.accuracy <= 20f ->
                            MaterialTheme.colorScheme.onPrimaryContainer

                        lokasi!!.accuracy <= 50f ->
                            MaterialTheme.colorScheme.onSecondaryContainer

                        else ->
                            MaterialTheme.colorScheme.onErrorContainer
                    }

                    Spacer(Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = warnaStatus
                    ) {

                        Row(
                            modifier = Modifier.padding(
                                horizontal = 12.dp,
                                vertical = 8.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = warnaTeks,
                                modifier = Modifier.size(18.dp)
                            )

                            Spacer(Modifier.width(7.dp))

                            Text(
                                statusAkurasi,
                                style = MaterialTheme.typography.labelMedium,
                                color = warnaTeks
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        "Status ini menunjukkan perkiraan ketepatan GPS, bukan jarak dari kantor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        mintaLokasi()
                    },
                    enabled = !sedangAmbilLokasi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {

                    if (sedangAmbilLokasi) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            strokeWidth = 2.dp
                        )

                    } else {

                        Icon(
                            if (lokasi == null) {
                                Icons.Default.MyLocation
                            } else {
                                Icons.Default.Refresh
                            },
                            contentDescription = null
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Text(
                        when {
                            sedangAmbilLokasi ->
                                "Mengambil lokasi..."

                            lokasi == null ->
                                "Ambil Lokasi GPS"

                            else ->
                                "Perbarui Lokasi GPS"
                        }
                    )
                }
            }

            // PESAN ERROR

            if (pesanError.isNotBlank()) {

                Spacer(Modifier.height(12.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {

                    Text(
                        pesanError,
                        modifier = Modifier.padding(14.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // PESAN SUKSES

            if (pesanSukses.isNotBlank()) {

                Spacer(Modifier.height(12.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {

                    Text(
                        pesanSukses,
                        modifier = Modifier.padding(14.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // TOMBOL SIMPAN

            Button(
                onClick = {
                    simpanKegiatan()
                },
                enabled = siapSimpan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {

                if (sedangMenyimpan) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                } else {

                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    if (sedangMenyimpan) {
                        "Menyimpan..."
                    } else {
                        "Simpan Kegiatan"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// =====================================================
// GPS HELPER
// =====================================================

private suspend fun ambilLokasiKegiatan(
    context: Context
): LokasiKegiatan = suspendCancellableCoroutine { continuation ->

    val manager = context.getSystemService(
        Context.LOCATION_SERVICE
    ) as LocationManager

    val fineGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val coarseGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!fineGranted && !coarseGranted) {

        continuation.resumeWith(
            Result.failure(
                Exception("Izin lokasi belum diberikan.")
            )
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

            if (selesai) return

            if (!location.hasAccuracy() || location.accuracy <= 0f) {
                return
            }

            selesai = true
            bersihkan()

            continuation.resume(
                LokasiKegiatan(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy
                )
            )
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

    } catch (e: Exception) {

        if (continuation.isActive) {

            continuation.resumeWith(
                Result.failure(
                    Exception("Tidak dapat memeriksa penyedia GPS.")
                )
            )
        }

        return@suspendCancellableCoroutine
    }

    if (providers.isEmpty()) {

        continuation.resumeWith(
            Result.failure(
                Exception(
                    "Aktifkan GPS atau layanan lokasi HP terlebih dahulu."
                )
            )
        )

        return@suspendCancellableCoroutine
    }

    try {

        for (provider in providers) {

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
                            Exception(
                                "Lokasi belum ditemukan. Coba aktifkan GPS dan ulangi."
                            )
                        )
                    )
                }
            }

        }, 20000L)

    } catch (e: SecurityException) {

        selesai = true
        bersihkan()

        if (continuation.isActive) {

            continuation.resumeWith(
                Result.failure(
                    Exception("Izin lokasi tidak tersedia.")
                )
            )
        }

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

// =====================================================
// SECTION
// =====================================================

@Composable
private fun AbsenKegiatanSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Surface(
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {

                    Box(contentAlignment = Alignment.Center) {

                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(14.dp))

            content()
        }
    }
}

// =====================================================
// LOCATION ROW
// =====================================================

@Composable
private fun LocationInfoRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )

        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1.6f)
        )
    }
}
