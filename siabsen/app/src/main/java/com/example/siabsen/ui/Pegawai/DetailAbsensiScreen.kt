
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.siabsen.ui.Pegawai

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.siabsen.ui.data.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

private const val DETAIL_ABSENSI_URL =
    "http://192.168.1.4/si_absen_api/detail_absensi.php"

private data class DetailPresensiItem(
    val id: Int,
    val jenis: String,
    val kategori: String,
    val waktu: String,
    val keterangan: String,
    val fotoUrl: String,
    val latitude: Double?,
    val longitude: Double?,
    val akurasi: Double?,
    val jarak: Double?,
    val radiusMaksimal: Double?,
    val dalamRadius: Boolean?,
    val status: String
)

private data class DetailAbsensiData(
    val tanggal: String,
    val durasiMenit: Int?,
    val masuk: DetailPresensiItem?,
    val pulang: DetailPresensiItem?,
    val kegiatan: List<DetailPresensiItem>
)

@Composable
fun DetailAbsensiScreen(
    navController: NavController? = null,
    tanggal: String
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    var detail by remember {
        mutableStateOf<DetailAbsensiData?>(null)
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var reloadKey by remember {
        mutableIntStateOf(0)
    }

    // MEMUAT DETAIL DARI SERVER
    LaunchedEffect(tanggal, reloadKey) {
        loading = true
        errorMessage = null

        try {
            detail = withContext(Dispatchers.IO) {
                val token = SessionManager.getToken(context)

                if (token.isBlank()) {
                    throw Exception(
                        "Sesi login tidak ditemukan. Silakan login kembali."
                    )
                }

                val url = URL(
                    "$DETAIL_ABSENSI_URL?tanggal=$tanggal"
                )

                val connection =
                    url.openConnection() as HttpURLConnection

                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 15000
                    connection.readTimeout = 20000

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
                            )?.bufferedReader()?.use {
                            it.readText()
                        } ?: throw Exception(
                        "Tidak ada respons dari server."
                    )

                    val json = try {
                        JSONObject(responseText)
                    } catch (e: Exception) {
                        throw Exception(
                            "Respons server bukan JSON. Periksa alamat API dan file PHP."
                        )
                    }

                    if (!json.optBoolean("success", false)) {
                        throw Exception(
                            json.optString(
                                "message",
                                "Gagal mengambil detail absensi."
                            )
                        )
                    }

                    val dataJson = json.optJSONObject("data")
                        ?: throw Exception(
                            "Data detail absensi tidak ditemukan."
                        )

                    parseDetailAbsensi(dataJson)

                } finally {
                    connection.disconnect()
                }
            }

        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Terjadi kesalahan saat mengambil detail absensi."
        } finally {
            loading = false
        }
    }

    // TAMPILAN UTAMA
    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Detail Absensi",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Informasi kehadiran pegawai",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (navController != null) {
                        IconButton(
                            onClick = {
                                navController.popBackStack()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()

                        Spacer(
                            modifier = Modifier.height(12.dp)
                        )

                        Text("Memuat detail absensi...")
                    }
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = colorScheme.error
                        )

                        Spacer(
                            modifier = Modifier.height(12.dp)
                        )

                        Text(
                            text = "Gagal Memuat Detail",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(
                            modifier = Modifier.height(6.dp)
                        )

                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )

                        Spacer(
                            modifier = Modifier.height(16.dp)
                        )

                        Button(
                            onClick = {
                                reloadKey++
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null
                            )

                            Spacer(
                                modifier = Modifier.width(6.dp)
                            )

                            Text("Coba Lagi")
                        }
                    }
                }
            }

            detail != null -> {
                val data = detail!!

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {

                    // HEADER TANGGAL
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.primary
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = colorScheme.onPrimary
                            )

                            Spacer(
                                modifier = Modifier.width(14.dp)
                            )

                            Column {
                                Text(
                                    text = "Tanggal Kehadiran",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )

                                Text(
                                    text = detailFormatTanggal(data.tanggal),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimary
                                )

                                Spacer(
                                    modifier = Modifier.height(4.dp)
                                )

                                Text(
                                    text = if (
                                        data.masuk != null ||
                                        data.pulang != null ||
                                        data.kegiatan.isNotEmpty()
                                    ) {
                                        "Data presensi ditemukan"
                                    } else {
                                        "Belum ada catatan presensi"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )
                            }
                        }
                    }

                    // RINGKASAN KEHADIRAN
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 1.dp
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(25.dp)
                                )

                                Spacer(
                                    modifier = Modifier.width(10.dp)
                                )

                                Text(
                                    text = "Ringkasan Kehadiran",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            HorizontalDivider()

                            Text(
                                text = "Durasi Kerja",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )

                            Text(
                                text = formatDurasi(data.durasiMenit),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary
                            )
                        }
                    }

                    // PRESENSI MASUK
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 1.dp
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(25.dp)
                                )

                                Spacer(
                                    modifier = Modifier.width(10.dp)
                                )

                                Column {
                                    Text(
                                        text = "Presensi Masuk",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "Informasi presensi saat mulai bekerja",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider()

                            if (data.masuk != null) {
                                DetailPresensiContent(
                                    item = data.masuk,
                                    judul = "Absen Masuk"
                                )
                            } else {
                                DetailEmptyCard(
                                    message = "Belum ada catatan presensi masuk pada tanggal ini."
                                )
                            }
                        }
                    }

                    // PRESENSI PULANG
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 1.dp
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(25.dp)
                                )

                                Spacer(
                                    modifier = Modifier.width(10.dp)
                                )

                                Column {
                                    Text(
                                        text = "Presensi Pulang",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "Informasi presensi saat selesai bekerja",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider()

                            if (data.pulang != null) {
                                DetailPresensiContent(
                                    item = data.pulang,
                                    judul = "Absen Pulang"
                                )
                            } else {
                                DetailEmptyCard(
                                    message = "Belum ada catatan presensi pulang pada tanggal ini."
                                )
                            }
                        }
                    }

                    // PRESENSI KEGIATAN
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 1.dp
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Work,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(25.dp)
                                )

                                Spacer(
                                    modifier = Modifier.width(10.dp)
                                )

                                Column {
                                    Text(
                                        text = "Presensi Kegiatan",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "Daftar kegiatan formal dan nonformal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider()

                            if (data.kegiatan.isEmpty()) {
                                DetailEmptyCard(
                                    message = "Tidak ada kegiatan yang tercatat pada tanggal ini."
                                )
                            } else {
                                data.kegiatan.forEachIndexed { index, item ->
                                    if (index > 0) {
                                        HorizontalDivider()
                                    }

                                    DetailKegiatanContent(
                                        item = item,
                                        nomor = index + 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(12.dp)
                    )
                }
            }
        }
    }
}

