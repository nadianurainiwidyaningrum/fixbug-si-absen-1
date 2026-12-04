
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.siabsen.ui.dukuh

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.example.siabsen.ui.data.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// =====================================================
// DAFTAR TUGAS DUKUH
// =====================================================

private val daftarTugasDukuh = listOf(
    "Melaksanakan pembinaan ketenteraman dan ketertiban masyarakat.",
    "Melaksanakan perlindungan masyarakat dan pemantauan mobilitas penduduk.",
    "Melaksanakan penataan dan pengelolaan wilayah padukuhan.",
    "Mengawasi pelaksanaan pembangunan di wilayah padukuhan.",
    "Melaksanakan pembinaan lingkungan.",
    "Mendorong pemberdayaan masyarakat.",
    "Membantu pelayanan administrasi kependudukan masyarakat.",
    "Membina pemanfaatan sarana dan prasarana padukuhan.",
    "Melaksanakan pembinaan sosial dan kemasyarakatan.",
    "Membina lembaga kemasyarakatan tingkat padukuhan.",
    "Menyampaikan informasi dan kebijakan pemerintah kepada masyarakat.",
    "Melaksanakan pemantauan penggunaan dan pemanfaatan tanah.",
    "Memantau pemanfaatan tata ruang Tanah Kasultanan dan Tanah Kadipaten.",
    "Melaksanakan pelestarian kebudayaan di wilayah padukuhan.",
    "Melaporkan kondisi dan perkembangan wilayah kepada Lurah.",
    "Lainnya"
)

