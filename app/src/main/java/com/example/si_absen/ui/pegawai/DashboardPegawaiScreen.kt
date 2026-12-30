
@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.si_absen.ui.Pegawai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.si_absen.data.SessionManager
import com.example.si_absen.ui.data.AttendanceQueueDbHelper
import com.example.si_absen.ui.data.AttendanceSyncWorker
import com.example.si_absen.ui.navigation.Screen
import com.example.si_absen.ui.theme.BluePrimary
import com.example.si_absen.ui.theme.SuccessColor
import com.example.si_absen.ui.theme.WarningColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

private const val DASHBOARD_URL =
    "http://192.168.1.4/si_absen_api/dashboard_pegawai.php"



private data class DashboardData(
    val nama: String = "",
    val nik: String = "",
    val role: String = "",
    val tanggal: String = "",
    val sudahMasuk: Boolean = false,
    val jamMasuk: String? = null,
    val sudahPulang: Boolean = false,
    val jamPulang: String? = null,
    val totalKegiatanHariIni: Int = 0,
    val periode: String = "",
    val totalHariHadir: Int = 0,
    val totalMasuk: Int = 0,
    val totalPulang: Int = 0,
    val totalKegiatan: Int = 0
)

private data class DashboardResult(
    val success: Boolean,
    val message: String,
    val data: DashboardData? = null
)

