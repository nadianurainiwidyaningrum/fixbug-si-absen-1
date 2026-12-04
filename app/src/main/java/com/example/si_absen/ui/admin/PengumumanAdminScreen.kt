
package com.example.si_absen.ui.admin

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.PengumumanApi
import kotlinx.coroutines.launch

/**
 * HALAMAN ADMIN PENGUMUMAN
 */
@Composable
fun PengumumanAdminScreen(
    navController: NavHostController
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val warna = MaterialTheme.colorScheme

    var daftarPengumuman by remember {
        mutableStateOf<List<PengumumanApi>>(emptyList())
    }

    var sedangMemuat by remember {
        mutableStateOf(true)
    }

    var sedangMenyimpan by remember {
        mutableStateOf(false)
    }

    var pesanError by remember {
        mutableStateOf("")
    }

    var pengumumanDipilih by remember {
        mutableStateOf<PengumumanApi?>(null)
    }

    var tampilDialogForm by remember {
        mutableStateOf(false)
    }

    var tampilDialogHapus by remember {
        mutableStateOf(false)
    }

    var pengumumanUntukDihapus by remember {
        mutableStateOf<PengumumanApi?>(null)
    }

    var filterStatus by remember {
        mutableStateOf("semua")
    }

    fun tampilkanPesan(pesan: String) {
        Toast.makeText(
            context,
            pesan,
            Toast.LENGTH_SHORT
        ).show()
    }

    fun muatPengumuman() {
        scope.launch {
            sedangMemuat = true
            pesanError = ""

            try {
                val response = ApiService.getPengumuman(context)
                daftarPengumuman = response.pengumuman
            } catch (e: Exception) {
                pesanError = e.message
                    ?: "Gagal mengambil data pengumuman."
            } finally {
                sedangMemuat = false
            }
        }
    }

    fun simpanPengumuman(
        id: String?,
        judul: String,
        isi: String,
        prioritas: String,
        tanggalMulai: String?,
        tanggalSelesai: String?,
        status: String
    ) {
        scope.launch {
            sedangMenyimpan = true

            try {
                val response = if (id.isNullOrBlank()) {
                    ApiService.tambahPengumuman(
                        context = context,
                        judul = judul,
                        isi = isi,
                        prioritas = prioritas,
                        tanggalMulai = tanggalMulai,
                        tanggalSelesai = tanggalSelesai,
                        status = status
                    )
                } else {
                    ApiService.editPengumuman(
                        context = context,
                        id = id,
                        judul = judul,
                        isi = isi,
                        prioritas = prioritas,
                        tanggalMulai = tanggalMulai,
                        tanggalSelesai = tanggalSelesai,
                        status = status
                    )
                }

                if (response.success) {
                    tampilDialogForm = false
                    pengumumanDipilih = null
                    tampilkanPesan(response.message)
                    muatPengumuman()
                } else {
                    tampilkanPesan(response.message)
                }
            } catch (e: Exception) {
                tampilkanPesan(
                    e.message ?: "Gagal menyimpan pengumuman."
                )
            } finally {
                sedangMenyimpan = false
            }
        }
    }

    fun hapusPengumuman(item: PengumumanApi) {
        scope.launch {
            sedangMenyimpan = true

            try {
                val response = ApiService.hapusPengumuman(
                    context = context,
                    id = item.id
                )

                if (response.success) {
                    tampilDialogHapus = false
                    pengumumanUntukDihapus = null
                    tampilkanPesan(response.message)
                    muatPengumuman()
                } else {
                    tampilkanPesan(response.message)
                }
            } catch (e: Exception) {
                tampilkanPesan(
                    e.message ?: "Gagal menghapus pengumuman."
                )
            } finally {
                sedangMenyimpan = false
            }
        }
    }

    fun ubahStatus(item: PengumumanApi) {
        scope.launch {
            try {
                val statusBaru = if (item.status == "aktif") {
                    "nonaktif"
                } else {
                    "aktif"
                }

                val response = ApiService.ubahStatusPengumuman(
                    context = context,
                    id = item.id,
                    status = statusBaru
                )

                if (response.success) {
                    tampilkanPesan(response.message)
                    muatPengumuman()
                } else {
                    tampilkanPesan(response.message)
                }
            } catch (e: Exception) {
                tampilkanPesan(
                    e.message ?: "Gagal mengubah status pengumuman."
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        muatPengumuman()
    }

    val daftarDitampilkan = when (filterStatus) {
        "aktif" -> daftarPengumuman.filter {
            it.status == "aktif"
        }

        "nonaktif" -> daftarPengumuman.filter {
            it.status == "nonaktif"
        }

        else -> daftarPengumuman
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(warna.background)
    ) {
        // HEADER
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(warna.surface)
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        navController.popBackStack()
                    }
                ) {
                    Text(
                        text = "‹ Kembali",
                        color = warna.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(
                    onClick = {
                        muatPengumuman()
                    }
                ) {
                    Text(
                        text = "Muat ulang",
                        color = warna.primary
                    )
                }
            }

            Text(
                text = "Manajemen Pengumuman",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = warna.onSurface
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = "Kelola informasi dan pengumuman untuk pengguna aplikasi SI Absen.",
                fontSize = 13.sp,
                color = warna.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    pengumumanDipilih = null
                    tampilDialogForm = true
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "+ Tambah Pengumuman",
                    modifier = Modifier.padding(vertical = 5.dp),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // RINGKASAN
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KartuRingkasanPengumuman(
                judul = "Total",
                jumlah = daftarPengumuman.size.toString(),
                warna = warna.primary,
                modifier = Modifier.weight(1f)
            )

            KartuRingkasanPengumuman(
                judul = "Aktif",
                jumlah = daftarPengumuman.count {
                    it.status == "aktif"
                }.toString(),
                warna = warna.tertiary,
                modifier = Modifier.weight(1f)
            )

            KartuRingkasanPengumuman(
                judul = "Nonaktif",
                jumlah = daftarPengumuman.count {
                    it.status == "nonaktif"
                }.toString(),
                warna = warna.secondary,
                modifier = Modifier.weight(1f)
            )
        }

        // FILTER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "semua" to "Semua",
                "aktif" to "Aktif",
                "nonaktif" to "Nonaktif"
            ).forEach { (value, label) ->

                val terpilih = filterStatus == value

                Button(
                    onClick = {
                        filterStatus = value
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (terpilih) {
                            warna.primary
                        } else {
                            warna.surface
                        },
                        contentColor = if (terpilih) {
                            warna.onPrimary
                        } else {
                            warna.onSurface
                        }
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // DAFTAR PENGUMUMAN
        when {
            sedangMemuat -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            pesanError.isNotBlank() && daftarPengumuman.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = pesanError,
                            color = warna.error,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                muatPengumuman()
                            }
                        ) {
                            Text("Coba Lagi")
                        }
                    }
                }
            }

            daftarDitampilkan.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Belum Ada Pengumuman",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = warna.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Pengumuman yang dibuat akan muncul di halaman ini.",
                            fontSize = 13.sp,
                            color = warna.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 16.dp,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = daftarDitampilkan,
                        key = { it.id }
                    ) { item ->
                        KartuPengumumanAdmin(
                            pengumuman = item,
                            onEdit = {
                                pengumumanDipilih = item
                                tampilDialogForm = true
                            },
                            onDelete = {
                                pengumumanUntukDihapus = item
                                tampilDialogHapus = true
                            },
                            onToggleStatus = {
                                ubahStatus(item)
                            }
                        )
                    }
                }
            }
        }
    }

    // DIALOG TAMBAH DAN EDIT
    if (tampilDialogForm) {
        FormPengumumanDialog(
            pengumuman = pengumumanDipilih,
            sedangMenyimpan = sedangMenyimpan,
            onDismiss = {
                if (!sedangMenyimpan) {
                    tampilDialogForm = false
                    pengumumanDipilih = null
                }
            },
            onSave = { judul, isi, prioritas, mulai, selesai, status ->
                simpanPengumuman(
                    id = pengumumanDipilih?.id,
                    judul = judul,
                    isi = isi,
                    prioritas = prioritas,
                    tanggalMulai = mulai,
                    tanggalSelesai = selesai,
                    status = status
                )
            }
        )
    }

    // DIALOG KONFIRMASI HAPUS
    if (tampilDialogHapus && pengumumanUntukDihapus != null) {
        AlertDialog(
            onDismissRequest = {
                if (!sedangMenyimpan) {
                    tampilDialogHapus = false
                    pengumumanUntukDihapus = null
                }
            },
            title = {
                Text(
                    text = "Hapus Pengumuman",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Apakah kamu yakin ingin menghapus pengumuman \"${pengumumanUntukDihapus?.judul}\"?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pengumumanUntukDihapus?.let {
                            hapusPengumuman(it)
                        }
                    },
                    enabled = !sedangMenyimpan,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = warna.error
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        tampilDialogHapus = false
                        pengumumanUntukDihapus = null
                    },
                    enabled = !sedangMenyimpan
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

/**
 * KARTU RINGKASAN
 */
@Composable
private fun KartuRingkasanPengumuman(
    judul: String,
    jumlah: String,
    warna: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = judul,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = jumlah,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = warna
            )
        }
    }
}

