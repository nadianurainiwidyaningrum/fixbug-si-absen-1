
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
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
fun AbsenMasukDukuhScreen(
    navController: NavController? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fotoFile by remember { mutableStateOf<File?>(null) }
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

    // =====================================================
    // WAKTU BERJALAN
    // =====================================================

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
        ).format(waktuSekarang)
    }

    val jamSekarang = remember(waktuSekarang) {
        SimpleDateFormat(
            "HH:mm:ss",
            Locale("id", "ID")
        ).format(waktuSekarang)
    }

    // =====================================================
    // FUNGSI MENGAMBIL GPS
    // =====================================================

    suspend fun ambilLokasiAktual() {
        if (sedangMencariLokasi) return

        sedangMencariLokasi = true
        pesanLokasi = "Sedang mencari lokasi GPS..."

        try {
            val hasil = ambilLokasiPerangkat(context)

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

    // Ambil lokasi otomatis jika izin sudah diberikan.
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

            if (file != null && file.exists() && file.length() > 0L) {
                scope.launch {
                    val bitmap = withContext(Dispatchers.IO) {
                        BitmapFactory.decodeFile(file.absolutePath)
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
                "absen_masuk_dukuh_",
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
    // KIRIM ABSENSI KE SERVER
    // =====================================================

    fun kirimAbsensi() {
        if (sedangMengirim) return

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
                "Lokasi GPS belum tersedia. Periksa lokasi perangkat.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        scope.launch {
            sedangMengirim = true

            try {
                val response = ApiService.uploadAbsenMasuk(
                    context = context,
                    fotoFile = fileFoto,
                    latitude = koordinat.latitude,
                    longitude = koordinat.longitude,
                    akurasiLokasi = koordinat.accuracy,
                    keterangan = keterangan.trim()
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
                Toast.makeText(
                    context,
                    e.message ?: "Gagal mengirim presensi masuk.",
                    Toast.LENGTH_LONG
                ).show()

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
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Absensi Masuk",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            text = "Presensi kehadiran Dukuh",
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

            // HEADER LOKASI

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
                                text = "Status Lokasi Absensi",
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

            // INFORMASI LOKASI

            SectionCardDukuh(
                title = "Informasi Lokasi",
                icon = Icons.Default.LocationOn
            ) {
                LocationInfoRowDukuh(
                    label = "Latitude",
                    value = lokasi?.latitude?.let {
                        String.format(Locale.US, "%.6f", it)
                    } ?: "-"
                )

                LocationInfoRowDukuh(
                    label = "Longitude",
                    value = lokasi?.longitude?.let {
                        String.format(Locale.US, "%.6f", it)
                    } ?: "-"
                )

                LocationInfoRowDukuh(
                    label = "Akurasi GPS",
                    value = lokasi?.accuracy?.let {
                        "${it.toInt()} meter"
                    } ?: "-"
                )

                LocationInfoRowDukuh(
                    label = "Status",
                    value = if (lokasi != null) "Tersedia" else "Belum tersedia",
                    valueColor = if (lokasi != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Absensi Dukuh tidak dibatasi radius kantor. Lokasi aktual tetap dicatat untuk monitoring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // WAKTU ABSENSI

            SectionCardDukuh(
                title = "Waktu Absensi",
                icon = Icons.Default.AccessTime
            ) {
                LocationInfoRowDukuh(
                    label = "Tanggal",
                    value = tanggalHariIni
                )

                LocationInfoRowDukuh(
                    label = "Waktu Perangkat",
                    value = "$jamSekarang WIB"
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Jam masuk Dukuh fleksibel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Waktu resmi presensi disimpan berdasarkan waktu server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // FOTO SELFIE

            SectionCardDukuh(
                title = "Foto Selfie",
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
                    if (fotoBitmap != null) {
                        Image(
                            bitmap = fotoBitmap!!.asImageBitmap(),
                            contentDescription = "Foto presensi Dukuh",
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
                                text = "Ambil foto selfie untuk bukti presensi.",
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
                        text = if (fotoBitmap == null) {
                            "Ambil Foto Selfie"
                        } else {
                            "Ambil Ulang Foto"
                        }
                    )
                }

                if (fotoBitmap != null) {
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Foto berhasil diambil.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // KETERANGAN

            SectionCardDukuh(
                title = "Keterangan",
                icon = Icons.AutoMirrored.Filled.Notes
            ) {
                OutlinedTextField(
                    value = keterangan,
                    onValueChange = {
                        keterangan = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Tambahkan catatan jika diperlukan")
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // TOMBOL ABSEN

            Button(
                onClick = {
                    kirimAbsensi()
                },
                enabled = !sedangMengirim &&
                        !sedangMencariLokasi &&
                        fotoBitmap != null &&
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

                    Text("Mengirim Presensi...")
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "ABSEN MASUK",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =====================================================
// HELPER GPS PERANGKAT
// =====================================================

private suspend fun ambilLokasiPerangkat(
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

    if (
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    ) {
        providers.add(LocationManager.GPS_PROVIDER)
    }

    if (
        locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    ) {
        providers.add(LocationManager.NETWORK_PROVIDER)
    }

    if (providers.isEmpty()) {
        throw Exception("GPS perangkat belum aktif. Silakan aktifkan lokasi.")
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

// =====================================================
// KOMPONEN SECTION
// =====================================================

@Composable
private fun SectionCardDukuh(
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
private fun LocationInfoRowDukuh(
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
