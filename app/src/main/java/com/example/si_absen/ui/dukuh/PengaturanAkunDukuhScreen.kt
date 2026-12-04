
@file:Suppress("DEPRECATION")

package com.example.si_absen.ui.dukuh

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.si_absen.data.SessionManager
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.data.ProfilDukuhApi
import com.example.si_absen.ui.navigation.Screen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PengaturanAkunDukuhScreen(
    navController: NavHostController
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var profil by remember {
        mutableStateOf<ProfilDukuhApi?>(null)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var isSaving by remember {
        mutableStateOf(false)
    }

    var isLoggingOut by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var refreshTrigger by remember {
        mutableIntStateOf(0)
    }

    var dialogEdit by remember {
        mutableStateOf("")
    }

    var nilaiEdit by remember {
        mutableStateOf("")
    }

    var dialogLogout by remember {
        mutableStateOf(false)
    }

    // =====================================================
    // AMBIL PROFIL DARI SERVER
    // =====================================================

    LaunchedEffect(refreshTrigger) {
        isLoading = true
        errorMessage = ""

        try {
            profil = ApiService.getProfilDukuh(context)
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Gagal mengambil data profil."
        } finally {
            isLoading = false
        }
    }

    // =====================================================
    // SIMPAN PERUBAHAN PROFIL
    // =====================================================

    fun simpanPerubahan() {
        val dataProfil = profil ?: return

        scope.launch {
            isSaving = true

            try {
                val nomorBaru = if (dialogEdit == "nomor") {
                    nilaiEdit.trim()
                } else {
                    dataProfil.nomorWhatsapp
                }

                val emailBaru = if (dialogEdit == "email") {
                    nilaiEdit.trim()
                } else {
                    dataProfil.email
                }

                val response = ApiService.updateProfilDukuh(
                    context = context,
                    nomorWhatsapp = nomorBaru,
                    email = emailBaru
                )

                if (!response.success) {
                    throw Exception(
                        response.message.ifBlank {
                            "Gagal memperbarui profil."
                        }
                    )
                }

                dialogEdit = ""
                nilaiEdit = ""

                snackbarHostState.showSnackbar(
                    response.message.ifBlank {
                        "Profil berhasil diperbarui."
                    }
                )

                // Ambil ulang data terbaru dari database.
                refreshTrigger++

            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    e.message ?: "Terjadi kesalahan saat menyimpan profil."
                )
            } finally {
                isSaving = false
            }
        }
    }

    // =====================================================
    // LOGOUT
    // =====================================================

    fun prosesLogout() {
        scope.launch {
            isLoggingOut = true

            try {
                ApiService.logout(context)
            } catch (_: Exception) {
                // Sesi lokal tetap dihapus meskipun server tidak terjangkau.
            } finally {
                SessionManager.clearSession(context)

                isLoggingOut = false
                dialogLogout = false

                navController.navigate(Screen.Login.route) {
                    popUpTo(Screen.Splash.route) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }
    }

    // =====================================================
    // HALAMAN UTAMA
    // =====================================================

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Pengaturan Akun",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Kelola informasi akun Dukuh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->

        when {
            isLoading && profil == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Memuat profil...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            profil == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(42.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Profil tidak dapat dimuat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                refreshTrigger++
                            }
                        ) {
                            Text("Coba Lagi")
                        }
                    }
                }
            }

            else -> {
                val data = profil!!

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {

                    Spacer(modifier = Modifier.height(12.dp))

                    // =================================================
                    // PROFIL AKUN
                    // =================================================

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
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
                            Surface(
                                modifier = Modifier.size(58.dp),
                                shape = RoundedCornerShape(17.dp),
                                color = MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = 0.15f
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = buatInisial(data.namaLengkap),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = data.namaLengkap.ifBlank {
                                        "Nama tidak tersedia"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )

                                Spacer(modifier = Modifier.height(3.dp))

                                Text(
                                    text = listOf(
                                        data.jabatan,
                                        data.wilayah.takeIf { it.isNotBlank() }
                                            ?.let { "Dusun $it" }
                                    ).filterNotNull()
                                        .filter { it.isNotBlank() }
                                        .joinToString(" "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.85f
                                    )
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(50.dp),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(
                                        alpha = 0.15f
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = 9.dp,
                                            vertical = 5.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )

                                        Spacer(modifier = Modifier.width(5.dp))

                                        Text(
                                            text = if (
                                                data.status.equals(
                                                    "aktif",
                                                    ignoreCase = true
                                                )
                                            ) {
                                                "Akun Aktif"
                                            } else {
                                                data.status.ifBlank {
                                                    "Status tidak diketahui"
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // =================================================
                    // KEAMANAN DAN KONTAK
                    // =================================================

                    Text(
                        text = "Informasi Kontak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Perbarui informasi kontak yang terhubung dengan akun.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                            modifier = Modifier.padding(14.dp)
                        ) {
                            AccountSettingItem(
                                icon = Icons.Default.Phone,
                                title = "Nomor WhatsApp",
                                description = data.nomorWhatsapp.ifBlank {
                                    "Belum ada nomor WhatsApp"
                                },
                                onClick = {
                                    nilaiEdit = data.nomorWhatsapp
                                    dialogEdit = "nomor"
                                }
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            AccountSettingItem(
                                icon = Icons.Default.Email,
                                title = "Email",
                                description = data.email.ifBlank {
                                    "Belum ada alamat email"
                                },
                                onClick = {
                                    nilaiEdit = data.email
                                    dialogEdit = "email"
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // =================================================
                    // INFORMASI AKUN
                    // =================================================

                    Text(
                        text = "Informasi Akun",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                            modifier = Modifier.padding(16.dp)
                        ) {
                            AccountInfoRow(
                                icon = Icons.Default.VerifiedUser,
                                label = "NIK",
                                value = data.nik
                            )

                            AccountInfoRow(
                                icon = Icons.Default.VerifiedUser,
                                label = "Role",
                                value = data.namaRole
                            )

                            AccountInfoRow(
                                icon = Icons.Default.Phone,
                                label = "Nomor WhatsApp",
                                value = data.nomorWhatsapp
                            )

                            AccountInfoRow(
                                icon = Icons.Default.Email,
                                label = "Email",
                                value = data.email
                            )

                            AccountInfoRow(
                                icon = Icons.Default.Info,
                                label = "Jabatan",
                                value = data.jabatan
                            )

                            AccountInfoRow(
                                icon = Icons.Default.Info,
                                label = "Wilayah",
                                value = data.wilayah
                            )

                            AccountInfoRow(
                                icon = Icons.Default.Info,
                                label = "Alamat",
                                value = data.alamat
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // =================================================
                    // INFORMASI APLIKASI
                    // =================================================

                    Text(
                        text = "Informasi Aplikasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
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
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "SI ABSEN",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "Sistem Informasi Absensi",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            AppInfoRow(
                                label = "Versi",
                                value = "1.0.0"
                            )

                            AppInfoRow(
                                label = "Instansi",
                                value = "Kalurahan Purwobinangun"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // =================================================
                    // LOGOUT
                    // =================================================

                    OutlinedButton(
                        onClick = {
                            dialogLogout = true
                        },
                        enabled = !isLoggingOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = ButtonDefaults.outlinedButtonBorder
                    ) {
                        if (isLoggingOut) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = "Logout",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }

    // =====================================================
    // DIALOG EDIT NOMOR / EMAIL
    // =====================================================

    if (dialogEdit.isNotBlank()) {
        val isNomor = dialogEdit == "nomor"

        AlertDialog(
            onDismissRequest = {
                if (!isSaving) {
                    dialogEdit = ""
                    nilaiEdit = ""
                }
            },
            title = {
                Text(
                    text = if (isNomor) {
                        "Ubah Nomor WhatsApp"
                    } else {
                        "Ubah Email"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = if (isNomor) {
                            "Masukkan nomor WhatsApp baru yang aktif."
                        } else {
                            "Masukkan alamat email baru."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = nilaiEdit,
                        onValueChange = {
                            nilaiEdit = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isSaving,
                        label = {
                            Text(
                                if (isNomor) {
                                    "Nomor WhatsApp"
                                } else {
                                    "Alamat Email"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (isNomor) {
                                    "Contoh: 081234567890"
                                } else {
                                    "Contoh: nama@email.com"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isNomor) {
                                    Icons.Default.Phone
                                } else {
                                    Icons.Default.Email
                                },
                                contentDescription = null
                            )
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        simpanPerubahan()
                    },
                    enabled = !isSaving && nilaiEdit.isNotBlank()
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Simpan")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dialogEdit = ""
                        nilaiEdit = ""
                    },
                    enabled = !isSaving
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // =====================================================
    // DIALOG KONFIRMASI LOGOUT
    // =====================================================

    if (dialogLogout) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    dialogLogout = false
                }
            },
            title = {
                Text(
                    text = "Konfirmasi Logout",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("Apakah Anda yakin ingin keluar dari akun Dukuh?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        prosesLogout()
                    },
                    enabled = !isLoggingOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Ya, Logout")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dialogLogout = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

// =========================================================
// MEMBUAT INISIAL NAMA
// =========================================================

private fun buatInisial(nama: String): String {
    val bagianNama = nama.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }

    return when {
        bagianNama.isEmpty() -> "D"
        bagianNama.size == 1 -> bagianNama[0]
            .take(2)
            .uppercase()

        else -> (
                bagianNama.first().first().toString() +
                        bagianNama.last().first().toString()
                ).uppercase()
    }
}

// =========================================================
// ITEM PENGATURAN
// =========================================================

@Composable
private fun AccountSettingItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 4.dp,
                    vertical = 13.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Ubah",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// =========================================================
// BARIS INFORMASI AKUN
// =========================================================

@Composable
private fun AccountInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = label,
            modifier = Modifier.weight(0.85f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value.ifBlank { "-" },
            modifier = Modifier.weight(1.15f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// =========================================================
// INFORMASI APLIKASI
// =========================================================

@Composable
private fun AppInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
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