/**
 * KARTU DATA PENGUMUMAN
 */
@Composable
private fun KartuPengumumanAdmin(
    pengumuman: PengumumanApi,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleStatus: () -> Unit
) {
    val warna = MaterialTheme.colorScheme

    val warnaPrioritas = when (pengumuman.prioritas) {
        "sangat_penting" -> warna.error
        "penting" -> warna.tertiary
        else -> warna.primary
    }

    val labelPrioritas = when (pengumuman.prioritas) {
        "sangat_penting" -> "Sangat Penting"
        "penting" -> "Penting"
        else -> "Normal"
    }

    val aktif = pengumuman.status == "aktif"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = warna.surface
        ),
        shape = RoundedCornerShape(16.dp),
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
                Surface(
                    color = warnaPrioritas.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = labelPrioritas,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = warnaPrioritas
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    color = if (aktif) {
                        warna.tertiary.copy(alpha = 0.12f)
                    } else {
                        warna.surfaceVariant
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (aktif) "Aktif" else "Nonaktif",
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (aktif) {
                            warna.tertiary
                        } else {
                            warna.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = pengumuman.judul,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = warna.onSurface
            )

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = pengumuman.isi,
                fontSize = 13.sp,
                color = warna.onSurfaceVariant,
                lineHeight = 19.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Mulai: ${formatTanggalPengumuman(pengumuman.tanggalMulai)}",
                fontSize = 11.sp,
                color = warna.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "Selesai: ${formatTanggalPengumuman(pengumuman.tanggalSelesai)}",
                fontSize = 11.sp,
                color = warna.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "Dibuat: ${pengumuman.createdAt.ifBlank { "-" }}",
                fontSize = 11.sp,
                color = warna.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextButton(
                    onClick = onToggleStatus,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (aktif) "Nonaktifkan" else "Aktifkan",
                        fontSize = 11.sp,
                        color = if (aktif) {
                            warna.tertiary
                        } else {
                            warna.primary
                        }
                    )
                }

                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Edit",
                        fontSize = 12.sp,
                        color = warna.primary
                    )
                }

                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Hapus",
                        fontSize = 12.sp,
                        color = warna.error
                    )
                }
            }
        }
    }
}

