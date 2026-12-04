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
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.coroutines.resume

private const val KANTOR_LATITUDE_PULANG = -7.649075
private const val KANTOR_LONGITUDE_PULANG = 110.3923238
private const val RADIUS_PEGAWAI_PULANG = 25.0

@Composable
fun AbsenPulangScreen(navController: NavController? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fotoFile by remember { mutableStateOf<File?>(null) }
    var fotoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var sedangMembukaKamera by remember { mutableStateOf(false) }
    var sedangMemuatFoto by remember { mutableStateOf(false) }
    var sedangMengirim by remember { mutableStateOf(false) }
    var sedangMencariLokasi by remember { mutableStateOf(false) }
    var absenBerhasil by remember { mutableStateOf(false) }

    var statusKamera by remember { mutableStateOf("Belum ada foto") }
    var statusLokasi by remember { mutableStateOf("Mencari lokasi...") }
    var namaLokasi by remember { mutableStateOf("Belum tersedia") }
    var pesanHasil by remember { mutableStateOf("") }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var akurasiLokasi by remember { mutableStateOf<Float?>(null) }
    var jarakKantor by remember { mutableStateOf<Float?>(null) }

    var keterangan by remember { mutableStateOf("") }

    val namaPengguna = SessionManager.getNama(context)
    val rolePengguna = SessionManager.getRole(context)
    val penggunaPegawai = rolePengguna.equals("Pegawai", ignoreCase = true)

    val tanggalHariIni = remember {
        SimpleDateFormat(
            "EEEE, dd MMMM yyyy",
            Locale("id", "ID")
        ).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    }

    val jamSekarang = remember {
        SimpleDateFormat(
            "HH:mm",
            Locale("id", "ID")
        ).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    }

    suspend fun perbaruiLokasi(): Location {
        if (sedangMencariLokasi) {
            throw Exception("Sedang mencari lokasi. Tunggu sebentar.")
        }

        sedangMencariLokasi = true
        statusLokasi = "Sedang mengambil lokasi GPS..."

        try {
            val lokasi = withTimeoutOrNull(25000L) {
                ambilLokasiGPSPulang(context)
            } ?: throw Exception(
                "Lokasi belum ditemukan. Periksa GPS."
            )

            latitude = lokasi.latitude
            longitude = lokasi.longitude
            akurasiLokasi = lokasi.accuracy

            val hasilJarak = FloatArray(1)

            Location.distanceBetween(
                lokasi.latitude,
                lokasi.longitude,
                KANTOR_LATITUDE_PULANG,
                KANTOR_LONGITUDE_PULANG,
                hasilJarak
            )

            jarakKantor = hasilJarak[0]

            namaLokasi = withContext(Dispatchers.IO) {
                cariAlamatPulang(
                    context,
                    lokasi.latitude,
                    lokasi.longitude
                )
            }

            statusLokasi = "Lokasi berhasil ditemukan"
            return lokasi

        } catch (e: Exception) {
            latitude = null
            longitude = null
            akurasiLokasi = null
            jarakKantor = null
            namaLokasi = "Belum tersedia"
            statusLokasi = e.message ?: "Gagal mendapatkan lokasi"
            throw e

        } finally {
            sedangMencariLokasi = false
        }
    }

    val izinLokasiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        if (hasil[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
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
            statusLokasi = "Izin lokasi belum diberikan"

            Toast.makeText(
                context,
                "Izin lokasi presisi diperlukan.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        val izin = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (izin) {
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

    val kameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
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
                        file.delete()
                        fotoFile = null
                        fotoBitmap = null
                        statusKamera = "Foto tidak dapat dibaca"

                        Toast.makeText(
                            context,
                            "Silakan ambil foto ulang.",
                            Toast.LENGTH_LONG
                        ).show()
                    }

                } catch (e: Exception) {
                    file.delete()
                    fotoFile = null
                    fotoBitmap = null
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
            file?.delete()
            fotoFile = null
            fotoBitmap = null
            statusKamera = "Pengambilan foto dibatalkan"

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
            absenBerhasil
        ) return

        try {
            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null

            val folder = File(
                context.cacheDir,
                "attendance"
            )

            if (!folder.exists() && !folder.mkdirs()) {
                throw Exception("Folder foto gagal dibuat.")
            }

            val fileBaru = File.createTempFile(
                "absen_pulang_",
                ".jpg",
                folder
            )

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fileBaru
            )

            fotoFile = fileBaru

            val intent = Intent(
                MediaStore.ACTION_IMAGE_CAPTURE
            ).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)

                clipData = ClipData.newUri(
                    context.contentResolver,
                    "Foto Absen Pulang",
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
            fotoFile?.delete()
            fotoFile = null
            fotoBitmap = null
            statusKamera = "Kamera gagal dibuka"

            Toast.makeText(
                context,
                "Gagal membuka kamera: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    suspend fun prosesAbsenPulang() {
        if (absenBerhasil || sedangMengirim) return

        val fileFoto = fotoFile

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

        sedangMengirim = true
        pesanHasil = "Memeriksa lokasi..."

        try {
            val lokasi = perbaruiLokasi()

            if (!lokasi.hasAccuracy()) {
                throw Exception("Akurasi GPS belum tersedia.")
            }

            if (
                penggunaPegawai &&
                (jarakKantor == null ||
                        jarakKantor!! > RADIUS_PEGAWAI_PULANG)
            ) {
                throw Exception(
                    "Anda berada di luar radius presensi kantor 25 meter."
                )
            }

            val syncKey = UUID.randomUUID().toString()

            val waktuPresensi = SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss",
                Locale("id", "ID")
            ).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }.format(Date())

            val tanggalPresensi = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
            ).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }.format(Date())

            val userId = SessionManager.getUserId(context)

            if (userId.isBlank()) {
                throw Exception(
                    "Sesi pengguna tidak ditemukan. Silakan login kembali."
                )
            }

            suspend fun simpanOffline() {
                pesanHasil = "Menyimpan presensi ke perangkat..."

                val item = PresensiPending(
                    syncKey = syncKey,
                    userId = userId,
                    jenisAbsensi = "pulang",
                    tanggal = tanggalPresensi,
                    waktuPresensi = waktuPresensi,
                    namaKegiatan = "",
                    keterangan = keterangan.trim(),
                    fotoPath = fileFoto.absolutePath,
                    latitude = lokasi.latitude,
                    longitude = lokasi.longitude,
                    akurasiLokasi = lokasi.accuracy.toDouble(),
                    jarakMeter = jarakKantor?.toDouble(),
                    status = "PENDING"
                )

                withContext(Dispatchers.IO) {
                    AttendanceQueueDbHelper(context).use { database ->
                        database.simpanPending(item)
                    }
                }

                AttendanceSyncWorker.jadwalkan(context)

                absenBerhasil = true

                pesanHasil =
                    "Presensi pulang tersimpan di perangkat dan menunggu sinkronisasi internet."

                Toast.makeText(
                    context,
                    pesanHasil,
                    Toast.LENGTH_LONG
                ).show()
            }

            if (!jaringanTersedia(context)) {
                simpanOffline()
                return
            }

            pesanHasil = "Mengirim presensi ke server..."

            try {
                val hasil = ApiService.uploadAbsenPulang(
                    context = context,
                    fotoFile = fileFoto,
                    latitude = lokasi.latitude,
                    longitude = lokasi.longitude,
                    akurasiLokasi = lokasi.accuracy,
                    keterangan = keterangan.trim(),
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

            } catch (e: Exception) {
                if (penyebabGangguanJaringan(e)) {
                    simpanOffline()
                } else {
                    throw e
                }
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

    val lokasiMemenuhiSyarat = when {
        latitude == null || longitude == null -> false
        penggunaPegawai ->
            jarakKantor != null &&
                    jarakKantor!! <= RADIUS_PEGAWAI_PULANG
        else -> true
    }

    val statusRadius = when {
        jarakKantor == null -> "Jarak kantor belum diketahui"
        !penggunaPegawai -> "Validasi lokasi mengikuti ketentuan Dukuh"
        jarakKantor!! <= RADIUS_PEGAWAI_PULANG ->
            "Di dalam radius kantor"
        else -> "Di luar radius kantor 25 meter"
    }

    val warnaStatus = when {
        jarakKantor == null ->
            MaterialTheme.colorScheme.onSurfaceVariant
        !penggunaPegawai ->
            MaterialTheme.colorScheme.primary
        jarakKantor!! <= RADIUS_PEGAWAI_PULANG ->
            MaterialTheme.colorScheme.primary
        else ->
            MaterialTheme.colorScheme.error
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Absen Pulang",
                        fontWeight = FontWeight.SemiBold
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
                            contentDescription = "Kembali"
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // INFORMASI PENGGUNA
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            namaPengguna.ifBlank { "Pengguna" },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        tanggalHariIni,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AccessTime,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        Spacer(Modifier.width(6.dp))

                        Text(
                            "$jamSekarang WIB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // LOKASI
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            "Lokasi Absensi",
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        namaLokasi,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        statusLokasi,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latitude != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )

                    if (jarakKantor != null) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            "Jarak kantor: %.1f meter".format(
                                Locale.US,
                                jarakKantor
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    if (akurasiLokasi != null) {
                        Text(
                            "Akurasi GPS: %.1f meter".format(
                                Locale.US,
                                akurasiLokasi
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        statusRadius,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = warnaStatus
                    )

                    Spacer(Modifier.height(12.dp))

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
                        if (sedangMencariLokasi) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null
                            )
                        }

                        Spacer(Modifier.width(8.dp))
                        Text("Perbarui Lokasi")
                    }
                }
            }

            // FOTO
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            "Foto Absensi",
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(Modifier.height(12.dp))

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
                                CircularProgressIndicator()
                            }

                            fotoBitmap != null -> {
                                Image(
                                    bitmap = fotoBitmap!!.asImageBitmap(),
                                    contentDescription = "Foto Absen Pulang",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            else -> {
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
                                    Text("Belum ada foto")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        statusKamera,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            bukaKamera()
                        },
                        enabled = !sedangMembukaKamera &&
                                !sedangMemuatFoto &&
                                !sedangMengirim &&
                                !absenBerhasil,
                        modifier = Modifier.fillMaxWidth(),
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
            }

            // KETERANGAN
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Keterangan (Opsional)",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = keterangan,
                        onValueChange = {
                            keterangan = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Tambahkan keterangan jika diperlukan")
                        },
                        minLines = 2,
                        maxLines = 3,
                        enabled = !sedangMengirim && !absenBerhasil,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // TOMBOL KIRIM
            Button(
                onClick = {
                    val izin = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    if (izin) {
                        scope.launch {
                            prosesAbsenPulang()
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
                        !absenBerhasil,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (sedangMengirim) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                    Spacer(Modifier.width(8.dp))
                    Text("Mengirim...")
                } else {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        if (absenBerhasil) {
                            "Presensi Berhasil"
                        } else {
                            "Kirim Absen Pulang"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (pesanHasil.isNotBlank()) {
                Text(
                    pesanHasil,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (absenBerhasil) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun jaringanTersedia(context: Context): Boolean {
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

private fun penyebabGangguanJaringan(error: Throwable): Boolean {
    var penyebab: Throwable? = error

    while (penyebab != null) {
        if (
            penyebab is IOException ||
            penyebab is SocketTimeoutException
        ) {
            return true
        }

        penyebab = penyebab.cause
    }

    return false
}

private suspend fun ambilLokasiGPSPulang(
    context: Context
): Location? = suspendCancellableCoroutine { continuation ->

    val izin = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!izin) {
        continuation.resume(null)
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
        continuation.resume(null)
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

    continuation.invokeOnCancellation {
        try {
            manager.removeUpdates(listener)
        } catch (_: Exception) {
        }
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
    } catch (_: Exception) {
        try {
            manager.removeUpdates(listener)
        } catch (_: Exception) {
        }

        if (continuation.isActive) {
            continuation.resume(null)
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun cariAlamatPulang(
    context: Context,
    latitude: Double,
    longitude: Double
): String = withContext(Dispatchers.IO) {

    if (!Geocoder.isPresent()) {
        return@withContext "Alamat tidak tersedia"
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