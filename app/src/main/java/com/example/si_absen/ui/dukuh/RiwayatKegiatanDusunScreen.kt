
package com.example.si_absen.ui.dukuh

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.KegiatanDusunApi
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiwayatKegiatanDusunScreen() {

    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    var search by remember {
        mutableStateOf("")
    }

    var riwayat by remember {
        mutableStateOf<List<KegiatanDusunApi>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    suspend fun muatRiwayat() {
        isLoading = true
        errorMessage = null

        try {
            riwayat = ApiService.getDaftarKegiatanDusun(context)
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Gagal memuat riwayat kegiatan."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        muatRiwayat()
    }

    val filteredList = riwayat.filter {
        it.namaKegiatan.contains(search, ignoreCase = true) ||
                it.tanggalKegiatan.contains(search, ignoreCase = true) ||
                it.status.contains(search, ignoreCase = true)
    }

    val jumlahDisetujui = riwayat.count {
        it.status.equals("disetujui", ignoreCase = true) ||
                it.status.equals("diterima", ignoreCase = true)
    }

    val jumlahMenunggu = riwayat.count {
        it.status.equals("menunggu", ignoreCase = true) ||
                it.status.equals("pending", ignoreCase = true)
    }

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Riwayat Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Riwayat kegiatan wilayah dusun",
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
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.primary
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Total Kegiatan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onPrimary.copy(alpha = 0.85f)
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (isLoading) "..." else riwayat.size.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimary
                            )

                            Text(
                                text = "Kegiatan yang telah diajukan",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }

                        Surface(
                            modifier = Modifier.size(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = colorScheme.onPrimary.copy(alpha = 0.15f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Event,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RiwayatSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Disetujui",
                        value = jumlahDisetujui.toString(),
                        icon = Icons.Default.CheckCircle
                    )

                    RiwayatSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Menunggu",
                        value = jumlahMenunggu.toString(),
                        icon = Icons.Default.HourglassTop
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = {
                        search = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = {
                        Text("Cari Kegiatan")
                    },
                    placeholder = {
                        Text("Masukkan nama kegiatan...")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Daftar Kegiatan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )

                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${filteredList.size} Data",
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
            }

            if (isLoading) {

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Memuat riwayat kegiatan...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

            } else if (errorMessage != null) {

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Gagal Memuat Data",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    // Memuat ulang data dilakukan oleh coroutine
                                },
                                enabled = false
                            ) {
                                Text("Coba Lagi")
                            }

                            TextButton(
                                onClick = {
                                    search = ""
                                }
                            ) {
                                Text("Hapus Pencarian")
                            }
                        }
                    }
                }

            } else if (filteredList.isEmpty()) {

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = if (search.isNotBlank()) {
                                    "Kegiatan tidak ditemukan"
                                } else {
                                    "Belum Ada Kegiatan"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (search.isNotBlank()) {
                                    "Coba gunakan kata kunci pencarian yang berbeda."
                                } else {
                                    "Riwayat kegiatan yang diajukan akan ditampilkan di sini."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

            } else {

                items(
                    items = filteredList,
                    key = {
                        it.id
                    }
                ) { item ->

                    RiwayatKegiatanCard(
                        item = item
                    )
                }
            }
        }
    }
}

@Composable
private fun RiwayatSummaryCard(
    modifier: Modifier,
    title: String,
    value: String,
    icon: ImageVector
) {
    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = modifier,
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
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary
            )
        }
    }
}

@Composable
private fun RiwayatKegiatanCard(
    item: KegiatanDusunApi
) {
    val colorScheme = MaterialTheme.colorScheme

    val status = item.status.trim().lowercase()

    val isApproved = status == "disetujui" || status == "diterima"
    val isRejected = status == "ditolak"

    val statusContainer = when {
        isApproved -> colorScheme.primaryContainer
        isRejected -> colorScheme.errorContainer
        else -> colorScheme.secondaryContainer
    }

    val statusContent = when {
        isApproved -> colorScheme.onPrimaryContainer
        isRejected -> colorScheme.onErrorContainer
        else -> colorScheme.onSecondaryContainer
    }

    val statusIcon = when {
        isApproved -> Icons.Default.CheckCircle
        else -> Icons.Default.HourglassTop
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.namaKegiatan,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.width(5.dp))

                        Text(
                            text = formatTanggalKegiatan(item.tanggalKegiatan),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (item.lokasi.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Lokasi: ${item.lokasi}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            if (item.deskripsi.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = item.deskripsi,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = statusContent
                    )

                    Spacer(modifier = Modifier.width(7.dp))

                    Text(
                        text = "Status Pengajuan",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = statusContainer
                ) {
                    Text(
                        text = item.status.replaceFirstChar {
                            it.uppercase()
                        },
                        modifier = Modifier.padding(
                            horizontal = 11.dp,
                            vertical = 6.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusContent
                    )
                }
            }
        }
    }
}

private fun formatTanggalKegiatan(tanggal: String): String {
    return try {
        val inputFormat = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale("id", "ID")
        )

        val outputFormat = SimpleDateFormat(
            "dd MMMM yyyy",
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
