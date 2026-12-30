
package com.example.siabsen.ui.admin

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.si_absen.data.SessionManager
import com.example.si_absen.ui.data.ApiService
import com.example.si_absen.ui.navigation.Screen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilAdminScreen(navController: NavHostController) {

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var isUpdatingAccount by remember { mutableStateOf(false) }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }

    var namaAdmin by remember {
        mutableStateOf(
            SessionManager.getNama(context).ifBlank {
                "Administrator"
            }
        )
    }

    var nikAdmin by remember {
        mutableStateOf(
            SessionManager.getNik(context).ifBlank {
                "-"
            }
        )
    }

    var userId by remember {
        mutableStateOf(
            SessionManager.getUserId(context).ifBlank {
                "-"
            }
        )
    }

    // FORM UBAH AKUN
    var namaBaru by remember { mutableStateOf("") }
    var nikBaru by remember { mutableStateOf("") }
    var passwordLama by remember { mutableStateOf("") }
    var passwordBaru by remember { mutableStateOf("") }
    var konfirmasiPassword by remember { mutableStateOf("") }

    // =============================================
    // AMBIL DATA PROFIL ADMIN
    // =============================================

    LaunchedEffect(refreshKey) {

        isLoading = true
        errorMessage = ""

        try {
            val response = ApiService.getDashboardAdmin(context)

            namaAdmin = response.namaLengkap.ifBlank {
                namaAdmin
            }

            nikAdmin = response.nik.ifBlank {
                nikAdmin
            }

            userId = response.userId.ifBlank {
                userId
            }

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Terjadi kesalahan saat mengambil profil."

        } finally {
            isLoading = false
        }
    }

    // =============================================
    // KEMBALI KE LOGIN
    // =============================================

    fun kembaliKeLogin() {

        navController.navigate(Screen.Login.route) {
            popUpTo(0) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    // =============================================
    // PROSES UBAH NAMA, NIK, DAN PASSWORD
    // =============================================

    suspend fun prosesUbahAkun() {

        if (isUpdatingAccount) return

        val namaYangDiubah = namaBaru.trim().takeIf {
            it.isNotBlank() && it != namaAdmin
        }

        val nikYangDiubah = nikBaru.trim().takeIf {
            it.isNotBlank() && it != nikAdmin
        }

        val passwordDiubah = passwordBaru.isNotBlank()

        if (namaYangDiubah == null &&
            nikYangDiubah == null &&
            !passwordDiubah
        ) {
            Toast.makeText(
                context,
                "Tidak ada perubahan akun.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // VALIDASI NAMA
        if (namaYangDiubah != null) {

            if (namaYangDiubah.length < 3) {
                Toast.makeText(
                    context,
                    "Nama lengkap minimal 3 karakter.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            if (namaYangDiubah.length > 150) {
                Toast.makeText(
                    context,
                    "Nama lengkap maksimal 150 karakter.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }

        // VALIDASI NIK
        if (nikYangDiubah != null &&
            !nikYangDiubah.matches(Regex("^\\d{16}$"))
        ) {
            Toast.makeText(
                context,
                "NIK harus terdiri dari 16 angka.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        // VALIDASI PASSWORD
        if (passwordDiubah) {

            if (passwordLama.isBlank()) {
                Toast.makeText(
                    context,
                    "Password lama wajib diisi.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            if (passwordBaru.length < 8) {
                Toast.makeText(
                    context,
                    "Password baru minimal 8 karakter.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            if (passwordBaru != konfirmasiPassword) {
                Toast.makeText(
                    context,
                    "Konfirmasi password baru tidak sama.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }

        isUpdatingAccount = true

        try {

            val response = ApiService.ubahAkun(
                context = context,
                namaLengkapBaru = namaYangDiubah,
                nikBaru = nikYangDiubah,
                passwordLama = passwordLama.takeIf {
                    passwordDiubah
                },
                passwordBaru = passwordBaru.takeIf {
                    passwordDiubah
                }
            )

            if (response.success) {

                if (namaYangDiubah != null) {
                    namaAdmin = namaYangDiubah
                }

                if (nikYangDiubah != null) {
                    nikAdmin = nikYangDiubah
                }

                Toast.makeText(
                    context,
                    response.message.ifBlank {
                        "Perubahan akun berhasil disimpan."
                    },
                    Toast.LENGTH_LONG
                ).show()

                // Password berubah berarti sesi lama dicabut server.
                if (passwordDiubah) {

                    SessionManager.clearSession(context)
                    kembaliKeLogin()

                } else {

                    // Bersihkan form setelah perubahan berhasil.
                    namaBaru = ""
                    nikBaru = ""
                    passwordLama = ""
                    passwordBaru = ""
                    konfirmasiPassword = ""

                    refreshKey++
                }

            } else {

                Toast.makeText(
                    context,
                    response.message.ifBlank {
                        "Gagal mengubah akun."
                    },
                    Toast.LENGTH_LONG
                ).show()
            }

        } catch (e: Exception) {

            Toast.makeText(
                context,
                e.message ?: "Terjadi kesalahan saat mengubah akun.",
                Toast.LENGTH_LONG
            ).show()

        } finally {
            isUpdatingAccount = false
        }
    }

    // =============================================
    // PROSES LOGOUT
    // =============================================

    suspend fun prosesLogout() {

        if (isLoggingOut) return

        isLoggingOut = true

        try {

            val response = ApiService.logout(context)

            if (response.success) {

                SessionManager.clearSession(context)

                Toast.makeText(
                    context,
                    "Berhasil keluar dari akun.",
                    Toast.LENGTH_SHORT
                ).show()

                kembaliKeLogin()

            } else {

                Toast.makeText(
                    context,
                    response.message.ifBlank {
                        "Logout gagal."
                    },
                    Toast.LENGTH_LONG
                ).show()
            }

        } catch (e: Exception) {

            Toast.makeText(
                context,
                e.message ?: "Terjadi kesalahan saat logout.",
                Toast.LENGTH_LONG
            ).show()

        } finally {
            isLoggingOut = false
        }
    }

    // =============================================
    // TAMPILAN UTAMA
    // =============================================

    Scaffold(
        topBar = {

            TopAppBar(
                title = {
                    Text(
                        text = "Profil Admin",
                        fontWeight = FontWeight.Bold
                    )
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
                        enabled = !isLoading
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),

            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // =========================================
            // FOTO DAN IDENTITAS ADMIN
            // =========================================

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),

                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Surface(
                        modifier = Modifier.size(90.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {

                        Box(
                            contentAlignment = Alignment.Center
                        ) {

                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin",
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = namaAdmin,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {

                        Text(
                            text = "Administrator",
                            modifier = Modifier.padding(
                                horizontal = 14.dp,
                                vertical = 6.dp
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // =========================================
            // INFORMASI AKUN
            // =========================================

            SectionHeaderAdmin(
                title = "Informasi Akun",
                subtitle = "Informasi identitas administrator"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    ProfileInfoRow(
                        icon = Icons.Default.Person,
                        label = "Nama Lengkap",
                        value = namaAdmin
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    ProfileInfoRow(
                        icon = Icons.Default.Badge,
                        label = "NIK",
                        value = nikAdmin
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    ProfileInfoRow(
                        icon = Icons.Default.AdminPanelSettings,
                        label = "ID Pengguna",
                        value = userId
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    ProfileInfoRow(
                        icon = Icons.Default.Security,
                        label = "Hak Akses",
                        value = "Administrator"
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // =========================================
            // PENGATURAN AKUN
            // =========================================

            SectionHeaderAdmin(
                title = "Pengaturan Akun",
                subtitle = "Ubah nama lengkap, NIK, atau password administrator"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {

                    // ---------------------------------
                    // UBAH NAMA LENGKAP
                    // ---------------------------------

                    Text(
                        text = "Ubah Nama Lengkap",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = namaBaru,
                        onValueChange = {
                            if (it.length <= 150) {
                                namaBaru = it
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Nama Lengkap Baru")
                        },
                        placeholder = {
                            Text("Masukkan nama lengkap")
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        enabled = !isUpdatingAccount
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Kosongkan jika tidak ingin mengubah nama.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 18.dp)
                    )

                    // ---------------------------------
                    // UBAH NIK
                    // ---------------------------------

                    Text(
                        text = "Ubah NIK",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nikBaru,
                        onValueChange = {
                            if (it.length <= 16 && it.all(Char::isDigit)) {
                                nikBaru = it
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("NIK Baru")
                        },
                        placeholder = {
                            Text("Masukkan 16 angka NIK")
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Badge,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        enabled = !isUpdatingAccount
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Kosongkan jika tidak ingin mengubah NIK.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 18.dp)
                    )

                    // ---------------------------------
                    // UBAH PASSWORD
                    // ---------------------------------

                    Text(
                        text = "Ubah Password",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = passwordLama,
                        onValueChange = {
                            passwordLama = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Password Lama")
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        enabled = !isUpdatingAccount
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = passwordBaru,
                        onValueChange = {
                            passwordBaru = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Password Baru")
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        enabled = !isUpdatingAccount
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = konfirmasiPassword,
                        onValueChange = {
                            konfirmasiPassword = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Konfirmasi Password Baru")
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Security,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        enabled = !isUpdatingAccount
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Kosongkan semua kolom password jika hanya ingin mengubah nama atau NIK. Password baru minimal 8 karakter.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // ---------------------------------
                    // TOMBOL SIMPAN
                    // ---------------------------------

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                prosesUbahAkun()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isUpdatingAccount
                    ) {

                        if (isUpdatingAccount) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Text("Menyimpan...")

                        } else {

                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = "Simpan Perubahan",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // =========================================
            // STATUS DATA
            // =========================================

            if (isLoading) {

                Spacer(modifier = Modifier.height(16.dp))

                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Memuat informasi profil...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            if (errorMessage.isNotBlank()) {

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {

                    Text(
                        text = errorMessage,
                        modifier = Modifier.padding(14.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // =========================================
            // KEAMANAN SESI
            // =========================================

            SectionHeaderAdmin(
                title = "Keamanan Sesi",
                subtitle = "Informasi keamanan akun administrator"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    ProfileStatusRow(
                        label = "Status Akun",
                        value = "Aktif"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    ProfileStatusRow(
                        label = "Status Sesi",
                        value = "Terhubung"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    ProfileInfoRow(
                        icon = Icons.Default.Security,
                        label = "Batas Perangkat",
                        value = "Maksimal 2 perangkat"
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // =========================================
            // TOMBOL LOGOUT
            // =========================================

            Button(
                onClick = {
                    showLogoutDialog = true
                },

                enabled = !isLoggingOut && !isUpdatingAccount,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),

                shape = RoundedCornerShape(14.dp)
            ) {

                if (isLoggingOut) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text("Sedang Keluar...")

                } else {

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Logout"
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = "Keluar Akun",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "SI ABSEN",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Sistem Informasi Absensi • Versi 1.0.0",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // =============================================
    // DIALOG KONFIRMASI LOGOUT
    // =============================================

    if (showLogoutDialog) {

        AlertDialog(

            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },

            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null
                )
            },

            title = {
                Text(
                    text = "Keluar dari Akun?",
                    fontWeight = FontWeight.Bold
                )
            },

            text = {
                Text(
                    text = "Apakah Anda yakin ingin keluar dari akun administrator?"
                )
            },

            confirmButton = {

                Button(
                    onClick = {

                        showLogoutDialog = false

                        coroutineScope.launch {
                            prosesLogout()
                        }
                    },

                    enabled = !isLoggingOut
                ) {
                    Text("Ya, Keluar")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },

                    enabled = !isLoggingOut
                ) {
                    Text("Batal")
                }
            },

            shape = RoundedCornerShape(18.dp)
        )
    }
}

// =============================================
// KOMPONEN HEADER BAGIAN
// =============================================

@Composable
private fun SectionHeaderAdmin(
    title: String,
    subtitle: String
) {

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {

        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// =============================================
// KOMPONEN INFORMASI PROFIL
// =============================================

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Icon(
            painter = rememberVectorPainter(image = icon),
            contentDescription = label,
            modifier = Modifier.size(22.dp),
            tint = LocalContentColor.current
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// =============================================
// KOMPONEN STATUS PROFIL
// =============================================

@Composable
private fun ProfileStatusRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
