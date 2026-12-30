package com.example.siabsen.ui.Pegawai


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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.siabsen.ui.data.SessionManager
import com.example.siabsen.ui.navigation.Screen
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
fun DashboardPegawaiScreen(
    navController: NavController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dashboard by remember {
        mutableStateOf<DashboardData?>(null)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    suspend fun loadDashboard() {
        isLoading = true
        errorMessage = ""

        val token = SessionManager.getToken(context)

        if (token.isBlank()) {
            errorMessage =
                "Sesi login tidak ditemukan. Silakan login kembali."
            isLoading = false
            return
        }

        val result = getDashboardData(token)

        if (result.success && result.data != null) {
            dashboard = result.data
            errorMessage = ""
        } else {
            errorMessage = result.message
        }

        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadDashboard()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            PegawaiBottomNavigation(navController)
        }
    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            item {
                PegawaiHeader(
                    name = dashboard?.nama
                        ?: SessionManager.getNama(context).ifBlank {
                            "Pengguna"
                        },
                    nik = dashboard?.nik
                        ?: SessionManager.getNik(context),
                    role = dashboard?.role
                        ?: SessionManager.getRole(context),
                    tanggal = dashboard?.tanggal.orEmpty(),
                    onNotificationClick = {
                        navController.navigate(Screen.Notifikasi.route)
                    },
                    onProfileClick = {
                        navController.navigate(Screen.Profil.route)
                    }
                )
            }

            if (isLoading && dashboard == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Memuat data dashboard...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (errorMessage.isNotBlank()) {
                item {
                    ErrorDashboardCard(
                        message = errorMessage,
                        onRetry = {
                            scope.launch {
                                loadDashboard()
                            }
                        }
                    )
                }
            }

            if (dashboard != null) {

                item {
                    SectionTitle(
                        title = "Absensi Hari Ini",
                        description = "Pantau status kehadiranmu hari ini."
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    AttendanceReminderCard(
                        data = dashboard!!,
                        onAbsenMasuk = {
                            navController.navigate(Screen.AbsenMasuk.route)
                        },
                        onAbsenPulang = {
                            navController.navigate(Screen.AbsenPulang.route)
                        },
                        onAbsenKegiatan = {
                            navController.navigate(Screen.AbsenKegiatan.route)
                        }
                    )
                }

                item {
                    SectionTitle(
                        title = "Jadwal Hari Ini",
                        description = "Informasi jadwal kerja pegawai."
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    ScheduleReminderCard(
                        onClick = {
                            navController.navigate(Screen.JadwalKerja.route)
                        }
                    )
                }

                item {
                    SectionTitle(
                        title = "Ringkasan Kehadiran",
                        description = "Rekap kehadiran bulan ini."
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    AttendanceSummaryCard(
                        data = dashboard!!,
                        onClick = {
                            navController.navigate(
                                Screen.RekapKehadiran.route
                            )
                        }
                    )
                }

                item {
                    RiwayatKegiatanMenuCard(
                        onClick = {
                            navController.navigate(
                                Screen.RiwayatKegiatan.route
                            )
                        }
                    )
                }

                item {
                    InformasiAplikasiMenuCard(
                        onPanduanClick = {
                            navController.navigate(Screen.Panduan.route)
                        },
                        onTentangClick = {
                            navController.navigate(Screen.Tentang.route)
                        }
                    )
                }

                item {
                    SystemStatusCard(
                        onLocationClick = {
                            navController.navigate(
                                Screen.LokasiAbsensi.route
                            )
                        }
                    )
                }

                item {
                    TextButton(
                        onClick = {
                            scope.launch {
                                loadDashboard()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (isLoading) {
                                "Memperbarui..."
                            } else {
                                "Perbarui data dashboard"
                            }
                        )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "SI ABSEN",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Kalurahan Purwobinangun",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// =============================================================
// REQUEST DASHBOARD API
// =============================================================

private suspend fun getDashboardData(
    token: String
): DashboardResult = withContext(Dispatchers.IO) {

    var connection: HttpURLConnection? = null

    try {
        connection =
            (URL(DASHBOARD_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }

        val responseCode = connection.responseCode

        val responseText = if (responseCode in 200..299) {
            connection.inputStream.bufferedReader().use {
                it.readText()
            }
        } else {
            connection.errorStream?.bufferedReader()?.use {
                it.readText()
            }.orEmpty()
        }

        if (responseText.isBlank()) {
            return@withContext DashboardResult(
                success = false,
                message = "Server tidak memberikan respons."
            )
        }

        val json = JSONObject(responseText)
        val success = json.optBoolean("success", false)
        val message = json.optString(
            "message",
            "Gagal mengambil data dashboard."
        )

        if (!success) {
            return@withContext DashboardResult(
                success = false,
                message = message
            )
        }

        val data = json.optJSONObject("data")
            ?: return@withContext DashboardResult(
                success = false,
                message = "Format data dashboard tidak sesuai."
            )

        val pengguna = data.optJSONObject("pengguna") ?: JSONObject()
        val absensi = data.optJSONObject("absensi_hari_ini") ?: JSONObject()
        val rekap = data.optJSONObject("rekap_bulanan") ?: JSONObject()

        val dashboardData = DashboardData(
            nama = pengguna.optString("nama_lengkap", ""),
            nik = pengguna.optString("nik", ""),
            role = pengguna.optString("role", ""),
            tanggal = data.optString("tanggal_hari_ini", ""),
            sudahMasuk = absensi.optBoolean("sudah_masuk", false),
            jamMasuk = absensi.optString("jam_masuk")
                .takeUnless { it == "null" || it.isBlank() },
            sudahPulang = absensi.optBoolean("sudah_pulang", false),
            jamPulang = absensi.optString("jam_pulang")
                .takeUnless { it == "null" || it.isBlank() },
            totalKegiatanHariIni = absensi.optInt("total_kegiatan", 0),
            periode = rekap.optString("periode", ""),
            totalHariHadir = rekap.optInt("total_hari_hadir", 0),
            totalMasuk = rekap.optInt("total_masuk", 0),
            totalPulang = rekap.optInt("total_pulang", 0),
            totalKegiatan = rekap.optInt("total_kegiatan", 0)
        )

        DashboardResult(
            success = true,
            message = message,
            data = dashboardData
        )

    } catch (exception: Exception) {
        DashboardResult(
            success = false,
            message = exception.message
                ?: "Tidak dapat terhubung ke server."
        )
    } finally {
        connection?.disconnect()
    }
}

// =============================================================
// FORMAT TANGGAL DAN WAKTU
// =============================================================

private fun formatTanggalIndonesia(tanggal: String): String {
    return try {
        val inputFormat = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )

        val outputFormat = SimpleDateFormat(
            "EEEE, d MMMM yyyy",
            Locale("id", "ID")
        )

        val date = inputFormat.parse(tanggal) ?: return tanggal
        outputFormat.format(date)
    } catch (e: Exception) {
        tanggal
    }
}

private fun formatJam(jam: String?): String {
    if (jam.isNullOrBlank()) return "Belum"

    return try {
        if (jam.length >= 16) {
            jam.substring(11, 16)
        } else {
            jam.take(5)
        }
    } catch (e: Exception) {
        jam
    }
}

private fun formatPeriode(periode: String): String {
    return try {
        val input = SimpleDateFormat("yyyy-MM", Locale.US)
        val output = SimpleDateFormat(
            "MMMM yyyy",
            Locale("id", "ID")
        )

        output.format(input.parse(periode) ?: return periode)
    } catch (e: Exception) {
        periode
    }
}

// =============================================================
// ERROR CARD
// =============================================================

@Composable
private fun ErrorDashboardCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )

                Spacer(modifier = Modifier.size(8.dp))

                Text(
                    text = "Data dashboard belum tersedia",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )

            TextButton(onClick = onRetry) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.size(5.dp))
                Text("Coba lagi")
            }
        }
    }
}

// =============================================================
// HEADER
// =============================================================

@Composable
private fun PegawaiHeader(
    name: String,
    nik: String,
    role: String,
    tanggal: String,
    onNotificationClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Box(
        modifier = Modifier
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
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "SI ABSEN",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                    Text(
                        text = "Kalurahan Purwobinangun",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                    )
                }

                HeaderIconButton(
                    icon = Icons.Default.Notifications,
                    contentDescription = "Notifikasi",
                    onClick = onNotificationClick
                )

                Spacer(modifier = Modifier.size(8.dp))

                HeaderProfileButton(onClick = onProfileClick)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Selamat datang 👋",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = name.ifBlank { "Pengguna" },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = role,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )

            if (nik.isNotBlank()) {
                Text(
                    text = "NIK: $nik",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = formatTanggalIndonesia(tanggal),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.13f)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun HeaderProfileButton(
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.13f)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = "Profil",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(21.dp)
        )
    }
}

// =============================================================
// SECTION TITLE
// =============================================================

@Composable
private fun SectionTitle(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// =============================================================
// ATTENDANCE REMINDER
// =============================================================

@Composable
private fun AttendanceReminderCard(
    data: DashboardData,
    onAbsenMasuk: () -> Unit,
    onAbsenPulang: () -> Unit,
    onAbsenKegiatan: () -> Unit
) {
    val statusText = when {
        data.sudahMasuk && data.sudahPulang -> "Presensi Lengkap"
        data.sudahMasuk -> "Sudah Absen Masuk"
        data.sudahPulang -> "Sudah Absen Pulang"
        else -> "Belum Absen Masuk"
    }

    val statusColor = if (data.sudahMasuk) {
        Color(0xFF2E7D32)
    } else {
        Color(0xFFF57C00)
    }

    val statusBackground = if (data.sudahMasuk) {
        Color(0xFFE8F5E9)
    } else {
        Color(0xFFFFF3E0)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Spacer(modifier = Modifier.size(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Status Kehadiran",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                StatusBadge(
                    text = if (data.sudahMasuk) "Hadir" else "Belum",
                    color = statusColor,
                    background = statusBackground
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AttendanceTypeCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Badge,
                    title = "Masuk",
                    value = formatJam(data.jamMasuk),
                    completed = data.sudahMasuk,
                    onClick = onAbsenMasuk
                )

                AttendanceTypeCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Schedule,
                    title = "Pulang",
                    value = formatJam(data.jamPulang),
                    completed = data.sudahPulang,
                    onClick = onAbsenPulang
                )

                AttendanceTypeCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Event,
                    title = "Kegiatan",
                    value = if (data.totalKegiatanHariIni > 0) {
                        "${data.totalKegiatanHariIni} kegiatan"
                    } else {
                        "Belum"
                    },
                    completed = data.totalKegiatanHariIni > 0,
                    onClick = onAbsenKegiatan
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(modifier = Modifier.size(8.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Lokasi absensi",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "Lokasi diperiksa saat melakukan presensi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "GPS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AttendanceTypeCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    completed: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(104.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (completed) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (completed) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(21.dp)
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = if (completed) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

// =============================================================
// STATUS BADGE
// =============================================================

@Composable
private fun StatusBadge(
    text: String,
    color: Color,
    background: Color
) {
    Surface(
        shape = RoundedCornerShape(50.dp),
        color = background
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(
                horizontal = 10.dp,
                vertical = 6.dp
            ),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

// =============================================================
// SCHEDULE REMINDER
// =============================================================

@Composable
private fun ScheduleReminderCard(
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Column(
            modifier = Modifier.padding(17.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Spacer(modifier = Modifier.size(11.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Jadwal Kerja Pegawai",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.82f)
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "08:00 — 16:00",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(15.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(17.dp)
                )

                Spacer(modifier = Modifier.size(7.dp))

                Text(
                    text = "Lihat informasi jadwal kerja",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = "Detail →",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

// =============================================================
// ATTENDANCE SUMMARY
// =============================================================

@Composable
private fun AttendanceSummaryCard(
    data: DashboardData,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = formatPeriode(data.periode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Ringkasan kehadiran",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "Lihat rekap →",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                SummaryItem(
                    modifier = Modifier.weight(1f),
                    title = "Hari hadir",
                    value = data.totalHariHadir.toString(),
                    icon = Icons.Default.CheckCircle
                )

                SummaryItem(
                    modifier = Modifier.weight(1f),
                    title = "Masuk",
                    value = data.totalMasuk.toString(),
                    icon = Icons.Default.Badge
                )

                SummaryItem(
                    modifier = Modifier.weight(1f),
                    title = "Pulang",
                    value = data.totalPulang.toString(),
                    icon = Icons.Default.Schedule
                )

                SummaryItem(
                    modifier = Modifier.weight(1f),
                    title = "Kegiatan",
                    value = data.totalKegiatan.toString(),
                    icon = Icons.Default.Event
                )
            }
        }
    }
}

@Composable
private fun SummaryItem(
    modifier: Modifier,
    title: String,
    value: String,
    icon: ImageVector
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(
                vertical = 11.dp,
                horizontal = 3.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

// =============================================================
// MENU RIWAYAT KEGIATAN
// =============================================================

@Composable
private fun RiwayatKegiatanMenuCard(
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.size(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Riwayat Kegiatan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "Lihat daftar dan status kegiatan yang sudah dilaporkan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Buka riwayat kegiatan",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// =============================================================
// MENU INFORMASI APLIKASI: PANDUAN DAN TENTANG
// =============================================================

@Composable
private fun InformasiAplikasiMenuCard(
    onPanduanClick: () -> Unit,
    onTentangClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.size(9.dp))

                Text(
                    text = "Informasi Aplikasi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            InformasiAplikasiItem(
                icon = Icons.Default.MenuBook,
                title = "Panduan Penggunaan",
                description = "Pelajari cara menggunakan fitur SI ABSEN",
                onClick = onPanduanClick
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            InformasiAplikasiItem(
                icon = Icons.Default.Apps,
                title = "Tentang Aplikasi",
                description = "Informasi mengenai SI ABSEN",
                onClick = onTentangClick
            )
        }
    }
}

@Composable
private fun InformasiAplikasiItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.size(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Buka $title",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

// =============================================================
// SYSTEM STATUS
// =============================================================

@Composable
private fun SystemStatusCard(
    onLocationClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Status Sistem",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            SystemStatusRow(
                icon = Icons.Default.LocationOn,
                title = "Lokasi",
                description = "GPS akan diperiksa saat presensi",
                status = "Siap",
                statusColor = MaterialTheme.colorScheme.primary,
                onClick = onLocationClick
            )

            Spacer(modifier = Modifier.height(10.dp))

            SystemStatusRow(
                icon = Icons.Default.CloudDone,
                title = "Koneksi Server",
                description = "Dashboard berhasil mengambil data server",
                status = "Online",
                statusColor = Color(0xFF2E7D32),
                onClick = {}
            )
        }
    }
}

@Composable
private fun SystemStatusRow(
    icon: ImageVector,
    title: String,
    description: String,
    status: String,
    statusColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.size(10.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = statusColor
        )
    }
}

// =============================================================
// BOTTOM NAVIGATION
// =============================================================

@Composable
private fun PegawaiBottomNavigation(
    navController: NavController
) {
    NavigationBar(
        modifier = Modifier.navigationBarsPadding()
    ) {
        NavigationBarItem(
            selected = true,
            onClick = {},
            icon = {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = "Beranda"
                )
            },
            label = {
                Text("Beranda")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.RiwayatAbsensi.route)
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Assessment,
                    contentDescription = "Riwayat"
                )
            },
            label = {
                Text("Riwayat")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.Notifikasi.route)
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifikasi"
                )
            },
            label = {
                Text("Notifikasi")
            }
        )

        NavigationBarItem(
            selected = false,
            onClick = {
                navController.navigate(Screen.PengaturanAkun.route)
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "Lainnya"
                )
            },
            label = {
                Text("Lainnya")
            }
        )
    }
}
