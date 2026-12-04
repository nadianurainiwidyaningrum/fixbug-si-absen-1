package com.example.siabsen.ui.Pegawai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

private const val LAT_KANTOR = -7.649075
private const val LNG_KANTOR = 110.3923238
private const val RADIUS_ABSENSI = 25

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LokasiAbsensiScreen() {

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var isRefreshing by remember { mutableStateOf(false) }
    var latitude by remember { mutableStateOf("--") }
    var longitude by remember { mutableStateOf("--") }
    var jarakSaatIni by remember { mutableStateOf("--") }
    var akurasiGPS by remember { mutableStateOf("--") }

    var statusLokasi by remember {
        mutableStateOf("Belum Diperiksa")
    }

    var statusPesan by remember {
        mutableStateOf("Tekan tombol untuk mengambil lokasi GPS perangkat Anda.")
    }

    var lokasiBerhasil by remember {
        mutableStateOf(false)
    }

    fun perbaruiLokasi() {
        if (isRefreshing) return

        scope.launch {
            isRefreshing = true
            statusPesan = "Sedang mengambil koordinat GPS terbaru..."

            try {
                val lokasi = ambilLokasiGPS(context)

                if (lokasi == null) {
                    lokasiBerhasil = false
                    statusLokasi = "Lokasi Tidak Tersedia"
                    statusPesan =
                        "GPS belum mendapatkan lokasi. Pastikan GPS aktif dan coba kembali."
                    return@launch
                }

                latitude = String.format(
                    Locale.US,
                    "%.6f",
                    lokasi.latitude
                )

                longitude = String.format(
                    Locale.US,
                    "%.6f",
                    lokasi.longitude
                )

                akurasiGPS = "${lokasi.accuracy.roundToInt()} meter"

                // Koordinat kantor sebagai titik pembanding
                val lokasiKantor = Location("Lokasi Kantor").apply {
                    this.latitude = LAT_KANTOR
                    this.longitude = LNG_KANTOR
                }

                // Menghitung jarak GPS perangkat ke kantor
                val jarak = lokasi.distanceTo(lokasiKantor)
                val jarakMeter = jarak.roundToInt()

                jarakSaatIni = "$jarakMeter meter"

                if (lokasi.accuracy > 50f) {
                    lokasiBerhasil = false
                    statusLokasi = "Akurasi GPS Lemah"
                    statusPesan =
                        "Akurasi GPS saat ini ${lokasi.accuracy.roundToInt()} meter. " +
                                "Coba pindah ke area terbuka dan perbarui lokasi."
                } else if (jarak <= RADIUS_ABSENSI) {
                    lokasiBerhasil = true
                    statusLokasi = "Dalam Radius"
                    statusPesan =
                        "Lokasi perangkat berada dalam radius absensi kantor."
                } else {
                    lokasiBerhasil = false
                    statusLokasi = "Di Luar Radius"
                    statusPesan =
                        "Lokasi perangkat berada di luar radius absensi kantor."
                }

            } catch (e: SecurityException) {
                lokasiBerhasil = false
                statusLokasi = "Izin Lokasi Ditolak"
                statusPesan =
                    "Aplikasi membutuhkan izin lokasi untuk melakukan verifikasi."

            } catch (e: Exception) {
                lokasiBerhasil = false
                statusLokasi = "Gagal Memperbarui"
                statusPesan =
                    e.message ?: "Terjadi kesalahan saat mengambil lokasi GPS."
            } finally {
                isRefreshing = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->

        val diizinkan = permissions.values.any { it }

        if (diizinkan || memilikiIzinLokasi(context)) {
            perbaruiLokasi()
        } else {
            statusLokasi = "Izin Lokasi Ditolak"
            statusPesan =
                "Aktifkan izin lokasi melalui pengaturan aplikasi."
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Lokasi Absensi",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Verifikasi lokasi sebelum absensi",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Spacer(modifier = Modifier.height(2.dp))

            // HEADER STATUS LOKASI
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(27.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column {
                            Text(
                                text = "Status Lokasi",
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.8f
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = statusLokasi,
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.2f
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Column {
                            Text(
                                text = "Jarak ke kantor",
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.75f
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            Text(
                                text = jarakSaatIni,
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = 0.14f
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = 7.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Text(
                                    text = if (lokasiBerhasil) "Valid" else "Belum Valid",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // INFORMASI STATUS
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = statusPesan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // LOKASI KANTOR
            LocationCard(
                title = "Lokasi Kantor",
                subtitle = "Titik acuan verifikasi absensi",
                icon = Icons.Default.LocationOn
            ) {
                LocationInfoRow(
                    label = "Nama lokasi",
                    value = "Kalurahan Purwobinangun"
                )

                LocationInfoRow(
                    label = "Latitude",
                    value = LAT_KANTOR.toString()
                )

                LocationInfoRow(
                    label = "Longitude",
                    value = LNG_KANTOR.toString()
                )

                LocationInfoRow(
                    label = "Radius absensi",
                    value = "$RADIUS_ABSENSI Meter"
                )
            }

            // LOKASI PERANGKAT
            LocationCard(
                title = "Lokasi Saya",
                subtitle = "Koordinat GPS perangkat saat ini",
                icon = Icons.Default.MyLocation
            ) {
                LocationInfoRow(
                    label = "Latitude",
                    value = latitude
                )

                LocationInfoRow(
                    label = "Longitude",
                    value = longitude
                )

                LocationInfoRow(
                    label = "Jarak ke kantor",
                    value = jarakSaatIni
                )

                LocationInfoRow(
                    label = "Akurasi GPS",
                    value = akurasiGPS
                )
            }

            // TOMBOL PERBARUI LOKASI
            Button(
                onClick = {
                    if (memilikiIzinLokasi(context)) {
                        perbaruiLokasi()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = !isRefreshing
            ) {

                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(text = "Mengambil Lokasi...")
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "Perbarui Lokasi",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

private fun memilikiIzinLokasi(context: Context): Boolean {
    val fineLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val coarseLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    return fineLocation || coarseLocation
}

@SuppressLint("MissingPermission")
private suspend fun ambilLokasiGPS(context: Context): Location? {

    val locationManager = context.getSystemService(
        Context.LOCATION_SERVICE
    ) as LocationManager

    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER
    ).filter { provider ->
        try {
            locationManager.isProviderEnabled(provider)
        } catch (e: Exception) {
            false
        }
    }

    if (providers.isEmpty()) {
        throw IllegalStateException(
            "GPS perangkat belum aktif. Aktifkan lokasi terlebih dahulu."
        )
    }

    var listenerAktif: LocationListener? = null

    try {
        return withTimeoutOrNull(20_000L) {

            suspendCancellableCoroutine { continuation ->

                val listener = object : LocationListener {

                    override fun onLocationChanged(location: Location) {
                        if (
                            location.hasAccuracy() &&
                            location.accuracy > 0f &&
                            continuation.isActive
                        ) {
                            continuation.resume(location)
                        }
                    }

                    override fun onProviderEnabled(provider: String) {}

                    override fun onProviderDisabled(provider: String) {}

                    @Deprecated("Deprecated in Android")
                    override fun onStatusChanged(
                        provider: String?,
                        status: Int,
                        extras: Bundle?
                    ) {}
                }

                listenerAktif = listener

                continuation.invokeOnCancellation {
                    try {
                        locationManager.removeUpdates(listener)
                    } catch (_: Exception) {
                    }
                }

                try {
                    providers.forEach { provider ->
                        locationManager.requestLocationUpdates(
                            provider,
                            1000L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                    }
                } catch (e: SecurityException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                } catch (e: Exception) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }
            }
        }
    } finally {
        listenerAktif?.let { listener ->
            try {
                locationManager.removeUpdates(listener)
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
private fun LocationCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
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
            modifier = Modifier.padding(16.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            content()
        }
    }
}

@Composable
private fun LocationInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
