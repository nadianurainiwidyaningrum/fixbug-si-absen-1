
@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.si_absen.ui.dukuh

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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
    val warna = MaterialTheme.colorScheme

    var tugasDipilih by remember { mutableStateOf("") }
    var namaKegiatan by remember { mutableStateOf("") }
    var dropdownTugasTerbuka by remember { mutableStateOf(false) }

    val pilihLainnya = tugasDipilih == "Lainnya"
    val namaKegiatanFinal = if (pilihLainnya) {
        namaKegiatan.trim()
    } else {
        tugasDipilih.trim()
    }

    var tanggalKegiatanMillis by remember {
        mutableLongStateOf(buatTanggalUtcHariIniKegiatanDukuh())
    }
    var tampilDatePicker by remember { mutableStateOf(false) }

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

    var fotoFile by remember { mutableStateOf<File?>(null) }
    var fotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lokasi by remember { mutableStateOf<Location?>(null) }

    var sedangMencariLokasi by remember { mutableStateOf(false) }
    var sedangMengirim by remember { mutableStateOf(false) }
    var pesanLokasi by remember { mutableStateOf("Lokasi belum diperoleh") }
    var waktuSekarang by remember { mutableStateOf(Date()) }

    val fotoValid = fotoBitmap != null && fotoFile?.let {
        it.exists() && it.length() > 0L
    } == true

    LaunchedEffect(Unit) {
        while (true) {
            waktuSekarang = Date()
            delay(1000)
        }
    }

    val jamSekarang = remember(waktuSekarang) {
        SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(waktuSekarang)
    }

    val tanggalHariIni = remember(waktuSekarang) {
        SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(waktuSekarang)
    }

    suspend fun ambilLokasiAktual() {
        if (sedangMencariLokasi) return

        sedangMencariLokasi = true
        pesanLokasi = "Sedang mencari lokasi GPS..."

        try {
            lokasi = ambilLokasiKegiatanDukuh(context)
            pesanLokasi = "Lokasi berhasil diperoleh"
        } catch (e: Exception) {
            lokasi = null
            pesanLokasi = e.message ?: "Gagal memperoleh lokasi perangkat"
            Toast.makeText(context, pesanLokasi, Toast.LENGTH_LONG).show()
        } finally {
            sedangMencariLokasi = false
        }
    }

    val izinLokasiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        val diizinkan =
            hasil[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    hasil[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (diizinkan) {
            scope.launch { ambilLokasiAktual() }
        } else {
            lokasi = null
            pesanLokasi = "Izin lokasi diperlukan untuk melakukan absensi."
            Toast.makeText(context, pesanLokasi, Toast.LENGTH_LONG).show()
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
            scope.launch { ambilLokasiAktual() }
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

        if (fine || coarse) ambilLokasiAktual()
    }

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
                            BitmapFactory.Options().apply { inSampleSize = 2 }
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
            val folderFoto = File(context.cacheDir, "attendance").apply {
                if (!exists()) mkdirs()
            }

            val fileBaru = File.createTempFile(
                "absen_kegiatan_dukuh_",
                ".jpg",
                folderFoto
            )

            fotoFile?.let { if (it.exists()) it.delete() }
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

    fun kirimAbsensi() {
        if (sedangMengirim) return

        val nama = namaKegiatanFinal
        val fileFoto = fotoFile
        val koordinat = lokasi

        if (tugasDipilih.isBlank()) {
            Toast.makeText(context, "Pilih tugas kegiatan terlebih dahulu.", Toast.LENGTH_LONG).show()
            return
        }

        if (nama.isBlank()) {
            Toast.makeText(context, "Nama kegiatan wajib diisi.", Toast.LENGTH_LONG).show()
            return
        }

        if (nama.length > 150) {
            Toast.makeText(context, "Nama kegiatan maksimal 150 karakter.", Toast.LENGTH_LONG).show()
            return
        }

        if (!fotoValid || fileFoto == null || !fileFoto.exists() || fileFoto.length() <= 0L) {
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

            // Dibuat sekali dan dipakai ulang jika pengiriman gagal karena jaringan.
            val syncKey = UUID.randomUUID().toString()
            val waktuPresensi = SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss",
                Locale("id", "ID")
            ).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }.format(Date()).let { tanggalDanJam ->
                // Tanggal presensi harus mengikuti tanggal kegiatan yang dipilih.
                "$tanggalKegiatan ${tanggalDanJam.substringAfter(' ')}"
            }

            suspend fun simpanKeAntreanOffline(): Boolean {
                val userId = SessionManager.getUserId(context)

                if (userId.isBlank()) {
                    throw IllegalStateException(
                        "Sesi pengguna tidak ditemukan. Silakan login kembali."
                    )
                }

                val item = PresensiPending(
                    syncKey = syncKey,
                    userId = userId,
                    jenisAbsensi = "kegiatan",
                    tanggal = tanggalKegiatan,
                    waktuPresensi = waktuPresensi,
                    namaKegiatan = nama,
                    keterangan = "",
                    fotoPath = fileFoto.absolutePath,
                    latitude = koordinat.latitude,
                    longitude = koordinat.longitude,
                    akurasiLokasi = koordinat.accuracy.toDouble(),
                    jarakMeter = null,
                    status = "PENDING"
                )

                withContext(Dispatchers.IO) {
                    AttendanceQueueDbHelper(context).use { database ->
                        database.simpanPending(item)
                    }
                }

                // Foto sudah disalin ke penyimpanan permanen oleh DB helper.
                fileFoto.delete()
                AttendanceSyncWorker.jadwalkan(context)
                return true
            }

            try {
                if (!jaringanTersediaKegiatanDukuh(context)) {
                    simpanKeAntreanOffline()

                    Toast.makeText(
                        context,
                        "Presensi kegiatan tersimpan di perangkat dan akan disinkronkan saat internet tersedia.",
                        Toast.LENGTH_LONG
                    ).show()

                    navController?.popBackStack()
                    return@launch
                }

                val response = ApiService.uploadAbsenKegiatan(
                    context = context,
                    fotoFile = fileFoto,
                    latitude = koordinat.latitude,
                    longitude = koordinat.longitude,
                    akurasiLokasi = koordinat.accuracy,
                    tanggalKegiatan = tanggalKegiatan,
                    namaKegiatan = nama,
                    kategoriKegiatan = "",
                    keterangan = "",
                    syncKey = syncKey,
                    waktuPresensi = waktuPresensi
                )

                if (response.success) {
                    Toast.makeText(
                        context,
                        response.message,
                        Toast.LENGTH_LONG
                    ).show()

                    fileFoto.delete()
                    navController?.popBackStack()
                } else {
                    Toast.makeText(
                        context,
                        response.message,
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                if (penyebabGangguanJaringanKegiatanDukuh(e)) {
                    try {
                        simpanKeAntreanOffline()

                        Toast.makeText(
                            context,
                            "Koneksi terputus. Presensi disimpan di perangkat dan akan disinkronkan otomatis.",
                            Toast.LENGTH_LONG
                        ).show()

                        navController?.popBackStack()
                    } catch (simpanError: Exception) {
                        Toast.makeText(
                            context,
                            "Gagal menyimpan antrean offline: ${simpanError.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    Toast.makeText(
                        context,
                        e.message ?: "Gagal mengirim presensi kegiatan.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                sedangMengirim = false
            }
        }
    }

    if (tampilDatePicker) {
        DatePickerDialog(
            onDismissRequest = { tampilDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        tanggalKegiatanMillis = it
                    }
                    tampilDatePicker = false
                }) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { tampilDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                showModeToggle = false,
                colors = DatePickerDefaults.colors(
                    containerColor = warna.surface,
                    titleContentColor = warna.onSurface,
                    headlineContentColor = warna.onSurface,
                    weekdayContentColor = warna.onSurfaceVariant,
                    subheadContentColor = warna.onSurfaceVariant,
                    yearContentColor = warna.onSurface,
                    currentYearContentColor = warna.primary,
                    selectedYearContentColor = warna.onPrimary,
                    selectedYearContainerColor = warna.primary,
                    dayContentColor = warna.onSurface,
                    disabledDayContentColor = warna.onSurface.copy(alpha = 0.38f),
                    selectedDayContentColor = warna.onPrimary,
                    selectedDayContainerColor = warna.primary,
                    todayContentColor = warna.primary,
                    todayDateBorderColor = warna.primary,
                    dayInSelectionRangeContentColor = warna.onPrimaryContainer,
                    dayInSelectionRangeContainerColor = warna.primaryContainer
                ),
                title = {
                    Text(
                        "Pilih Tanggal Kegiatan",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                        color = warna.onSurface
                    )
                }
            )
        }
    }

    Scaffold(
        containerColor = warna.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = warna.surface,
                    titleContentColor = warna.onSurface,
                    navigationIconContentColor = warna.onSurface
                ),
                navigationIcon = {
                    IconButton(onClick = { navController?.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                    }
                },
                title = {
                    Column {
                        Text(
                            "Absensi Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Presensi kegiatan Dukuh",
                            style = MaterialTheme.typography.bodySmall,
                            color = warna.onSurfaceVariant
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
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = warna.primaryContainer
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(warna.onPrimaryContainer.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.GpsFixed,
                                "GPS",
                                tint = warna.onPrimaryContainer,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column {
                            Text(
                                "Status Lokasi Kegiatan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = warna.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                if (lokasi != null) "Lokasi Ditemukan" else "Menunggu Lokasi",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = warna.onPrimaryContainer
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(pesanLokasi, style = MaterialTheme.typography.bodySmall, color = warna.onPrimaryContainer)
                    Spacer(Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { periksaIzinLokasi() },
                        enabled = !sedangMencariLokasi,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = warna.onPrimaryContainer
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            warna.onPrimaryContainer.copy(alpha = 0.5f)
                        )
                    ) {
                        Icon(Icons.Default.GpsFixed, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (sedangMencariLokasi) "Mencari Lokasi..." else "Perbarui Lokasi")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            SectionCardKegiatanDukuh("Informasi Kegiatan", Icons.Default.Event) {
                Text(
                    "Pilih Tugas Dukuh",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = warna.onSurface
                )
                Spacer(Modifier.height(8.dp))

                ExposedDropdownMenuBox(
                    expanded = dropdownTugasTerbuka,
                    onExpandedChange = { dropdownTugasTerbuka = !dropdownTugasTerbuka },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = tugasDipilih,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        placeholder = { Text("Pilih tugas atau kegiatan Dukuh") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(dropdownTugasTerbuka)
                        },
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = warna.onSurface,
                            unfocusedTextColor = warna.onSurface,
                            focusedBorderColor = warna.primary,
                            unfocusedBorderColor = warna.outline,
                            focusedLabelColor = warna.primary,
                            cursorColor = warna.primary
                        )
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownTugasTerbuka,
                        onDismissRequest = { dropdownTugasTerbuka = false },
                        modifier = Modifier.background(warna.surface)
                    ) {
                        daftarTugasDukuh.forEach { tugas ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        tugas,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = warna.onSurface
                                    )
                                },
                                onClick = {
                                    tugasDipilih = tugas
                                    dropdownTugasTerbuka = false
                                    namaKegiatan = ""
                                }
                            )
                        }
                    }
                }

                if (pilihLainnya) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Nama Kegiatan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = warna.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = namaKegiatan,
                        onValueChange = { if (it.length <= 150) namaKegiatan = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Tuliskan nama kegiatan") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        supportingText = { Text("${namaKegiatan.length}/150 karakter") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = warna.onSurface,
                            unfocusedTextColor = warna.onSurface,
                            focusedBorderColor = warna.primary,
                            unfocusedBorderColor = warna.outline,
                            focusedLabelColor = warna.primary,
                            cursorColor = warna.primary
                        )
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    "Tanggal Kegiatan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = warna.onSurface
                )
                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        datePickerState.selectedDateMillis = tanggalKegiatanMillis
                        tampilDatePicker = true
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Event, null)
                    Spacer(Modifier.width(10.dp))
                    Text(tanggalKegiatanTampil, fontWeight = FontWeight.Medium)
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "Pilih tanggal sesuai waktu pelaksanaan kegiatan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = warna.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(16.dp))

            SectionCardKegiatanDukuh("Informasi Lokasi", Icons.Default.LocationOn) {
                LocationInfoRowKegiatanDukuh(
                    "Latitude",
                    lokasi?.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: "-"
                )
                LocationInfoRowKegiatanDukuh(
                    "Longitude",
                    lokasi?.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: "-"
                )
                LocationInfoRowKegiatanDukuh(
                    "Akurasi GPS",
                    lokasi?.accuracy?.let { "${it.toInt()} meter" } ?: "-"
                )
                LocationInfoRowKegiatanDukuh(
                    "Status",
                    if (lokasi != null) "Tersedia" else "Belum tersedia",
                    if (lokasi != null) warna.primary else warna.error
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Lokasi aktual kegiatan dicatat untuk monitoring. Absensi kegiatan Dukuh tidak dibatasi radius kantor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = warna.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(16.dp))

            SectionCardKegiatanDukuh("Waktu Pencatatan", Icons.Default.AccessTime) {
                LocationInfoRowKegiatanDukuh("Tanggal Kegiatan", tanggalKegiatanTampil)
                LocationInfoRowKegiatanDukuh("Tanggal Perangkat", tanggalHariIni)
                LocationInfoRowKegiatanDukuh("Waktu Perangkat", "$jamSekarang WIB")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Tanggal kegiatan mengikuti pilihan kalender. Waktu pencatatan mengikuti waktu perangkat saat presensi dibuat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = warna.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(16.dp))

            SectionCardKegiatanDukuh("Foto Kegiatan (Wajib)", Icons.Default.CameraAlt) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(warna.surfaceVariant),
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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.CameraAlt,
                                null,
                                tint = warna.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Belum Ada Foto",
                                fontWeight = FontWeight.Medium,
                                color = warna.onSurfaceVariant
                            )
                            Text(
                                "Ambil foto sebagai bukti kegiatan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = warna.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { bukaKamera() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (fotoValid) "Ambil Ulang Foto" else "Ambil Foto Kegiatan")
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    if (fotoValid) "Foto berhasil diambil dan siap dikirim."
                    else "Foto wajib diambil langsung menggunakan kamera.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (fotoValid) warna.primary else warna.error
                )
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = { kirimAbsensi() },
                enabled = !sedangMengirim &&
                        !sedangMencariLokasi &&
                        tugasDipilih.isNotBlank() &&
                        namaKegiatanFinal.isNotBlank() &&
                        fotoValid &&
                        lokasi != null,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (sedangMengirim) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        color = warna.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Menyimpan Absensi Kegiatan...")
                } else {
                    Icon(Icons.Default.CheckCircle, null)
                    Spacer(Modifier.width(8.dp))
                    Text("KIRIM ABSENSI KEGIATAN", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun jaringanTersediaKegiatanDukuh(context: Context): Boolean {
    val manager = context.getSystemService(
        Context.CONNECTIVITY_SERVICE
    ) as ConnectivityManager

    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false

    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun penyebabGangguanJaringanKegiatanDukuh(error: Throwable): Boolean {
    var penyebab: Throwable? = error

    while (penyebab != null) {
        if (penyebab is IOException) return true
        penyebab = penyebab.cause
    }

    return false
}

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
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
            LocationManager.GPS_PROVIDER

        locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
            LocationManager.NETWORK_PROVIDER

        else -> throw Exception("GPS perangkat belum aktif. Silakan aktifkan lokasi.")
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
        } catch (_: SecurityException) {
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

@Composable
private fun SectionCardKegiatanDukuh(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val warna = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = warna.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = warna.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            null,
                            tint = warna.onPrimaryContainer,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = warna.onSurface
                )
            }

            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun LocationInfoRowKegiatanDukuh(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val warna = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = warna.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}
