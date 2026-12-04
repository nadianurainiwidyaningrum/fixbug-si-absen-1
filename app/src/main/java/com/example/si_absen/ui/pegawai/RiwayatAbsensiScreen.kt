package com.example.siabsen.ui.Pegawai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.navigation.Screen
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

data class AbsensiItem(
    val tanggalApi: String,
    val tanggal: String,
    val masuk: String,
    val pulang: String,
    val status: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiwayatAbsensiScreen(
    navController: NavController
) {

    val colorScheme = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current

    var data by remember {
        mutableStateOf<List<AbsensiItem>>(emptyList())
    }

    var totalHariHadir by remember {
        mutableIntStateOf(0)
    }

    var totalMasuk by remember {
        mutableIntStateOf(0)
    }

    var totalPulang by remember {
        mutableIntStateOf(0)
    }

    var periode by remember {
        mutableStateOf("")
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

    // =====================================================
    // AMBIL DATA DARI API
    // =====================================================

    LaunchedEffect(reloadKey) {

        loading = true
        errorMessage = null

        try {

            val response = ApiService.getRiwayatPegawai(context)

            val rekap = response.optJSONObject("rekap_bulanan")
                ?: JSONObject()

            totalHariHadir = rekap.optInt("total_hari_hadir", 0)
            totalMasuk = rekap.optInt("total_masuk", 0)
            totalPulang = rekap.optInt("total_pulang", 0)

            periode = response.optString("periode", "")

            val array = response.optJSONArray("riwayat_absensi")

            val daftarAbsensi = mutableListOf<AbsensiItem>()

            if (array != null) {

                for (i in 0 until array.length()) {

                    val item = array.optJSONObject(i) ?: continue

                    val tanggalApi = item.optString("tanggal", "")

                    if (tanggalApi.isBlank() || tanggalApi == "null") {
                        continue
                    }

                    val jamMasuk = formatJam(
                        item.optString("jam_masuk", "")
                    )

                    val jamPulang = formatJam(
                        item.optString("jam_pulang", "")
                    )

                    val status = formatStatus(
                        item.optString("status", "")
                    )

                    daftarAbsensi.add(
                        AbsensiItem(
                            tanggalApi = tanggalApi,
                            tanggal = formatTanggal(tanggalApi),
                            masuk = jamMasuk,
                            pulang = jamPulang,
                            status = status
                        )
                    )
                }
            }

            data = daftarAbsensi

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Gagal mengambil data riwayat absensi."

        } finally {

            loading = false
        }
    }

    // =====================================================
    // TAMPILAN
    // =====================================================

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {

            TopAppBar(
                title = {

                    Column {

                        Text(
                            text = "Riwayat Absensi",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Riwayat kehadiran pegawai",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }

    ) { padding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .padding(padding),

            contentPadding = PaddingValues(
                horizontal = 16.dp,
                vertical = 12.dp
            ),

            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // =================================================
            // HEADER
            // =================================================

            item {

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

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {

                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = null,
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {

                            Text(
                                text = "Riwayat Absensi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimary
                            )

                            Text(
                                text = formatPeriode(periode),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onPrimary.copy(alpha = 0.85f)
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = if (loading) {
                                    "Memuat data..."
                                } else {
                                    "${data.size} hari tercatat"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // =================================================
            // RINGKASAN
            // =================================================

            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    RiwayatSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Hari Hadir",
                        value = if (loading) "-" else "$totalHariHadir",
                        icon = Icons.Default.CheckCircle
                    )

                    RiwayatSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Absen Masuk",
                        value = if (loading) "-" else "$totalMasuk",
                        icon = Icons.Default.AccessTime
                    )
                }
            }

            item {

                RiwayatSummaryCard(
                    modifier = Modifier.fillMaxWidth(),
                    title = "Absen Pulang",
                    value = if (loading) "-" else "$totalPulang",
                    icon = Icons.Default.AccessTime
                )
            }

            // =================================================
            // JUDUL
            // =================================================

            item {

                Column {

                    Text(
                        text = "Riwayat Terbaru",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "Pilih data untuk melihat detail absensi",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // =================================================
            // LOADING
            // =================================================

            if (loading) {

                item {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 35.dp),
                        contentAlignment = Alignment.Center
                    ) {

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            CircularProgressIndicator()

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Mengambil riwayat absensi...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =================================================
            // ERROR
            // =================================================

            else if (errorMessage != null) {

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.errorContainer
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                text = "Gagal Memuat Riwayat",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    reloadKey++
                                }
                            ) {

                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Text("Coba Lagi")
                            }
                        }
                    }
                }
            }

            // =================================================
            // DATA KOSONG
            // =================================================

            else if (data.isEmpty()) {

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surface
                        )
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Belum Ada Riwayat",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "Belum ada data absensi pada periode ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =================================================
            // DAFTAR ABSENSI
            // =================================================

            else {

                items(
                    items = data,
                    key = { it.tanggalApi }
                ) { item ->

                    RiwayatAbsensiCard(
                        item = item,
                        onClick = {

                            navController.navigate(
                                "${Screen.DetailAbsensi.route}/${item.tanggalApi}"
                            )
                        }
                    )
                }
            }

            // =================================================
            // INFORMASI SINKRONISASI
            // =================================================

            item {

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceVariant
                ) {

                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {

                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = colorScheme.primary
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {

                            Text(
                                text = "Sinkronisasi Absensi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Data riwayat ditampilkan berdasarkan catatan yang tersimpan di server. Absensi offline akan ditampilkan setelah berhasil disinkronkan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

// =========================================================
// KARTU RINGKASAN
// =========================================================

@Composable
private fun RiwayatSummaryCard(
    modifier: Modifier,
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {

    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        color = colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {

                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )

                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// =========================================================
// KARTU RIWAYAT ABSENSI
// =========================================================

@Composable
private fun RiwayatAbsensiCard(
    item: AbsensiItem,
    onClick: () -> Unit
) {

    val colorScheme = MaterialTheme.colorScheme

    val statusColor = when (item.status.lowercase()) {
        "valid" -> colorScheme.primary
        "pending", "menunggu" -> colorScheme.tertiary
        "ditolak", "tidak valid" -> colorScheme.error
        else -> colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {

                        Text(
                            text = item.tanggal,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Data kehadiran",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.12f)
                ) {

                    Text(
                        text = item.status,
                        modifier = Modifier.padding(
                            horizontal = 9.dp,
                            vertical = 5.dp
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                AbsensiTimeBox(
                    modifier = Modifier.weight(1f),
                    title = "Jam Masuk",
                    time = item.masuk
                )

                AbsensiTimeBox(
                    modifier = Modifier.weight(1f),
                    title = "Jam Pulang",
                    time = item.pulang
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Lihat detail absensi",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.primary
            )
        }
    }
}

// =========================================================
// KOTAK WAKTU
// =========================================================

@Composable
private fun AbsensiTimeBox(
    modifier: Modifier,
    title: String,
    time: String
) {

    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceVariant
    ) {

        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = colorScheme.primary
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column {

                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )

                Text(
                    text = time,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// =========================================================
// FORMAT TANGGAL
// =========================================================

private fun formatTanggal(tanggal: String): String {

    if (tanggal.isBlank() || tanggal == "null") {
        return "-"
    }

    return try {

        val inputFormat = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )

        val outputFormat = SimpleDateFormat(
            "dd MMM yyyy",
            Locale("id", "ID")
        )

        val date = inputFormat.parse(tanggal)

        if (date != null) {
            outputFormat.format(date)
        } else {
            tanggal
        }

    } catch (e: Exception) {
        tanggal
    }
}

// =========================================================
// FORMAT JAM
// =========================================================

private fun formatJam(waktu: String): String {

    if (waktu.isBlank() || waktu == "null") {
        return "-"
    }

    return try {

        val jam = if (waktu.contains(" ")) {
            waktu.substringAfterLast(" ")
        } else {
            waktu
        }

        if (jam.length >= 8) {
            jam.substring(0, 8)
        } else {
            jam
        }

    } catch (e: Exception) {
        "-"
    }
}

// =========================================================
// FORMAT STATUS
// =========================================================

private fun formatStatus(status: String): String {

    if (status.isBlank() || status == "null") {
        return "Belum diketahui"
    }

    return status
        .lowercase()
        .replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
}

// =========================================================
// FORMAT PERIODE
// =========================================================

private fun formatPeriode(periode: String): String {

    if (periode.isBlank()) {
        return "Periode kehadiran"
    }

    return try {

        val inputFormat = SimpleDateFormat(
            "yyyy-MM",
            Locale.US
        )

        val outputFormat = SimpleDateFormat(
            "MMMM yyyy",
            Locale("id", "ID")
        )

        val date = inputFormat.parse(periode)

        if (date != null) {
            outputFormat.format(date)
        } else {
            periode
        }

    } catch (e: Exception) {
        periode
    }
}