@Composable
fun DashboardPegawaiScreen(navController: NavController) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dashboard by remember { mutableStateOf<DashboardData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }
    var jumlahPending by remember { mutableIntStateOf(0) }

    suspend fun muatJumlahPending() {
        val userId = SessionManager.getUserId(context)

        jumlahPending = if (userId.isNotBlank()) {
            withContext(Dispatchers.IO) {
                AttendanceQueueDbHelper(context).use { db ->
                    db.hitungPending(userId)
                }
            }
        } else {
            0
        }
    }

    suspend fun loadDashboard() {
        isLoading = true
        errorMessage = ""

        val token = SessionManager.getToken(context)

        if (token.isBlank()) {
            errorMessage = "Sesi login tidak ditemukan. Silakan login kembali."
            isLoading = false
            return
        }

        val result = getDashboardData(token)

        if (result.success && result.data != null) {
            dashboard = result.data
        } else {
            errorMessage = result.message
        }

        isLoading = false
    }

    LaunchedEffect(Unit) {
        muatJumlahPending()
        loadDashboard()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            PegawaiBottomNavigation(navController)
        }
    ) { padding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            item {
                PegawaiHeader(
                    nama = dashboard?.nama
                        ?: SessionManager.getNama(context).ifBlank { "Pengguna" },
                    tanggal = dashboard?.tanggal.orEmpty(),
                    onNotification = {
                        navController.navigate(Screen.Notifikasi.route)
                    },
                    onProfile = {
                        navController.navigate(Screen.Profil.route)
                    }
                )
            }

            if (jumlahPending > 0) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = WarningColor.copy(alpha = 0.12f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = WarningColor,
                                modifier = Modifier.size(30.dp)
                            )

                            Spacer(Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    "$jumlahPending presensi menunggu sinkronisasi",
                                    fontWeight = FontWeight.Bold,
                                    color = WarningColor
                                )

                                Text(
                                    "Data tersimpan di perangkat dan akan dikirim saat internet tersedia.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = {
                                    AttendanceSyncWorker.jadwalkan(context)
                                    scope.launch {
                                        muatJumlahPending()
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Sync,
                                    contentDescription = "Sinkronkan",
                                    tint = WarningColor
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading && dashboard == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = BluePrimary)
                    }
                }
            }

            if (errorMessage.isNotBlank()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "Dashboard belum dapat dimuat",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(Modifier.height(4.dp))

                            Text(
                                errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall
                            )

                            TextButton(
                                onClick = {
                                    scope.launch {
                                        loadDashboard()
                                        muatJumlahPending()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Refresh, null)
                                Spacer(Modifier.width(5.dp))
                                Text("Coba lagi")
                            }
                        }
                    }
                }
            }

            dashboard?.let { data ->

                item {
                    AttendanceCard(
                        data = data,
                        onMasuk = {
                            navController.navigate(Screen.AbsenMasuk.route)
                        },
                        onPulang = {
                            navController.navigate(Screen.AbsenPulang.route)
                        },
                        onKegiatan = {
                            navController.navigate(Screen.AbsenKegiatan.route)
                        }
                    )
                }

                item {
                    SectionHeader(
                        "Ringkasan Kehadiran",
                        formatPeriode(data.periode)
                    )

                    SummaryCard(data) {
                        navController.navigate(Screen.RekapKehadiran.route)
                    }
                }

                item {
                    SectionHeader(
                        "Menu Pegawai",
                        "Fitur pendukung aktivitas kerja"
                    )
                }

                item {
                    MenuCard(
                        Icons.Default.CalendarMonth,
                        "Jadwal Kerja",
                        "Lihat jadwal dan jam kerja"
                    ) {
                        navController.navigate(Screen.JadwalKerja.route)
                    }
                }

                item {
                    MenuCard(
                        Icons.Default.EventNote,
                        "Riwayat Kegiatan",
                        "Kegiatan yang telah dilaporkan"
                    ) {
                        navController.navigate(Screen.RiwayatKegiatan.route)
                    }
                }

                item {
                    MenuCard(
                        Icons.Default.MenuBook,
                        "Panduan Penggunaan",
                        "Petunjuk penggunaan aplikasi"
                    ) {
                        navController.navigate(Screen.Panduan.route)
                    }
                }

                item {
                    MenuCard(
                        Icons.Default.Info,
                        "Tentang Aplikasi",
                        "Informasi SI ABSEN"
                    ) {
                        navController.navigate(Screen.Tentang.route)
                    }
                }

                item {
                    TextButton(
                        onClick = {
                            scope.launch {
                                loadDashboard()
                                muatJumlahPending()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, null)
                        }

                        Spacer(Modifier.width(7.dp))
                        Text("Perbarui Dashboard")
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "SI ABSEN",
                        color = BluePrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )

                    Text(
                        "Kalurahan Purwobinangun",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

// ======================================================
// API DASHBOARD
// ======================================================

private suspend fun getDashboardData(token: String): DashboardResult =
    withContext(Dispatchers.IO) {

        var connection: HttpURLConnection? = null

        try {
            connection = (URL(DASHBOARD_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }

            val code = connection.responseCode

            val response = if (code in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }

            if (response.isBlank()) {
                return@withContext DashboardResult(
                    false,
                    "Server tidak memberikan respons."
                )
            }

            val json = JSONObject(response)

            if (!json.optBoolean("success", false)) {
                return@withContext DashboardResult(
                    false,
                    json.optString("message", "Gagal mengambil dashboard.")
                )
            }

            val data = json.optJSONObject("data")
                ?: return@withContext DashboardResult(
                    false,
                    "Format data dashboard tidak sesuai."
                )

            val pengguna = data.optJSONObject("pengguna") ?: JSONObject()
            val absensi = data.optJSONObject("absensi_hari_ini") ?: JSONObject()
            val rekap = data.optJSONObject("rekap_bulanan") ?: JSONObject()

            val result = DashboardData(
                nama = pengguna.optString("nama_lengkap", ""),
                nik = pengguna.optString("nik", ""),
                role = pengguna.optString("role", ""),
                tanggal = data.optString("tanggal_hari_ini", ""),
                sudahMasuk = absensi.optBoolean("sudah_masuk", false),
                jamMasuk = absensi.optString("jam_masuk")
                    .takeUnless { it.isBlank() || it == "null" },
                sudahPulang = absensi.optBoolean("sudah_pulang", false),
                jamPulang = absensi.optString("jam_pulang")
                    .takeUnless { it.isBlank() || it == "null" },
                totalKegiatanHariIni = absensi.optInt("total_kegiatan", 0),
                periode = rekap.optString("periode", ""),
                totalHariHadir = rekap.optInt("total_hari_hadir", 0),
                totalMasuk = rekap.optInt("total_masuk", 0),
                totalPulang = rekap.optInt("total_pulang", 0),
                totalKegiatan = rekap.optInt("total_kegiatan", 0)
            )

            DashboardResult(true, "Berhasil mengambil dashboard.", result)

        } catch (e: Exception) {
            DashboardResult(
                false,
                e.message ?: "Tidak dapat terhubung ke server."
            )
        } finally {
            connection?.disconnect()
        }
    }

// ======================================================
// HEADER
// ======================================================

@Composable
private fun PegawaiHeader(
    nama: String,
    tanggal: String,
    onNotification: () -> Unit,
    onProfile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    bottomStart = 24.dp,
                    bottomEnd = 24.dp
                )
            )
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "SI ABSEN",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )

                Text(
                    "Kalurahan Purwobinangun",
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            HeaderButton(Icons.Default.Notifications, onNotification)
            Spacer(Modifier.width(9.dp))
            HeaderButton(Icons.Default.Person, onProfile)
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "Selamat datang,",
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium
        )

        Text(
            nama.ifBlank { "Pengguna" },
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineSmall
        )

        if (tanggal.isNotBlank()) {
            Spacer(Modifier.height(5.dp))

            Text(
                formatTanggal(tanggal),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun HeaderButton(
    icon: ImageVector,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary)
    }
}

// ======================================================
// ABSENSI HARI INI
// ======================================================

@Composable
private fun AttendanceCard(
    data: DashboardData,
    onMasuk: () -> Unit,
    onPulang: () -> Unit,
    onKegiatan: () -> Unit
) {
    val status = when {
        data.sudahMasuk && data.sudahPulang -> "Presensi hari ini lengkap"
        data.sudahMasuk -> "Sudah melakukan absen masuk"
        else -> "Belum melakukan absen masuk"
    }

    val statusColor = if (data.sudahMasuk) SuccessColor else WarningColor

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Absensi Hari Ini",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        status,
                        color = statusColor,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        if (data.sudahMasuk) "HADIR" else "BELUM",
                        modifier = Modifier.padding(
                            horizontal = 11.dp,
                            vertical = 7.dp
                        ),
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                AttendanceAction(
                    Modifier.weight(1f),
                    Icons.Default.Login,
                    "Masuk",
                    formatJam(data.jamMasuk),
                    data.sudahMasuk,
                    onMasuk
                )

                AttendanceAction(
                    Modifier.weight(1f),
                    Icons.Default.Logout,
                    "Pulang",
                    formatJam(data.jamPulang),
                    data.sudahPulang,
                    onPulang
                )

                AttendanceAction(
                    Modifier.weight(1f),
                    Icons.Default.Event,
                    "Kegiatan",
                    if (data.totalKegiatanHariIni > 0) {
                        "${data.totalKegiatanHariIni} kegiatan"
                    } else {
                        "Belum"
                    },
                    data.totalKegiatanHariIni > 0,
                    onKegiatan
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    null,
                    tint = BluePrimary
                )

                Spacer(Modifier.width(8.dp))

                Column {
                    Text(
                        "Presensi menggunakan GPS",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium
                    )

                    Text(
                        "Aktifkan lokasi perangkat saat melakukan presensi",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceAction(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    completed: Boolean,
    onClick: () -> Unit
) {
    val background = if (completed) {
        SuccessColor.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(background)
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            null,
            tint = if (completed) SuccessColor else BluePrimary,
            modifier = Modifier.size(21.dp)
        )

        Spacer(Modifier.height(5.dp))

        Text(
            title,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium
        )

        Text(
            value,
            color = if (completed) SuccessColor else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

// ======================================================
// RINGKASAN KEHADIRAN
// ======================================================

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            title,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun SummaryCard(
    data: DashboardData,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        formatPeriode(data.periode),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )

                    Text(
                        "Rekap kehadiran bulanan",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Text(
                    "Lihat rekap",
                    color = BluePrimary,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelSmall
                )

                Icon(
                    Icons.Default.ChevronRight,
                    null,
                    tint = BluePrimary
                )
            }

            Spacer(Modifier.height(13.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                SummaryValue(
                    Modifier.weight(1f),
                    "Hadir",
                    data.totalHariHadir,
                    Icons.Default.CheckCircle
                )

                SummaryValue(
                    Modifier.weight(1f),
                    "Masuk",
                    data.totalMasuk,
                    Icons.Default.Login
                )

                SummaryValue(
                    Modifier.weight(1f),
                    "Pulang",
                    data.totalPulang,
                    Icons.Default.Logout
                )

                SummaryValue(
                    Modifier.weight(1f),
                    "Kegiatan",
                    data.totalKegiatan,
                    Icons.Default.Event
                )
            }
        }
    }
}

@Composable
private fun SummaryValue(
    modifier: Modifier,
    title: String,
    value: Int,
    icon: ImageVector
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            null,
            tint = BluePrimary,
            modifier = Modifier.size(19.dp)
        )

        Spacer(Modifier.height(4.dp))

        Text(
            value.toString(),
            fontWeight = FontWeight.Bold
        )

        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

// ======================================================
// MENU PEGAWAI
// ======================================================

@Composable
private fun MenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(15.dp)
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = BluePrimary)
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Icon(
                Icons.Default.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ======================================================
// NAVIGASI BAWAH
// ======================================================

@Composable
private fun PegawaiBottomNavigation(navController: NavController) {
    NavigationBar {
        NavigationBarItem(
            selected = true,
            onClick = {},
            icon = { Icon(Icons.Default.Home, "Beranda") },
            label = { Text("Beranda") }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.RiwayatAbsensi.route)
            },
            icon = { Icon(Icons.Default.Assessment, "Riwayat") },
            label = { Text("Riwayat") }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.Notifikasi.route)
            },
            icon = { Icon(Icons.Default.Notifications, "Notifikasi") },
            label = { Text("Notifikasi") }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.PengaturanAkun.route)
            },
            icon = { Icon(Icons.Default.MoreHoriz, "Lainnya") },
            label = { Text("Lainnya") }
        )
    }
}

// ======================================================
// FORMAT TANGGAL DAN WAKTU
// ======================================================

private fun formatTanggal(tanggal: String): String {
    return try {
        val input = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val output = SimpleDateFormat(
            "EEEE, d MMMM yyyy",
            Locale("id", "ID")
        )

        output.format(input.parse(tanggal) ?: return tanggal)
    } catch (e: Exception) {
        tanggal
    }
}

private fun formatJam(jam: String?): String {
    if (jam.isNullOrBlank()) return "Belum"

    return try {
        if (jam.length >= 16) jam.substring(11, 16) else jam.take(5)
    } catch (e: Exception) {
        jam
    }
}

private fun formatPeriode(periode: String): String {
    if (periode.isBlank()) return "Bulan ini"

    return try {
        val input = SimpleDateFormat("yyyy-MM", Locale.US)
        val output = SimpleDateFormat("MMMM yyyy", Locale("id", "ID"))

        output.format(input.parse(periode) ?: return periode)
    } catch (e: Exception) {
        periode
    }
}

