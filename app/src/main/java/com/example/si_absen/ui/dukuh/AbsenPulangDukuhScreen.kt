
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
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
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
fun AbsenPulangDukuhScreen(
    navController: NavController? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fotoFile by remember { mutableStateOf<File?>(null) }
    var fotoUri by remember { mutableStateOf<Uri?>(null) }
    var fotoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var keterangan by remember { mutableStateOf("") }

    var lokasi by remember { mutableStateOf<Location?>(null) }
    var sedangMencariLokasi by remember { mutableStateOf(false) }
    var sedangMengirim by remember { mutableStateOf(false) }

    var pesanLokasi by remember {
        mutableStateOf("Lokasi belum diperoleh")
    }

    var waktuSekarang by remember {
        mutableStateOf(Date())
    }

    var absenBerhasil by remember { mutableStateOf(false) }
    var presensiTersimpan by remember { mutableStateOf(false) }
    var pesanHasil by remember { mutableStateOf("") }

    val fotoValid = fotoBitmap != null &&
            fotoFile?.let {
                it.exists() && it.length() > 0L
            } == true

    // =====================================================
    // WAKTU
    // =====================================================

    val zonaWaktu = TimeZone.getTimeZone("Asia/Jakarta")

    LaunchedEffect(Unit) {
        while (true) {
            waktuSekarang = Date()
            delay(1000)
        }
    }

    val tanggalHariIni = remember(waktuSekarang) {
        SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("id", "ID")
        ).apply {
            timeZone = zonaWaktu
        }.format(waktuSekarang)
    }

    val jamSekarang = remember(waktuSekarang) {
        SimpleDateFormat(
            "HH:mm:ss",
            Locale("id", "ID")
        ).apply {
            timeZone = zonaWaktu
        }.format(waktuSekarang)
    }

    // =====================================================
    // GPS
    // =====================================================

    suspend fun ambilLokasiAktual() {
        if (sedangMencariLokasi) return

        sedangMencariLokasi = true
        pesanLokasi = "Sedang mencari lokasi..."

        try {
            lokasi = ambilLokasiPerangkatPulang(context)
            pesanLokasi = "Lokasi berhasil diperoleh"
        } catch (e: Exception) {
            lokasi = null
            pesanLokasi = e.message ?: "Gagal memperoleh lokasi"

            Toast.makeText(
                context,
                pesanLokasi,
                Toast.LENGTH_LONG
            ).show()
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
            scope.launch {
                ambilLokasiAktual()
            }
        } else {
            pesanLokasi = "Izin lokasi diperlukan untuk absensi."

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
    // KAMERA
    // =====================================================

    val kameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { berhasil ->

        if (berhasil) {
            val file = fotoFile
            val uri = fotoUri

            if (
                file != null &&
                uri != null &&
                file.exists() &&
                file.length() > 0L
            ) {
                scope.launch {
                    try {
                        val bitmap = withContext(Dispatchers.IO) {
                            context.contentResolver
                                .openInputStream(uri)
                                ?.use { inputStream ->
                                    BitmapFactory.decodeStream(inputStream)
                                }
                        }

                        if (bitmap != null) {
                            fotoBitmap = bitmap

                            Toast.makeText(
                                context,
                                "Foto berhasil diambil.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            fotoBitmap = null

                            Toast.makeText(
                                context,
                                "Foto gagal ditampilkan. Silakan ambil ulang.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } catch (e: Exception) {
                        fotoBitmap = null

                        Toast.makeText(
                            context,
                            "Gagal membaca foto: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } else {
                fotoBitmap = null

                Toast.makeText(
                    context,
                    "File foto tidak ditemukan atau kosong.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            fotoFile?.delete()
            fotoFile = null
            fotoUri = null
            fotoBitmap = null
        }
    }

    fun bukaKamera() {
        if (
            sedangMengirim ||
            absenBerhasil ||
            presensiTersimpan
        ) return

        try {
            val folderFoto = File(
                context.cacheDir,
                "attendance"
            )

            if (!folderFoto.exists() && !folderFoto.mkdirs()) {
                throw IllegalStateException(
                    "Folder penyimpanan foto gagal dibuat."
                )
            }

            val fileBaru = File.createTempFile(
                "absen_pulang_dukuh_",
                ".jpg",
                folderFoto
            )

            val uriBaru = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fileBaru
            )

            fotoFile?.let {
                if (it.exists()) it.delete()
            }

            fotoBitmap = null
            fotoFile = fileBaru
            fotoUri = uriBaru
            pesanHasil = ""

            kameraLauncher.launch(uriBaru)

        } catch (e: Exception) {
            fotoFile?.delete()
            fotoFile = null
            fotoUri = null
            fotoBitmap = null

            Toast.makeText(
                context,
                "Tidak dapat membuka kamera: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // =====================================================
    // KIRIM ABSENSI PULANG
    // =====================================================

    fun kirimAbsensi() {
        if (
            sedangMengirim ||
            absenBerhasil ||
            presensiTersimpan
        ) return

        val fileFoto = fotoFile
        val koordinat = lokasi

        if (
            fileFoto == null ||
            !fileFoto.exists() ||
            fileFoto.length() <= 0L ||
            fotoBitmap == null
        ) {
            Toast.makeText(
                context,
                "Silakan ambil foto terlebih dahulu.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (koordinat == null) {
            Toast.makeText(
                context,
                "Lokasi GPS belum tersedia.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (
            !koordinat.hasAccuracy() ||
            !koordinat.accuracy.isFinite() ||
            koordinat.accuracy < 0f
        ) {
            Toast.makeText(
                context,
                "Akurasi GPS belum valid. Perbarui lokasi.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val userId = SessionManager.getUserId(context)

        if (userId.isBlank()) {
            Toast.makeText(
                context,
                "ID pengguna tidak ditemukan. Silakan login kembali.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        // Simpan satu waktu asli untuk menjaga tanggal dan jam tetap konsisten.
        val waktuSekarangPresensi = Date()

        val waktuPresensi = SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale("id", "ID")
        ).apply {
            timeZone = zonaWaktu
        }.format(waktuSekarangPresensi)

        val tanggalPresensi = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).apply {
            timeZone = zonaWaktu
        }.format(waktuSekarangPresensi)

        val syncKey = UUID.randomUUID().toString()

        scope.launch {
            sedangMengirim = true
            pesanHasil = "Mengirim presensi ke server..."

            try {
                val response = ApiService.uploadAbsenPulang(
                    context = context,
                    fotoFile = fileFoto,
                    latitude = koordinat.latitude,
                    longitude = koordinat.longitude,
                    akurasiLokasi = koordinat.accuracy,
                    keterangan = keterangan.trim(),
                    syncKey = syncKey,
                    waktuPresensi = waktuPresensi
                )

                pesanHasil = response.message

                Toast.makeText(
                    context,
                    response.message,
                    Toast.LENGTH_LONG
                ).show()

                if (response.success) {
                    absenBerhasil = true
                    fileFoto.delete()
                    navController?.popBackStack()
                }

            } catch (errorKirim: Exception) {

                if (!penyebabGangguanJaringanDukuhPulang(errorKirim)) {
                    pesanHasil = errorKirim.message
                        ?: "Gagal mengirim presensi pulang."

                    Toast.makeText(
                        context,
                        pesanHasil,
                        Toast.LENGTH_LONG
                    ).show()

                    return@launch
                }

                // Gangguan jaringan: simpan ke antrean lokal.
                pesanHasil = "Menyimpan presensi di perangkat..."

                val itemPending = PresensiPending(
                    syncKey = syncKey,
                    userId = userId,
                    jenisAbsensi = "pulang",
                    tanggal = tanggalPresensi,
                    waktuPresensi = waktuPresensi,
                    namaKegiatan = "",
                    keterangan = keterangan.trim(),
                    fotoPath = fileFoto.absolutePath,
                    latitude = koordinat.latitude,
                    longitude = koordinat.longitude,
                    akurasiLokasi = koordinat.accuracy.toDouble(),
                    jarakMeter = null,
                    status = "PENDING"
                )

                try {
                    withContext(Dispatchers.IO) {
                        AttendanceQueueDbHelper(context).use { database ->
                            database.simpanPending(itemPending)
                        }
                    }

                    // Foto sudah disalin ke penyimpanan permanen.
                    fileFoto.delete()

                    AttendanceSyncWorker.jadwalkan(context)

                    presensiTersimpan = true
                    pesanHasil =
                        "Presensi pulang berhasil disimpan di perangkat. " +
                                "Data menunggu sinkronisasi dan akan dikirim " +
                                "otomatis saat jaringan tersedia."

                    Toast.makeText(
                        context,
                        pesanHasil,
                        Toast.LENGTH_LONG
                    ).show()

                } catch (errorSimpan: Exception) {
                    pesanHasil =
                        "Presensi belum berhasil disimpan: " +
                                (errorSimpan.message ?: "Kesalahan penyimpanan")

                    Toast.makeText(
                        context,
                        pesanHasil,
                        Toast.LENGTH_LONG
                    ).show()
                }

            } finally {
                sedangMengirim = false
            }
        }
    }

    // =====================================================
    // TAMPILAN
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
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Absensi Pulang",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // INFORMASI WAKTU DAN LOKASI

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.width(10.dp))

                        Column {
                            Text(
                                tanggalHariIni,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Text(
                                "$jamSekarang WIB",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.GpsFixed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.width(10.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (lokasi != null) {
                                    "Lokasi ditemukan"
                                } else {
                                    "Lokasi belum tersedia"
                                },
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                pesanLokasi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = {
                                periksaIzinLokasi()
                            },
                            enabled = !sedangMencariLokasi &&
                                    !sedangMengirim
                        ) {
                            Text(
                                if (sedangMencariLokasi) {
                                    "Mencari..."
                                } else {
                                    "Perbarui"
                                }
                            )
                        }
                    }

                    if (lokasi != null) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "Lat: ${
                                String.format(
                                    Locale.US,
                                    "%.6f",
                                    lokasi!!.latitude
                                )
                            }",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Text(
                            text = "Long: ${
                                String.format(
                                    Locale.US,
                                    "%.6f",
                                    lokasi!!.longitude
                                )
                            }",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Text(
                            text = "Akurasi: ${lokasi!!.accuracy.toInt()} meter",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Text(
                        text = "Jam pulang Dukuh fleksibel. Lokasi dicatat untuk monitoring dan tidak dibatasi radius kantor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            // FOTO SELFIE

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Foto Selfie",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val bitmap = fotoBitmap

                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Foto selfie absensi pulang",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(42.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    "Belum ada foto",
                                    fontWeight = FontWeight.Medium
                                )

                                Text(
                                    "Silakan ambil foto selfie.",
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
                        enabled = !sedangMengirim &&
                                !absenBerhasil &&
                                !presensiTersimpan,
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
                            if (fotoBitmap != null) {
                                "Ambil Ulang Foto"
                            } else {
                                "Ambil Foto Selfie"
                            }
                        )
                    }

                    if (fotoBitmap != null) {
                        Text(
                            text = "Foto berhasil diambil.",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            // KETERANGAN

            OutlinedTextField(
                value = keterangan,
                onValueChange = {
                    keterangan = it
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text("Keterangan (opsional)")
                },
                placeholder = {
                    Text("Tambahkan catatan jika diperlukan")
                },
                minLines = 2,
                maxLines = 3,
                enabled = !sedangMengirim &&
                        !absenBerhasil &&
                        !presensiTersimpan,
                shape = RoundedCornerShape(12.dp)
            )

            // TOMBOL ABSEN PULANG

            Button(
                onClick = {
                    kirimAbsensi()
                },
                enabled = !sedangMengirim &&
                        !sedangMencariLokasi &&
                        fotoValid &&
                        lokasi != null &&
                        !absenBerhasil &&
                        !presensiTersimpan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (sedangMengirim) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )

                    Spacer(Modifier.width(10.dp))

                    Text("Memproses...")
                } else {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        when {
                            absenBerhasil -> "Presensi Berhasil"
                            presensiTersimpan -> "Presensi Tersimpan"
                            else -> "ABSEN PULANG"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (pesanHasil.isNotBlank()) {
                Text(
                    text = pesanHasil,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (absenBerhasil || presensiTersimpan) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

// =====================================================
// DETEKSI GANGGUAN JARINGAN
// =====================================================

private fun penyebabGangguanJaringanDukuhPulang(
    error: Throwable
): Boolean {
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
// HELPER GPS PERANGKAT
// =====================================================

private suspend fun ambilLokasiPerangkatPulang(
    context: Context
): Location = withTimeout(25000L) {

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

    val providers = mutableListOf<String>()

    if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
        providers.add(LocationManager.GPS_PROVIDER)
    }

    if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
        providers.add(LocationManager.NETWORK_PROVIDER)
    }

    if (providers.isEmpty()) {
        throw Exception("GPS perangkat belum aktif.")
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
            for (provider in providers) {
                locationManager.requestLocationUpdates(
                    provider,
                    0L,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
            }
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