@Composable
fun AbsenKegiatanDukuhScreen(
    navController: NavController? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // =====================================================
    // DATA KEGIATAN
    // =====================================================

    var tugasDipilih by remember {
        mutableStateOf("")
    }

    var namaKegiatan by remember {
        mutableStateOf("")
    }

    var dropdownTugasTerbuka by remember {
        mutableStateOf(false)
    }

    var kategoriKegiatan by remember {
        mutableStateOf("formal")
    }

    var keterangan by remember {
        mutableStateOf("")
    }

    val pilihLainnya = tugasDipilih == "Lainnya"
    val namaKegiatanFinal = namaKegiatan.trim()

    var tanggalKegiatanMillis by remember {
        mutableLongStateOf(buatTanggalUtcHariIniKegiatanDukuh())
    }

    var tampilDatePicker by remember {
        mutableStateOf(false)
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = tanggalKegiatanMillis
    )

    val tanggalKegiatan = remember(tanggalKegiatanMillis) {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(tanggalKegiatanMillis))
    }

    val tanggalKegiatanTampil = remember(tanggalKegiatanMillis) {
        SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(tanggalKegiatanMillis))
    }

    // =====================================================
    // FOTO DAN LOKASI
    // =====================================================

    var fotoFile by remember {
        mutableStateOf<File?>(null)
    }

    var fotoBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var lokasi by remember {
        mutableStateOf<Location?>(null)
    }

    var sedangMencariLokasi by remember {
        mutableStateOf(false)
    }

    var sedangMengirim by remember {
        mutableStateOf(false)
    }

    var pesanLokasi by remember {
        mutableStateOf("Lokasi belum diperoleh")
    }

    var waktuSekarang by remember {
        mutableStateOf(Date())
    }

    val fotoValid = fotoBitmap != null &&
            fotoFile?.let {
                it.exists() && it.length() > 0L
            } == true

    // =====================================================
    // WAKTU PERANGKAT
    // =====================================================

    LaunchedEffect(Unit) {
        while (true) {
            waktuSekarang = Date()
            delay(1000)
        }
    }

    val jamSekarang = remember(waktuSekarang) {
        SimpleDateFormat(
            "HH:mm:ss",
            Locale("id", "ID")
        ).format(waktuSekarang)
    }

    val tanggalHariIni = remember(waktuSekarang) {
        SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("id", "ID")
        ).format(waktuSekarang)
    }

    // =====================================================
    // FUNGSI GPS
    // =====================================================

    suspend fun ambilLokasiAktual() {
        if (sedangMencariLokasi) return

        sedangMencariLokasi = true
        pesanLokasi = "Sedang mencari lokasi GPS..."

        try {
            val hasil = ambilLokasiKegiatanDukuh(context)

            lokasi = hasil
            pesanLokasi = "Lokasi berhasil diperoleh"

        } catch (e: Exception) {
            lokasi = null
            pesanLokasi = e.message
                ?: "Gagal memperoleh lokasi perangkat"

            Toast.makeText(
                context,
                pesanLokasi,
                Toast.LENGTH_LONG
            ).show()

        } finally {
            sedangMencariLokasi = false
        }
    }

    // =====================================================
    // IZIN LOKASI
    // =====================================================

    val izinLokasiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->

        val diizinkan =
            hasil[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    hasil[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (diizinkan) {
            scope.launch {
                ambilLokasiAktual()
            }
        } else {
            lokasi = null
            pesanLokasi = "Izin lokasi diperlukan untuk melakukan absensi."

            Toast.makeText(
                context,
                pesanLokasi,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun periksaIzinLokasi() {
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
                ambilLokasiAktual()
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

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fine || coarse) {
            ambilLokasiAktual()
        }
    }

    // =====================================================
    // KAMERA LANGSUNG
    // =====================================================

    val kameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { berhasil ->

        if (berhasil) {
            val file = fotoFile

            if (file != null && file.exists() && file.length() > 0L) {
                scope.launch {
                    val bitmap = withContext(Dispatchers.IO) {
                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            BitmapFactory.Options().apply {
                                inSampleSize = 2
                            }
                        )
                    }

                    if (bitmap != null) {
                        fotoBitmap = bitmap
                    } else {
                        file.delete()
                        fotoFile = null
                        fotoBitmap = null

                        Toast.makeText(
                            context,
                            "Foto tidak dapat dibaca. Silakan ambil ulang.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } else {
                fotoFile?.delete()
                fotoFile = null
                fotoBitmap = null

                Toast.makeText(
                    context,
                    "File foto tidak ditemukan. Silakan ambil ulang.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null
        }
    }

    fun bukaKamera() {
        try {
            val folderFoto = File(
                context.cacheDir,
                "attendance"
            ).apply {
                if (!exists()) mkdirs()
            }

            val fileBaru = File.createTempFile(
                "absen_kegiatan_dukuh_",
                ".jpg",
                folderFoto
            )

            fotoFile?.let {
                if (it.exists()) it.delete()
            }

            fotoBitmap = null
            fotoFile = fileBaru

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fileBaru
            )

            kameraLauncher.launch(uri)

        } catch (e: Exception) {
            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null

            Toast.makeText(
                context,
                "Tidak dapat membuka kamera: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // =====================================================
    // KIRIM ABSENSI KEGIATAN
    // =====================================================

    fun kirimAbsensi() {
        if (sedangMengirim) return

        val nama = namaKegiatanFinal
        val fileFoto = fotoFile
        val koordinat = lokasi

        if (tugasDipilih.isBlank()) {
            Toast.makeText(
                context,
                "Pilih tugas kegiatan terlebih dahulu.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (nama.isBlank()) {
            Toast.makeText(
                context,
                "Nama kegiatan wajib diisi.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (nama.length > 150) {
            Toast.makeText(
                context,
                "Nama kegiatan maksimal 150 karakter.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (kategoriKegiatan !in listOf("formal", "nonformal")) {
            Toast.makeText(
                context,
                "Pilih kategori kegiatan terlebih dahulu.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (
            !fotoValid ||
            fileFoto == null ||
            !fileFoto.exists() ||
            fileFoto.length() <= 0L
        ) {
            Toast.makeText(
                context,
                "Foto kegiatan wajib diambil melalui kamera.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (koordinat == null) {
            Toast.makeText(
                context,
                "Lokasi GPS belum tersedia. Periksa lokasi perangkat.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        scope.launch {
            sedangMengirim = true

            try {
                val response = ApiService.uploadAbsenKegiatan(
                    context = context,
                    fotoFile = fileFoto,
                    latitude = koordinat.latitude,
                    longitude = koordinat.longitude,
                    akurasiLokasi = koordinat.accuracy,
                    tanggalKegiatan = tanggalKegiatan,
                    namaKegiatan = nama,
                    kategoriKegiatan = kategoriKegiatan,
                    keterangan = keterangan.trim()
                )

                if (response.success) {
                    Toast.makeText(
                        context,
                        response.message,
                        Toast.LENGTH_LONG
                    ).show()

                    fotoFile?.delete()
                    navController?.popBackStack()

                } else {
                    Toast.makeText(
                        context,
                        response.message,
                        Toast.LENGTH_LONG
                    ).show()
                }

            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    e.message ?: "Gagal mengirim presensi kegiatan.",
                    Toast.LENGTH_LONG
                ).show()

            } finally {
                sedangMengirim = false
            }
        }
    }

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
                            tanggalKegiatanMillis = it
                        }

                        tampilDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        tampilDatePicker = false
                    }
                ) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                showModeToggle = false,
                title = {
                    Text(
                        text = "Pilih Tanggal Kegiatan",
                        modifier = Modifier.padding(
                            start = 24.dp,
                            top = 16.dp
                        )
                    )
                }
            )
        }
    }

    // =====================================================
    // TAMPILAN UTAMA
    // =====================================================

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
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Absensi Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            text = "Presensi kegiatan Dukuh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {

            Spacer(modifier = Modifier.height(12.dp))

            // =====================================================
            // STATUS LOKASI
            // =====================================================

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GpsFixed,
                                contentDescription = "GPS",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Status Lokasi Kegiatan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.85f
                                )
                            )

                            Text(
                                text = if (lokasi != null) {
                                    "Lokasi Ditemukan"
                                } else {
                                    "Menunggu Lokasi"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = pesanLokasi,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.9f
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            periksaIzinLokasi()
                        },
                        enabled = !sedangMencariLokasi,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.GpsFixed,
                            contentDescription = null
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = if (sedangMencariLokasi) {
                                "Mencari Lokasi..."
                            } else {
                                "Perbarui Lokasi"
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =====================================================
            // INFORMASI KEGIATAN
            // =====================================================

            SectionCardKegiatanDukuh(
                title = "Informasi Kegiatan",
                icon = Icons.Default.Event
            ) {

                Text(
                    text = "Pilih Tugas Dukuh",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                ExposedDropdownMenuBox(
                    expanded = dropdownTugasTerbuka,
                    onExpandedChange = {
                        dropdownTugasTerbuka = !dropdownTugasTerbuka
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = tugasDipilih,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        placeholder = {
                            Text("Pilih tugas atau kegiatan Dukuh")
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(
                                expanded = dropdownTugasTerbuka
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        maxLines = 3
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownTugasTerbuka,
                        onDismissRequest = {
                            dropdownTugasTerbuka = false
                        }
                    ) {
                        daftarTugasDukuh.forEach { tugas ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tugas,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                onClick = {
                                    tugasDipilih = tugas
                                    dropdownTugasTerbuka = false

                                    namaKegiatan = if (tugas == "Lainnya") {
                                        ""
                                    } else {
                                        tugas
                                    }
                                }
                            )
                        }
                    }
                }

                // =====================================================
                // NAMA KEGIATAN - BISA DIEDIT UNTUK SEMUA PILIHAN
                // =====================================================

                if (tugasDipilih.isNotBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = if (pilihLainnya) {
                            "Nama Kegiatan Lainnya"
                        } else {
                            "Nama Kegiatan"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = namaKegiatan,
                        onValueChange = {
                            if (it.length <= 150) {
                                namaKegiatan = it
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Tuliskan nama kegiatan Dukuh")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            Text("${namaKegiatan.length}/150 karakter")
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (pilihLainnya) {
                            "Tuliskan nama kegiatan sesuai pelaksanaan."
                        } else {
                            "Nama kegiatan otomatis mengikuti Tupoksi yang dipilih dan dapat diubah."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Kategori Kegiatan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null
                                )
                            }
                        } else {
                            null
                        },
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
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null
                                )
                            }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (kategoriKegiatan == "formal") {
                        "Kegiatan resmi seperti rapat, musyawarah, dan koordinasi pemerintahan."
                    } else {
                        "Kegiatan sosial dan kemasyarakatan di lingkungan wilayah Dukuh."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Tanggal Kegiatan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        datePickerState.selectedDateMillis =
                            tanggalKegiatanMillis
                        tampilDatePicker = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = tanggalKegiatanTampil,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Pilih tanggal sesuai waktu pelaksanaan kegiatan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =====================================================
            // INFORMASI LOKASI
            // =====================================================

            SectionCardKegiatanDukuh(
                title = "Informasi Lokasi",
                icon = Icons.Default.LocationOn
            ) {
                LocationInfoRowKegiatanDukuh(
                    label = "Latitude",
                    value = lokasi?.latitude?.let {
                        String.format(Locale.US, "%.6f", it)
                    } ?: "-"
                )

                LocationInfoRowKegiatanDukuh(
                    label = "Longitude",
                    value = lokasi?.longitude?.let {
                        String.format(Locale.US, "%.6f", it)
                    } ?: "-"
                )

                LocationInfoRowKegiatanDukuh(
                    label = "Akurasi GPS",
                    value = lokasi?.accuracy?.let {
                        "${it.toInt()} meter"
                    } ?: "-"
                )

                LocationInfoRowKegiatanDukuh(
                    label = "Status",
                    value = if (lokasi != null) {
                        "Tersedia"
                    } else {
                        "Belum tersedia"
                    },
                    valueColor = if (lokasi != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Lokasi aktual kegiatan dicatat untuk monitoring. Absensi kegiatan Dukuh tidak dibatasi radius kantor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =====================================================
            // WAKTU PENCATATAN
            // =====================================================

            SectionCardKegiatanDukuh(
                title = "Waktu Pencatatan",
                icon = Icons.Default.AccessTime
            ) {
                LocationInfoRowKegiatanDukuh(
                    label = "Tanggal Kegiatan",
                    value = tanggalKegiatanTampil
                )

                LocationInfoRowKegiatanDukuh(
                    label = "Tanggal Perangkat",
                    value = tanggalHariIni
                )

                LocationInfoRowKegiatanDukuh(
                    label = "Waktu Perangkat",
                    value = "$jamSekarang WIB"
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Tanggal kegiatan mengikuti pilihan kalender. Waktu pencatatan resmi disimpan oleh server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =====================================================
            // FOTO KEGIATAN
            // =====================================================

            SectionCardKegiatanDukuh(
                title = "Foto Kegiatan (Wajib)",
                icon = Icons.Default.CameraAlt
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (fotoValid) {
                        Image(
                            bitmap = fotoBitmap!!.asImageBitmap(),
                            contentDescription = "Foto kegiatan Dukuh",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Belum Ada Foto",
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text(
                                text = "Ambil foto sebagai bukti kegiatan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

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
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = if (fotoValid) {
                            "Ambil Ulang Foto"
                        } else {
                            "Ambil Foto Kegiatan"
                        }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (fotoValid) {
                        "Foto berhasil diambil dan siap dikirim."
                    } else {
                        "Foto wajib diambil langsung menggunakan kamera."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (fotoValid) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =====================================================
            // KETERANGAN
            // =====================================================

            SectionCardKegiatanDukuh(
                title = "Keterangan Tambahan",
                icon = Icons.AutoMirrored.Filled.Notes
            ) {
                OutlinedTextField(
                    value = keterangan,
                    onValueChange = {
                        keterangan = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Tambahkan keterangan kegiatan jika diperlukan")
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // =====================================================
            // TOMBOL KIRIM
            // =====================================================

            Button(
                onClick = {
                    kirimAbsensi()
                },
                enabled = !sedangMengirim &&
                        !sedangMencariLokasi &&
                        tugasDipilih.isNotBlank() &&
                        namaKegiatanFinal.isNotBlank() &&
                        fotoValid &&
                        lokasi != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (sedangMengirim) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text("Mengirim Absensi Kegiatan...")
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "KIRIM ABSENSI KEGIATAN",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =====================================================
// MEMBUAT TANGGAL HARI INI DALAM FORMAT UTC
// =====================================================

private fun buatTanggalUtcHariIniKegiatanDukuh(): Long {
    val kalenderLokal = Calendar.getInstance()

    return Calendar.getInstance(
        TimeZone.getTimeZone("UTC"),
        Locale.US
    ).apply {
        clear()
        set(
            kalenderLokal.get(Calendar.YEAR),
            kalenderLokal.get(Calendar.MONTH),
            kalenderLokal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0
        )
    }.timeInMillis
}

// =====================================================
// HELPER GPS PERANGKAT
// =====================================================

private suspend fun ambilLokasiKegiatanDukuh(
    context: Context
): Location = withTimeout(30000L) {

    val fineGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val coarseGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!fineGranted && !coarseGranted) {
        throw Exception("Izin lokasi belum diberikan.")
    }

    val locationManager = context.getSystemService(
        Context.LOCATION_SERVICE
    ) as LocationManager

    val provider = when {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> {
            LocationManager.GPS_PROVIDER
        }

        locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> {
            LocationManager.NETWORK_PROVIDER
        }

        else -> {
            throw Exception(
                "GPS perangkat belum aktif. Silakan aktifkan lokasi."
            )
        }
    }

    suspendCancellableCoroutine { continuation ->

        var sudahSelesai = false

        lateinit var listener: LocationListener

        fun selesaikan(location: Location) {
            if (!sudahSelesai && continuation.isActive) {
                sudahSelesai = true

                try {
                    locationManager.removeUpdates(listener)
                } catch (_: Exception) {
                }

                continuation.resume(location)
            }
        }

        listener = object : LocationListener {

            override fun onLocationChanged(location: Location) {
                selesaikan(location)
            }

            override fun onProviderEnabled(provider: String) {
            }

            override fun onProviderDisabled(provider: String) {
            }

            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(
                provider: String?,
                status: Int,
                extras: Bundle?
            ) {
            }
        }

        continuation.invokeOnCancellation {
            try {
                locationManager.removeUpdates(listener)
            } catch (_: Exception) {
            }
        }

        try {
            locationManager.requestLocationUpdates(
                provider,
                0L,
                0f,
                listener,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            if (continuation.isActive) {
                continuation.resumeWithException(
                    Exception("Izin lokasi tidak tersedia.")
                )
            }
        } catch (e: Exception) {
            if (continuation.isActive) {
                continuation.resumeWithException(
                    Exception("Gagal mengaktifkan GPS: ${e.message}")
                )
            }
        }
    }
}

// =====================================================
// KOMPONEN SECTION
// =====================================================

@Composable
private fun SectionCardKegiatanDukuh(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            content()
        }
    }
}

// =====================================================
// KOMPONEN BARIS INFORMASI
// =====================================================

@Composable
private fun LocationInfoRowKegiatanDukuh(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color =
        MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}
