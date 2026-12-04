
package com.example.siabsen.ui.Pegawai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Schedule

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext

import com.example.si_absen.ui.data.ApiService

import java.text.SimpleDateFormat
import java.util.Locale

data class RekapStatistik(
    val title: String,
    val value: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RekapKehadiranScreen() {

    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    var totalHariHadir by remember {
        mutableIntStateOf(0)
    }

    var totalMasuk by remember {
        mutableIntStateOf(0)
    }

    var totalPulang by remember {
        mutableIntStateOf(0)
    }

    var totalKegiatan by remember {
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
    // AMBIL REKAP DARI DATABASE
    // =====================================================

    LaunchedEffect(reloadKey) {

        loading = true
        errorMessage = null

        try {

            val response = ApiService.getRiwayatPegawai(context)

            val rekap = response.optJSONObject("rekap_bulanan")

            totalHariHadir = rekap?.optInt(
                "total_hari_hadir", 0
            ) ?: 0

            totalMasuk = rekap?.optInt(
                "total_masuk", 0
            ) ?: 0

            totalPulang = rekap?.optInt(
                "total_pulang", 0
            ) ?: 0

            totalKegiatan = rekap?.optInt(
                "total_kegiatan", 0
            ) ?: 0

            periode = response.optString("periode", "")

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Gagal mengambil data rekap kehadiran."

        } finally {

            loading = false
        }
    }

    // =====================================================
    // DATA STATISTIK
    // =====================================================

    val statistik = listOf(
        RekapStatistik(
            title = "Hari Hadir",
            value = "$totalHariHadir Hari",
            icon = Icons.Default.CheckCircle
        ),
        RekapStatistik(
            title = "Absen Masuk",
            value = "$totalMasuk Kali",
            icon = Icons.Default.Event
        ),
        RekapStatistik(
            title = "Absen Pulang",
            value = "$totalPulang Kali",
            icon = Icons.Default.Schedule
        ),
        RekapStatistik(
            title = "Kegiatan",
            value = "$totalKegiatan Kali",
            icon = Icons.Default.Groups
        )
    )

    // =====================================================
    // TAMPILAN UTAMA
    // =====================================================

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {

                        Text(
                            text = "Rekap Kehadiran",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Ringkasan kehadiran pegawai",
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
            // HEADER REKAP
            // =================================================

            item {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.primary
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {

                        Row(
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
                                    text = "Rekap Kehadiran",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimary
                                )

                                Text(
                                    text = rekapFormatPeriode(periode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Text(
                            text = if (loading) "-" else "$totalHariHadir",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimary
                        )

                        Text(
                            text = "Total Hari Hadir",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.9f
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Jumlah hari kehadiran yang tercatat pada periode ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.85f
                            )
                        )
                    }
                }
            }

            // =================================================
            // JUDUL STATISTIK
            // =================================================

            item {

                Column {

                    Text(
                        text = "Statistik Kehadiran",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "Ringkasan absensi selama periode berjalan",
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
                            .padding(vertical = 30.dp),
                        contentAlignment = Alignment.Center
                    ) {

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            CircularProgressIndicator()

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Memuat rekap kehadiran...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

            } else if (errorMessage != null) {

                // =================================================
                // ERROR
                // =================================================

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.errorContainer
                        )
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                text = "Gagal Memuat Rekap",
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

                                Text("Coba Lagi")
                            }
                        }
                    }
                }

            } else {

                // =================================================
                // KARTU STATISTIK
                // =================================================

                items(
                    items = statistik.chunked(2)
                ) { rowItems ->

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        rowItems.forEach { item ->

                            StatistikRekapCard(
                                statistik = item,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (rowItems.size == 1) {

                            Spacer(
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // =============================================
                // STATUS DATA
                // =============================================

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth(),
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

                            Text(
                                text = "Informasi Rekap",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            StatusRekapRow(
                                label = "Periode",
                                value = rekapFormatPeriode(periode)
                            )

                            StatusRekapRow(
                                label = "Hari hadir",
                                value = "$totalHariHadir hari"
                            )

                            StatusRekapRow(
                                label = "Absensi masuk",
                                value = "$totalMasuk kali"
                            )

                            StatusRekapRow(
                                label = "Absensi pulang",
                                value = "$totalPulang kali"
                            )

                            StatusRekapRow(
                                label = "Kegiatan",
                                value = "$totalKegiatan kali"
                            )
                        }
                    }
                }
            }

            // =================================================
            // KETERANGAN
            // =================================================

            item {

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceVariant
                ) {

                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {

                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {

                            Text(
                                text = "Keterangan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = "Data rekap dihitung berdasarkan catatan absensi yang tersimpan di database SI Absen pada periode yang dipilih oleh sistem.",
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
// KARTU STATISTIK
// =========================================================

@Composable
private fun StatistikRekapCard(
    statistik: RekapStatistik,
    modifier: Modifier = Modifier
) {

    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = modifier.height(130.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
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
                    imageVector = statistik.icon,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = statistik.title,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = statistik.value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// =========================================================
// BARIS INFORMASI REKAP
// =========================================================

@Composable
private fun StatusRekapRow(
    label: String,
    value: String
) {

    val colorScheme = MaterialTheme.colorScheme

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
            color = colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = colorScheme.primary
        )
    }
}

// =========================================================
// FORMAT PERIODE
// =========================================================

private fun rekapFormatPeriode(periode: String): String {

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
