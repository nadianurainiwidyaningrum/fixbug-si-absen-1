
@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.si_absen.ui.admin

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.LaporanAdminResponse
import com.example.si_absen.ui.data.PegawaiApi
import com.example.si_absen.ui.data.DukuhApi
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Composable
fun LaporanScreen(
    navController: NavController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var periode by remember {
        mutableStateOf(
            SimpleDateFormat("MMMM yyyy", Locale("id", "ID"))
                .format(Date())
        )
    }

    var jenisLaporan by remember { mutableStateOf("Semua Data") }

    var laporan by remember {
        mutableStateOf<LaporanAdminResponse?>(null)
    }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    // =====================================================
    // DATA PEGAWAI DAN DUKUH
    // =====================================================

    var daftarPegawai by remember {
        mutableStateOf<List<PegawaiApi>>(emptyList())
    }

    var daftarDukuh by remember {
        mutableStateOf<List<DukuhApi>>(emptyList())
    }

    var userIdDipilih by remember {
        mutableStateOf("")
    }

    var namaDipilih by remember {
        mutableStateOf("")
    }

    var dropdownNamaTerbuka by remember {
        mutableStateOf(false)
    }

    var isLoadingNama by remember {
        mutableStateOf(false)
    }

    var errorNama by remember {
        mutableStateOf("")
    }

    var fileExcel by remember { mutableStateOf<ByteArray?>(null) }
    var filePdf by remember { mutableStateOf<ByteArray?>(null) }

    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null && fileExcel != null) {
            simpanFile(context, uri, fileExcel!!, "Excel")
        }
        fileExcel = null
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && filePdf != null) {
            simpanFile(context, uri, filePdf!!, "PDF")
        }
        filePdf = null
    }

    // =====================================================
    // FORMAT PERIODE
    // =====================================================

    fun formatPeriodeKeApi(nilai: String): String {
        return try {
            val formatInput = SimpleDateFormat(
                "MMMM yyyy",
                Locale("id", "ID")
            )
            formatInput.isLenient = false

            val tanggal = formatInput.parse(nilai)
                ?: return ""

            SimpleDateFormat("yyyy-MM", Locale.US).format(tanggal)
        } catch (e: Exception) {
            ""
        }
    }

    // =====================================================
    // FORMAT JENIS LAPORAN
    // =====================================================

    fun formatJenisLaporan(nilai: String): String {
        return when (nilai) {
            "Semua Data" -> "semua_data"
            "Semua Pegawai" -> "semua_pegawai"
            "Per Pegawai" -> "per_pegawai"
            "Semua Dukuh" -> "semua_dukuh"
            "Per Dukuh" -> "per_dukuh"
            else -> "semua_data"
        }
    }

    // =====================================================
    // MEMUAT DAFTAR NAMA
    // =====================================================

    suspend fun muatDaftarNama(jenis: String) {
        try {
            isLoadingNama = true
            errorNama = ""

            when (jenis) {
                "Per Pegawai" -> {
                    val hasil = ApiService.getDataPegawai(context)
                    daftarPegawai = hasil.pegawai
                }

                "Per Dukuh" -> {
                    val hasil = ApiService.getDataDukuh(context)
                    daftarDukuh = hasil.dukuh
                }
            }
        } catch (e: Exception) {
            errorNama = e.message
                ?: "Gagal mengambil daftar nama."
        } finally {
            isLoadingNama = false
        }
    }

    // =====================================================
    // MEMUAT LAPORAN
    // =====================================================

    fun muatLaporan(
        periodeDipilih: String = periode,
        jenisDipilih: String = jenisLaporan,
        idDipilih: String = userIdDipilih
    ) {
        scope.launch {
            isLoading = true
            errorMessage = ""

            try {
                val periodeApi = formatPeriodeKeApi(periodeDipilih)

                if (periodeApi.isBlank()) {
                    throw Exception("Format periode tidak valid.")
                }

                val jenisApi = formatJenisLaporan(jenisDipilih)

                if (
                    jenisApi == "per_pegawai" ||
                    jenisApi == "per_dukuh"
                ) {
                    if (idDipilih.isBlank()) {
                        throw Exception(
                            "Silakan pilih nama terlebih dahulu."
                        )
                    }
                }

                val hasil = ApiService.getLaporanAdmin(
                    context = context,
                    periode = periodeApi,
                    jenisLaporan = jenisApi,
                    userId = idDipilih.takeIf { it.isNotBlank() }
                )

                laporan = hasil

            } catch (e: Exception) {
                errorMessage = e.message
                    ?: "Gagal mengambil data laporan."
                laporan = null
            } finally {
                isLoading = false
            }
        }
    }

    // =====================================================
    // MEMUAT NAMA SAAT JENIS LAPORAN BERUBAH
    // =====================================================

    LaunchedEffect(jenisLaporan) {
        laporan = null
        errorMessage = ""
        userIdDipilih = ""
        namaDipilih = ""
        dropdownNamaTerbuka = false

        when (jenisLaporan) {
            "Per Pegawai", "Per Dukuh" -> {
                muatDaftarNama(jenisLaporan)
            }
        }
    }

    // =====================================================
    // PEMILIH BULAN
    // =====================================================

    fun bukaPemilihBulan() {
        val formatInput = SimpleDateFormat(
            "MMMM yyyy",
            Locale("id", "ID")
        )

        val kalender = Calendar.getInstance()

        try {
            val tanggal = formatInput.parse(periode)
            if (tanggal != null) {
                kalender.time = tanggal
            }
        } catch (_: Exception) {
        }

        DatePickerDialog(
            context,
            { _, tahun, bulan, _ ->
                val kalenderDipilih = Calendar.getInstance().apply {
                    set(Calendar.YEAR, tahun)
                    set(Calendar.MONTH, bulan)
                    set(Calendar.DAY_OF_MONTH, 1)
                }

                val periodeBaru = SimpleDateFormat(
                    "MMMM yyyy",
                    Locale("id", "ID")
                ).format(kalenderDipilih.time)

                periode = periodeBaru

                muatLaporan(
                    periodeDipilih = periodeBaru,
                    jenisDipilih = jenisLaporan
                )
            },
            kalender.get(Calendar.YEAR),
            kalender.get(Calendar.MONTH),
            1
        ).show()
    }

    LaunchedEffect(Unit) {
        muatLaporan()
    }

    // =====================================================
    // TAMPILAN
    // =====================================================

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Laporan",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rekap dan ekspor data absensi",
                            style = MaterialTheme.typography.bodySmall,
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
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // =====================================================
            // HEADER
            // =====================================================

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = null,
                                modifier = Modifier.size(27.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = "Laporan Absensi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Kelola dan unduh data kehadiran pegawai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // =====================================================
            // FILTER LAPORAN
            // =====================================================

            Text(
                text = "Filter Laporan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    // PERIODE

                    Column {
                        Text(
                            text = "Periode Laporan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(7.dp))

                        OutlinedButton(
                            onClick = { bukaPemilihBulan() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(
                                horizontal = 14.dp,
                                vertical = 14.dp
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = periode,
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = "Pilih Bulan",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = "Pilih bulan dan tahun untuk melihat laporan absensi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    // JENIS LAPORAN

                    Column {
                        Text(
                            text = "Jenis Laporan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val pilihan = listOf(
                            "Semua Data",
                            "Semua Pegawai",
                            "Per Pegawai",
                            "Semua Dukuh",
                            "Per Dukuh"
                        )

                        pilihan.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = jenisLaporan == item,
                                    onClick = {
                                        jenisLaporan = item
                                    }
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Text(text = item)
                            }
                        }
                    }

                    // =====================================================
                    // DROPDOWN NAMA PEGAWAI / DUKUH
                    // =====================================================

                    if (
                        jenisLaporan == "Per Pegawai" ||
                        jenisLaporan == "Per Dukuh"
                    ) {
                        HorizontalDivider()

                        Column {
                            Text(
                                text = if (jenisLaporan == "Per Pegawai")
                                    "Pilih Nama Pegawai"
                                else
                                    "Pilih Nama Dukuh",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            if (isLoadingNama) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "Mengambil daftar nama...",
                                    style = MaterialTheme.typography.bodySmall
                                )

                            } else if (errorNama.isNotBlank()) {
                                Text(
                                    text = errorNama,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )

                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            muatDaftarNama(jenisLaporan)
                                        }
                                    }
                                ) {
                                    Text("Muat Ulang Nama")
                                }

                            } else {
                                ExposedDropdownMenuBox(
                                    expanded = dropdownNamaTerbuka,
                                    onExpandedChange = {
                                        dropdownNamaTerbuka = !dropdownNamaTerbuka
                                    }
                                ) {
                                    OutlinedTextField(
                                        value = namaDipilih,
                                        onValueChange = {},
                                        readOnly = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(
                                                MenuAnchorType.PrimaryNotEditable
                                            ),
                                        placeholder = {
                                            Text("Pilih nama...")
                                        },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(
                                                expanded = dropdownNamaTerbuka
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )

                                    ExposedDropdownMenu(
                                        expanded = dropdownNamaTerbuka,
                                        onDismissRequest = {
                                            dropdownNamaTerbuka = false
                                        }
                                    ) {
                                        if (jenisLaporan == "Per Pegawai") {
                                            if (daftarPegawai.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text("Belum ada data Pegawai")
                                                    },
                                                    onClick = {
                                                        dropdownNamaTerbuka = false
                                                    }
                                                )
                                            } else {
                                                daftarPegawai.forEach { pegawai ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(
                                                                    text = pegawai.namaLengkap,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )

                                                                Text(
                                                                    text = pegawai.jabatan,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            userIdDipilih = pegawai.id
                                                            namaDipilih = pegawai.namaLengkap
                                                            dropdownNamaTerbuka = false
                                                            laporan = null
                                                            errorMessage = ""
                                                        }
                                                    )
                                                }
                                            }
                                        } else {
                                            if (daftarDukuh.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text("Belum ada data Dukuh")
                                                    },
                                                    onClick = {
                                                        dropdownNamaTerbuka = false
                                                    }
                                                )
                                            } else {
                                                daftarDukuh.forEach { dukuh ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(
                                                                    text = dukuh.namaLengkap,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )

                                                                Text(
                                                                    text = dukuh.wilayah,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            userIdDipilih = dukuh.id
                                                            namaDipilih = dukuh.namaLengkap
                                                            dropdownNamaTerbuka = false
                                                            laporan = null
                                                            errorMessage = ""
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (namaDipilih.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(5.dp))

                                    Text(
                                        text = "Nama terpilih: $namaDipilih",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // TOMBOL TAMPILKAN LAPORAN

                    Button(
                        onClick = {
                            muatLaporan()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        enabled = !isLoading &&
                                !isLoadingNama &&
                                (
                                        (
                                                jenisLaporan != "Per Pegawai" &&
                                                        jenisLaporan != "Per Dukuh"
                                                ) || userIdDipilih.isNotBlank()
                                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tampilkan Laporan")
                        }
                    }
                }
            }

            // =====================================================
            // LOADING LAPORAN
            // =====================================================

            if (isLoading) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Mengambil data dari server...")
                    }
                }
            }

            // =====================================================
            // ERROR LAPORAN
            // =====================================================

            if (errorMessage.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Gagal memuat laporan",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )

                        TextButton(
                            onClick = {
                                muatLaporan()
                            }
                        ) {
                            Text("Coba Lagi")
                        }
                    }
                }
            }

            // =====================================================
            // HASIL LAPORAN
            // =====================================================

            laporan?.let { data ->

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ringkasan Laporan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "$jenisLaporan • $periode" +
                                    if (namaDipilih.isNotBlank()) {
                                        " • $namaDipilih"
                                    } else {
                                        ""
                                    },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null
                    )
                }

                // RINGKASAN

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LaporanSummaryRow(
                            icon = Icons.Default.Groups,
                            label = "Total Pegawai",
                            value = "${data.ringkasan.totalPegawai} orang"
                        )

                        HorizontalDivider()

                        LaporanSummaryRow(
                            icon = Icons.Default.Groups,
                            label = "Total Dukuh",
                            value = "${data.ringkasan.totalDukuh} orang"
                        )

                        HorizontalDivider()

                        LaporanSummaryRow(
                            icon = Icons.Default.Assessment,
                            label = "Total Kehadiran",
                            value = "${data.ringkasan.totalKehadiran} data"
                        )
                    }
                }

                // STATISTIK

                Text(
                    text = "Statistik Kehadiran",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatistikLaporanCard(
                        modifier = Modifier.weight(1f),
                        label = "Masuk",
                        value = data.ringkasan.totalMasuk.toString()
                    )

                    StatistikLaporanCard(
                        modifier = Modifier.weight(1f),
                        label = "Pulang",
                        value = data.ringkasan.totalPulang.toString()
                    )

                    StatistikLaporanCard(
                        modifier = Modifier.weight(1f),
                        label = "Kegiatan",
                        value = data.ringkasan.totalKegiatan.toString()
                    )
                }

                // JUMLAH DATA

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = "Jumlah data laporan",
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = "${data.totalData} data",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // =====================================================
                // EKSPOR LAPORAN
                // =====================================================

                Text(
                    text = "Ekspor Laporan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pilih format file yang ingin digunakan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // EXCEL

                        Button(
                            onClick = {
                                try {
                                    fileExcel = buatFileExcel(
                                        data,
                                        periode,
                                        jenisLaporan
                                    )

                                    excelLauncher.launch(
                                        "Laporan_Absensi_${namaFile(periode)}.xlsx"
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Gagal membuat Excel: ${e.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableView,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Export Excel",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // PDF

                        OutlinedButton(
                            onClick = {
                                try {
                                    filePdf = buatFilePdf(
                                        data,
                                        periode,
                                        jenisLaporan
                                    )

                                    pdfLauncher.launch(
                                        "Laporan_Absensi_${namaFile(periode)}.pdf"
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Gagal membuat PDF: ${e.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Export PDF",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // CETAK

                        OutlinedButton(
                            onClick = {
                                try {
                                    val bytes = buatFilePdf(
                                        data,
                                        periode,
                                        jenisLaporan
                                    )
                                    cetakPdf(context, bytes, periode)
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Gagal menyiapkan cetak: ${e.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cetak Laporan",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // INFORMASI

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = "Laporan menggunakan data absensi dari database sesuai periode dan jenis laporan yang dipilih.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// =====================================================
// SIMPAN FILE
// =====================================================

private fun simpanFile(
    context: Context,
    uri: Uri,
    bytes: ByteArray,
    jenis: String
) {
    try {
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(bytes)
            output.flush()
        } ?: throw Exception("Lokasi penyimpanan tidak dapat dibuka.")

        Toast.makeText(
            context,
            "File $jenis berhasil disimpan.",
            Toast.LENGTH_LONG
        ).show()
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Gagal menyimpan file: ${e.message}",
            Toast.LENGTH_LONG
        ).show()
    }
}

// =====================================================
// NAMA FILE
// =====================================================

private fun namaFile(nilai: String): String {
    return nilai
        .lowercase(Locale.ROOT)
        .replace(" ", "_")
        .replace(Regex("[^a-z0-9_]"), "")
}

// =====================================================
// XML ESCAPE
// =====================================================

private fun xmlEscape(value: String): String {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}

// =====================================================
// MEMBUAT FILE EXCEL
// =====================================================

private fun buatFileExcel(
    data: LaporanAdminResponse,
    periode: String,
    jenisLaporan: String
): ByteArray {
    val output = ByteArrayOutputStream()
    val zip = ZipOutputStream(output)

    val headers = listOf(
        "No",
        "Tanggal",
        "Waktu",
        "NIK",
        "Nama Lengkap",
        "Jabatan",
        "Wilayah",
        "Jenis Absensi",
        "Keterangan",
        "Latitude",
        "Longitude",
        "Akurasi Lokasi",
        "Jarak Meter",
        "Status Verifikasi",
        "Catatan Admin"
    )

    val rows = mutableListOf<List<String>>()

    rows.add(listOf("LAPORAN ABSENSI SI ABSEN"))
    rows.add(listOf("Periode", periode))
    rows.add(listOf("Jenis Laporan", jenisLaporan))
    rows.add(listOf("Total Pegawai", data.ringkasan.totalPegawai.toString()))
    rows.add(listOf("Total Dukuh", data.ringkasan.totalDukuh.toString()))
    rows.add(listOf("Total Kehadiran", data.ringkasan.totalKehadiran.toString()))
    rows.add(listOf("Total Masuk", data.ringkasan.totalMasuk.toString()))
    rows.add(listOf("Total Pulang", data.ringkasan.totalPulang.toString()))
    rows.add(listOf("Total Kegiatan", data.ringkasan.totalKegiatan.toString()))
    rows.add(emptyList())
    rows.add(headers)

    data.laporan.forEachIndexed { index, item ->
        rows.add(
            listOf(
                (index + 1).toString(),
                item.tanggal.toString(),
                item.waktuAbsensi.toString(),
                item.nik.toString(),
                item.namaLengkap.toString(),
                item.jabatan.toString(),
                item.wilayah.toString(),
                item.jenisAbsensi.toString(),
                item.keterangan.toString(),
                item.latitude.toString(),
                item.longitude.toString(),
                item.akurasiLokasi.toString(),
                item.jarakMeter.toString(),
                item.statusVerifikasi.toString(),
                item.catatanAdmin.toString()
            )
        )
    }

    fun cellReference(column: Int, row: Int): String {
        var number = column
        var columnName = ""

        while (number > 0) {
            val remainder = (number - 1) % 26
            columnName = ('A' + remainder) + columnName
            number = (number - 1) / 26
        }

        return "$columnName$row"
    }

    val sheetXml = buildString {
        append(
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
        )
        append(
            """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>"""
        )

        rows.forEachIndexed { rowIndex, row ->
            val excelRow = rowIndex + 1
            append("""<row r="$excelRow">""")

            row.forEachIndexed { columnIndex, value ->
                val reference = cellReference(columnIndex + 1, excelRow)
                append(
                    """<c r="$reference" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(value)}</t></is></c>"""
                )
            }

            append("</row>")
        }

        append("</sheetData></worksheet>")
    }

    val entries = mapOf(
        "[Content_Types].xml" to """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
            <Default Extension="xml" ContentType="application/xml"/>
            <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
            <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            </Types>
        """.trimIndent(),

        "_rels/.rels" to """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent(),

        "xl/workbook.xml" to """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
            <sheets><sheet name="Laporan Absensi" sheetId="1" r:id="rId1"/></sheets>
            </workbook>
        """.trimIndent(),

        "xl/_rels/workbook.xml.rels" to """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            </Relationships>
        """.trimIndent(),

        "xl/worksheets/sheet1.xml" to sheetXml
    )

    entries.forEach { (path, content) ->
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    zip.finish()
    zip.close()

    return output.toByteArray()
}

// =====================================================
// MEMBUAT FILE PDF
// =====================================================

private fun buatFilePdf(
    data: LaporanAdminResponse,
    periode: String,
    jenisLaporan: String
): ByteArray {
    val document = PdfDocument()

    val pageWidth = 595
    val pageHeight = 842
    val margin = 38f
    val contentWidth = pageWidth - margin * 2

    val titlePaint = Paint().apply {
        color = android.graphics.Color.BLACK
        textSize = 19f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }

    val headingPaint = Paint().apply {
        color = android.graphics.Color.BLACK
        textSize = 12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }

    val normalPaint = Paint().apply {
        color = android.graphics.Color.DKGRAY
        textSize = 10f
        isAntiAlias = true
    }

    val smallPaint = Paint().apply {
        color = android.graphics.Color.GRAY
        textSize = 8f
        isAntiAlias = true
    }

    val linePaint = Paint().apply {
        color = android.graphics.Color.LTGRAY
        strokeWidth = 1f
    }

    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var canvas: android.graphics.Canvas? = null
    var y = 0f

    fun startPage() {
        pageNumber++

        val info = PdfDocument.PageInfo.Builder(
            pageWidth,
            pageHeight,
            pageNumber
        ).create()

        page = document.startPage(info)
        canvas = page!!.canvas
        y = 42f

        canvas!!.drawText(
            "LAPORAN ABSENSI SI ABSEN",
            margin,
            y,
            titlePaint
        )
        y += 23f

        canvas!!.drawText(
            "Kalurahan Purwobinangun",
            margin,
            y,
            normalPaint
        )
        y += 18f

        canvas!!.drawText(
            "Periode: $periode",
            margin,
            y,
            normalPaint
        )
        y += 15f

        canvas!!.drawText(
            "Jenis laporan: $jenisLaporan",
            margin,
            y,
            normalPaint
        )
        y += 16f

        canvas!!.drawLine(
            margin,
            y,
            pageWidth - margin,
            y,
            linePaint
        )
        y += 20f
    }

    fun finishPage() {
        page?.let { document.finishPage(it) }
        page = null
        canvas = null
    }

    startPage()

    canvas!!.drawText("RINGKASAN LAPORAN", margin, y, headingPaint)
    y += 19f

    val summary = listOf(
        "Total Pegawai: ${data.ringkasan.totalPegawai}",
        "Total Dukuh: ${data.ringkasan.totalDukuh}",
        "Total Kehadiran: ${data.ringkasan.totalKehadiran}",
        "Total Masuk: ${data.ringkasan.totalMasuk}",
        "Total Pulang: ${data.ringkasan.totalPulang}",
        "Total Kegiatan: ${data.ringkasan.totalKegiatan}"
    )

    summary.forEach { line ->
        canvas!!.drawText(line, margin, y, normalPaint)
        y += 15f
    }

    y += 12f
    canvas!!.drawLine(margin, y, pageWidth - margin, y, linePaint)
    y += 20f

    canvas!!.drawText("DETAIL DATA ABSENSI", margin, y, headingPaint)
    y += 20f

    if (data.laporan.isEmpty()) {
        canvas!!.drawText(
            "Tidak ada data absensi pada periode ini.",
            margin,
            y,
            normalPaint
        )
        y += 18f
    } else {
        data.laporan.forEachIndexed { index, item ->
            if (y > pageHeight - 115f) {
                finishPage()
                startPage()
                canvas!!.drawText(
                    "DETAIL DATA ABSENSI (LANJUTAN)",
                    margin,
                    y,
                    headingPaint
                )
                y += 20f
            }

            canvas!!.drawText(
                "${index + 1}. ${item.namaLengkap}",
                margin,
                y,
                headingPaint
            )
            y += 15f

            val detailLines = listOf(
                "NIK: ${item.nik} | Jabatan: ${item.jabatan}",
                "Wilayah: ${item.wilayah}",
                "Tanggal: ${item.tanggal} | Waktu: ${item.waktuAbsensi}",
                "Jenis Absensi: ${item.jenisAbsensi}",
                "Keterangan: ${item.keterangan}",
                "Lokasi: ${item.latitude}, ${item.longitude}",
                "Akurasi: ${item.akurasiLokasi} | Jarak: ${item.jarakMeter}",
                "Status: ${item.statusVerifikasi}",
                "Catatan admin: ${item.catatanAdmin}"
            )

            detailLines.forEach { line ->
                if (y > pageHeight - 65f) {
                    finishPage()
                    startPage()
                }

                val words = line.split(" ")
                var currentLine = ""

                words.forEach { word ->
                    val candidate = if (currentLine.isEmpty()) {
                        word
                    } else {
                        "$currentLine $word"
                    }

                    if (normalPaint.measureText(candidate) > contentWidth) {
                        if (currentLine.isNotEmpty()) {
                            canvas!!.drawText(
                                currentLine,
                                margin,
                                y,
                                normalPaint
                            )
                            y += 13f
                        }
                        currentLine = word
                    } else {
                        currentLine = candidate
                    }
                }

                if (currentLine.isNotEmpty()) {
                    canvas!!.drawText(
                        currentLine,
                        margin,
                        y,
                        normalPaint
                    )
                    y += 13f
                }
            }

            y += 9f
            canvas!!.drawLine(
                margin,
                y,
                pageWidth - margin,
                y,
                linePaint
            )
            y += 15f
        }
    }

    val footer = "Dicetak pada: ${
        SimpleDateFormat(
            "dd MMMM yyyy HH:mm",
            Locale("id", "ID")
        ).format(Date())
    }"

    if (y > pageHeight - 45f) {
        finishPage()
        startPage()
    }

    canvas!!.drawText(footer, margin, pageHeight - 25f, smallPaint)

    finishPage()

    val output = ByteArrayOutputStream()
    document.writeTo(output)
    document.close()

    return output.toByteArray()
}

// =====================================================
// CETAK PDF
// =====================================================

private fun cetakPdf(
    context: Context,
    pdfBytes: ByteArray,
    periode: String
) {
    val printManager =
        context.getSystemService(Context.PRINT_SERVICE) as PrintManager

    val adapter = object : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback?,
            extras: android.os.Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback?.onLayoutCancelled()
                return
            }

            val info = PrintDocumentInfo.Builder(
                "Laporan_Absensi_${namaFile(periode)}.pdf"
            )
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()

            callback?.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor?,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback?.onWriteCancelled()
                return
            }

            try {
                if (destination == null) {
                    throw Exception("Tujuan cetak tidak tersedia.")
                }

                FileOutputStream(destination.fileDescriptor).use { output ->
                    output.write(pdfBytes)
                    output.flush()
                }

                callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback?.onWriteFailed(e.message)
            }
        }
    }

    printManager.print(
        "Laporan Absensi $periode",
        adapter,
        PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setResolution(
                PrintAttributes.Resolution(
                    "pdf",
                    "PDF",
                    300,
                    300
                )
            )
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
    )
}

// =====================================================
// KOMPONEN RINGKASAN
// =====================================================

@Composable
private fun LaporanSummaryRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(11.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            fontWeight = FontWeight.Bold
        )
    }
}

// =====================================================
// KOMPONEN STATISTIK
// =====================================================

@Composable
private fun StatistikLaporanCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
