package com.example.siabsen.ui.Pegawai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Badge

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp


private data class FiturTentang(
    val judul: String,
    val deskripsi: String,
    val jenis: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TentangScreen() {

    val colorScheme = MaterialTheme.colorScheme

    val fitur = listOf(
        FiturTentang(
            judul = "Login Pengguna",
            deskripsi = "Akses aplikasi menggunakan akun yang telah didaftarkan oleh admin.",
            jenis = "akun"
        ),
        FiturTentang(
            judul = "Profil Pegawai",
            deskripsi = "Menampilkan informasi akun dan data pegawai yang terdaftar.",
            jenis = "profil"
        ),
        FiturTentang(
            judul = "Absensi Masuk dan Pulang",
            deskripsi = "Mencatat waktu kehadiran dan kepulangan pegawai secara digital.",
            jenis = "absensi"
        ),
        FiturTentang(
            judul = "Absensi Kegiatan",
            deskripsi = "Mencatat kehadiran pegawai dalam kegiatan formal maupun nonformal.",
            jenis = "kegiatan"
        ),
        FiturTentang(
            judul = "Verifikasi Lokasi GPS",
            deskripsi = "Mendukung pencatatan lokasi pengguna ketika melakukan absensi.",
            jenis = "lokasi"
        ),
        FiturTentang(
            judul = "Dokumentasi Foto",
            deskripsi = "Mendukung pengambilan foto sebagai dokumentasi pelaksanaan absensi.",
            jenis = "foto"
        ),
        FiturTentang(
            judul = "Riwayat dan Rekap Kehadiran",
            deskripsi = "Mendukung pencatatan serta peninjauan data kehadiran pegawai.",
            jenis = "riwayat"
        ),
        FiturTentang(
            judul = "Monitoring Absensi",
            deskripsi = "Mendukung pemantauan dan pemeriksaan data absensi oleh admin.",
            jenis = "monitoring"
        )
    )

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Tentang Aplikasi",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Informasi SI ABSEN",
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
                .background(colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(
                horizontal = 16.dp,
                vertical = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // HEADER APLIKASI
            item {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.primary
                    )
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Surface(
                            modifier = Modifier.size(82.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.15f
                            )
                        ) {

                            Box(
                                contentAlignment = Alignment.Center
                            ) {

                                Icon(
                                    imageVector = Icons.Default.Android,
                                    contentDescription = "Logo SI ABSEN",
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }

                        Spacer(
                            modifier = Modifier.height(16.dp)
                        )

                        Text(
                            text = "SI ABSEN",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onPrimary
                        )

                        Spacer(
                            modifier = Modifier.height(5.dp)
                        )

                        Text(
                            text = "Sistem Informasi Absensi",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.95f
                            )
                        )

                        Spacer(
                            modifier = Modifier.height(4.dp)
                        )

                        Text(
                            text = "Kalurahan Purwobinangun",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.8f
                            )
                        )

                        Spacer(
                            modifier = Modifier.height(16.dp)
                        )

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colorScheme.onPrimary.copy(
                                alpha = 0.16f
                            )
                        ) {

                            Text(
                                text = "VERSI 1.0.0",
                                modifier = Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = 7.dp
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            // INFORMASI APLIKASI
            item {

                AboutSection(
                    title = "Informasi Aplikasi",
                    subtitle = "Identitas aplikasi SI ABSEN",
                    icon = Icons.Default.Android
                ) {

                    AboutInfoRow(
                        label = "Nama Aplikasi",
                        value = "SI ABSEN"
                    )

                    AboutInfoRow(
                        label = "Versi Aplikasi",
                        value = "1.0.0"
                    )

                    AboutInfoRow(
                        label = "Tahun",
                        value = "2026"
                    )

                    AboutInfoRow(
                        label = "Platform",
                        value = "Android"
                    )

                    AboutInfoRow(
                        label = "Instansi",
                        value = "Kalurahan Purwobinangun"
                    )
                }
            }

            // DESKRIPSI APLIKASI
            item {

                AboutSection(
                    title = "Tentang SI ABSEN",
                    subtitle = "Mengenal aplikasi lebih dekat",
                    icon = Icons.Default.Assessment
                ) {

                    Text(
                        text = "SI ABSEN merupakan aplikasi sistem informasi absensi berbasis Android yang dirancang untuk membantu proses pencatatan kehadiran pegawai dan dukuh di lingkungan Kalurahan Purwobinangun.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    Text(
                        text = "Melalui aplikasi ini, proses pencatatan absensi diharapkan menjadi lebih terstruktur, praktis, dan mudah dipantau sehingga dapat mendukung kegiatan administrasi pemerintahan kalurahan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // JUDUL FITUR
            item {

                Column {

                    Text(
                        text = "Fitur Utama",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onBackground
                    )

                    Spacer(
                        modifier = Modifier.height(4.dp)
                    )

                    Text(
                        text = "Fungsi utama yang disediakan dalam SI ABSEN",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // DAFTAR FITUR
            items(
                items = fitur,
                key = { it.judul }
            ) { fiturItem ->

                FiturTentangCard(
                    fitur = fiturItem
                )
            }

            // CATATAN FITUR
            item {

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.secondaryContainer
                ) {

                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {

                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(
                            modifier = Modifier.width(10.dp)
                        )

                        Text(
                            text = "Ketersediaan setiap fitur mengikuti tahap penerapan dan pengembangan aplikasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // KEAMANAN DATA
            item {

                AboutSection(
                    title = "Keamanan Data",
                    subtitle = "Penggunaan informasi pengguna",
                    icon = Icons.Default.Security
                ) {

                    Text(
                        text = "Informasi akun dan data absensi digunakan untuk mendukung administrasi serta pencatatan kehadiran di lingkungan Kalurahan Purwobinangun.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )

                    Spacer(
                        modifier = Modifier.height(8.dp)
                    )

                    Text(
                        text = "Pengguna diharapkan menjaga kerahasiaan informasi akun dan menggunakan aplikasi sesuai dengan kebutuhan serta ketentuan yang berlaku.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // IDENTITAS INSTANSI DAN HAK CIPTA
            item {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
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
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = CircleShape,
                            color = colorScheme.primaryContainer
                        ) {

                            Box(
                                contentAlignment = Alignment.Center
                            ) {

                                Icon(
                                    imageVector = Icons.Default.Badge,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        }

                        Spacer(
                            modifier = Modifier.height(12.dp)
                        )

                        Text(
                            text = "SI ABSEN",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(
                            modifier = Modifier.height(5.dp)
                        )

                        Text(
                            text = "Kalurahan Purwobinangun",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            text = "Kabupaten Sleman",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Daerah Istimewa Yogyakarta",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )

                        Spacer(
                            modifier = Modifier.height(14.dp)
                        )

                        HorizontalDivider(
                            color = colorScheme.outlineVariant
                        )

                        Spacer(
                            modifier = Modifier.height(12.dp)
                        )

                        Text(
                            text = "© 2026 Kalurahan Purwobinangun",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Seluruh hak cipta dilindungi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Spacer(
                    modifier = Modifier.height(8.dp)
                )
            }
        }
    }
}

@Composable
private fun FiturTentangCard(
    fitur: FiturTentang
) {

    val colorScheme = MaterialTheme.colorScheme

    val icon = when (fitur.jenis) {
        "akun" -> Icons.Default.Security
        "profil" -> Icons.Default.Badge
        "absensi" -> Icons.Default.CheckCircle
        "kegiatan" -> Icons.Default.Assessment
        "lokasi" -> Icons.Default.LocationOn
        "foto" -> Icons.Default.CameraAlt
        "riwayat" -> Icons.Default.Assessment
        "monitoring" -> Icons.Default.CheckCircle
        else -> Icons.Default.CheckCircle
    }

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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.primaryContainer
            ) {

                Box(
                    contentAlignment = Alignment.Center
                ) {

                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.width(13.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = fitur.judul,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )

                Spacer(
                    modifier = Modifier.height(4.dp)
                )

                Text(
                    text = fitur.deskripsi,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AboutSection(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {

    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(17.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.primaryContainer
                ) {

                    Box(
                        contentAlignment = Alignment.Center
                    ) {

                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.width(12.dp)
                )

                Column {

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(15.dp)
            )

            content()
        }
    }
}

@Composable
private fun AboutInfoRow(
    label: String,
    value: String
) {

    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )

        Spacer(
            modifier = Modifier.width(12.dp)
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier.weight(1.3f)
        )
    }
}