/**
 * DIALOG FORM TAMBAH DAN EDIT PENGUMUMAN
 */
@Composable
private fun FormPengumumanDialog(
    pengumuman: PengumumanApi?,
    sedangMenyimpan: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        judul: String,
        isi: String,
        prioritas: String,
        tanggalMulai: String?,
        tanggalSelesai: String?,
        status: String
    ) -> Unit
) {
    val warna = MaterialTheme.colorScheme

    var judul by remember(pengumuman?.id) {
        mutableStateOf(pengumuman?.judul.orEmpty())
    }

    var isi by remember(pengumuman?.id) {
        mutableStateOf(pengumuman?.isi.orEmpty())
    }

    var prioritas by remember(pengumuman?.id) {
        mutableStateOf(pengumuman?.prioritas ?: "normal")
    }

    var tanggalMulai by remember(pengumuman?.id) {
        mutableStateOf(
            pengumuman?.tanggalMulai
                ?.take(10)
                ?.takeIf { it.isNotBlank() }
                .orEmpty()
        )
    }

    var tanggalSelesai by remember(pengumuman?.id) {
        mutableStateOf(
            pengumuman?.tanggalSelesai
                ?.take(10)
                ?.takeIf { it.isNotBlank() }
                .orEmpty()
        )
    }

    var status by remember(pengumuman?.id) {
        mutableStateOf(pengumuman?.status ?: "aktif")
    }

    var prioritasTerbuka by remember {
        mutableStateOf(false)
    }

    var statusTerbuka by remember {
        mutableStateOf(false)
    }

    var pesanValidasi by remember {
        mutableStateOf("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (pengumuman == null) {
                    "Tambah Pengumuman"
                } else {
                    "Edit Pengumuman"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = judul,
                    onValueChange = {
                        judul = it
                        pesanValidasi = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Judul Pengumuman")
                    },
                    placeholder = {
                        Text("Masukkan judul pengumuman")
                    },
                    singleLine = true,
                    enabled = !sedangMenyimpan
                )

                OutlinedTextField(
                    value = isi,
                    onValueChange = {
                        isi = it
                        pesanValidasi = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    label = {
                        Text("Isi Pengumuman")
                    },
                    placeholder = {
                        Text("Tuliskan isi pengumuman...")
                    },
                    enabled = !sedangMenyimpan
                )

                // PRIORITAS
                Column {
                    Text(
                        text = "Prioritas",
                        fontSize = 12.sp,
                        color = warna.onSurfaceVariant
                    )

                    Box {
                        Button(
                            onClick = {
                                prioritasTerbuka = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = warna.secondaryContainer,
                                contentColor = warna.onSecondaryContainer
                            )
                        ) {
                            Text(
                                when (prioritas) {
                                    "penting" -> "Penting"
                                    "sangat_penting" -> "Sangat Penting"
                                    else -> "Normal"
                                }
                            )
                        }

                        DropdownMenu(
                            expanded = prioritasTerbuka,
                            onDismissRequest = {
                                prioritasTerbuka = false
                            }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text("Normal")
                                },
                                onClick = {
                                    prioritas = "normal"
                                    prioritasTerbuka = false
                                }
                            )

                            DropdownMenuItem(
                                text = {
                                    Text("Penting")
                                },
                                onClick = {
                                    prioritas = "penting"
                                    prioritasTerbuka = false
                                }
                            )

                            DropdownMenuItem(
                                text = {
                                    Text("Sangat Penting")
                                },
                                onClick = {
                                    prioritas = "sangat_penting"
                                    prioritasTerbuka = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = tanggalMulai,
                    onValueChange = {
                        tanggalMulai = it
                        pesanValidasi = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Tanggal Mulai (Opsional)")
                    },
                    placeholder = {
                        Text("YYYY-MM-DD")
                    },
                    singleLine = true,
                    enabled = !sedangMenyimpan
                )

                OutlinedTextField(
                    value = tanggalSelesai,
                    onValueChange = {
                        tanggalSelesai = it
                        pesanValidasi = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Tanggal Selesai (Opsional)")
                    },
                    placeholder = {
                        Text("YYYY-MM-DD")
                    },
                    singleLine = true,
                    enabled = !sedangMenyimpan
                )

                // STATUS
                Column {
                    Text(
                        text = "Status Pengumuman",
                        fontSize = 12.sp,
                        color = warna.onSurfaceVariant
                    )

                    Box {
                        Button(
                            onClick = {
                                statusTerbuka = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = warna.secondaryContainer,
                                contentColor = warna.onSecondaryContainer
                            )
                        ) {
                            Text(
                                if (status == "aktif") {
                                    "Aktif"
                                } else {
                                    "Nonaktif"
                                }
                            )
                        }

                        DropdownMenu(
                            expanded = statusTerbuka,
                            onDismissRequest = {
                                statusTerbuka = false
                            }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text("Aktif")
                                },
                                onClick = {
                                    status = "aktif"
                                    statusTerbuka = false
                                }
                            )

                            DropdownMenuItem(
                                text = {
                                    Text("Nonaktif")
                                },
                                onClick = {
                                    status = "nonaktif"
                                    statusTerbuka = false
                                }
                            )
                        }
                    }
                }

                if (pesanValidasi.isNotBlank()) {
                    Text(
                        text = pesanValidasi,
                        color = warna.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        judul.isBlank() -> {
                            pesanValidasi =
                                "Judul pengumuman wajib diisi."
                        }

                        isi.isBlank() -> {
                            pesanValidasi =
                                "Isi pengumuman wajib diisi."
                        }

                        tanggalMulai.isNotBlank() &&
                                !tanggalMulai.matches(
                                    Regex("^\\d{4}-\\d{2}-\\d{2}$")
                                ) -> {
                            pesanValidasi =
                                "Format tanggal mulai harus YYYY-MM-DD."
                        }

                        tanggalSelesai.isNotBlank() &&
                                !tanggalSelesai.matches(
                                    Regex("^\\d{4}-\\d{2}-\\d{2}$")
                                ) -> {
                            pesanValidasi =
                                "Format tanggal selesai harus YYYY-MM-DD."
                        }

                        tanggalMulai.isNotBlank() &&
                                tanggalSelesai.isNotBlank() &&
                                tanggalSelesai < tanggalMulai -> {
                            pesanValidasi =
                                "Tanggal selesai tidak boleh sebelum tanggal mulai."
                        }

                        else -> {
                            onSave(
                                judul.trim(),
                                isi.trim(),
                                prioritas,
                                tanggalMulai
                                    .takeIf { it.isNotBlank() }
                                    ?.let { "$it 00:00:00" },
                                tanggalSelesai
                                    .takeIf { it.isNotBlank() }
                                    ?.let { "$it 23:59:59" },
                                status
                            )
                        }
                    }
                },
                enabled = !sedangMenyimpan
            ) {
                if (sedangMenyimpan) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .width(18.dp)
                            .height(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        if (pengumuman == null) {
                            "Simpan"
                        } else {
                            "Simpan Perubahan"
                        }
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !sedangMenyimpan
            ) {
                Text("Batal")
            }
        }
    )
}

private fun formatTanggalPengumuman(
    tanggal: String
): String {
    if (tanggal.isBlank() || tanggal == "null") {
        return "Tidak ditentukan"
    }

    return tanggal.take(10)
}
