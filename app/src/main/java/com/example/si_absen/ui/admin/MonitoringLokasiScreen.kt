
package com.example.si_absen.ui.admin

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.MonitoringLokasiApi
import com.example.si_absen.ui.data.MonitoringLokasiResponse
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitoringLokasiScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // STATE PENCARIAN
    var search by remember {
        mutableStateOf("")
    }

    // STATE DATA API
    var monitoringData by remember {
        mutableStateOf<MonitoringLokasiResponse?>(null)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var refreshKey by remember {
        mutableIntStateOf(0)
    }

    // AMBIL DATA MONITORING DARI SERVER
    LaunchedEffect(refreshKey) {
        isLoading = true
        errorMessage = null

        try {
            monitoringData = ApiService.getMonitoringLokasi(context)
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Gagal mengambil data monitoring lokasi."
        } finally {
            isLoading = false
        }
    }

    val dataLokasi = monitoringData?.lokasi ?: emptyList()

    // FILTER PENCARIAN
    val filteredData = dataLokasi.filter { item ->
        item.namaLengkap.contains(search, ignoreCase = true) ||
                item.nik.contains(search, ignoreCase = true) ||
                item.jabatan.contains(search, ignoreCase = true)
    }

    // RINGKASAN DARI SERVER
    val ringkasan = monitoringData?.ringkasan

    val dalamRadius = ringkasan?.dalamRadius ?: 0
    val luarRadius = ringkasan?.luarRadius ?: 0
    val belumAdaLokasi = ringkasan?.belumAdaLokasi ?: 0

    val radiusPegawai = monitoringData?.radiusPegawaiMeter ?: 25

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Monitoring Lokasi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Pantau posisi Pegawai dan Dukuh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            refreshKey++
                        },
                        enabled = !isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues),
            contentPadding = PaddingValues(
                horizontal = 16.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // HEADER MONITORING
            item {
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
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Monitoring GPS",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            Text(
                                text = if (isLoading && monitoringData == null) {
                                    "Mengambil data lokasi..."
                                } else {
                                    "${ringkasan?.totalPengguna ?: 0} pengguna terdaftar"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.82f
                                )
                            )
                        }
                    }
                }
            }

            // LOADING
            if (isLoading && monitoringData == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Memuat data monitoring lokasi...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ERROR DAN TOMBOL COBA LAGI
            if (errorMessage != null && monitoringData == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(32.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Gagal Memuat Data",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    refreshKey++
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null
                                )

                                Spacer(modifier = Modifier.width(7.dp))

                                Text("Coba Lagi")
                            }
                        }
                    }
                }
            }

            // KONTEN HANYA DITAMPILKAN JIKA DATA BERHASIL DIMUAT
            if (monitoringData != null) {

                // INDIKATOR ERROR SAAT MEMUAT ULANG
                if (errorMessage != null) {
                    item {
                        Text(
                            text = "Pembaruan gagal: ${errorMessage.orEmpty()}",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // RINGKASAN LOKASI
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LokasiSummaryCard(
                                modifier = Modifier.weight(1f),
                                title = "Dalam Radius",
                                value = dalamRadius.toString(),
                                icon = Icons.Default.CheckCircle
                            )

                            LokasiSummaryCard(
                                modifier = Modifier.weight(1f),
                                title = "Luar Radius",
                                value = luarRadius.toString(),
                                icon = Icons.Default.Warning,
                                warning = true
                            )
                        }

                        LokasiSummaryCard(
                            modifier = Modifier.fillMaxWidth(),
                            title = "Belum Ada Lokasi",
                            value = belumAdaLokasi.toString(),
                            icon = Icons.Default.LocationOn,
                            neutral = true
                        )
                    }
                }

                // INFORMASI RADIUS KANTOR
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Radius Presensi $radiusPegawai Meter",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = "Validasi radius berlaku untuk Pegawai. Lokasi Dukuh tetap ditampilkan tanpa pemeriksaan radius.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // PENCARIAN
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = {
                            search = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.PersonSearch,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        search = ""
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Hapus pencarian"
                                    )
                                }
                            }
                        },
                        label = {
                            Text("Cari Pengguna")
                        },
                        placeholder = {
                            Text("Nama, NIK, atau jabatan")
                        }
                    )
                }

                // JUDUL DAFTAR LOKASI
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Lokasi Pengguna",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "Data posisi terakhir yang tercatat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "${filteredData.size} data",
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = 6.dp
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // DATA KOSONG
                if (filteredData.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SearchOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = if (search.isNotBlank()) {
                                        "Pengguna tidak ditemukan"
                                    } else {
                                        "Belum Ada Data Lokasi"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = if (search.isNotBlank()) {
                                        "Coba gunakan nama, NIK, atau jabatan yang berbeda."
                                    } else {
                                        "Belum ada data Pegawai atau Dukuh yang dapat ditampilkan."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // DAFTAR LOKASI DARI API
                    items(
                        items = filteredData,
                        key = {
                            it.userId
                        }
                    ) { item ->
                        LokasiCard(
                            item = item,
                            onMapsClick = {
                                bukaLokasiMaps(
                                    latitude = item.latitude,
                                    longitude = item.longitude,
                                    context = context
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

// =====================================================
// KARTU RINGKASAN
// =====================================================

@Composable
private fun LokasiSummaryCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector,
    warning: Boolean = false,
    neutral: Boolean = false
) {
    val containerColor = when {
        warning -> MaterialTheme.colorScheme.errorContainer
        neutral -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.primaryContainer
    }

    val contentColor = when {
        warning -> MaterialTheme.colorScheme.onErrorContainer
        neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(contentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = contentColor
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.8f)
                )
            }
        }
    }
}

// =====================================================
// KARTU DETAIL LOKASI
// =====================================================

@Composable
private fun LokasiCard(
    item: MonitoringLokasiApi,
    onMapsClick: () -> Unit
) {
    val initials = item.namaLengkap
        .trim()
        .split(Regex("\\s+"))
        .take(2)
        .mapNotNull {
            it.firstOrNull()?.uppercase()
        }
        .joinToString("")

    val isDalamRadius = item.statusLokasi == "Dalam Radius"
    val isLuarRadius = item.statusLokasi == "Luar Radius"
    val isBelumAdaLokasi = item.statusLokasi == "Belum Ada Lokasi"

    // WARNA STATUS LOKASI
    val statusContainerColor = when {
        isDalamRadius -> MaterialTheme.colorScheme.primaryContainer
        isLuarRadius -> MaterialTheme.colorScheme.errorContainer
        isBelumAdaLokasi -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.secondaryContainer
    }

    val statusContentColor = when {
        isDalamRadius -> MaterialTheme.colorScheme.onPrimaryContainer
        isLuarRadius -> MaterialTheme.colorScheme.onErrorContainer
        isBelumAdaLokasi -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    // VALIDASI KOORDINAT SEBELUM MEMBUKA MAPS
    val latitudeValue = item.latitude.toDoubleOrNull()
    val longitudeValue = item.longitude.toDoubleOrNull()

    val hasValidCoordinates =
        latitudeValue != null &&
                longitudeValue != null &&
                latitudeValue in -90.0..90.0 &&
                longitudeValue in -180.0..180.0

    val jarakText = item.jarakMeter?.let {
        String.format(Locale("id", "ID"), "%.2f Meter", it)
    } ?: "Belum tersedia"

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
            modifier = Modifier.padding(16.dp)
        ) {

            // IDENTITAS PENGGUNA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials.ifBlank { "?" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.namaLengkap,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "${item.jabatan} • ${item.nik}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = statusContainerColor
                ) {
                    Text(
                        text = item.statusLokasi,
                        modifier = Modifier.padding(
                            horizontal = 9.dp,
                            vertical = 5.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusContentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            // INFORMASI JARAK
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Jarak dari titik kantor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = when {
                                isBelumAdaLokasi -> "Belum ada koordinat"
                                item.jabatan.equals("Dukuh", ignoreCase = true) ->
                                    "Tidak menggunakan validasi radius"
                                else -> jarakText
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = when {
                            isDalamRadius -> "Valid"
                            isLuarRadius -> "Periksa"
                            isBelumAdaLokasi -> "Kosong"
                            else -> "Terdeteksi"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = statusContentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // INFORMASI ABSENSI TERAKHIR
            Text(
                text = "Informasi Presensi Terakhir",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (item.waktuAbsensi.isNotBlank()) {
                    "${item.jenisAbsensi.ifBlank { "Presensi" }} • ${item.waktuAbsensi}"
                } else {
                    "Belum ada riwayat lokasi presensi"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (item.akurasiLokasi.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Akurasi GPS: ${item.akurasiLokasi} Meter",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // KOORDINAT
            Text(
                text = "Koordinat",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoordinateItem(
                    modifier = Modifier.weight(1f),
                    title = "Latitude",
                    value = if (hasValidCoordinates) {
                        item.latitude
                    } else {
                        "-"
                    }
                )

                CoordinateItem(
                    modifier = Modifier.weight(1f),
                    title = "Longitude",
                    value = if (hasValidCoordinates) {
                        item.longitude
                    } else {
                        "-"
                    }
                )
            }

            // TOMBOL MAPS HANYA JIKA KOORDINAT VALID
            if (hasValidCoordinates) {
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onMapsClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(modifier = Modifier.width(7.dp))

                    Text("Lihat Lokasi di Maps")
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Lokasi belum tersedia sehingga tidak dapat dibuka di Maps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// =====================================================
// KOMPONEN KOORDINAT
// =====================================================

@Composable
private fun CoordinateItem(
    modifier: Modifier = Modifier,
    title: String,
    value: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(9.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// =====================================================
// MEMBUKA KOORDINAT DI GOOGLE MAPS
// =====================================================

private fun bukaLokasiMaps(
    latitude: String,
    longitude: String,
    context: android.content.Context
) {
    val lat = latitude.toDoubleOrNull()
    val lon = longitude.toDoubleOrNull()

    if (lat == null || lon == null ||
        lat !in -90.0..90.0 ||
        lon !in -180.0..180.0
    ) {
        Toast.makeText(
            context,
            "Koordinat lokasi tidak valid.",
            Toast.LENGTH_SHORT
        ).show()
        return
    }

    try {
        val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon")

        val intent = Intent(
            Intent.ACTION_VIEW,
            uri
        )

        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Tidak dapat membuka aplikasi Maps.",
            Toast.LENGTH_SHORT
        ).show()
    }
}
