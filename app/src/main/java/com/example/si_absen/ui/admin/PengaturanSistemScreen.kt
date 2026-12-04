
package com.example.si_absen.ui.admin

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.PengaturanSistemApi
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PengaturanSistemScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var radius by remember { mutableStateOf("25") }
    var toleransi by remember { mutableStateOf("15") }

    var jamMasukPegawai by remember { mutableStateOf("08:00") }
    var jamMasukDukuh by remember { mutableStateOf("fleksibel") }
    var jamPulang by remember { mutableStateOf("16:00") }
    var jamPulangJumat by remember { mutableStateOf("15:00") }

    var gpsAktif by remember { mutableStateOf(true) }
    var fotoAktif by remember { mutableStateOf(true) }
    var notifikasiAktif by remember { mutableStateOf(true) }
    var offlineSyncAktif by remember { mutableStateOf(true) }

    var batasPerangkat by remember { mutableStateOf("2") }
    var masaSesi by remember { mutableStateOf("7") }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var dataLoaded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun tampilkanPesan(pesan: String) {
        Toast.makeText(context, pesan, Toast.LENGTH_SHORT).show()
    }

    fun isiPengaturan(data: PengaturanSistemApi) {
        radius = data.radiusAbsensiMeter.toString()
        toleransi = data.toleransiMenit.toString()

        jamMasukPegawai = data.jamMasukPegawai
        jamMasukDukuh = data.jamMasukDukuh
        jamPulang = data.jamPulang
        jamPulangJumat = data.jamPulangJumat

        gpsAktif = data.validasiGps
        fotoAktif = data.wajibFoto
        notifikasiAktif = data.notifikasiAktif
        offlineSyncAktif = data.offlineSyncAktif

        batasPerangkat = data.batasPerangkat.toString()
        masaSesi = data.masaSesiTidakAktif.toString()
    }

    fun muatPengaturan() {
        scope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response = ApiService.getPengaturanSistem(context)

                isiPengaturan(response.pengaturan)
                dataLoaded = true

            } catch (e: Exception) {
                errorMessage = e.message
                    ?: "Gagal mengambil pengaturan sistem."

                tampilkanPesan(errorMessage!!)
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        muatPengaturan()
    }

    fun formatJamValid(jam: String): Boolean {
        return Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
            .matches(jam.trim())
    }

    fun simpanPengaturan() {

        val radiusValue = radius.toIntOrNull()
        val toleransiValue = toleransi.toIntOrNull()
        val perangkatValue = batasPerangkat.toIntOrNull()
        val sesiValue = masaSesi.toIntOrNull()

        if (radiusValue == null || radiusValue !in 1..5000) {
            tampilkanPesan("Radius harus antara 1 sampai 5000 meter.")
            return
        }

        if (toleransiValue == null || toleransiValue !in 0..180) {
            tampilkanPesan("Toleransi harus antara 0 sampai 180 menit.")
            return
        }

        if (perangkatValue == null || perangkatValue !in 1..10) {
            tampilkanPesan("Batas perangkat harus antara 1 sampai 10.")
            return
        }

        if (sesiValue == null || sesiValue !in 1..365) {
            tampilkanPesan("Masa sesi harus antara 1 sampai 365 hari.")
            return
        }

        if (!formatJamValid(jamMasukPegawai)) {
            tampilkanPesan("Format jam masuk Pegawai harus HH:mm.")
            return
        }

        if (
            jamMasukDukuh.trim().lowercase() != "fleksibel" &&
            !formatJamValid(jamMasukDukuh)
        ) {
            tampilkanPesan("Jam masuk Dukuh harus HH:mm atau fleksibel.")
            return
        }

        if (!formatJamValid(jamPulang)) {
            tampilkanPesan("Format jam pulang harus HH:mm.")
            return
        }

        if (!formatJamValid(jamPulangJumat)) {
            tampilkanPesan("Format jam pulang Jumat harus HH:mm.")
            return
        }

        val pengaturan = PengaturanSistemApi(
            batasPerangkat = perangkatValue,
            jamMasukPegawai = jamMasukPegawai.trim(),
            jamMasukDukuh = jamMasukDukuh.trim().lowercase(),
            jamPulang = jamPulang.trim(),
            jamPulangJumat = jamPulangJumat.trim(),
            masaSesiTidakAktif = sesiValue,
            notifikasiAktif = notifikasiAktif,
            offlineSyncAktif = offlineSyncAktif,
            radiusAbsensiMeter = radiusValue,
            toleransiMenit = toleransiValue,
            validasiGps = gpsAktif,
            wajibFoto = fotoAktif
        )

        scope.launch {
            isSaving = true

            try {
                val response = ApiService.simpanPengaturanSistem(
                    context,
                    pengaturan
                )

                if (response.success) {
                    tampilkanPesan(
                        response.message.ifBlank {
                            "Pengaturan berhasil disimpan."
                        }
                    )

                    dataLoaded = true
                    errorMessage = null
                } else {
                    tampilkanPesan(
                        response.message.ifBlank {
                            "Pengaturan gagal disimpan."
                        }
                    )
                }

            } catch (e: Exception) {
                tampilkanPesan(
                    e.message ?: "Terjadi kesalahan saat menyimpan pengaturan."
                )
            } finally {
                isSaving = false
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Pengaturan Sistem",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Konfigurasi aturan dan fitur SI ABSEN",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Konfigurasi SI ABSEN",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            Text(
                                text = "Atur aturan presensi yang digunakan oleh seluruh pengguna.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.85f
                                )
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Text("Mengambil pengaturan dari server...")
                        }
                    }
                }
            }

            if (errorMessage != null && !dataLoaded) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = errorMessage ?: "Gagal memuat data.",
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = { muatPengaturan() }
                            ) {
                                Text("Coba Muat Ulang")
                            }
                        }
                    }
                }
            }

            if (dataLoaded) {

                item {
                    SectionHeader(
                        title = "Aturan Absensi",
                        description = "Tentukan batas lokasi dan toleransi keterlambatan."
                    )
                }

                item {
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
                        Column(modifier = Modifier.padding(16.dp)) {

                            NumberSettingField(
                                value = radius,
                                onValueChange = { radius = it },
                                title = "Radius Absensi",
                                placeholder = "Contoh: 25",
                                description = "Jarak maksimal pegawai dari titik kantor.",
                                unit = "Meter",
                                icon = Icons.Default.GpsFixed
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            NumberSettingField(
                                value = toleransi,
                                onValueChange = { toleransi = it },
                                title = "Toleransi Keterlambatan",
                                placeholder = "Contoh: 15",
                                description = "Batas waktu toleransi setelah jam masuk.",
                                unit = "Menit",
                                icon = Icons.Default.AccessTime
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Jam Kerja",
                        description = "Atur jadwal presensi Pegawai dan Dukuh."
                    )
                }

                item {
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
                        Column(modifier = Modifier.padding(16.dp)) {

                            TimeSettingRow(
                                icon = Icons.Default.AccessTime,
                                title = "Jam Masuk Pegawai",
                                description = "Jam mulai presensi masuk Pegawai.",
                                value = jamMasukPegawai,
                                onValueChange = { jamMasukPegawai = it }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            TimeSettingRow(
                                icon = Icons.Default.AccessTime,
                                title = "Jam Masuk Dukuh",
                                description = "Isi fleksibel jika jam masuk Dukuh tidak ditentukan.",
                                value = jamMasukDukuh,
                                onValueChange = { jamMasukDukuh = it }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            TimeSettingRow(
                                icon = Icons.Default.AccessTime,
                                title = "Jam Pulang",
                                description = "Waktu standar presensi pulang.",
                                value = jamPulang,
                                onValueChange = { jamPulang = it }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            TimeSettingRow(
                                icon = Icons.Default.AccessTime,
                                title = "Jam Pulang Jumat",
                                description = "Waktu standar pulang khusus hari Jumat.",
                                value = jamPulangJumat,
                                onValueChange = { jamPulangJumat = it }
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Fitur Sistem",
                        description = "Aktifkan fitur yang digunakan dalam proses presensi."
                    )
                }

                item {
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
                        Column {

                            SystemFeatureRow(
                                icon = Icons.Default.GpsFixed,
                                title = "Validasi GPS",
                                description = "Gunakan lokasi perangkat untuk memvalidasi radius.",
                                checked = gpsAktif,
                                onCheckedChange = { gpsAktif = it }
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            SystemFeatureRow(
                                icon = Icons.Default.CameraAlt,
                                title = "Wajib Foto",
                                description = "Pengguna mengambil foto saat melakukan presensi.",
                                checked = fotoAktif,
                                onCheckedChange = { fotoAktif = it }
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            SystemFeatureRow(
                                icon = Icons.Default.Notifications,
                                title = "Notifikasi",
                                description = "Aktifkan pemberitahuan terkait aktivitas absensi.",
                                checked = notifikasiAktif,
                                onCheckedChange = { notifikasiAktif = it }
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            SystemFeatureRow(
                                icon = Icons.Default.Sync,
                                title = "Offline Sync",
                                description = "Izinkan data presensi tersinkronisasi saat internet tersedia.",
                                checked = offlineSyncAktif,
                                onCheckedChange = { offlineSyncAktif = it }
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Keamanan Akun",
                        description = "Atur batas perangkat dan masa aktif sesi pengguna."
                    )
                }

                item {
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
                        Column(modifier = Modifier.padding(16.dp)) {

                            NumberSettingField(
                                value = batasPerangkat,
                                onValueChange = { batasPerangkat = it },
                                title = "Batas Perangkat",
                                placeholder = "Contoh: 2",
                                description = "Maksimal perangkat yang dapat digunakan per akun.",
                                unit = "Perangkat",
                                icon = Icons.Default.Settings
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            NumberSettingField(
                                value = masaSesi,
                                onValueChange = { masaSesi = it },
                                title = "Masa Sesi Tidak Aktif",
                                placeholder = "Contoh: 7",
                                description = "Pengguna harus login kembali setelah tidak aktif selama periode ini.",
                                unit = "Hari",
                                icon = Icons.Default.AccessTime
                            )
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(17.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )

                                Spacer(modifier = Modifier.width(9.dp))

                                Text(
                                    text = "Ringkasan Konfigurasi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            ConfigurationSummaryRow(
                                title = "Radius Presensi",
                                value = "$radius Meter"
                            )

                            ConfigurationSummaryRow(
                                title = "Jam Masuk Pegawai",
                                value = jamMasukPegawai
                            )

                            ConfigurationSummaryRow(
                                title = "Jam Masuk Dukuh",
                                value = jamMasukDukuh
                            )

                            ConfigurationSummaryRow(
                                title = "Jam Pulang",
                                value = jamPulang
                            )

                            ConfigurationSummaryRow(
                                title = "Jam Pulang Jumat",
                                value = jamPulangJumat
                            )

                            ConfigurationSummaryRow(
                                title = "Toleransi",
                                value = "$toleransi Menit"
                            )

                            ConfigurationSummaryRow(
                                title = "Validasi GPS",
                                value = if (gpsAktif) "Aktif" else "Nonaktif"
                            )

                            ConfigurationSummaryRow(
                                title = "Wajib Foto",
                                value = if (fotoAktif) "Aktif" else "Nonaktif"
                            )

                            ConfigurationSummaryRow(
                                title = "Notifikasi",
                                value = if (notifikasiAktif) "Aktif" else "Nonaktif"
                            )

                            ConfigurationSummaryRow(
                                title = "Offline Sync",
                                value = if (offlineSyncAktif) "Aktif" else "Nonaktif"
                            )

                            ConfigurationSummaryRow(
                                title = "Batas Perangkat",
                                value = "$batasPerangkat Perangkat"
                            )

                            ConfigurationSummaryRow(
                                title = "Masa Sesi",
                                value = "$masaSesi Hari"
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = { simpanPengaturan() },
                        enabled = !isSaving && !isLoading && dataLoaded,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text("Menyimpan...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = "Simpan Pengaturan",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberSettingField(
    value: String,
    onValueChange: (String) -> Unit,
    title: String,
    placeholder: String,
    description: String,
    unit: String,
    icon: ImageVector
) {
    OutlinedTextField(
        value = value,
        onValueChange = {
            if (it.all { char -> char.isDigit() }) {
                onValueChange(it)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        label = { Text(title) },
        placeholder = { Text(placeholder) },
        supportingText = { Text(description) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        },
        trailingIcon = {
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number
        )
    )
}

@Composable
private fun SectionHeader(
    title: String,
    description: String
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimeSettingRow(
    icon: ImageVector,
    title: String,
    description: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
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
                modifier = Modifier.size(21.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                placeholder = { Text("HH:mm") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text
                )
            )
        }
    }
}

@Composable
private fun SystemFeatureRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 14.dp
            ),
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
                modifier = Modifier.size(21.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ConfigurationSummaryRow(
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                alpha = 0.75f
            )
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
