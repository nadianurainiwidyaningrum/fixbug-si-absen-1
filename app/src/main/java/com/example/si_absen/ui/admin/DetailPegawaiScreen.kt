
package com.example.si_absen.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.DetailPegawaiResponse
import com.example.si_absen.ui.data.RiwayatAbsensiPegawaiApi
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailPegawaiScreen(
    navController: NavController,
    id: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var detailPegawai by remember {
        mutableStateOf<DetailPegawaiResponse?>(null)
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

    var pesanHasil by remember {
        mutableStateOf<String?>(null)
    }

    var berhasilNonaktifkan by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(id, refreshKey) {
        isLoading = true
        errorMessage = null

        try {
            detailPegawai = ApiService.getDetailPegawai(
                context = context,
                id = id
            )
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Gagal mengambil detail pegawai."

            detailPegawai = null
        } finally {
            isLoading = false
        }
    }

    val detail = detailPegawai
    val pegawai = detail?.pegawai

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Detail Pegawai",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Informasi dan riwayat kehadiran",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            navController.popBackStack()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            refreshKey++
                        },
                        enabled = !isLoading && !sedangNonaktifkan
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

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Memuat detail pegawai...")
                    }
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Gagal Memuat Data",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                refreshKey++
                            }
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

            detail != null && pegawai != null -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(
                        horizontal = 16.dp,
                        vertical = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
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
                                    .padding(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = pegawai.namaLengkap
                                                .split(" ")
                                                .take(2)
                                                .mapNotNull {
                                                    it.firstOrNull()?.uppercase()
                                                }
                                                .joinToString(""),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = pegawai.namaLengkap,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = pegawai.jabatan.ifBlank {
                                                "Jabatan belum diisi"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Surface(
                                            shape = RoundedCornerShape(50.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = pegawai.status
                                                    .uppercase()
                                                    .ifBlank {
                                                        "TIDAK DIKETAHUI"
                                                    },
                                                modifier = Modifier.padding(
                                                    horizontal = 10.dp,
                                                    vertical = 5.dp
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                HorizontalDivider()

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Badge,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column {
                                        Text(
                                            text = "NIK",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Text(
                                            text = pegawai.nik,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Informasi Pegawai",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = 1.dp
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                InformasiPegawaiRow(
                                    icon = Icons.Default.Badge,
                                    label = "NIK",
                                    value = pegawai.nik
                                )

                                InformasiPegawaiRow(
                                    icon = Icons.Default.Work,
                                    label = "Jabatan",
                                    value = pegawai.jabatan
                                )

                                InformasiPegawaiRow(
                                    icon = Icons.Default.Phone,
                                    label = "Nomor WhatsApp",
                                    value = pegawai.nomorWhatsapp
                                )

                                InformasiPegawaiRow(
                                    icon = Icons.Default.Email,
                                    label = "Email",
                                    value = pegawai.email
                                )

                                InformasiPegawaiRow(
                                    icon = Icons.Default.LocationOn,
                                    label = "Wilayah",
                                    value = pegawai.wilayah
                                )

                                InformasiPegawaiRow(
                                    icon = Icons.Default.LocationOn,
                                    label = "Alamat",
                                    value = pegawai.alamat
                                )

                                InformasiPegawaiRow(
                                    icon = Icons.Default.CalendarMonth,
                                    label = "Tanggal Terdaftar",
                                    value = pegawai.createdAt
                                )
                            }
                        }
                    }

                    // TOMBOL NONAKTIFKAN AKUN

                    item {
                        if (pegawai.status.equals("aktif", ignoreCase = true)) {
                            OutlinedButton(
                                onClick = {
                                    tampilDialogNonaktifkan = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !sedangNonaktifkan,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = null
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Text("Nonaktifkan Akun")
                            }
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Akun pegawai ini sudah nonaktif.",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Riwayat Absensi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Catatan kehadiran pegawai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${detail.totalRiwayat} Data",
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (detail.riwayat.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp)
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = "Belum Ada Riwayat Absensi",
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "Catatan absensi pegawai akan muncul di sini.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = detail.riwayat,
                            key = { it.id }
                        ) { data ->
                            AbsensiPegawaiCard(data = data)
                        }
                    }
                }
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Data pegawai tidak ditemukan.")
                }
            }
        }
    }

    // DIALOG KONFIRMASI

    if (tampilDialogNonaktifkan && pegawai != null) {
        AlertDialog(
            onDismissRequest = {
                if (!sedangNonaktifkan) {
                    tampilDialogNonaktifkan = false
                }
            },
            title = {
                Text("Nonaktifkan Akun?")
            },
            text = {
                Text(
                    "Akun ${pegawai.namaLengkap} akan dinonaktifkan dan seluruh sesi login akan dicabut. " +
                            "Riwayat absensinya tetap tersimpan. Akun tidak dapat digunakan untuk login sampai diaktifkan kembali."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            sedangNonaktifkan = true
                            pesanHasil = null

                            try {
                                val response = ApiService.nonaktifkanPengguna(
                                    context = context,
                                    userId = id.toString()
                                )

                                if (!response.success) {
                                    throw Exception(
                                        response.message.ifBlank {
                                            "Gagal menonaktifkan akun."
                                        }
                                    )
                                }

                                tampilDialogNonaktifkan = false
                                berhasilNonaktifkan = true
                                pesanHasil = response.message.ifBlank {
                                    "Akun berhasil dinonaktifkan."
                                }
                            } catch (e: Exception) {
                                pesanHasil = e.message
                                    ?: "Terjadi kesalahan saat menonaktifkan akun."
                            } finally {
                                sedangNonaktifkan = false
                            }
                        }
                    },
                    enabled = !sedangNonaktifkan,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    if (sedangNonaktifkan) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Text(
                        if (sedangNonaktifkan) "Memproses..." else "Ya, Nonaktifkan"
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        tampilDialogNonaktifkan = false
                    },
                    enabled = !sedangNonaktifkan
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // HASIL NONAKTIFKAN

    if (pesanHasil != null) {
        AlertDialog(
            onDismissRequest = {
                pesanHasil = null

                if (berhasilNonaktifkan) {
                    navController.popBackStack()
                }
            },
            title = {
                Text(
                    if (berhasilNonaktifkan) {
                        "Berhasil"
                    } else {
                        "Gagal"
                    }
                )
            },
            text = {
                Text(pesanHasil.orEmpty())
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pesanHasil = null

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
}

// =====================================================
// KOMPONEN INFORMASI PEGAWAI
// =====================================================

@Composable
private fun InformasiPegawaiRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = value.ifBlank { "-" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// =====================================================
// KOMPONEN KARTU RIWAYAT ABSENSI
// =====================================================

@Composable
private fun AbsensiPegawaiCard(
    data: RiwayatAbsensiPegawaiApi
) {
    val jenis = when (data.jenisAbsensi.lowercase()) {
        "masuk" -> "Absen Masuk"
        "pulang" -> "Absen Pulang"
        "kegiatan" -> "Absensi Kegiatan"
        else -> data.jenisAbsensi.replaceFirstChar {
            it.uppercase()
        }
    }

    val status = data.statusVerifikasi
        .ifBlank { "Belum diverifikasi" }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = jenis,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = data.tanggal,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = status,
                        modifier = Modifier.padding(
                            horizontal = 9.dp,
                            vertical = 5.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider()

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Waktu Absensi",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = data.waktuAbsensi.ifBlank { "-" },
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (data.kategoriKegiatan.isNotBlank() &&
                data.kategoriKegiatan != "null"
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kategori Kegiatan",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = data.kategoriKegiatan.replaceFirstChar {
                            it.uppercase()
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (data.keterangan.isNotBlank() &&
                data.keterangan != "null"
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Keterangan",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = data.keterangan,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (data.catatanAdmin.isNotBlank() &&
                data.catatanAdmin != "null"
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = "Catatan Admin",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = data.catatanAdmin,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
