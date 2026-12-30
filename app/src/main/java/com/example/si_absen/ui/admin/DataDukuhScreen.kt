
package com.example.si_absen.ui.admin

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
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
import com.example.si_absen.ui.data.DukuhApi
import com.example.si_absen.ui.navigation.Screen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataDukuhScreen(
    navController: NavController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var search by remember { mutableStateOf("") }
    var dukuhList by remember { mutableStateOf<List<DukuhApi>>(emptyList()) }

    var totalDukuh by remember { mutableIntStateOf(0) }
    var jumlahDitemukan by remember { mutableIntStateOf(0) }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var tambahError by remember { mutableStateOf<String?>(null) }

    var refreshKey by remember { mutableIntStateOf(0) }
    var showTambahDialog by remember { mutableStateOf(false) }

    var nik by remember { mutableStateOf("") }
    var namaLengkap by remember { mutableStateOf("") }
    var nomorWhatsapp by remember { mutableStateOf("") }
    var wilayah by remember { mutableStateOf("") }
    var alamat by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // =====================================================
    // AMBIL DATA DUKUH DARI SERVER
    // =====================================================

    LaunchedEffect(search, refreshKey) {
        isLoading = true
        errorMessage = null

        try {
            val response = ApiService.getDataDukuh(
                context = context,
                search = search
            )

            dukuhList = response.dukuh
            totalDukuh = response.total
            jumlahDitemukan = response.jumlahDitemukan

        } catch (e: Exception) {
            errorMessage = e.message ?: "Gagal mengambil data Dukuh."
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Data Dukuh",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Manajemen data wilayah",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    nik = ""
                    namaLengkap = ""
                    nomorWhatsapp = ""
                    wilayah = ""
                    alamat = ""
                    password = ""
                    tambahError = null
                    showTambahDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Dukuh"
                )
            }
        }
    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 100.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // RINGKASAN

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                text = "Total Dukuh",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.85f
                                )
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = if (isLoading && dukuhList.isEmpty()) {
                                    "..."
                                } else {
                                    totalDukuh.toString()
                                },
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )

                            Text(
                                text = "Terdaftar di sistem",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.85f
                                )
                            )
                        }
                    }
                }
            }

            // JUDUL

            item {
                Column {
                    Text(
                        text = "Daftar Dukuh",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "Cari dan lihat informasi dukuh berdasarkan nama, wilayah, atau nomor HP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // PENCARIAN

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Cari nama, wilayah, atau nomor HP")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Cari"
                        )
                    },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(
                                onClick = { search = "" }
                            ) {
                                Text(
                                    text = "×",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )
            }

            // JUMLAH DATA

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Data terdaftar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (isLoading) {
                                "Memuat..."
                            } else {
                                "$jumlahDitemukan dukuh"
                            },
                            modifier = Modifier.padding(
                                horizontal = 9.dp,
                                vertical = 5.dp
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // LOADING

            if (isLoading && dukuhList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(30.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 3.dp
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Memuat data Dukuh...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ERROR

            if (errorMessage != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Gagal memuat data Dukuh",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = { refreshKey++ }
                            ) {
                                Text("Coba Lagi")
                            }
                        }
                    }
                }
            }

            // DAFTAR DUKUH

            if (!isLoading && errorMessage == null) {
                if (dukuhList.isEmpty()) {
                    item {
                        EmptyDukuhCard(search = search)
                    }
                } else {
                    items(
                        items = dukuhList,
                        key = { it.id }
                    ) { dukuh ->

                        DukuhCard(
                            dukuh = dukuh,
                            onClick = {
                                val dukuhId = dukuh.id.toIntOrNull()

                                if (dukuhId != null) {
                                    navController.navigate(
                                        Screen.DetailDukuh.createRoute(dukuhId)
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // INFORMASI

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = "Informasi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Data dukuh dikelola oleh administrator dan digunakan untuk mendukung pengelolaan wilayah serta presensi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // =====================================================
    // DIALOG TAMBAH DUKUH
    // =====================================================

    if (showTambahDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSaving) {
                    showTambahDialog = false
                }
            },
            title = {
                Text(
                    text = "Tambah Dukuh",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Masukkan informasi akun Dukuh baru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = nik,
                        onValueChange = { nik = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("NIK / Username *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = namaLengkap,
                        onValueChange = { namaLengkap = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nama Lengkap *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = nomorWhatsapp,
                        onValueChange = { nomorWhatsapp = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nomor WhatsApp") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = wilayah,
                        onValueChange = { wilayah = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Wilayah / Padukuhan *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = alamat,
                        onValueChange = { alamat = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Alamat") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password Akun *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (tambahError != null) {
                        Text(
                            text = tambahError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        when {
                            nik.isBlank() -> {
                                tambahError = "NIK / Username wajib diisi."
                            }

                            namaLengkap.isBlank() -> {
                                tambahError = "Nama lengkap wajib diisi."
                            }

                            wilayah.isBlank() -> {
                                tambahError = "Wilayah wajib diisi."
                            }

                            password.isBlank() -> {
                                tambahError = "Password wajib diisi."
                            }

                            else -> {
                                scope.launch {
                                    isSaving = true
                                    tambahError = null

                                    try {
                                        val response = ApiService.tambahDukuh(
                                            context = context,
                                            nik = nik.trim(),
                                            namaLengkap = namaLengkap.trim(),
                                            nomorWhatsapp = nomorWhatsapp.trim(),
                                            wilayah = wilayah.trim(),
                                            jabatan = "Dukuh",
                                            alamat = alamat.trim(),
                                            password = password
                                        )

                                        if (response.success) {
                                            Toast.makeText(
                                                context,
                                                response.message.ifBlank {
                                                    "Akun Dukuh berhasil ditambahkan."
                                                },
                                                Toast.LENGTH_LONG
                                            ).show()

                                            showTambahDialog = false
                                            refreshKey++

                                        } else {
                                            tambahError = response.message.ifBlank {
                                                "Server menolak penambahan akun Dukuh."
                                            }
                                        }

                                    } catch (e: Exception) {
                                        tambahError = e.message
                                            ?: "Terjadi kesalahan saat menambahkan Dukuh."
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                        }
                    }
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )

                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Text(
                        text = if (isSaving) {
                            "Menyimpan..."
                        } else {
                            "Simpan"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showTambahDialog = false
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

// =====================================================
// KARTU DUKUH
// =====================================================

@Composable
private fun DukuhCard(
    dukuh: DukuhApi,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    val initials = dukuh.namaLengkap
        .trim()
        .split(" ")
        .take(2)
        .mapNotNull {
            it.firstOrNull()?.uppercase()
        }
        .joinToString("")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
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
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = dukuh.namaLengkap,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(7.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )

                    Spacer(modifier = Modifier.width(5.dp))

                    Text(
                        text = dukuh.wilayah,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = dukuh.nomorWhatsapp.ifBlank {
                            "Nomor HP belum tersedia"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (dukuh.status.equals("aktif", ignoreCase = true)) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                ) {
                    Text(
                        text = dukuh.status,
                        modifier = Modifier.padding(
                            horizontal = 8.dp,
                            vertical = 3.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dukuh.status.equals("aktif", ignoreCase = true)) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = "Lihat detail",
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// =====================================================
// TAMPILAN KOSONG
// =====================================================

@Composable
private fun EmptyDukuhCard(
    search: String
) {
    val colorScheme = MaterialTheme.colorScheme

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
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (search.isBlank()) {
                    "Belum ada data Dukuh"
                } else {
                    "Data tidak ditemukan"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (search.isBlank()) {
                    "Tambahkan data Dukuh melalui tombol +."
                } else {
                    "Coba gunakan kata kunci yang berbeda."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}
