
package com.example.si_absen.ui.dukuh

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.*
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
import androidx.navigation.NavController
import com.example.si_absen.data.SessionManager
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.AttendanceQueueDbHelper
import com.example.si_absen.ui.data.AttendanceSyncWorker
import com.example.si_absen.ui.data.DashboardDukuhResponse
import com.example.si_absen.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class MenuDukuh(
    val judul: String,
    val deskripsi: String,
    val ikon: ImageVector,
    val route: String
)

@Composable
fun DashboardDukuhScreen(navController: NavController) {

    val context = LocalContext.current

    var dashboard by remember {
        mutableStateOf<DashboardDukuhResponse?>(null)
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var error by remember {
        mutableStateOf<String?>(null)
    }

    var jumlahNotifikasi by remember {
        mutableIntStateOf(0)
    }

    var jumlahPending by remember {
        mutableIntStateOf(0)
    }

    var jumlahErrorOffline by remember {
        mutableIntStateOf(0)
    }

    var reload by remember {
        mutableIntStateOf(0)
    }

    // Memuat jumlah antrean lokal berdasarkan akun Dukuh.
    suspend fun muatAntreanOffline() {
        val userId = SessionManager.getUserId(context)

        if (userId.isBlank()) {
            jumlahPending = 0
            jumlahErrorOffline = 0
            return
        }

        val hasil = withContext(Dispatchers.IO) {
            AttendanceQueueDbHelper(context).use { db ->
                Pair(
                    db.hitungPending(userId),
                    db.hitungError(userId)
                )
            }
        }

        jumlahPending = hasil.first
        jumlahErrorOffline = hasil.second
    }

    LaunchedEffect(reload) {
        loading = true
        error = null

        // Antrean lokal tetap bisa dibaca tanpa internet.
        try {
            muatAntreanOffline()
        } catch (_: Exception) {
            jumlahPending = 0
            jumlahErrorOffline = 0
        }

        try {
            dashboard = ApiService.getDashboardDukuh(context)
        } catch (e: Exception) {
            error = e.message ?: "Gagal memuat dashboard."
        } finally {
            loading = false
        }

        try {
            jumlahNotifikasi = ApiService.getNotifikasi(context)
                .count { !it.sudahDibaca }
        } catch (_: Exception) {
            jumlahNotifikasi = 0
        }
    }

    val menu = listOf(
        MenuDukuh(
            "Absen Masuk",
            "Presensi masuk harian",
            Icons.Default.Badge,
            Screen.AbsenMasukDukuh.route
        ),
        MenuDukuh(
            "Absen Pulang",
            "Presensi pulang harian",
            Icons.Default.Schedule,
            Screen.AbsenPulangDukuh.route
        ),
        MenuDukuh(
            "Absen Kegiatan",
            "Presensi kegiatan dengan foto dan GPS",
            Icons.AutoMirrored.Filled.EventNote,
            Screen.AbsenKegiatanDukuh.route
        ),
        MenuDukuh(
            "Kegiatan Dusun",
            "Kelola kegiatan dusun",
            Icons.Default.CalendarMonth,
            Screen.KegiatanDusun.route
        ),
        MenuDukuh(
            "Riwayat Kegiatan",
            "Lihat laporan kegiatan",
            Icons.Default.Today,
            Screen.RiwayatKegiatanDusun.route
        ),
        MenuDukuh(
            "Rekap Absensi",
            "Riwayat kehadiran",
            Icons.Default.Assessment,
            Screen.RekapDusun.route
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomNavDukuh(navController)
        }
    ) { padding ->

        when {
            loading && dashboard == null -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Memuat dashboard Dukuh...")
                    }
                }
            }

            dashboard == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (jumlahPending > 0 || jumlahErrorOffline > 0) {
                        OfflineDukuhCard(
                            jumlahPending = jumlahPending,
                            jumlahError = jumlahErrorOffline,
                            onSinkronkan = {
                                AttendanceSyncWorker.jadwalkan(context)
                            }
                        )

                        Spacer(Modifier.height(20.dp))
                    }

                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(42.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "Dashboard belum dapat dimuat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        error ?: "Periksa koneksi internet dan server.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            reload++
                        }
                    ) {
                        Text("Coba Lagi")
                    }
                }
            }

            else -> {
                val data = dashboard!!

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        HeaderDukuh(
                            nama = data.profil.namaLengkap,
                            jabatan = data.profil.jabatan,
                            wilayah = data.profil.wilayah,
                            jumlahNotifikasi = jumlahNotifikasi,
                            onProfil = {
                                navController.navigate(Screen.ProfilDukuh.route)
                            },
                            onNotifikasi = {
                                navController.navigate(Screen.NotifikasiDukuh.route)
                            }
                        )
                    }

                    if (jumlahPending > 0 || jumlahErrorOffline > 0) {
                        item {
                            OfflineDukuhCard(
                                jumlahPending = jumlahPending,
                                jumlahError = jumlahErrorOffline,
                                onSinkronkan = {
                                    AttendanceSyncWorker.jadwalkan(context)
                                }
                            )
                        }
                    }

                    item {
                        PresensiDukuhCard(
                            status = data.absensiHariIni.status,
                            masuk = data.absensiHariIni.jamMasuk ?: "—",
                            pulang = data.absensiHariIni.jamPulang ?: "—",
                            onClick = {
                                navController.navigate(
                                    Screen.AbsenMasukDukuh.route
                                )
                            }
                        )
                    }

                    item {
                        Column(
                            Modifier.padding(horizontal = 16.dp)
                        ) {
                            JudulBagian(
                                judul = "Ringkasan Bulanan",
                                keterangan = data.ringkasan.labelBulan
                            )

                            Spacer(Modifier.height(12.dp))

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(178.dp),
                                userScrollEnabled = false,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    StatDukuh(
                                        "Kehadiran",
                                        "${data.ringkasan.jumlahHariHadir} Hari",
                                        "Bulan ini",
                                        Icons.Default.CheckCircle
                                    )
                                }

                                item {
                                    StatDukuh(
                                        "Kegiatan",
                                        "${data.ringkasan.jumlahKegiatan}",
                                        "Dilaporkan",
                                        Icons.Default.CalendarMonth
                                    )
                                }

                                item {
                                    StatDukuh(
                                        "Wilayah",
                                        data.profil.wilayah.ifBlank {
                                            "Belum diatur"
                                        },
                                        "Wilayah tugas",
                                        Icons.Default.LocationOn
                                    )
                                }

                                item {
                                    StatDukuh(
                                        "Jabatan",
                                        data.profil.jabatan.ifBlank {
                                            "Dukuh"
                                        },
                                        "Jabatan pengguna",
                                        Icons.Default.Badge
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Column(
                            Modifier.padding(horizontal = 16.dp)
                        ) {
                            JudulBagian(
                                judul = "Menu Utama",
                                keterangan = "Pilih layanan yang ingin digunakan"
                            )

                            Spacer(Modifier.height(12.dp))

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(450.dp),
                                userScrollEnabled = false,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(menu) { item ->
                                    MenuCardDukuh(item) {
                                        navController.navigate(item.route)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        InfoDukuhCard(
                            judul = "Wilayah Tugas",
                            isi = data.profil.wilayah.ifBlank {
                                "Belum diatur"
                            },
                            keterangan = "Pastikan kegiatan sesuai wilayah tugas.",
                            ikon = Icons.Default.LocationOn
                        )
                    }

                    item {
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.primaryContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(
                                    Modifier.weight(1f)
                                ) {
                                    Text(
                                        data.profil.namaLengkap.ifBlank {
                                            "Pengguna Dukuh"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        listOf(
                                            data.profil.jabatan,
                                            data.profil.wilayah
                                        )
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                            .ifBlank { "Dukuh" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        navController.navigate(
                                            Screen.ProfilDukuh.route
                                        )
                                    }
                                ) {
                                    Text("Profil")
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            "SI ABSEN • Kalurahan Purwobinangun",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ======================================================
// KARTU STATUS ANTREAN OFFLINE
// ======================================================

@Composable
private fun OfflineDukuhCard(
    jumlahPending: Int,
    jumlahError: Int,
    onSinkronkan: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (jumlahPending > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = Color(0xFFF57C00),
                        modifier = Modifier.size(30.dp)
                    )

                    Spacer(Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "$jumlahPending presensi menunggu sinkronisasi",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100)
                        )

                        Text(
                            "Data tersimpan di perangkat dan akan dikirim saat internet tersedia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = onSinkronkan) {
                        Icon(
                            Icons.Default.Sync,
                            contentDescription = "Sinkronkan presensi",
                            tint = Color(0xFFF57C00)
                        )
                    }
                }
            }

            if (jumlahError > 0) {
                if (jumlahPending > 0) {
                    HorizontalDivider()
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )

                    Spacer(Modifier.width(12.dp))

                    Column {
                        Text(
                            "$jumlahError presensi perlu diperiksa",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )

                        Text(
                            "Ada data yang gagal diproses. Periksa kembali data presensi tersebut.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ======================================================
// HEADER DUKUH
// ======================================================

@Composable
private fun HeaderDukuh(
    nama: String,
    jabatan: String,
    wilayah: String,
    jumlahNotifikasi: Int,
    onProfil: () -> Unit,
    onNotifikasi: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    bottomStart = 28.dp,
                    bottomEnd = 28.dp
                )
            )
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "SI ABSEN",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )

                Text(
                    "Kalurahan Purwobinangun",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                )
            }

            Box {
                IconButton(onClick = onNotifikasi) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = "Notifikasi",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }

                if (jumlahNotifikasi > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (jumlahNotifikasi > 99) {
                                "99+"
                            } else {
                                jumlahNotifikasi.toString()
                            },
                            color = MaterialTheme.colorScheme.onError,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            IconButton(onClick = onProfil) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = "Profil",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "Selamat datang 👋",
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(4.dp))

        Text(
            nama.ifBlank { "Pengguna Dukuh" },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary
        )

        Spacer(Modifier.height(8.dp))

        Surface(
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
            shape = RoundedCornerShape(50.dp)
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(Modifier.width(6.dp))

                Text(
                    listOf(jabatan, wilayah)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                        .ifBlank { "Dukuh" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

// ======================================================
// PRESENSI DUKUH
// ======================================================

@Composable
private fun PresensiDukuhCard(
    status: String,
    masuk: String,
    pulang: String,
    onClick: () -> Unit
) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.FactCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        "Presensi Hari Ini",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        status,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = if (status.equals("Hadir", true)) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        if (status.equals("Hadir", true)) {
                            "Sudah absen"
                        } else {
                            "Belum absen"
                        },
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 7.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WaktuCard(
                    Modifier.weight(1f),
                    "Jam Masuk",
                    masuk,
                    Icons.Default.Login
                )

                WaktuCard(
                    Modifier.weight(1f),
                    "Jam Pulang",
                    pulang,
                    Icons.Default.Logout
                )
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Lihat Presensi")
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun WaktuCard(
    modifier: Modifier,
    judul: String,
    waktu: String,
    ikon: ImageVector
) {
    Surface(
        modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                ikon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )

            Spacer(Modifier.width(9.dp))

            Column {
                Text(
                    judul,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    waktu,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ======================================================
// JUDUL BAGIAN
// ======================================================

@Composable
private fun JudulBagian(
    judul: String,
    keterangan: String
) {
    Column {
        Text(
            judul,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            keterangan,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ======================================================
// STATISTIK DUKUH
// ======================================================

@Composable
private fun StatDukuh(
    judul: String,
    nilai: String,
    keterangan: String,
    ikon: ImageVector
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    ikon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(10.dp))

            Column {
                Text(
                    judul,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    nilai,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )

                Text(
                    keterangan,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ======================================================
// MENU CARD DUKUH
// ======================================================

@Composable
private fun MenuCardDukuh(
    item: MenuDukuh,
    onClick: () -> Unit
) {
    Card(
        Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    item.ikon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(23.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                item.judul,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall
            )

            Spacer(Modifier.height(3.dp))

            Text(
                item.deskripsi,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ======================================================
// INFORMASI WILAYAH DUKUH
// ======================================================

@Composable
private fun InfoDukuhCard(
    judul: String,
    isi: String,
    keterangan: String,
    ikon: ImageVector
) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    ikon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.width(12.dp))

            Column {
                Text(
                    judul,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                Text(
                    isi,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                Text(
                    keterangan,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                        alpha = 0.8f
                    )
                )
            }
        }
    }
}

// ======================================================
// NAVIGASI BAWAH DUKUH
// ======================================================

@Composable
private fun BottomNavDukuh(navController: NavController) {
    NavigationBar(
        modifier = Modifier.navigationBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        NavigationBarItem(
            selected = true,
            onClick = {},
            icon = {
                Icon(Icons.Default.Home, contentDescription = null)
            },
            label = {
                Text("Beranda")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.AbsenMasukDukuh.route)
            },
            icon = {
                Icon(Icons.Default.Badge, contentDescription = null)
            },
            label = {
                Text("Absensi")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.KegiatanDusun.route)
            },
            icon = {
                Icon(Icons.Default.CalendarMonth, contentDescription = null)
            },
            label = {
                Text("Kegiatan")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.RekapDusun.route)
            },
            icon = {
                Icon(Icons.Default.Assessment, contentDescription = null)
            },
            label = {
                Text("Riwayat")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.PengaturanAkunDukuh.route)
            },
            icon = {
                Icon(Icons.Default.MoreHoriz, contentDescription = null)
            },
            label = {
                Text("Lainnya")
            }
        )
    }
}
