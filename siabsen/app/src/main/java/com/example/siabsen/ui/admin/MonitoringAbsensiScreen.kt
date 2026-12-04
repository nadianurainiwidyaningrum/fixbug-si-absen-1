package com.example.siabsen.ui.admin



import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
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
import com.example.siabsen.ui.data.ApiService
import com.example.siabsen.ui.data.MonitoringAbsensiApi
import com.example.siabsen.ui.data.MonitoringAbsensiResponse
import com.example.siabsen.ui.data.RiwayatMonitoringAbsensiApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// =====================================================
// HALAMAN MONITORING ABSENSI ADMIN
// =====================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitoringAbsensiScreen() {

    val context = LocalContext.current

    var search by remember {
        mutableStateOf("")
    }

    var selectedMonth by remember {
        mutableStateOf(
            SimpleDateFormat("yyyy-MM", Locale.US).format(
                Calendar.getInstance().time
            )
        )
    }

    var monitoringData by remember {
        mutableStateOf<MonitoringAbsensiResponse?>(null)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var refreshKey by remember {
        mutableIntStateOf(0)
    }

    // =================================================
    // MENGAMBIL DATA MONITORING
    // =================================================

    LaunchedEffect(search, selectedMonth, refreshKey) {

        if (search.isNotBlank()) {
            delay(350)
        }

        isLoading = true
        errorMessage = ""

        try {
            monitoringData = ApiService.getMonitoringAbsensi(
                context = context,
                bulan = selectedMonth,
                search = search.trim()
            )
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Terjadi kesalahan saat mengambil data monitoring."
        } finally {
            isLoading = false
        }
    }

    val ringkasan = monitoringData?.ringkasan

    val daftarMonitoring = monitoringData?.monitoring
        ?: emptyList()

    val jumlahDitemukan = monitoringData?.jumlahDitemukan ?: 0

    val labelBulan = monitoringData?.labelBulan
        ?: formatBulanMonitoring(selectedMonth)

    // =================================================
    // MENGUBAH BULAN
    // =================================================

    fun ubahBulan(arah: Int) {
        val calendar = Calendar.getInstance()

        try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(selectedMonth)

            if (date != null) {
                calendar.time = date
            }
        } catch (_: Exception) {
            // Menggunakan bulan sekarang jika format gagal.
        }

        calendar.add(Calendar.MONTH, arah)

        selectedMonth = SimpleDateFormat(
            "yyyy-MM",
            Locale.US
        ).format(calendar.time)
    }

    // =================================================
    // TAMPILAN UTAMA
    // =================================================

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Monitoring Absensi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Rekap kehadiran Pegawai dan Dukuh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            refreshKey++
                        }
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
                .padding(paddingValues),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // =============================================
            // HEADER MONITORING BULANAN
            // =============================================

            item {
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
                            .padding(18.dp)
                    ) {

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        MaterialTheme.colorScheme.onPrimary.copy(
                                            alpha = 0.15f
                                        ),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Rekap Absensi Bulanan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )

                                Text(
                                    text = labelBulan,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )
                            }

                            Text(
                                text = "${ringkasan?.totalPengguna ?: 0}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    ubahBulan(-1)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Bulan Sebelumnya")
                            }

                            OutlinedButton(
                                onClick = {
                                    ubahBulan(1)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Berikutnya")
                            }
                        }
                    }
                }
            }

            // =============================================
            // RINGKASAN ABSENSI
            // =============================================

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AbsensiSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Hadir",
                        value = "${ringkasan?.hadir ?: 0}",
                        icon = Icons.Default.CheckCircle
                    )

                    AbsensiSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Pegawai",
                        value = "${ringkasan?.totalPegawai ?: 0}",
                        icon = Icons.Default.Groups
                    )

                    AbsensiSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Belum",
                        value = "${ringkasan?.belumHadir ?: 0}",
                        icon = Icons.Default.Schedule
                    )
                }
            }

            // =============================================
            // INFORMASI JUMLAH DUKUH
            // =============================================

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = "Total Dukuh",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        Text(
                            text = "${ringkasan?.totalDukuh ?: 0}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // =============================================
            // PENCARIAN
            // =============================================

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
                            contentDescription = "Cari"
                        )
                    },
                    placeholder = {
                        Text("Cari nama, NIK, jabatan, atau wilayah...")
                    },
                    label = {
                        Text("Pencarian")
                    },
                    trailingIcon = {
                        if (search.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    search = ""
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SearchOff,
                                    contentDescription = "Hapus pencarian"
                                )
                            }
                        }
                    }
                )
            }

            // =============================================
            // JUDUL DAFTAR
            // =============================================

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Data Absensi Bulanan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Rekap aktivitas setiap Pegawai dan Dukuh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "$jumlahDitemukan data",
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 6.dp
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // =============================================
            // LOADING
            // =============================================

            if (isLoading && monitoringData == null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 35.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Mengambil data monitoring...")
                    }
                }

                // =============================================
                // ERROR
                // =============================================

            } else if (errorMessage.isNotBlank() && monitoringData == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(38.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Gagal Memuat Data",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(14.dp))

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

                // =============================================
                // DATA KOSONG
                // =============================================

            } else if (!isLoading && daftarMonitoring.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                modifier = Modifier.size(46.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Data tidak ditemukan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Coba gunakan kata kunci pencarian lain.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // =============================================
                // DAFTAR MONITORING
                // =============================================

            } else {
                items(
                    items = daftarMonitoring,
                    key = { it.userId }
                ) { item ->
                    AbsensiCardApi(item = item)
                }
            }

            // =============================================
            // INDIKATOR REFRESH
            // =============================================

            if (isLoading && monitoringData != null) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (errorMessage.isNotBlank() && monitoringData != null) {
                item {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

// =====================================================
// KARTU RINGKASAN ABSENSI
// =====================================================

@Composable
private fun AbsensiSummaryCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.height(9.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// =====================================================
// KARTU DATA ABSENSI BULANAN
// =====================================================

@Composable
private fun AbsensiCardApi(
    item: MonitoringAbsensiApi
) {

    var expanded by remember(item.userId) {
        mutableStateOf(false)
    }

    val initials = item.namaLengkap
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull {
            it.firstOrNull()?.uppercase()
        }
        .joinToString("")
        .ifBlank {
            "?"
        }

    val statusContainerColor = when (item.statusAbsensi) {
        "Hadir" -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val statusContentColor = when (item.statusAbsensi) {
        "Hadir" -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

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
                        text = initials,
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = item.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (item.nik.isNotBlank()) {
                        Text(
                            text = "NIK: ${item.nik}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = statusContainerColor
                ) {
                    Text(
                        text = item.statusAbsensi.ifBlank {
                            "Belum Hadir"
                        },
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

            Text(
                text = "Jabatan: ${item.jabatan.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (item.wilayah.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Wilayah: ${item.wilayah}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // JUMLAH ABSENSI

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AbsensiCountItem(
                    modifier = Modifier.weight(1f),
                    title = "Hari Hadir",
                    value = item.jumlahHariHadir.toString()
                )

                AbsensiCountItem(
                    modifier = Modifier.weight(1f),
                    title = "Pulang",
                    value = item.jumlahPulang.toString()
                )

                AbsensiCountItem(
                    modifier = Modifier.weight(1f),
                    title = "Kegiatan",
                    value = item.jumlahKegiatan.toString()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // JAM MASUK DAN PULANG

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AbsensiTimeItem(
                    modifier = Modifier.weight(1f),
                    title = "Masuk Terakhir",
                    value = item.jamMasuk
                )

                AbsensiTimeItem(
                    modifier = Modifier.weight(1f),
                    title = "Pulang Terakhir",
                    value = item.jamPulang
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // KEGIATAN TERAKHIR

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Column {
                        Text(
                            text = "Kegiatan Terakhir",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = item.jamKegiatanTerakhir.ifBlank {
                                "Belum ada kegiatan"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (item.statusVerifikasiMasuk.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Verifikasi Masuk: ${item.statusVerifikasiMasuk}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // TOMBOL BUKA/TUTUP RIWAYAT

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        expanded = !expanded
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.width(9.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Riwayat Transaksi Absensi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${item.riwayatAbsensi.size} transaksi pada bulan ini",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = if (expanded) {
                        Icons.Default.ExpandLess
                    } else {
                        Icons.Default.ExpandMore
                    },
                    contentDescription = if (expanded) {
                        "Tutup riwayat"
                    } else {
                        "Buka riwayat"
                    },
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // DETAIL TRANSAKSI

            if (expanded) {

                Spacer(modifier = Modifier.height(8.dp))

                if (item.riwayatAbsensi.isEmpty()) {
                    Text(
                        text = "Belum ada riwayat transaksi absensi pada bulan ini.",
                        modifier = Modifier.padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    item.riwayatAbsensi.forEach { riwayat ->
                        RiwayatAbsensiCard(
                            riwayat = riwayat
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

// =====================================================
// KARTU DETAIL SATU TRANSAKSI ABSENSI
// =====================================================

@Composable
private fun RiwayatAbsensiCard(
    riwayat: RiwayatMonitoringAbsensiApi
) {

    val jenis = riwayat.jenisAbsensi
        .replaceFirstChar {
            it.uppercase()
        }

    val jenisColor = when (riwayat.jenisAbsensi.lowercase()) {
        "masuk" -> MaterialTheme.colorScheme.primaryContainer
        "pulang" -> MaterialTheme.colorScheme.secondaryContainer
        "kegiatan" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val jenisTextColor = when (riwayat.jenisAbsensi.lowercase()) {
        "masuk" -> MaterialTheme.colorScheme.onPrimaryContainer
        "pulang" -> MaterialTheme.colorScheme.onSecondaryContainer
        "kegiatan" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val latitude = riwayat.latitude.toDoubleOrNull()
    val longitude = riwayat.longitude.toDoubleOrNull()

    val lokasiValid = latitude != null &&
            longitude != null &&
            latitude in -90.0..90.0 &&
            longitude in -180.0..180.0

    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = 0.45f
            )
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp)
        ) {

            // JENIS DAN WAKTU ABSENSI

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = jenisColor
                ) {
                    Text(
                        text = jenis,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 6.dp
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = jenisTextColor
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = riwayat.waktuAbsensi.ifBlank { "-" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.width(7.dp))

                Text(
                    text = formatTanggalMonitoring(riwayat.tanggal),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // DETAIL KEGIATAN

            if (riwayat.jenisAbsensi.equals("kegiatan", ignoreCase = true)) {

                Spacer(modifier = Modifier.height(12.dp))

                if (riwayat.kategoriKegiatan.isNotBlank()) {
                    Text(
                        text = "Kategori: ${riwayat.kategoriKegiatan.replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val namaKegiatan = ambilInfoKegiatan(
                    riwayat.keterangan,
                    "Nama kegiatan"
                )

                val keteranganKegiatan = ambilInfoKegiatan(
                    riwayat.keterangan,
                    "Keterangan"
                )

                if (!namaKegiatan.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = "Nama kegiatan: $namaKegiatan",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (!keteranganKegiatan.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = "Keterangan: $keteranganKegiatan",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (
                    riwayat.keterangan.isNotBlank() &&
                    namaKegiatan.isNullOrBlank()
                ) {
                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = "Keterangan: ${riwayat.keterangan}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

            } else if (riwayat.keterangan.isNotBlank()) {

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Keterangan: ${riwayat.keterangan}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // FOTO BUKTI ABSENSI

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.width(7.dp))

                Text(
                    text = "Foto Bukti Absensi",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (riwayat.fotoPath.isNotBlank()) {
                FotoBuktiAbsensi(
                    fotoPath = riwayat.fotoPath
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(105.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Foto bukti belum tersedia",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(13.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(11.dp))

            // INFORMASI LOKASI

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.width(7.dp))

                Text(
                    text = "Informasi Lokasi",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(9.dp))

            if (lokasiValid) {

                Text(
                    text = "Latitude: $latitude",
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Longitude: $longitude",
                    style = MaterialTheme.typography.bodySmall
                )

                if (riwayat.akurasiLokasi.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Akurasi GPS: ${riwayat.akurasiLokasi} meter",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                val jarak = riwayat.jarakMeter.toDoubleOrNull()

                if (jarak != null) {
                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Jarak dari kantor: ${formatJarakMonitoring(jarak)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(11.dp))

                Button(
                    onClick = {
                        val mapsUrl =
                            "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"

                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(mapsUrl)
                            )

                            context.startActivity(intent)
                        } catch (_: Exception) {
                            // Tidak melakukan apa-apa jika aplikasi Maps tidak tersedia.
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text("Lihat Lokasi di Google Maps")
                }

            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = "Lokasi belum tersedia untuk transaksi ini.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // STATUS VERIFIKASI

            if (riwayat.statusVerifikasi.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Spacer(modifier = Modifier.height(9.dp))

                Text(
                    text = "Status Verifikasi: ${riwayat.statusVerifikasi}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (riwayat.catatanAdmin.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = "Catatan Admin: ${riwayat.catatanAdmin}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// =====================================================
// PEMUAT FOTO BUKTI ABSENSI
// =====================================================

@Composable
private fun FotoBuktiAbsensi(
    fotoPath: String
) {

    val fotoUrl = remember(fotoPath) {
        ApiService.getFotoAbsensiUrl(fotoPath)
    }

    var bitmap by remember(fotoUrl) {
        mutableStateOf<Bitmap?>(null)
    }

    var isLoading by remember(fotoUrl) {
        mutableStateOf(true)
    }

    var gagalMemuat by remember(fotoUrl) {
        mutableStateOf(false)
    }

    LaunchedEffect(fotoUrl) {
        isLoading = true
        gagalMemuat = false
        bitmap = null

        try {
            bitmap = withContext(Dispatchers.IO) {
                val connection = URL(fotoUrl)
                    .openConnection()

                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                connection.useCaches = false

                try {
                    connection.getInputStream().use { input ->
                        BitmapFactory.decodeStream(input)
                    }
                } finally {
                    (connection as? java.net.HttpURLConnection)
                        ?.disconnect()
                }
            }

            if (bitmap == null) {
                gagalMemuat = true
            }

        } catch (_: Exception) {
            gagalMemuat = true
        } finally {
            isLoading = false
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        when {
            isLoading -> {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(27.dp),
                            strokeWidth = 2.dp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Memuat foto...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            gagalMemuat || bitmap == null -> {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(7.dp))

                        Text(
                            text = "Foto tidak dapat dimuat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            else -> {
                androidx.compose.foundation.Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Foto bukti absensi",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

// =====================================================
// HELPER MENGAMBIL INFORMASI KEGIATAN DARI KETERANGAN
// =====================================================

private fun ambilInfoKegiatan(
    keterangan: String,
    label: String
): String? {

    if (keterangan.isBlank()) {
        return null
    }

    val pola = Regex(
        "(?i)${Regex.escape(label)}\\s*:\\s*(.*?)(?=\\s*\\|\\s*(?:Nama kegiatan|Keterangan)\\s*:|$)"
    )

    return pola.find(keterangan)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.takeIf { it.isNotBlank() }
}

// =====================================================
// KOMPONEN JUMLAH ABSENSI
// =====================================================

@Composable
private fun AbsensiCountItem(
    modifier: Modifier = Modifier,
    title: String,
    value: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )

            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

// =====================================================
// KOMPONEN JAM ABSENSI
// =====================================================

@Composable
private fun AbsensiTimeItem(
    modifier: Modifier = Modifier,
    title: String,
    value: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(11.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = value.ifBlank {
                    "-"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// =====================================================
// HELPER FORMAT JARAK
// =====================================================

private fun formatJarakMonitoring(
    jarak: Double
): String {
    return if (jarak >= 1000) {
        String.format(Locale.US, "%.2f km", jarak / 1000)
    } else {
        String.format(Locale.US, "%.1f meter", jarak)
    }
}

// =====================================================
// HELPER FORMAT TANGGAL
// =====================================================

private fun formatTanggalMonitoring(
    tanggal: String
): String {

    if (tanggal.isBlank()) {
        return "-"
    }

    return try {
        val parser = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )

        val formatter = SimpleDateFormat(
            "EEEE, dd MMMM yyyy",
            Locale("id", "ID")
        )

        val date = parser.parse(tanggal)

        if (date != null) {
            formatter.format(date)
        } else {
            tanggal
        }

    } catch (_: Exception) {
        tanggal
    }
}

// =====================================================
// HELPER FORMAT BULAN INDONESIA
// =====================================================

private fun formatBulanMonitoring(
    bulan: String
): String {

    if (bulan.isBlank()) {
        return ""
    }

    return try {
        val formatServer = SimpleDateFormat(
            "yyyy-MM",
            Locale.US
        )

        val formatTampilan = SimpleDateFormat(
            "MMMM yyyy",
            Locale("id", "ID")
        )

        val date = formatServer.parse(bulan)

        if (date != null) {
            formatTampilan.format(date)
        } else {
            bulan
        }

    } catch (_: Exception) {
        bulan
    }
}
