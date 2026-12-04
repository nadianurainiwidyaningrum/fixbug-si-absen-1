
package com.example.si_absen.ui.dukuh

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.example.si_absen.ui.data.ApiService
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TambahKegiatanDusunScreen(
    navController: NavController
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var namaKegiatan by remember { mutableStateOf("") }
    var lokasi by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }

    var tanggalApi by remember {
        mutableStateOf(formatTanggalApi(System.currentTimeMillis()))
    }

    var tanggalTampil by remember {
        mutableStateOf(formatTanggalTampil(System.currentTimeMillis()))
    }

    var tampilDatePicker by remember { mutableStateOf(false) }

    var fotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fotoFile by remember { mutableStateOf<File?>(null) }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }

    var sedangMengambilLokasi by remember { mutableStateOf(false) }
    var sedangMenyimpan by remember { mutableStateOf(false) }
    var pesanLokasi by remember {
        mutableStateOf("Lokasi belum diambil")
    }

    val datePickerState = rememberDatePickerState()

    val formValid =
        namaKegiatan.isNotBlank() &&
                tanggalApi.isNotBlank() &&
                deskripsi.isNotBlank()

    fun tampilkanPesan(pesan: String) {
        scope.launch {
            snackbarHostState.showSnackbar(pesan)
        }
    }

    // =====================================================
    // KAMERA
    // =====================================================

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->

        if (bitmap != null) {
            try {
                val file = File(
                    context.cacheDir,
                    "kegiatan_dusun_${System.currentTimeMillis()}.jpg"
                )

                FileOutputStream(file).use { output ->
                    bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        85,
                        output
                    )
                    output.flush()
                }

                fotoBitmap = bitmap
                fotoFile = file

                tampilkanPesan("Foto berhasil diambil.")
            } catch (e: Exception) {
                tampilkanPesan(
                    "Gagal menyimpan foto: ${e.message ?: "Kesalahan tidak diketahui"}"
                )
            }
        }
    }

    // =====================================================
    // GPS
    // =====================================================

    fun ambilLokasiPerangkat() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) {
            tampilkanPesan("Izin lokasi belum diberikan.")
            return
        }

        try {
            val locationManager = context.getSystemService(
                Context.LOCATION_SERVICE
            ) as LocationManager

            val provider = when {
                fineGranted &&
                        locationManager.isProviderEnabled(
                            LocationManager.GPS_PROVIDER
                        ) -> LocationManager.GPS_PROVIDER

                locationManager.isProviderEnabled(
                    LocationManager.NETWORK_PROVIDER
                ) -> LocationManager.NETWORK_PROVIDER

                else -> null
            }

            if (provider == null) {
                sedangMengambilLokasi = false
                pesanLokasi = "GPS atau layanan lokasi belum aktif."
                tampilkanPesan(pesanLokasi)
                return
            }

            sedangMengambilLokasi = true
            pesanLokasi = "Sedang mengambil lokasi..."

            val listener = object : LocationListener {

                override fun onLocationChanged(location: Location) {
                    latitude = location.latitude
                    longitude = location.longitude

                    sedangMengambilLokasi = false
                    pesanLokasi = "Lokasi berhasil diperoleh."

                    tampilkanPesan("Lokasi berhasil diperbarui.")
                }

                override fun onProviderEnabled(provider: String) {}

                override fun onProviderDisabled(provider: String) {
                    sedangMengambilLokasi = false
                    pesanLokasi = "Penyedia lokasi dinonaktifkan."
                }

                @Deprecated("Deprecated in Android")
                override fun onStatusChanged(
                    provider: String?,
                    status: Int,
                    extras: Bundle?
                ) {}
            }

            locationManager.requestSingleUpdate(
                provider,
                listener,
                Looper.getMainLooper()
            )

        } catch (e: SecurityException) {
            sedangMengambilLokasi = false
            pesanLokasi = "Izin lokasi tidak tersedia."
            tampilkanPesan(pesanLokasi)
        } catch (e: Exception) {
            sedangMengambilLokasi = false
            pesanLokasi = "Gagal mengambil lokasi."
            tampilkanPesan(
                e.message ?: "Terjadi kesalahan saat mengambil GPS."
            )
        }
    }

    val locationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val granted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (granted) {
                ambilLokasiPerangkat()
            } else {
                tampilkanPesan(
                    "Izin lokasi diperlukan untuk mengambil koordinat."
                )
            }
        }

    // =====================================================
    // SIMPAN KE API
    // =====================================================

    fun simpanKegiatan() {
        if (namaKegiatan.isBlank()) {
            tampilkanPesan("Nama kegiatan wajib diisi.")
            return
        }

        if (deskripsi.isBlank()) {
            tampilkanPesan("Deskripsi kegiatan wajib diisi.")
            return
        }

        if (tanggalApi.isBlank()) {
            tampilkanPesan("Tanggal kegiatan wajib dipilih.")
            return
        }

        if (sedangMenyimpan) return

        scope.launch {
            sedangMenyimpan = true

            try {
                val hasil = ApiService.tambahKegiatanDusun(
                    context,
                    namaKegiatan.trim(),
                    tanggalApi,
                    lokasi.trim(),
                    deskripsi.trim(),
                    latitude,
                    longitude,
                    fotoFile
                )

                if (hasil.success) {
                    snackbarHostState.showSnackbar(
                        hasil.message.ifBlank {
                            "Kegiatan berhasil diajukan."
                        }
                    )

                    navController.popBackStack()
                } else {
                    snackbarHostState.showSnackbar(
                        hasil.message.ifBlank {
                            "Kegiatan gagal disimpan."
                        }
                    )
                }

            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    e.message ?: "Tidak dapat terhubung ke server."
                )
            } finally {
                sedangMenyimpan = false
            }
        }
    }

    Scaffold(
        containerColor = colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Tambah Kegiatan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Ajukan kegiatan wilayah dusun",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {

            Spacer(modifier = Modifier.height(8.dp))

            // HEADER

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = colorScheme.primary
                )
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(15.dp),
                        color = colorScheme.onPrimary.copy(alpha = 0.15f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = colorScheme.onPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pengajuan Kegiatan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimary
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        Text(
                            text = "Lengkapi informasi kegiatan yang akan dilaksanakan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // INFORMASI KEGIATAN

            FormSectionTitle(
                title = "Informasi Kegiatan",
                icon = Icons.Default.Description
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = namaKegiatan,
                onValueChange = { namaKegiatan = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Nama Kegiatan") },
                placeholder = {
                    Text("Contoh: Kerja Bakti Dusun")
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null
                    )
                },
                enabled = !sedangMenyimpan
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = tanggalTampil,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                readOnly = true,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Tanggal Kegiatan") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            tampilDatePicker = true
                        },
                        enabled = !sedangMenyimpan
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Pilih tanggal"
                        )
                    }
                },
                enabled = !sedangMenyimpan
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = lokasi,
                onValueChange = { lokasi = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Lokasi Kegiatan") },
                placeholder = {
                    Text("Contoh: Balai Dusun Klepu")
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null
                    )
                },
                enabled = !sedangMenyimpan
            )

            Spacer(modifier = Modifier.height(22.dp))

            // DOKUMENTASI

            FormSectionTitle(
                title = "Dokumentasi",
                icon = Icons.Default.CameraAlt
            )

            Spacer(modifier = Modifier.height(10.dp))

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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .background(
                                color = colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (fotoBitmap != null) {
                            Image(
                                bitmap = fotoBitmap!!.asImageBitmap(),
                                contentDescription = "Foto kegiatan",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    modifier = Modifier.size(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(27.dp),
                                            tint = colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = "Belum Ada Foto",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface
                                )

                                Spacer(modifier = Modifier.height(3.dp))

                                Text(
                                    text = "Tambahkan dokumentasi kegiatan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            cameraLauncher.launch(null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !sedangMenyimpan
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = if (fotoFile == null) {
                                "Ambil Foto"
                            } else {
                                "Ambil Ulang Foto"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (fotoFile != null) {
                        TextButton(
                            onClick = {
                                fotoBitmap = null
                                fotoFile?.delete()
                                fotoFile = null
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Hapus Foto")
                        }
                    }

                    Text(
                        text = "Foto bersifat opsional. Format JPG dengan ukuran maksimal 5 MB.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // LOKASI GPS

            FormSectionTitle(
                title = "Koordinat Lokasi",
                icon = Icons.Default.LocationOn
            )

            Spacer(modifier = Modifier.height(10.dp))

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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lokasi Perangkat",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = pesanLokasi,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        if (latitude != null && longitude != null) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Lokasi tersedia",
                                tint = colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    HorizontalDivider(
                        color = colorScheme.outlineVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    LocationDataRow(
                        label = "Latitude",
                        value = latitude?.toString() ?: "Belum tersedia"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LocationDataRow(
                        label = "Longitude",
                        value = longitude?.toString() ?: "Belum tersedia"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            val fineGranted =
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED

                            val coarseGranted =
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED

                            if (fineGranted || coarseGranted) {
                                ambilLokasiPerangkat()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !sedangMengambilLokasi &&
                                !sedangMenyimpan
                    ) {
                        if (sedangMengambilLokasi) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (
                                    latitude != null && longitude != null
                                ) {
                                    Icons.Default.Refresh
                                } else {
                                    Icons.Default.MyLocation
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = if (sedangMengambilLokasi) {
                                "Mengambil Lokasi..."
                            } else if (
                                latitude != null && longitude != null
                            ) {
                                "Perbarui Lokasi"
                            } else {
                                "Ambil Lokasi GPS"
                            }
                        )
                    }

                    Text(
                        text = "Koordinat akan dikirim bersama pengajuan kegiatan. Pengambilan lokasi membutuhkan GPS atau layanan lokasi yang aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // DESKRIPSI

            FormSectionTitle(
                title = "Deskripsi Kegiatan",
                icon = Icons.Default.Description
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = deskripsi,
                onValueChange = { deskripsi = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                shape = RoundedCornerShape(14.dp),
                minLines = 5,
                label = { Text("Deskripsi") },
                placeholder = {
                    Text(
                        "Jelaskan tujuan, kegiatan, atau informasi tambahan..."
                    )
                },
                enabled = !sedangMenyimpan
            )

            Spacer(modifier = Modifier.height(24.dp))

            // SIMPAN

            Button(
                onClick = {
                    simpanKegiatan()
                },
                enabled = formValid &&
                        !sedangMenyimpan &&
                        !sedangMengambilLokasi,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                )
            ) {
                if (sedangMenyimpan) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (sedangMenyimpan) {
                        "Menyimpan..."
                    } else {
                        "Simpan Kegiatan"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Setelah disimpan, kegiatan akan masuk ke proses validasi Admin.",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }

    // DATE PICKER

    if (tampilDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                tampilDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedDate =
                            datePickerState.selectedDateMillis

                        if (selectedDate != null) {
                            tanggalApi = formatTanggalApi(selectedDate)
                            tanggalTampil = formatTanggalTampil(selectedDate)
                        }

                        tampilDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        tampilDatePicker = false
                    }
                ) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

// =====================================================
// FORMAT TANGGAL
// =====================================================

private fun formatTanggalApi(millis: Long): String {
    val formatter = SimpleDateFormat(
        "yyyy-MM-dd",
        Locale.US
    ).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    return formatter.format(Date(millis))
}

private fun formatTanggalTampil(millis: Long): String {
    val formatter = SimpleDateFormat(
        "dd MMMM yyyy",
        Locale("id", "ID")
    ).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    return formatter.format(Date(millis))
}

// =====================================================
// KOMPONEN FORM
// =====================================================

@Composable
private fun FormSectionTitle(
    title: String,
    icon: ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LocationDataRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}