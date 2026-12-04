
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.siabsen.ui.Pegawai

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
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
import androidx.navigation.NavController
import com.example.si_absen.ui.data.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

/*
 * Samakan alamat ini dengan BASE_URL di ApiService.kt.
 *
 * Sesuaikan IP dengan IP komputer server yang sedang digunakan.
 */
private const val BASE_API_URL =
    "http://192.168.1.24/si_absen_api/"

private data class DetailKegiatanData(
    val id: String,
    val tanggal: String,
    val waktu: String,
    val kategori: String,
    val namaKegiatan: String,
    val keterangan: String,
    val status: String,
    val fotoPath: String,
    val latitude: Double?,
    val longitude: Double?,
    val akurasi: Double?
)

@Composable
fun DetailKegiatanScreen(
    navController: NavController? = null,
    idAbsensi: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var detail by remember {
        mutableStateOf<DetailKegiatanData?>(null)
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var fotoBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var loadingFoto by remember {
        mutableStateOf(false)
    }

    suspend fun loadDetail() {
        loading = true
        errorMessage = ""
        detail = null
        fotoBitmap = null
        loadingFoto = false

        try {
            if (idAbsensi.isBlank()) {
                throw Exception("ID presensi tidak valid.")
            }

            val response = ApiService.getRiwayatPegawai(context)

            val kegiatanArray =
                response.optJSONArray("riwayat_kegiatan")

            if (kegiatanArray == null) {
                throw Exception(
                    "Data riwayat kegiatan tidak ditemukan dari server."
                )
            }

            var selectedData: JSONObject? = null

            for (i in 0 until kegiatanArray.length()) {
                val item = kegiatanArray.optJSONObject(i) ?: continue

                val idItem = item.optString("id_absensi")
                    .takeIf {
                        it.isNotBlank() && it != "null"
                    }
                    ?: item.optString("id")
                        .takeIf {
                            it.isNotBlank() && it != "null"
                        }

                if (idItem == idAbsensi) {
                    selectedData = item
                    break
                }
            }

            val data = selectedData
                ?: throw Exception(
                    "Detail kegiatan dengan ID $idAbsensi tidak ditemukan."
                )

            val rawKeterangan = data.optString("keterangan")
                .takeUnless { it == "null" }
                .orEmpty()

            val namaDariApi = data.optString("nama_kegiatan")
                .takeUnless {
                    it.isBlank() || it == "null"
                }

            val namaKegiatan = namaDariApi
                ?: ambilNamaKegiatanDetail(rawKeterangan)

            val keterangan = ambilKeteranganDetail(rawKeterangan)

            val waktu = data.optString("waktu")
                .takeUnless {
                    it.isBlank() || it == "null"
                }
                ?: data.optString("waktu_absensi")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                ?: ""

            val status = data.optString("status_verifikasi")
                .takeUnless {
                    it.isBlank() || it == "null"
                }
                ?: data.optString("status")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                ?: "Menunggu"

            val fotoPath = data.optString("foto_path")
                .takeUnless {
                    it.isBlank() || it == "null"
                }
                ?: ""

            detail = DetailKegiatanData(
                id = data.optString("id_absensi")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                    ?: data.optString("id"),

                tanggal = data.optString("tanggal")
                    .takeUnless { it == "null" }
                    .orEmpty(),

                waktu = waktu,

                kategori = data.optString("kategori_kegiatan")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                    ?: "Kegiatan",

                namaKegiatan = namaKegiatan,
                keterangan = keterangan,
                status = formatStatusDetail(status),
                fotoPath = fotoPath,

                latitude = data.optString("latitude")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                    ?.toDoubleOrNull(),

                longitude = data.optString("longitude")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                    ?.toDoubleOrNull(),

                akurasi = data.optString("akurasi_lokasi")
                    .takeUnless {
                        it.isBlank() || it == "null"
                    }
                    ?.toDoubleOrNull()
            )

        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Gagal mengambil detail kegiatan dari server."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(idAbsensi) {
        loadDetail()
    }

    val currentDetail = detail

    LaunchedEffect(currentDetail?.fotoPath) {
        val path = currentDetail?.fotoPath.orEmpty()

        if (path.isBlank()) {
            fotoBitmap = null
            loadingFoto = false
        } else {
            loadingFoto = true
            fotoBitmap = null

            val imageUrl = if (
                path.startsWith("http://", ignoreCase = true) ||
                path.startsWith("https://", ignoreCase = true)
            ) {
                path
            } else {
                val cleanPath = path
                    .trim()
                    .removePrefix("/")
                    .removePrefix("si_absen_api/")

                BASE_API_URL + cleanPath
            }

            fotoBitmap = withContext(Dispatchers.IO) {
                try {
                    URL(imageUrl).openConnection().apply {
                        connectTimeout = 15000
                        readTimeout = 15000
                    }.getInputStream().use { input ->
                        BitmapFactory.decodeStream(input)
                    }
                } catch (_: Exception) {
                    null
                }
            }

            loadingFoto = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Detail Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Informasi presensi kegiatan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Mengambil detail kegiatan...")
                    }
                }
            }

            currentDetail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Detail tidak dapat dimuat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = errorMessage.ifBlank {
                                "Terjadi kesalahan saat mengambil data."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    loadDetail()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text("Coba Lagi")
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(
                        horizontal = 16.dp,
                        vertical = 12.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        ActivityStatusCard(
                            activityName = currentDetail.namaKegiatan,
                            date = formatTanggalDetail(currentDetail.tanggal),
                            time = formatWaktuDetail(currentDetail.waktu),
                            status = currentDetail.status
                        )
                    }

                    item {
                        DetailSection(
                            title = "Informasi Presensi",
                            icon = Icons.Default.Event
                        ) {
                            DetailInfoRow(
                                icon = Icons.Default.CalendarMonth,
                                label = "Tanggal Kegiatan",
                                value = formatTanggalDetail(
                                    currentDetail.tanggal
                                )
                            )

                            DetailInfoRow(
                                icon = Icons.Default.AccessTime,
                                label = "Waktu Presensi",
                                value = formatWaktuDetail(
                                    currentDetail.waktu
                                )
                            )

                            DetailInfoRow(
                                icon = Icons.Default.Badge,
                                label = "Kategori Kegiatan",
                                value = currentDetail.kategori
                                    .replaceFirstChar { it.uppercase() }
                            )

                            DetailInfoRow(
                                icon = Icons.Default.CheckCircle,
                                label = "Status Verifikasi",
                                value = currentDetail.status
                                    .ifBlank { "Belum tersedia" }
                            )
                        }
                    }

                    item {
                        DetailSection(
                            title = "Keterangan Kegiatan",
                            icon = Icons.Default.Description
                        ) {
                            Text(
                                text = currentDetail.keterangan
                                    .ifBlank {
                                        "Tidak ada keterangan."
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    item {
                        DetailSection(
                            title = "Lokasi Presensi",
                            icon = Icons.Default.LocationOn
                        ) {
                            if (
                                currentDetail.latitude != null &&
                                currentDetail.longitude != null
                            ) {
                                CoordinateCard(
                                    latitude = currentDetail.latitude,
                                    longitude = currentDetail.longitude,
                                    akurasi = currentDetail.akurasi
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedButton(
                                    onClick = {
                                        val latitude =
                                            currentDetail.latitude
                                        val longitude =
                                            currentDetail.longitude

                                        val uri = Uri.parse(
                                            "geo:$latitude,$longitude?q=$latitude,$longitude"
                                        )

                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            uri
                                        )

                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = null
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Text("Lihat Lokasi di Maps")
                                }
                            } else {
                                Text(
                                    text = "Data koordinat lokasi tidak tersedia.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    item {
                        DetailSection(
                            title = "Dokumentasi Kegiatan",
                            icon = Icons.Default.CameraAlt
                        ) {
                            when {
                                fotoBitmap != null -> {
                                    Image(
                                        bitmap = fotoBitmap!!.asImageBitmap(),
                                        contentDescription = "Foto dokumentasi kegiatan",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                            .clip(
                                                RoundedCornerShape(14.dp)
                                            ),
                                        contentScale = ContentScale.Crop
                                    )
                                }

                                loadingFoto -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }

                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .clip(
                                                RoundedCornerShape(14.dp)
                                            )
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CameraAlt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(36.dp)
                                            )

                                            Spacer(
                                                modifier = Modifier.height(8.dp)
                                            )

                                            Text(
                                                text = "Foto tidak tersedia",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "ID Presensi: ${currentDetail.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                start = 4.dp,
                                bottom = 8.dp
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun ambilNamaKegiatanDetail(
    keterangan: String
): String {
    val regex = Regex(
        pattern = """Nama kegiatan:\s*(.*?)(?:\s*\|\s*Keterangan:|$)""",
        options = setOf(
            RegexOption.IGNORE_CASE,
            RegexOption.DOT_MATCHES_ALL
        )
    )

    return regex.find(keterangan)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: "Kegiatan"
}

private fun ambilKeteranganDetail(
    keterangan: String
): String {
    val regex = Regex(
        pattern = """\|\s*Keterangan:\s*(.*)""",
        options = setOf(
            RegexOption.IGNORE_CASE,
            RegexOption.DOT_MATCHES_ALL
        )
    )

    val hasil = regex.find(keterangan)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()

    if (hasil != null) return hasil

    return if (
        keterangan.contains(
            "Nama kegiatan:",
            ignoreCase = true
        )
    ) {
        ""
    } else {
        keterangan.trim()
    }
}

private fun formatStatusDetail(status: String): String {
    return when (status.lowercase().trim()) {
        "valid", "disetujui", "approved" -> "Valid"
        "ditolak", "rejected" -> "Ditolak"
        "pending", "menunggu" -> "Menunggu"
        else -> status.ifBlank { "Menunggu" }
    }
}

private fun formatTanggalDetail(value: String): String {
    if (value.isBlank()) return "-"

    return try {
        val input = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale("id", "ID")
        )

        val output = SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("id", "ID")
        )

        output.format(input.parse(value)!!)
    } catch (_: Exception) {
        value
    }
}

private fun formatWaktuDetail(value: String): String {
    if (value.isBlank()) return "-"

    return try {
        val time = value.substringAfterLast(" ").trim()
        val pola = if (time.length >= 8) "HH:mm:ss" else "HH:mm"

        val input = SimpleDateFormat(
            pola,
            Locale.getDefault()
        )

        val output = SimpleDateFormat(
            "HH:mm",
            Locale.getDefault()
        )

        "${output.format(input.parse(time)!!)} WIB"
    } catch (_: Exception) {
        value
    }
}

@Composable
private fun ActivityStatusCard(
    activityName: String,
    date: String,
    time: String,
    status: String
) {
    val statusText = status.ifBlank { "Belum tersedia" }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(15.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(13.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Presensi Kegiatan",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = activityName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "$date • $time",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Color.White.copy(alpha = 0.14f)
            ) {
                Text(
                    text = statusText.uppercase(),
                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 7.dp
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun DetailSection(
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
        elevation = CardDefaults.cardElevation(1.dp)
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
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            content()
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CoordinateCard(
    latitude: Double,
    longitude: Double,
    akurasi: Double?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = "Koordinat Presensi",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Latitude: $latitude",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Longitude: $longitude",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (akurasi != null) {
                    Text(
                        text = "Akurasi GPS: $akurasi meter",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
