
package com.example.si_absen.ui.admin

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.si_absen.data.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val VERIFIKASI_BASE_URL =
    "http://192.168.1.4/si_absen_api/"

data class ValidasiKegiatan(
    val id: Int,
    val nama: String,
    val nik: String,
    val jabatan: String,
    val kegiatan: String,
    val kategori: String,
    val tanggal: String,
    val waktu: String,
    val lokasi: String,
    val latitude: String,
    val longitude: String,
    val akurasi: String,
    val fotoPath: String,
    val status: String,
    val catatanAdmin: String
)

private object VerifikasiKegiatanApi {

    private fun request(
        endpoint: String,
        token: String,
        method: String = "GET",
        body: JSONObject? = null
    ): JSONObject {

        val connection = URL(
            VERIFIKASI_BASE_URL + endpoint
        ).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )
            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
                )

                connection.outputStream.use { output ->
                    output.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }

            val responseCode = connection.responseCode

            val responseText = (
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    )?.bufferedReader()?.use {
                    it.readText()
                }.orEmpty()

            if (responseText.isBlank()) {
                throw Exception("Server tidak memberikan respons.")
            }
            android.util.Log.e(
                "VALIDASI_ABSENSI",
                "HTTP: $responseCode | RESPONSE: $responseText"
            )
            val json = JSONObject(responseText)

            if (responseCode !in 200..299) {
                throw Exception(
                    json.optString(
                        "message",
                        "Terjadi kesalahan server ($responseCode)."
                    )
                )
            }

            if (
                json.has("success") &&
                !json.optBoolean("success", true)
            ) {
                throw Exception(
                    json.optString(
                        "message",
                        "Permintaan gagal."
                    )
                )
            }

            return json

        } finally {
            connection.disconnect()
        }
    }

    suspend fun ambilDaftar(
        token: String
    ): List<ValidasiKegiatan> = withContext(Dispatchers.IO) {

        val response = request(
            endpoint = "daftar_verifikasi_kegiatan.php",
            token = token
        )

        val array = when {
            response.opt("data") is JSONArray ->
                response.getJSONArray("data")

            response.opt("absensi") is JSONArray ->
                response.getJSONArray("absensi")

            response.opt("daftar") is JSONArray ->
                response.getJSONArray("daftar")

            else -> JSONArray()
        }

        buildList {

            for (i in 0 until array.length()) {

                val item = array.optJSONObject(i) ?: continue

                add(
                    ValidasiKegiatan(
                        id = item.optInt("id"),

                        nama = item.optString(
                            "nama_lengkap",
                            item.optString("nama", "-")
                        ),

                        nik = item.optString("nik", "-"),

                        jabatan = item.optString(
                            "nama_role",
                            item.optString("jabatan", "-")
                        ),

                        kegiatan = item.optString(
                            "keterangan",
                            "-"
                        ),

                        kategori = item.optString(
                            "kategori_kegiatan",
                            "-"
                        ),

                        tanggal = item.optString(
                            "tanggal",
                            "-"
                        ),

                        waktu = item.optString(
                            "waktu_absensi",
                            "-"
                        ),

                        lokasi = item.optString(
                            "lokasi",
                            "Lokasi berdasarkan koordinat GPS"
                        ),

                        latitude = item.optString(
                            "latitude",
                            ""
                        ),

                        longitude = item.optString(
                            "longitude",
                            ""
                        ),

                        akurasi = item.optString(
                            "akurasi_lokasi",
                            "-"
                        ),

                        fotoPath = item.optString(
                            "foto_path",
                            ""
                        ),

                        status = item.optString(
                            "status_verifikasi",
                            "menunggu"
                        ),

                        catatanAdmin = item.optString(
                            "catatan_admin",
                            ""
                        )
                    )
                )
            }
        }
    }

    suspend fun updateStatus(
        token: String,
        idAbsensi: Int,
        status: String,
        catatan: String
    ): String = withContext(Dispatchers.IO) {

        val body = JSONObject().apply {
            put("id_absensi", idAbsensi)
            put("status_verifikasi", status)
            put("catatan_admin", catatan)
        }

        val response = request(
            endpoint = "update_verifikasi_kegiatan.php",
            token = token,
            method = "POST",
            body = body
        )

        response.optString(
            "message",
            "Status absensi berhasil diperbarui."
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidasiAbsensiScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var data by remember {
        mutableStateOf<List<ValidasiKegiatan>>(emptyList())
    }

    var selectedFilter by remember {
        mutableStateOf("Semua")
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var isUpdating by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var successMessage by remember {
        mutableStateOf("")
    }

    var selectedItem by remember {
        mutableStateOf<ValidasiKegiatan?>(null)
    }

    var rejectionNote by remember {
        mutableStateOf("")
    }

    var showRejectDialog by remember {
        mutableStateOf(false)
    }

    var showDetailDialog by remember {
        mutableStateOf<ValidasiKegiatan?>(null)
    }

    fun loadData() {

        scope.launch {

            isLoading = true
            errorMessage = ""

            try {

                val token = SessionManager.getToken(context)

                if (token.isBlank()) {
                    throw Exception(
                        "Sesi Admin tidak ditemukan. Silakan login kembali."
                    )
                }

                data = VerifikasiKegiatanApi.ambilDaftar(token)

            } catch (e: Exception) {

                errorMessage = e.message
                    ?: "Gagal mengambil data absensi."

                Log.e(
                    "ValidasiAbsensi",
                    "Gagal mengambil data",
                    e
                )

            } finally {
                isLoading = false
            }
        }
    }

    fun updateStatus(
        item: ValidasiKegiatan,
        status: String,
        catatan: String = ""
    ) {

        if (isUpdating) return

        scope.launch {

            isUpdating = true
            errorMessage = ""
            successMessage = ""

            try {

                val token = SessionManager.getToken(context)

                if (token.isBlank()) {
                    throw Exception(
                        "Sesi Admin tidak ditemukan. Silakan login kembali."
                    )
                }

                val message = VerifikasiKegiatanApi.updateStatus(
                    token = token,
                    idAbsensi = item.id,
                    status = status,
                    catatan = catatan
                )

                successMessage = message
                showRejectDialog = false
                selectedItem = null
                rejectionNote = ""

                loadData()

            } catch (e: Exception) {

                errorMessage = e.message
                    ?: "Gagal memperbarui status."

                Log.e(
                    "ValidasiAbsensi",
                    "Gagal update status",
                    e
                )

            } finally {
                isUpdating = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadData()
    }

    val filteredData = when (selectedFilter) {
        "Menunggu" -> data.filter {
            it.status == "menunggu"
        }

        "Disetujui" -> data.filter {
            it.status == "valid"
        }

        "Ditolak" -> data.filter {
            it.status == "ditolak"
        }

        else -> data
    }

    val totalMenunggu = data.count {
        it.status == "menunggu"
    }

    val totalDisetujui = data.count {
        it.status == "valid"
    }

    val totalDitolak = data.count {
        it.status == "ditolak"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Validasi Absensi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Verifikasi absensi kegiatan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },

                actions = {
                    IconButton(
                        onClick = {
                            loadData()
                        },
                        enabled = !isLoading && !isUpdating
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
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues),

            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 24.dp
            ),

            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            item {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {

                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = 0.14f
                            )
                        ) {

                            Box(
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {

                            Text(
                                text = "Menunggu Validasi",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.85f
                                )
                            )

                            Text(
                                text = totalMenunggu.toString(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )

                            Text(
                                text = "Pengajuan absensi kegiatan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.75f
                                )
                            )
                        }
                    }
                }
            }

            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    ValidasiSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Menunggu",
                        value = totalMenunggu.toString(),
                        icon = Icons.Default.Schedule,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )

                    ValidasiSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Disetujui",
                        value = totalDisetujui.toString(),
                        icon = Icons.Default.CheckCircle,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    ValidasiSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Ditolak",
                        value = totalDitolak.toString(),
                        icon = Icons.Default.Warning,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            item {

                Column {

                    Text(
                        text = "Filter Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),

                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        listOf(
                            "Semua",
                            "Menunggu",
                            "Disetujui",
                            "Ditolak"
                        ).forEach { filter ->

                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = {
                                    selectedFilter = filter
                                },
                                label = {
                                    Text(filter)
                                }
                            )
                        }
                    }
                }
            }

            if (errorMessage.isNotBlank()) {

                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            TextButton(
                                onClick = {
                                    loadData()
                                }
                            ) {
                                Text("Coba lagi")
                            }
                        }
                    }
                }
            }

            if (successMessage.isNotBlank()) {

                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Text(
                            text = successMessage,
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {

                        Text(
                            text = "Daftar Pengajuan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "${filteredData.size} pengajuan ditemukan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = filteredData.size.toString(),
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 5.dp
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isLoading) {

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 35.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Mengambil data absensi...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

            } else if (filteredData.isEmpty()) {

                item {
                    EmptyValidasiState()
                }

            } else {

                items(
                    items = filteredData,
                    key = {
                        it.id
                    }
                ) { item ->

                    ValidasiCard(
                        item = item,

                        onApprove = {
                            updateStatus(
                                item = item,
                                status = "valid"
                            )
                        },

                        onReject = {
                            selectedItem = item
                            rejectionNote = ""
                            showRejectDialog = true
                        },

                        onDetail = {
                            showDetailDialog = item
                        },

                        isUpdating = isUpdating
                    )
                }
            }

            item {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {

                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {

                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {

                            Text(
                                text = "Informasi Validasi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Periksa data kegiatan, lokasi, waktu, dan bukti foto sebelum menyetujui pengajuan absensi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // DIALOG PENOLAKAN

    if (showRejectDialog && selectedItem != null) {

        AlertDialog(
            onDismissRequest = {
                if (!isUpdating) {
                    showRejectDialog = false
                }
            },

            title = {
                Text(
                    text = "Tolak Absensi Kegiatan",
                    fontWeight = FontWeight.Bold
                )
            },

            text = {
                Column {

                    Text(
                        text = "Pengajuan dari ${selectedItem?.nama} akan ditolak."
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = rejectionNote,
                        onValueChange = {
                            rejectionNote = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Catatan Admin")
                        },
                        placeholder = {
                            Text("Tuliskan alasan penolakan...")
                        },
                        minLines = 3,
                        enabled = !isUpdating
                    )
                }
            },

            confirmButton = {
                Button(
                    onClick = {
                        selectedItem?.let {
                            updateStatus(
                                item = it,
                                status = "ditolak",
                                catatan = rejectionNote.trim()
                            )
                        }
                    },
                    enabled = rejectionNote.isNotBlank() && !isUpdating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Ya, Tolak")
                    }
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        showRejectDialog = false
                    },
                    enabled = !isUpdating
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // DIALOG DETAIL

    showDetailDialog?.let { item ->

        AlertDialog(
            onDismissRequest = {
                showDetailDialog = null
            },

            title = {
                Text(
                    text = "Detail Pengajuan",
                    fontWeight = FontWeight.Bold
                )
            },

            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Text("Nama: ${item.nama}")
                    Text("NIK: ${item.nik}")
                    Text("Jabatan: ${item.jabatan}")
                    Text("Kegiatan: ${item.kegiatan}")
                    Text("Kategori: ${item.kategori}")
                    Text("Tanggal: ${item.tanggal}")
                    Text("Waktu: ${item.waktu}")
                    Text("Status: ${statusLabel(item.status)}")
                    Text("Koordinat: ${item.latitude}, ${item.longitude}")
                    Text("Akurasi GPS: ${item.akurasi}")

                    if (item.catatanAdmin.isNotBlank()) {
                        Text("Catatan Admin: ${item.catatanAdmin}")
                    }

                    if (item.latitude.isNotBlank() &&
                        item.longitude.isNotBlank()
                    ) {

                        TextButton(
                            onClick = {
                                val uri = Uri.parse(
                                    "https://www.google.com/maps/search/?api=1&query=${item.latitude},${item.longitude}"
                                )

                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        uri
                                    )
                                )
                            }
                        ) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.width(5.dp))

                            Text("Lihat lokasi di Google Maps")
                        }
                    }

                    if (item.fotoPath.isNotBlank()) {

                        TextButton(
                            onClick = {
                                val photoUrl = if (
                                    item.fotoPath.startsWith("http")
                                ) {
                                    item.fotoPath
                                } else {
                                    VERIFIKASI_BASE_URL +
                                            item.fotoPath.trimStart('/')
                                }

                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(photoUrl)
                                    )
                                )
                            }
                        ) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.width(5.dp))

                            Text("Buka foto bukti")
                        }
                    }
                }
            },

            confirmButton = {
                TextButton(
                    onClick = {
                        showDetailDialog = null
                    }
                ) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun ValidasiSummaryCard(
    modifier: Modifier,
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
    ) {

        Column(
            modifier = Modifier.padding(12.dp)
        ) {

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )

            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun ValidasiCard(
    item: ValidasiKegiatan,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDetail: () -> Unit,
    isUpdating: Boolean
) {

    val isWaiting = item.status == "menunggu"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {

                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = item.nama,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${item.jabatan} • NIK ${item.nik}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ValidasiStatusChip(
                    status = statusLabel(item.status)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            HorizontalDivider()

            Spacer(modifier = Modifier.height(12.dp))

            ValidasiInfoRow(
                icon = Icons.Default.Event,
                label = "Kegiatan",
                value = item.kegiatan
            )

            ValidasiInfoRow(
                icon = Icons.Default.Event,
                label = "Kategori",
                value = item.kategori
            )

            ValidasiInfoRow(
                icon = Icons.Default.Schedule,
                label = "Tanggal",
                value = item.tanggal
            )

            ValidasiInfoRow(
                icon = Icons.Default.Schedule,
                label = "Waktu",
                value = item.waktu
            )

            ValidasiInfoRow(
                icon = Icons.Default.LocationOn,
                label = "Koordinat",
                value = if (
                    item.latitude.isNotBlank() &&
                    item.longitude.isNotBlank()
                ) {
                    "${item.latitude}, ${item.longitude}"
                } else {
                    "-"
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onDetail,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(modifier = Modifier.width(7.dp))

                Text("Lihat Detail dan Bukti")
            }

            if (item.catatanAdmin.isNotBlank()) {

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Catatan Admin: ${item.catatanAdmin}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (isWaiting) {

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(11.dp)
                    ) {

                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Text("Setujui")
                    }

                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {

                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Text("Tolak")
                    }
                }
            }
        }
    }
}

private fun statusLabel(status: String): String {
    return when (status.lowercase()) {
        "menunggu" -> "Menunggu"
        "valid" -> "Disetujui"
        "ditolak" -> "Ditolak"
        else -> status
    }
}

@Composable
private fun ValidasiStatusChip(
    status: String
) {

    val containerColor = when (status) {
        "Menunggu" -> MaterialTheme.colorScheme.secondaryContainer
        "Disetujui" -> MaterialTheme.colorScheme.primaryContainer
        "Ditolak" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val contentColor = when (status) {
        "Menunggu" -> MaterialTheme.colorScheme.onSecondaryContainer
        "Disetujui" -> MaterialTheme.colorScheme.onPrimaryContainer
        "Ditolak" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {

        Text(
            text = status,
            modifier = Modifier.padding(
                horizontal = 9.dp,
                vertical = 5.dp
            ),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor
        )
    }
}

@Composable
private fun ValidasiInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = label,
            modifier = Modifier.width(75.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyValidasiState() {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                modifier = Modifier.size(42.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Tidak ada pengajuan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Belum ada data pada filter yang dipilih.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