// PARSING JSON DETAIL ABSENSI
private fun parseDetailAbsensi(
    json: JSONObject
): DetailAbsensiData {

    val masukJson = json.optJSONObject("masuk")
    val pulangJson = json.optJSONObject("pulang")
    val kegiatanArray = json.optJSONArray("kegiatan")

    val daftarKegiatan = mutableListOf<DetailPresensiItem>()

    if (kegiatanArray != null) {
        for (i in 0 until kegiatanArray.length()) {
            val item = kegiatanArray.optJSONObject(i) ?: continue

            daftarKegiatan.add(
                parseDetailPresensi(item)
            )
        }
    }

    val durasi = if (json.isNull("durasi_menit")) {
        null
    } else {
        json.optInt("durasi_menit", -1).takeIf {
            it >= 0
        }
    }

    return DetailAbsensiData(
        tanggal = json.optString("tanggal", ""),
        durasiMenit = durasi,
        masuk = masukJson?.let {
            parseDetailPresensi(it)
        },
        pulang = pulangJson?.let {
            parseDetailPresensi(it)
        },
        kegiatan = daftarKegiatan
    )
}

private fun parseDetailPresensi(
    json: JSONObject
): DetailPresensiItem {

    return DetailPresensiItem(
        id = json.optInt("id", 0),
        jenis = json.optString("jenis_absensi", ""),
        kategori = json.optString("kategori_kegiatan", ""),
        waktu = json.optString("waktu", ""),
        keterangan = json.optString("keterangan", ""),

        fotoUrl = json.optString("foto_url", "")
            .takeIf {
                it.isNotBlank() && it != "null"
            } ?: "",

        latitude = json.getNullableDouble("latitude"),
        longitude = json.getNullableDouble("longitude"),
        akurasi = json.getNullableDouble("akurasi_lokasi"),

        jarak = json.getNullableDouble("jarak_meter")
            ?: json.getNullableDouble("jarak_dari_kantor_meter"),

        radiusMaksimal = json.getNullableDouble(
            "radius_maksimal_meter"
        ),

        dalamRadius = if (json.isNull("dalam_radius")) {
            null
        } else {
            json.optBoolean("dalam_radius")
        },

        status = json.optString("status_verifikasi", "")
    )
}

