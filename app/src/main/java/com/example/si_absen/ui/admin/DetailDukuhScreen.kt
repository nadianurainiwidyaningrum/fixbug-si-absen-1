
package com.example.si_absen.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.ui.platform.LocalContext
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.DetailDukuhApi
import com.example.si_absen.ui.data.DetailDukuhResponse
import com.example.si_absen.ui.data.RiwayatAbsensiDukuhApi
import com.example.si_absen.ui.theme.ErrorColor
import com.example.si_absen.ui.theme.SuccessColor
import com.example.si_absen.ui.theme.WarningColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailDukuhScreen(
    navController: NavController,
    id: Int
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var detail by remember {
        mutableStateOf<DetailDukuhResponse?>(null)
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

    var tampilDialogNonaktifkan by remember {
        mutableStateOf(false)
    }

    var sedangNonaktifkan by remember {
        mutableStateOf(false)
    }

    var tampilDialogHasil by remember {
        mutableStateOf(false)
    }

    var pesanHasil by remember {
        mutableStateOf("")
    }

    var berhasilNonaktifkan by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(id, refreshKey) {
        isLoading = true
        errorMessage = null

        try {
            detail = ApiService.getDetailDukuh(
                context = context,
                id = id
            )
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Terjadi kesalahan saat mengambil detail Dukuh."
        } finally {
            isLoading = false
        }
    }

    // Dialog konfirmasi penonaktifan akun
    if (tampilDialogNonaktifkan) {
        AlertDialog(
            onDismissRequest = {
                if (!sedangNonaktifkan) {
                    tampilDialogNonaktifkan = false
                }
            },
            title = {
                Text(
                    text = "Nonaktifkan Akun Dukuh?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Akun Dukuh ini tidak akan dapat digunakan untuk login " +
                            "lagi. Seluruh sesi login akan dicabut, tetapi riwayat " +
                            "absensi tetap tersimpan."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !sedangNonaktifkan,
                    onClick = {
                        coroutineScope.launch {
                            sedangNonaktifkan = true

                            try {
                                val response = ApiService.nonaktifkanPengguna(
                                    context = context,
                                    userId = id.toString()
                                )

                                if (response.success) {
                                    berhasilNonaktifkan = true
                                    pesanHasil = response.message
                                        ?: "Akun Dukuh berhasil dinonaktifkan."
                                } else {
                                    berhasilNonaktifkan = false
                                    pesanHasil = response.message
                                        ?: "Akun Dukuh gagal dinonaktifkan."
                                }
                            } catch (e: Exception) {
                                berhasilNonaktifkan = false
                                pesanHasil = e.message
                                    ?: "Terjadi kesalahan saat menonaktifkan akun."
                            } finally {
                                sedangNonaktifkan = false
                                tampilDialogNonaktifkan = false
                                tampilDialogHasil = true
                            }
                        }
                    }
                ) {
                    if (sedangNonaktifkan) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Ya, Nonaktifkan",
                            color = ErrorColor
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !sedangNonaktifkan,
                    onClick = {
                        tampilDialogNonaktifkan = false
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog hasil proses penonaktifan
    if (tampilDialogHasil) {
        AlertDialog(
            onDismissRequest = {
                tampilDialogHasil = false

                if (berhasilNonaktifkan) {
                    navController.popBackStack()
                }
            },
            title = {
                Text(
                    text = if (berhasilNonaktifkan) {
                        "Berhasil"
                    } else {
                        "Gagal"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (berhasilNonaktifkan) {
                        SuccessColor
                    } else {
                        ErrorColor
                    }
                )
            },
            text = {
                Text(pesanHasil)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        tampilDialogHasil = false

                        if (berhasilNonaktifkan) {
                            navController.popBackStack()
                        }
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Dukuh",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(
                        onClick = {
                            navController.popBackStack()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    androidx.compose.material3.IconButton(
                        onClick = {
                            refreshKey++
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->

        val loadedDetail = detail

        when {
            isLoading && loadedDetail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = "Memuat detail Dukuh...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            errorMessage != null && loadedDetail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Gagal Memuat Data",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ErrorColor
                        )

                        Text(
                            text = errorMessage ?: "Terjadi kesalahan.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Button(
                            onClick = {
                                refreshKey++
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.size(8.dp))

                            Text("Coba Lagi")
                        }
                    }
                }
            }

            loadedDetail != null -> {
                DetailDukuhContent(
                    dukuh = loadedDetail.dukuh,
                    riwayat = loadedDetail.riwayat,
                    totalRiwayat = loadedDetail.totalRiwayat,
                    isRefreshing = isLoading,
                    onNonaktifkan = {
                        tampilDialogNonaktifkan = true
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Data Dukuh tidak ditemukan.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailDukuhContent(
    dukuh: DetailDukuhApi,
    riwayat: List<RiwayatAbsensiDukuhApi>,
    totalRiwayat: Int,
    isRefreshing: Boolean,
    onNonaktifkan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val akunAktif = dukuh.status.equals(
        "aktif",
        ignoreCase = true
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = dukuh.namaLengkap.ifBlank {
                            "Nama Dukuh"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = dukuh.jabatan.ifBlank {
                            "Dukuh"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    StatusDukuhBadge(status = dukuh.status)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(
                        text = "Informasi Dukuh",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    DetailInfoRow(
                        icon = Icons.Default.Badge,
                        label = "NIK",
                        value = dukuh.nik
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.background
                    )

                    DetailInfoRow(
                        icon = Icons.Default.Phone,
                        label = "Nomor WhatsApp",
                        value = dukuh.nomorWhatsapp
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.background
                    )

                    DetailInfoRow(
                        icon = Icons.Default.Work,
                        label = "Jabatan",
                        value = dukuh.jabatan
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.background
                    )

                    DetailInfoRow(
                        icon = Icons.Default.LocationOn,
                        label = "Wilayah",
                        value = dukuh.wilayah
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.background
                    )

                    DetailInfoRow(
                        icon = Icons.Default.LocationOn,
                        label = "Alamat",
                        value = dukuh.alamat
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.background
                    )

                    DetailInfoRow(
                        icon = Icons.Default.CalendarMonth,
                        label = "Tanggal Terdaftar",
                        value = dukuh.createdAt
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = totalRiwayat.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "Total Riwayat Absensi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Riwayat Absensi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.weight(1f))

                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (riwayat.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada riwayat absensi.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = riwayat,
                key = { it.id }
            ) { item ->
                RiwayatAbsensiCard(
                    riwayat = item
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))

            if (akunAktif) {
                Button(
                    onClick = onNonaktifkan,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorColor
                    )
                ) {
                    Text(
                        text = "Nonaktifkan Akun Dukuh",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Akun Dukuh ini sudah nonaktif.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StatusDukuhBadge(
    status: String
) {
    val aktif = status.equals(
        "aktif",
        ignoreCase = true
    )

    val warna = if (aktif) {
        SuccessColor
    } else {
        ErrorColor
    }

    Surface(
        color = warna.copy(alpha = 0.10f),
        shape = RoundedCornerShape(50.dp)
    ) {
        Text(
            text = status.ifBlank {
                "Tidak diketahui"
            },
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = 6.dp
            ),
            color = warna,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(21.dp)
                .padding(top = 2.dp)
        )

        Spacer(modifier = Modifier.size(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = value.ifBlank {
                    "-"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RiwayatAbsensiCard(
    riwayat: RiwayatAbsensiDukuhApi
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = riwayat.jenisAbsensi
                            .replaceFirstChar {
                                it.uppercase()
                            },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = riwayat.tanggal,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StatusVerifikasiBadge(
                    status = riwayat.statusVerifikasi
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            HorizontalDivider(color = MaterialTheme.colorScheme.background)

            Spacer(modifier = Modifier.height(10.dp))

            DetailInfoRow(
                icon = Icons.Default.CalendarMonth,
                label = "Waktu Absensi",
                value = riwayat.waktuAbsensi
            )

            if (riwayat.kategoriKegiatan.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                DetailInfoRow(
                    icon = Icons.Default.Work,
                    label = "Kategori Kegiatan",
                    value = riwayat.kategoriKegiatan
                )
            }

            if (riwayat.keterangan.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                DetailInfoRow(
                    icon = Icons.Default.Person,
                    label = "Keterangan",
                    value = riwayat.keterangan
                )
            }

            if (riwayat.catatanAdmin.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                DetailInfoRow(
                    icon = Icons.Default.Badge,
                    label = "Catatan Admin",
                    value = riwayat.catatanAdmin
                )
            }
        }
    }
}

@Composable
private fun StatusVerifikasiBadge(
    status: String
) {
    val warna = when (status.lowercase()) {
        "disetujui", "terverifikasi", "valid" -> SuccessColor
        "ditolak" -> ErrorColor
        else -> WarningColor
    }

    Surface(
        color = warna.copy(alpha = 0.10f),
        shape = RoundedCornerShape(50.dp)
    ) {
        Text(
            text = status.ifBlank {
                "Menunggu"
            },
            modifier = Modifier.padding(
                horizontal = 10.dp,
                vertical = 5.dp
            ),
            color = warna,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
