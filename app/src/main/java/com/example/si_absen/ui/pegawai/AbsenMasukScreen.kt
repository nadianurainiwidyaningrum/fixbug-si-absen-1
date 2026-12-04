
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.si_absen.ui.Pegawai

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.provider.MediaStore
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.coroutines.resume

private const val KANTOR_LATITUDE = -7.649075
private const val KANTOR_LONGITUDE = 110.3923238
private const val RADIUS_PEGAWAI = 25.0

@Composable
fun AbsenMasukScreen(
    navController: NavController? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fotoFile by remember { mutableStateOf<File?>(null) }
    var fotoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var sedangMembukaKamera by remember { mutableStateOf(false) }
    var sedangMemuatFoto by remember { mutableStateOf(false) }
    var sedangMengirim by remember { mutableStateOf(false) }
    var sedangMencariLokasi by remember { mutableStateOf(false) }
    var absenBerhasil by remember { mutableStateOf(false) }
    var presensiTersimpan by remember { mutableStateOf(false) }

    var statusKamera by remember { mutableStateOf("Belum ada foto") }
    var statusLokasi by remember { mutableStateOf("Menunggu izin lokasi") }
    var pesanHasil by remember { mutableStateOf("") }

    var namaLokasi by remember { mutableStateOf("Mencari alamat...") }
    var sumberLokasi by remember { mutableStateOf("Belum tersedia") }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var akurasiLokasi by remember { mutableStateOf<Float?>(null) }
    var jarakKantor by remember { mutableStateOf<Float?>(null) }

    var keterangan by remember { mutableStateOf("") }

    val namaPengguna = SessionManager.getNama(context)
    val rolePengguna = SessionManager.getRole(context)

    val penggunaPegawai = rolePengguna.equals(
        "Pegawai",
        ignoreCase = true
    )

    suspend fun perbaruiLokasi(): Location {
        sedangMencariLokasi = true
        statusLokasi = "Sedang mencari lokasi GPS..."

        try {
            val lokasi = withTimeoutOrNull(25000L) {
                ambilLokasiGPS(context)
            } ?: throw Exception(
                "Lokasi belum ditemukan. Periksa GPS dan coba lagi."
            )

            latitude = lokasi.latitude
            longitude = lokasi.longitude
            akurasiLokasi = lokasi.accuracy

            sumberLokasi = when (lokasi.provider) {
                LocationManager.GPS_PROVIDER -> "GPS perangkat"
                LocationManager.NETWORK_PROVIDER -> "Jaringan perangkat"
                else -> "Lokasi perangkat"
            }

            val hasilJarak = FloatArray(1)

            Location.distanceBetween(
                lokasi.latitude,
                lokasi.longitude,
                KANTOR_LATITUDE,
                KANTOR_LONGITUDE,
                hasilJarak
            )

            jarakKantor = hasilJarak[0]
            statusLokasi = "Lokasi berhasil ditemukan"

            namaLokasi = withContext(Dispatchers.IO) {
                cariAlamat(
                    context,
                    lokasi.latitude,
                    lokasi.longitude
                )
            }

            return lokasi

        } catch (e: Exception) {
            latitude = null
            longitude = null
            akurasiLokasi = null
            jarakKantor = null

            sumberLokasi = "Belum tersedia"
            namaLokasi = "Alamat belum tersedia"
            statusLokasi = e.message ?: "Gagal mendapatkan lokasi"

            throw e

        } finally {
            sedangMencariLokasi = false
        }
    }

    val izinLokasiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { hasilIzin ->

        val izinPresisi =
            hasilIzin[Manifest.permission.ACCESS_FINE_LOCATION] == true

        if (izinPresisi) {
            scope.launch {
                try {
                    perbaruiLokasi()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        e.message ?: "Gagal mengambil lokasi",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            statusLokasi = "Izin lokasi presisi belum diberikan"
            namaLokasi = "Lokasi belum tersedia"

            Toast.makeText(
                context,
                "Izin lokasi presisi diperlukan untuk presensi.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        val izinPresisi = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (izinPresisi) {
            try {
                perbaruiLokasi()
            } catch (_: Exception) {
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

    suspend fun prosesAbsen() {
        if (
            absenBerhasil ||
            presensiTersimpan ||
            sedangMengirim
        ) return

        val fileFoto = fotoFile

        if (
            fileFoto == null ||
            !fileFoto.exists() ||
            fileFoto.length() <= 0L
        ) {
            Toast.makeText(
                context,
                "Silakan ambil foto terlebih dahulu.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        sedangMengirim = true
        pesanHasil = "Mengambil lokasi terbaru..."

        try {
            val lokasi = perbaruiLokasi()

            if (!lokasi.hasAccuracy()) {
                throw Exception(
                    "Akurasi GPS belum tersedia. Coba perbarui lokasi."
                )
            }

            if (
                !lokasi.accuracy.isFinite() ||
                lokasi.accuracy < 0f
            ) {
                throw Exception("Nilai akurasi GPS tidak valid.")
            }

            if (
                penggunaPegawai &&
                jarakKantor != null &&
                jarakKantor!! > RADIUS_PEGAWAI
            ) {
                throw Exception(
                    "Lokasi berada di luar radius presensi kantor. " +
                            "Presensi Pegawai hanya dapat dilakukan dalam radius 25 meter."
                )
            }

            if (penggunaPegawai && jarakKantor == null) {
                throw Exception(
                    "Jarak ke kantor belum berhasil dihitung. Perbarui lokasi."
                )
            }

            val userId = SessionManager.getUserId(context)

            if (userId.isBlank()) {
                throw Exception(
                    "ID pengguna tidak ditemukan. Silakan login kembali."
                )
            }

            // Satu waktu dan satu syncKey untuk seluruh proses presensi.
            val waktuSekarang = Date()
            val zonaWaktu = TimeZone.getTimeZone("Asia/Jakarta")

            val formatWaktu = SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss",
                Locale("id", "ID")
            ).apply {
                timeZone = zonaWaktu
            }

            val formatTanggal = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
            ).apply {
                timeZone = zonaWaktu
            }

            val waktuPresensi = formatWaktu.format(waktuSekarang)
            val tanggalPresensi = formatTanggal.format(waktuSekarang)
            val syncKey = UUID.randomUUID().toString()

            pesanHasil = "Mengirim foto dan data presensi..."

            try {
                // Coba kirim langsung ke server terlebih dahulu.
                val hasil = ApiService.uploadAbsenMasuk(
                    context = context,
                    fotoFile = fileFoto,
                    latitude = lokasi.latitude,
                    longitude = lokasi.longitude,
                    akurasiLokasi = lokasi.accuracy,
                    keterangan = keterangan,
                    syncKey = syncKey,
                    waktuPresensi = waktuPresensi
                )

                pesanHasil = hasil.message

                if (hasil.success) {
                    absenBerhasil = true
                }

                Toast.makeText(
                    context,
                    hasil.message,
                    Toast.LENGTH_LONG
                ).show()

            } catch (errorKirim: Exception) {

                // Jika pengiriman gagal, simpan ke antrean lokal.
                pesanHasil = "Menyimpan presensi ke perangkat..."

                val itemPending = PresensiPending(
                    syncKey = syncKey,
                    userId = userId,
                    jenisAbsensi = "masuk",
                    tanggal = tanggalPresensi,
                    waktuPresensi = waktuPresensi,
                    namaKegiatan = "",
                    keterangan = keterangan,
                    fotoPath = fileFoto.absolutePath,
                    latitude = lokasi.latitude,
                    longitude = lokasi.longitude,
                    akurasiLokasi = lokasi.accuracy.toDouble(),
                    jarakMeter = jarakKantor?.toDouble(),
                    status = "PENDING"
                )

                val database = AttendanceQueueDbHelper(context)

                try {
                    withContext(Dispatchers.IO) {
                        database.simpanPending(itemPending)
                    }
                } finally {
                    database.close()
                }

                // Jadwalkan sinkronisasi otomatis ketika internet tersedia.
                AttendanceSyncWorker.jadwalkan(context)

                presensiTersimpan = true
                pesanHasil =
                    "Presensi berhasil disimpan di perangkat dan menunggu sinkronisasi. " +
                            "Data akan dikirim otomatis saat jaringan tersedia."

                Toast.makeText(
                    context,
                    pesanHasil,
                    Toast.LENGTH_LONG
                ).show()
            }

        } catch (e: Exception) {
            pesanHasil = e.message ?: "Terjadi kesalahan."

            Toast.makeText(
                context,
                pesanHasil,
                Toast.LENGTH_LONG
            ).show()

        } finally {
            sedangMengirim = false
        }
    }

    val kameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->

        sedangMembukaKamera = false

        val file = fotoFile

        if (
            result.resultCode == Activity.RESULT_OK &&
            file != null &&
            file.exists() &&
            file.length() > 0L
        ) {
            sedangMemuatFoto = true
            statusKamera = "Memproses foto..."

            scope.launch {
                try {
                    val bitmap = withContext(Dispatchers.IO) {
                        val bounds = BitmapFactory.Options().apply {
                            inJustDecodeBounds = true
                        }

                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            bounds
                        )

                        if (
                            bounds.outWidth <= 0 ||
                            bounds.outHeight <= 0
                        ) {
                            return@withContext null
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

                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            options
                        )
                    }

                    if (bitmap != null) {
                        fotoBitmap = bitmap
                        statusKamera = "Foto berhasil diambil"

                        Toast.makeText(
                            context,
                            "Foto berhasil diambil.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        statusKamera = "Foto tidak dapat dibaca"
                    }

                } catch (e: Exception) {
                    statusKamera = "Gagal memproses foto"

                    Toast.makeText(
                        context,
                        "Gagal membaca foto: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()

                } finally {
                    sedangMemuatFoto = false
                }
            }
        } else {
            fotoBitmap = null
            statusKamera = "Pengambilan foto dibatalkan atau gagal"

            Toast.makeText(
                context,
                "Foto tidak ditemukan. Silakan coba lagi.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun bukaKamera() {
        if (
            sedangMembukaKamera ||
            sedangMemuatFoto ||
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
                "absen_masuk_",
                ".jpg",
                folderFoto
            )

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fileBaru
            )

            fotoFile = fileBaru
            fotoBitmap = null
            absenBerhasil = false
            presensiTersimpan = false
            pesanHasil = ""

            val intent = Intent(
                MediaStore.ACTION_IMAGE_CAPTURE
            ).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)

                clipData = ClipData.newUri(
                    context.contentResolver,
                    "Foto Absensi",
                    uri
                )

                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }

            sedangMembukaKamera = true
            statusKamera = "Membuka kamera..."

            kameraLauncher.launch(intent)

        } catch (e: Exception) {
            sedangMembukaKamera = false
            statusKamera = "Kamera gagal dibuka"

            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null

            Toast.makeText(
                context,
                "Gagal membuka kamera: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val tanggalHariIni = SimpleDateFormat(
        "dd MMMM yyyy",
        Locale("id", "ID")
    ).format(Date())

    val jamSekarang = SimpleDateFormat(
        "HH:mm",
        Locale("id", "ID")
    ).format(Date())

    val statusRadius = when {
        jarakKantor == null -> "Belum tersedia"
        !penggunaPegawai -> "Ketentuan lokasi Dukuh mengikuti server"
        jarakKantor!! <= RADIUS_PEGAWAI ->
            "Di dalam radius absensi 25 meter"
        else -> "Di luar radius absensi 25 meter"
    }

    val warnaRadius = when {
        jarakKantor == null ->
            MaterialTheme.colorScheme.onSurfaceVariant
        !penggunaPegawai ->
            MaterialTheme.colorScheme.primary
        jarakKantor!! <= RADIUS_PEGAWAI ->
            MaterialTheme.colorScheme.primary
        else ->
            MaterialTheme.colorScheme.error
    }

    val lokasiMemenuhiSyarat = when {
        latitude == null || longitude == null -> false
        penggunaPegawai ->
            jarakKantor != null && jarakKantor!! <= RADIUS_PEGAWAI
        else -> true
    }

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
                            "Absen Masuk",
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            "Presensi masuk pegawai",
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

            Spacer(Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.16f
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(13.dp))

                    Column(Modifier.weight(1f)) {
                        Text(
                            "Selamat Bekerja!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )

                        Spacer(Modifier.height(3.dp))

                        Text(
                            "Jangan lupa lakukan presensi masuk hari ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = 0.88f
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            AbsenMasukSection(
                title = "Informasi Absensi",
                icon = Icons.Default.Badge
            ) {
                AttendanceInfoRow(
                    "Nama",
                    namaPengguna.ifBlank { "Tidak diketahui" }
                )

                AttendanceInfoRow(
                    "Jabatan",
                    rolePengguna.ifBlank { "Tidak diketahui" }
                )

                AttendanceInfoRow("Tanggal", tanggalHariIni)
                AttendanceInfoRow("Waktu perangkat", "$jamSekarang WIB")
            }

            Spacer(Modifier.height(14.dp))

            AbsenMasukSection(
                title = "Lokasi Absensi",
                icon = Icons.Default.LocationOn
            ) {
                Text(
                    namaLokasi,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(8.dp))

                AttendanceInfoRow("Sumber lokasi", sumberLokasi)

                AttendanceInfoRow(
                    "Latitude",
                    latitude?.let {
                        "%.7f".format(Locale.US, it)
                    } ?: "Belum tersedia"
                )

                AttendanceInfoRow(
                    "Longitude",
                    longitude?.let {
                        "%.7f".format(Locale.US, it)
                    } ?: "Belum tersedia"
                )

                AttendanceInfoRow(
                    "Akurasi GPS",
                    akurasiLokasi?.let {
                        "%.1f meter".format(Locale.US, it)
                    } ?: "Belum tersedia"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 9.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Text(
                    "Jarak dari Kantor Kalurahan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                AttendanceInfoRow(
                    "Jarak ke kantor",
                    jarakKantor?.let {
                        "%.1f meter".format(Locale.US, it)
                    } ?: "Belum tersedia"
                )

                AttendanceInfoRow("Batas Pegawai", "25 meter")

                Spacer(Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = warnaRadius.copy(alpha = 0.10f)
                ) {
                    Text(
                        statusRadius,
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 9.dp
                        ),
                        color = warnaRadius,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sedangMencariLokasi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )

                        Spacer(Modifier.width(8.dp))
                    }

                    Text(
                        statusLokasi,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latitude != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        val izin = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                        if (izin) {
                            scope.launch {
                                try {
                                    perbaruiLokasi()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        e.message ?: "Gagal memperbarui lokasi",
                                        Toast.LENGTH_LONG
                                    ).show()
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
                    },
                    enabled = !sedangMencariLokasi && !sedangMengirim,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(7.dp))
                    Text("Perbarui Lokasi")
                }

                Text(
                    "Lokasi digunakan untuk memvalidasi jarak perangkat ke kantor. Validasi akhir tetap dilakukan oleh server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            AbsenMasukSection(
                title = "Foto Absensi",
                icon = Icons.Default.CameraAlt
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        sedangMemuatFoto -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(8.dp))
                                Text("Memproses foto...")
                            }
                        }

                        fotoBitmap != null -> {
                            Image(
                                bitmap = fotoBitmap!!.asImageBitmap(),
                                contentDescription = "Foto presensi",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    modifier = Modifier.size(58.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(29.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                Text(
                                    "Belum ada foto",
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    "Ambil foto sebagai bukti presensi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(11.dp))

                OutlinedButton(
                    onClick = { bukaKamera() },
                    enabled = !sedangMembukaKamera &&
                            !sedangMemuatFoto &&
                            !sedangMengirim &&
                            !absenBerhasil &&
                            !presensiTersimpan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (sedangMembukaKamera || sedangMemuatFoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            strokeWidth = 2.dp
                        )

                        Spacer(Modifier.width(8.dp))
                        Text("Memproses...")
                    } else {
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

                Text(
                    statusKamera,
                    modifier = Modifier.padding(top = 7.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            AbsenMasukSection(
                title = "Keterangan",
                icon = Icons.Default.Badge
            ) {
                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Keterangan tambahan (opsional)")
                    },
                    minLines = 2,
                    maxLines = 3,
                    enabled = !sedangMengirim &&
                            !absenBerhasil &&
                            !presensiTersimpan,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    val izin = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    if (izin) {
                        scope.launch {
                            prosesAbsen()
                        }
                    } else {
                        izinLokasiLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                enabled = fotoBitmap != null &&
                        fotoFile != null &&
                        lokasiMemenuhiSyarat &&
                        !sedangMembukaKamera &&
                        !sedangMemuatFoto &&
                        !sedangMencariLokasi &&
                        !sedangMengirim &&
                        !absenBerhasil &&
                        !presensiTersimpan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(53.dp),
                shape = RoundedCornerShape(13.dp)
            ) {
                if (sedangMengirim) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                    Spacer(Modifier.width(9.dp))
                    Text("Memproses presensi...")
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
                            else -> "Absen Masuk"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (pesanHasil.isNotBlank()) {
                Spacer(Modifier.height(10.dp))

                Text(
                    pesanHasil,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        absenBerhasil || presensiTersimpan ->
                            MaterialTheme.colorScheme.primary
                        else ->
                            MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            Spacer(Modifier.height(22.dp))
        }
    }
}

private suspend fun ambilLokasiGPS(
    context: Context
): Location = suspendCancellableCoroutine { continuation ->

    val izinPresisi = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!izinPresisi) {
        continuation.resumeWith(
            Result.failure(
                SecurityException("Izin lokasi belum diberikan.")
            )
        )
        return@suspendCancellableCoroutine
    }

    val manager = context.getSystemService(
        Context.LOCATION_SERVICE
    ) as LocationManager

    val providers = mutableListOf<String>()

    if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
        providers.add(LocationManager.GPS_PROVIDER)
    }

    if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
        providers.add(LocationManager.NETWORK_PROVIDER)
    }

    if (providers.isEmpty()) {
        continuation.resumeWith(
            Result.failure(
                Exception("GPS atau layanan lokasi belum aktif.")
            )
        )
        return@suspendCancellableCoroutine
    }

    val listener = object : LocationListener {

        override fun onLocationChanged(location: Location) {
            try {
                manager.removeUpdates(this)
            } catch (_: Exception) {
            }

            if (continuation.isActive) {
                continuation.resume(location)
            }
        }

        @Deprecated("Deprecated in Android API")
        override fun onStatusChanged(
            provider: String?,
            status: Int,
            extras: Bundle?
        ) {
        }

        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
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
    } catch (e: Exception) {
        try {
            manager.removeUpdates(listener)
        } catch (_: Exception) {
        }

        if (continuation.isActive) {
            continuation.resumeWith(Result.failure(e))
        }
    }

    continuation.invokeOnCancellation {
        try {
            manager.removeUpdates(listener)
        } catch (_: Exception) {
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun cariAlamat(
    context: Context,
    latitude: Double,
    longitude: Double
): String = withContext(Dispatchers.IO) {

    if (!Geocoder.isPresent()) {
        return@withContext "Alamat tidak tersedia pada perangkat"
    }

    try {
        val geocoder = Geocoder(
            context,
            Locale("id", "ID")
        )

        val hasil: List<Address>? = geocoder.getFromLocation(
            latitude,
            longitude,
            1
        )

        val alamat = hasil?.firstOrNull()

        alamat?.getAddressLine(0)
            ?.takeIf { it.isNotBlank() }
            ?: alamat?.locality
            ?: alamat?.subAdminArea
            ?: "Alamat tidak ditemukan"

    } catch (_: Exception) {
        "Alamat tidak dapat dimuat"
    }
}

@Composable
private fun AbsenMasukSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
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
                .padding(15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun AttendanceInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )

        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.3f)
        )
    }
}