private fun JSONObject.getNullableDouble(
    key: String
): Double? {
    if (!has(key) || isNull(key)) {
        return null
    }

    return optDouble(key).takeIf {
        it.isFinite()
    }
}

// KONTEN DETAIL PRESENSI
@Composable
private fun DetailPresensiContent(
    item: DetailPresensiItem,
    judul: String
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )

            Spacer(
                modifier = Modifier.width(10.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = judul,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = formatJamDetail(item.waktu),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            DetailStatusBadge(item.status)
        }

        HorizontalDivider()

        DetailInfoRow(
            label = "Keterangan",
            value = item.keterangan.ifBlank {
                "Tidak ada keterangan"
            }
        )

        if (item.jarak != null) {
            DetailInfoRow(
                label = "Jarak dari kantor",
                value = "${formatAngka(item.jarak)} meter"
            )
        }

        if (item.radiusMaksimal != null) {
            DetailInfoRow(
                label = "Radius maksimal",
                value = "${formatAngka(item.radiusMaksimal)} meter"
            )
        }

        if (item.dalamRadius != null) {
            DetailInfoRow(
                label = "Validasi radius",
                value = if (item.dalamRadius) {
                    "Dalam radius"
                } else {
                    "Di luar radius"
                },
                valueColor = if (item.dalamRadius) {
                    colorScheme.primary
                } else {
                    colorScheme.error
                }
            )
        }

        if (item.latitude != null && item.longitude != null) {
            DetailLocationSection(item)
        }

        if (item.fotoUrl.isNotBlank()) {
            HorizontalDivider()

            DetailPhoto(
                url = item.fotoUrl,
                title = "Foto Bukti $judul"
            )
        }
    }
}

// KONTEN DETAIL KEGIATAN
@Composable
private fun DetailKegiatanContent(
    item: DetailPresensiItem,
    nomor: Int
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Work,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )

            Spacer(
                modifier = Modifier.width(10.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Kegiatan $nomor",
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = formatJamDetail(item.waktu),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.primary
                )
            }

            DetailStatusBadge(item.status)
        }

        DetailInfoRow(
            label = "Kategori kegiatan",
            value = item.kategori.ifBlank {
                "Tidak disebutkan"
            }.replaceFirstChar {
                it.uppercase()
            }
        )

        DetailInfoRow(
            label = "Keterangan",
            value = item.keterangan.ifBlank {
                "Tidak ada keterangan"
            }
        )

        if (item.latitude != null && item.longitude != null) {
            DetailLocationSection(item)
        }

        if (item.fotoUrl.isNotBlank()) {
            HorizontalDivider()

            DetailPhoto(
                url = item.fotoUrl,
                title = "Foto Bukti Kegiatan"
            )
        }
    }
}

// INFORMASI LOKASI
@Composable
private fun DetailLocationSection(
    item: DetailPresensiItem
) {
    val context = LocalContext.current

    val latitude = item.latitude ?: return
    val longitude = item.longitude ?: return

    val colorScheme = MaterialTheme.colorScheme

    HorizontalDivider()

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = null,
            tint = colorScheme.primary
        )

        Spacer(
            modifier = Modifier.width(8.dp)
        )

        Text(
            text = "Informasi Lokasi GPS",
            fontWeight = FontWeight.Bold
        )
    }

    DetailInfoRow(
        label = "Latitude",
        value = String.format(Locale.US, "%.6f", latitude)
    )

    DetailInfoRow(
        label = "Longitude",
        value = String.format(Locale.US, "%.6f", longitude)
    )

    DetailInfoRow(
        label = "Akurasi GPS",
        value = item.akurasi?.let {
            "${formatAngka(it)} meter"
        } ?: "Tidak tersedia"
    )

    Text(
        text = "Akurasi GPS merupakan perkiraan ketelitian posisi perangkat, bukan jarak dari kantor.",
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant
    )

    OutlinedButton(
        onClick = {
            val mapsUri = Uri.parse(
                "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
            )

            val intent = Intent(
                Intent.ACTION_VIEW,
                mapsUri
            )

            context.startActivity(intent)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Default.Map,
            contentDescription = null
        )

        Spacer(
            modifier = Modifier.width(8.dp)
        )

        Text("Lihat Lokasi di Google Maps")
    }
}

