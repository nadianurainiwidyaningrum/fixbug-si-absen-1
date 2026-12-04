
@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.siabsen.ui.Pegawai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.navigation.Screen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private data class KegiatanRiwayat(
    val id: String,
    val nama: String,
    val kategori: String,
    val tanggal: String,
    val waktu: String,
    val status: String,
    val keterangan: String
)

@Composable
fun RiwayatKegiatanScreen(
    navController: NavController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val warna = MaterialTheme.colorScheme

    var daftarKegiatan by remember {
        mutableStateOf<List<KegiatanRiwayat>>(emptyList())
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

    fun loadRiwayat() {
        scope.launch {
            loading = true
            errorMessage = null

            try {
                val response = ApiService.getRiwayatPegawai(context)

                periode = response.optString("periode")
                    .takeUnless { it == "null" }
                    .orEmpty()

                val array = response.optJSONArray("riwayat_kegiatan")
                val hasil = mutableListOf<KegiatanRiwayat>()

                if (array != null) {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue

                        val id = item.optString("id_absensi")
                            .takeIf {
                                it.isNotBlank() && it != "null"
                            }
                            ?: item.optString("id")
                                .takeIf {
                                    it.isNotBlank() && it != "null"
                                }
                            ?: continue

                        val keteranganRaw = item.optString("keterangan")
                            .takeUnless { it == "null" }
                            .orEmpty()

                        val namaDariApi = item.optString("nama_kegiatan")
                            .takeUnless {
                                it.isBlank() || it == "null"
                            }

                        val nama = namaDariApi
                            ?: ambilNamaKegiatan(keteranganRaw)

                        val kategori = item.optString("kategori_kegiatan")
                            .takeUnless {
                                it.isBlank() || it == "null"
                            }
                            ?: "Kegiatan"

                        val statusRaw = item.optString("status_verifikasi")
                            .takeUnless {
                                it.isBlank() || it == "null"
                            }
                            ?: item.optString("status")
                                .takeUnless {
                                    it.isBlank() || it == "null"
                                }
                            ?: "Menunggu"

                        val waktuRaw = item.optString("waktu")
                            .takeUnless {
                                it.isBlank() || it == "null"
                            }
                            ?: item.optString("waktu_absensi")
                                .takeUnless {
                                    it.isBlank() || it == "null"
                                }
                            ?: ""

                        val tanggal = item.optString("tanggal")
                            .takeUnless { it == "null" }
                            .orEmpty()

                        hasil.add(
                            KegiatanRiwayat(
                                id = id,
                                nama = nama,
                                kategori = kategori,
                                tanggal = tanggal,
                                waktu = formatWaktu(waktuRaw),
                                status = formatStatus(statusRaw),
                                keterangan = ambilKeterangan(keteranganRaw)
                            )
                        )
                    }
                }

                daftarKegiatan = hasil

            } catch (e: Exception) {
                errorMessage = e.message
                    ?: "Gagal mengambil riwayat kegiatan."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadRiwayat()
    }

    Scaffold(
        containerColor = warna.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Riwayat Kegiatan",
                        fontWeight = FontWeight.Bold,
                        color = warna.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            navController.popBackStack()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = warna.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            loadRiwayat()
                        },
                        enabled = !loading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang",
                            tint = warna.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = warna.surface
                )
            )
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // KARTU PERIODE
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = warna.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(
                                color = warna.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = warna.primary
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Periode Riwayat",
                            color = warna.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )

                        Text(
                            text = periode.ifBlank {
                                "Semua Periode"
                            },
                            color = warna.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "${daftarKegiatan.size} kegiatan",
                        color = warna.primary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Daftar Kegiatan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = warna.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            when {
                loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = warna.error
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    loadRiwayat()
                                }
                            ) {
                                Text("Coba Lagi")
                            }
                        }
                    }
                }

                daftarKegiatan.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                tint = warna.onSurfaceVariant,
                                modifier = Modifier.size(54.dp)
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Belum Ada Riwayat Kegiatan",
                                fontWeight = FontWeight.SemiBold,
                                color = warna.onSurface
                            )

                            Text(
                                text = "Riwayat kegiatan yang kamu lakukan akan muncul di sini.",
                                color = warna.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        items(
                            items = daftarKegiatan,
                            key = { it.id }
                        ) { item ->
                            KegiatanRiwayatCard(
                                item = item,
                                onClick = {
                                    navController.navigate(
                                        Screen.DetailKegiatan.createRoute(item.id)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================
// KARTU RIWAYAT KEGIATAN
// =========================================================

@Composable
private fun KegiatanRiwayatCard(
    item: KegiatanRiwayat,
    onClick: () -> Unit
) {
    val warna = MaterialTheme.colorScheme

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = warna.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = warna.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null,
                        tint = warna.primary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.nama,
                        fontWeight = FontWeight.Bold,
                        color = warna.onSurface,
                        style = MaterialTheme.typography.titleSmall
                    )

                    Text(
                        text = item.kategori.replaceFirstChar {
                            it.uppercase()
                        },
                        color = warna.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Lihat detail",
                    tint = warna.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = warna.outlineVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Tanggal",
                        color = warna.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )

                    Text(
                        text = formatTanggal(item.tanggal),
                        color = warna.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Waktu",
                        color = warna.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )

                    Text(
                        text = item.waktu,
                        color = warna.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (item.keterangan.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Keterangan",
                    color = warna.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )

                Text(
                    text = item.keterangan,
                    color = warna.onSurface,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                StatusKegiatanBadge(item.status)
            }
        }
    }
}

// =========================================================
// BADGE STATUS
// =========================================================

@Composable
private fun StatusKegiatanBadge(status: String) {
    val warna = MaterialTheme.colorScheme

    val warnaStatus = when (status.lowercase()) {
        "valid", "disetujui" -> warna.tertiary
        "ditolak" -> warna.error
        else -> warna.secondary
    }

    Box(
        modifier = Modifier
            .background(
                color = warnaStatus.copy(alpha = 0.10f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(
                horizontal = 12.dp,
                vertical = 6.dp
            )
    ) {
        Text(
            text = status,
            color = warnaStatus,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

// =========================================================
// FORMAT STATUS
// =========================================================

private fun formatStatus(status: String): String {
    return when (status.lowercase().trim()) {
        "valid", "disetujui", "approved" -> "Valid"
        "ditolak", "rejected" -> "Ditolak"
        "pending", "menunggu" -> "Menunggu"
        else -> status.ifBlank {
            "Menunggu"
        }
    }
}

// =========================================================
// AMBIL NAMA KEGIATAN
// =========================================================

private fun ambilNamaKegiatan(keterangan: String): String {
    val marker = "Nama kegiatan:"

    val start = keterangan.indexOf(
        marker,
        ignoreCase = true
    )

    if (start == -1) return "Kegiatan Pegawai"

    val hasil = keterangan
        .substring(start + marker.length)
        .substringBefore("|")
        .trim()

    return hasil.ifBlank {
        "Kegiatan Pegawai"
    }
}

// =========================================================
// AMBIL KETERANGAN
// =========================================================

private fun ambilKeterangan(keterangan: String): String {
    val marker = "| Keterangan:"

    val start = keterangan.indexOf(
        marker,
        ignoreCase = true
    )

    return if (start >= 0) {
        keterangan.substring(start + marker.length).trim()
    } else if (
        keterangan.contains("Nama kegiatan:", ignoreCase = true)
    ) {
        ""
    } else {
        keterangan.trim()
    }
}

// =========================================================
// FORMAT TANGGAL
// =========================================================

private fun formatTanggal(tanggal: String): String {
    if (tanggal.isBlank()) return "-"

    return try {
        val input = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.getDefault()
        )

        val output = SimpleDateFormat(
            "dd MMMM yyyy",
            Locale("id", "ID")
        )

        output.format(input.parse(tanggal)!!)
    } catch (_: Exception) {
        tanggal
    }
}

// =========================================================
// FORMAT WAKTU
// =========================================================

private fun formatWaktu(waktu: String): String {
    if (waktu.isBlank()) return "-"

    return try {
        val bersih = waktu.substringAfterLast(" ").trim()

        val pola = if (bersih.length >= 8) {
            "HH:mm:ss"
        } else {
            "HH:mm"
        }

        val input = SimpleDateFormat(
            pola,
            Locale.getDefault()
        )

        val output = SimpleDateFormat(
            "HH:mm",
            Locale.getDefault()
        )

        "${output.format(input.parse(bersih)!!)} WIB"
    } catch (_: Exception) {
        waktu
    }
}
