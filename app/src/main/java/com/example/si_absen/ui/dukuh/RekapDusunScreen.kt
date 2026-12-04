
package com.example.si_absen.ui.dukuh

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.si_absen.ui.data.RekapDukuhResponse
import com.example.si_absen.ui.data.RekapDukuhService
import com.example.si_absen.ui.data.RiwayatRekapDukuhApi
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RekapItem(
    val title: String,
    val value: String,
    val description: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RekapDusunScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme

    var bulan by remember {
        mutableStateOf(formatBulan(Calendar.getInstance()))
    }

    var dataRekap by remember {
        mutableStateOf<RekapDukuhResponse?>(null)
    }

    var sedangMemuat by remember {
        mutableStateOf(true)
    }

    var pesanError by remember {
        mutableStateOf<String?>(null)
    }

    fun muatRekap() {
        scope.launch {
            sedangMemuat = true
            pesanError = null

            try {
                dataRekap = RekapDukuhService.getRekapDukuh(
                    context = context,
                    bulan = bulan
                )
            } catch (e: Exception) {
                pesanError = e.message
                    ?: "Terjadi kesalahan saat mengambil data rekap."
            } finally {
                sedangMemuat = false
            }
        }
    }

    LaunchedEffect(bulan) {
        muatRekap()
    }

    val ringkasan = dataRekap?.ringkasan
    val riwayat = dataRekap?.riwayat.orEmpty()

    val statistik = listOf(
        RekapItem(
            title = "Hadir",
            value = (ringkasan?.jumlahHariHadir ?: 0).toString(),
            description = "Hari hadir",
            icon = Icons.Default.CheckCircle
        ),
        RekapItem(
            title = "Kegiatan",
            value = (ringkasan?.jumlahKegiatan ?: 0).toString(),
            description = "Catatan kegiatan",
            icon = Icons.Default.Event
        )
    )

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Rekap Kehadiran",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Ringkasan kehadiran wilayah dusun",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // HEADER REKAP
            item(span = { GridItemSpan(maxLineSpan) }) {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.primary
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {

                                Text(
                                    text = "Rekap Bulan ${
                                        ringkasan?.labelBulan ?: bulan
                                    }",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = if (sedangMemuat) {
                                        "..."
                                    } else {
                                        "${ringkasan?.jumlahHariHadir ?: 0}"
                                    },
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimary
                                )

                                Text(
                                    text = "Hari kehadiran tercatat",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )
                            }

                            Surface(
                                modifier = Modifier.size(54.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.onPrimary.copy(
                                    alpha = 0.15f
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "Data berdasarkan catatan absensi pada bulan terpilih.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.85f
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            TextButton(
                                onClick = {
                                    bulan = ubahBulan(bulan, -1)
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = colorScheme.onPrimary
                                )
                            ) {
                                Text("Bulan sebelumnya")
                            }

                            TextButton(
                                onClick = {
                                    bulan = ubahBulan(bulan, 1)
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = colorScheme.onPrimary
                                )
                            ) {
                                Text("Berikutnya")
                            }
                        }
                    }
                }
            }

            // STATUS LOADING
            if (sedangMemuat) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Memuat rekap kehadiran...",
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ERROR
            if (!sedangMemuat && pesanError != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = pesanError ?: "Gagal memuat data.",
                                color = colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Button(
                                onClick = { muatRekap() }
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
            }

            // KONTEN SAAT BERHASIL
            if (!sedangMemuat && pesanError == null && ringkasan != null) {

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Statistik Kehadiran",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(
                            top = 8.dp,
                            bottom = 2.dp
                        )
                    )
                }

                items(
                    items = statistik,
                    key = { it.title }
                ) { item ->
                    RekapStatistikCard(item = item)
                }

                // INFORMASI
                item(span = { GridItemSpan(maxLineSpan) }) {

                    Column {
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Informasi Kehadiran",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = colorScheme.surface
                            ),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {

                                RekapInfoRow(
                                    icon = Icons.Default.CalendarMonth,
                                    label = "Periode",
                                    value = ringkasan.labelBulan
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    color = colorScheme.outlineVariant
                                )

                                RekapInfoRow(
                                    icon = Icons.Default.CheckCircle,
                                    label = "Total Hari Hadir",
                                    value = "${ringkasan.jumlahHariHadir} Hari",
                                    valueColor = colorScheme.primary
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    color = colorScheme.outlineVariant
                                )

                                RekapInfoRow(
                                    icon = Icons.Default.Event,
                                    label = "Total Kegiatan",
                                    value = "${ringkasan.jumlahKegiatan} Kegiatan",
                                    valueColor = colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // RIWAYAT
                item(span = { GridItemSpan(maxLineSpan) }) {

                    Column {
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {

                            Text(
                                text = "Riwayat Bulan Ini",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )

                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${riwayat.size} Data",
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 5.dp
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = colorScheme.surface
                            ),
                            border = CardDefaults.outlinedCardBorder()
                        ) {

                            if (riwayat.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Belum ada riwayat absensi pada periode ini.",
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    riwayat.forEachIndexed { index, item ->
                                        RiwayatRekapRow(
                                            item = item,
                                            isLast = index == riwayat.lastIndex
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // KESIMPULAN
                item(span = { GridItemSpan(maxLineSpan) }) {

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Surface(
                                modifier = Modifier.size(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = colorScheme.primaryContainer
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Assessment,
                                        contentDescription = null,
                                        tint = colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Ringkasan",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface
                                )

                                Spacer(modifier = Modifier.height(3.dp))

                                Text(
                                    text = "Pada ${ringkasan.labelBulan}, tercatat ${ringkasan.jumlahHariHadir} hari kehadiran dan ${ringkasan.jumlahKegiatan} kegiatan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RekapStatistikCard(
    item: RekapItem
) {
    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.primaryContainer
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = item.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary
            )

            Text(
                text = item.description,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RekapInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Surface(
            modifier = Modifier.size(38.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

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
            color = valueColor
        )
    }
}

@Composable
private fun RiwayatRekapRow(
    item: RiwayatRekapDukuhApi,
    isLast: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme

    val detailWaktu = buildList {
        if (item.jamMasuk.isNotBlank()) {
            add("Masuk: ${item.jamMasuk}")
        }

        if (item.jamPulang.isNotBlank()) {
            add("Pulang: ${item.jamPulang}")
        }

        if (item.jumlahKegiatan > 0) {
            add("Kegiatan: ${item.jumlahKegiatan}")
        }
    }.joinToString("  •  ")

    val statusHadir = item.jamMasuk.isNotBlank() ||
            item.status.equals("Hadir", ignoreCase = true)

    Column {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(10.dp),
                color = if (statusHadir) {
                    colorScheme.primaryContainer
                } else {
                    colorScheme.secondaryContainer
                }
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (statusHadir) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.Event
                        },
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = if (statusHadir) {
                            colorScheme.onPrimaryContainer
                        } else {
                            colorScheme.onSecondaryContainer
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = formatTanggalRekap(item.tanggal),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = detailWaktu.ifBlank {
                        "Tidak ada rincian waktu"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            if (item.status.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = if (statusHadir) {
                        colorScheme.primaryContainer
                    } else {
                        colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = item.status,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (statusHadir) {
                            colorScheme.onPrimaryContainer
                        } else {
                            colorScheme.onSecondaryContainer
                        }
                    )
                }
            }
        }

        if (!isLast) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = colorScheme.outlineVariant
            )
        }
    }
}

private fun formatBulan(calendar: Calendar): String {
    return String.format(
        Locale.US,
        "%04d-%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1
    )
}

private fun ubahBulan(
    bulan: String,
    selisih: Int
): String {
    return try {
        val bagian = bulan.split("-")
        val calendar = Calendar.getInstance().apply {
            set(
                bagian[0].toInt(),
                bagian[1].toInt() - 1,
                1
            )
            add(Calendar.MONTH, selisih)
        }
        formatBulan(calendar)
    } catch (_: Exception) {
        bulan
    }
}

private fun formatTanggalRekap(tanggal: String): String {
    return try {
        val input = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )
        val output = SimpleDateFormat(
            "EEEE, dd MMM yyyy",
            Locale("id", "ID")
        )
        val date: Date = input.parse(tanggal)
            ?: return tanggal
        output.format(date)
    } catch (_: Exception) {
        tanggal
    }
}