// FOTO BUKTI PRESENSI
@Composable
private fun DetailPhoto(
    url: String,
    title: String
) {
    var bitmap by remember(url) {
        mutableStateOf<Bitmap?>(null)
    }

    var loading by remember(url) {
        mutableStateOf(true)
    }

    var error by remember(url) {
        mutableStateOf(false)
    }

    LaunchedEffect(url) {
        loading = true
        error = false
        bitmap = null

        try {
            bitmap = withContext(Dispatchers.IO) {
                val connection = URL(url)
                    .openConnection() as HttpURLConnection

                try {
                    connection.connectTimeout = 15000
                    connection.readTimeout = 20000
                    connection.requestMethod = "GET"

                    if (connection.responseCode !in 200..299) {
                        throw Exception(
                            "Foto tidak dapat diakses."
                        )
                    }

                    connection.inputStream.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } finally {
                    connection.disconnect()
                }
            }

            if (bitmap == null) {
                error = true
            }

        } catch (e: Exception) {
            error = true
        } finally {
            loading = false
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loading -> {
                        CircularProgressIndicator()
                    }

                    bitmap != null -> {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(32.dp)
                            )

                            Spacer(
                                modifier = Modifier.height(6.dp)
                            )

                            Text(
                                text = "Foto tidak dapat ditampilkan",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

// STATUS BADGE
@Composable
private fun DetailStatusBadge(
    status: String
) {
    val colorScheme = MaterialTheme.colorScheme

    val valid = status.equals(
        "valid",
        ignoreCase = true
    )

    val backgroundColor = if (valid) {
        colorScheme.primaryContainer
    } else {
        colorScheme.surfaceVariant
    }

    val textColor = if (valid) {
        colorScheme.primary
    } else {
        colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 9.dp,
                vertical = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (valid) {
                    Icons.Default.CheckCircle
                } else {
                    Icons.Default.ErrorOutline
                },
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = textColor
            )

            Spacer(
                modifier = Modifier.width(4.dp)
            )

            Text(
                text = status.ifBlank {
                    "Belum diketahui"
                }.replaceFirstChar {
                    it.uppercase()
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

// BARIS INFORMASI
@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )

        Spacer(
            modifier = Modifier.width(10.dp)
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            modifier = Modifier.weight(1.1f)
        )
    }
}

// DATA KOSONG
@Composable
private fun DetailEmptyCard(
    message: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(
                modifier = Modifier.width(10.dp)
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// FORMAT TANGGAL
private fun detailFormatTanggal(
    tanggal: String
): String {
    return try {
        val input = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )

        val output = SimpleDateFormat(
            "EEEE, dd MMMM yyyy",
            Locale("id", "ID")
        )

        val date = input.parse(tanggal)

        if (date != null) {
            output.format(date)
        } else {
            tanggal
        }
    } catch (e: Exception) {
        tanggal
    }
}

// FORMAT JAM
private fun formatJamDetail(
    waktu: String
): String {
    if (waktu.isBlank() || waktu == "null") {
        return "Tidak tersedia"
    }

    return try {
        val jam = waktu.substringAfterLast(" ")

        if (jam.length >= 8) {
            jam.substring(0, 8)
        } else {
            waktu
        }
    } catch (e: Exception) {
        waktu
    }
}

// FORMAT DURASI
private fun formatDurasi(
    menit: Int?
): String {
    if (menit == null) {
        return "Belum tersedia"
    }

    val jam = menit / 60
    val sisaMenit = menit % 60

    return when {
        jam > 0 && sisaMenit > 0 ->
            "$jam jam $sisaMenit menit"

        jam > 0 ->
            "$jam jam"

        else ->
            "$sisaMenit menit"
    }
}

// FORMAT ANGKA
private fun formatAngka(
    angka: Double
): String {
    return if (angka % 1.0 == 0.0) {
        angka.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", angka)
    }
}
