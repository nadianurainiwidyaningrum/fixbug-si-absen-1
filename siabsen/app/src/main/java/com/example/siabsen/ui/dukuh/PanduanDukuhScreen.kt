
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.siabsen.ui.dukuh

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PanduanDukuhScreen() {

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Panduan Penggunaan",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    ) { innerPadding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            item {
                Spacer(modifier = Modifier.height(4.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assignment,
                                contentDescription = "Panduan",
                                modifier = Modifier.size(30.dp)
                            )

                            Text(
                                text = "Panduan SI ABSEN",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Panduan penggunaan aplikasi SI ABSEN untuk membantu Dukuh melakukan presensi dan mengelola kegiatan dusun.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Langkah Penggunaan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                PanduanItem(
                    nomor = 1,
                    icon = Icons.Default.Schedule,
                    judul = "Absen Masuk",
                    deskripsi = "Lakukan presensi masuk ketika mulai menjalankan tugas. Waktu presensi Dukuh mengikuti ketentuan jadwal yang berlaku dan tidak menggunakan batas jam masuk Pegawai. Pastikan lokasi GPS terdeteksi dan ambil foto sesuai instruksi aplikasi."
                )
            }

            item {
                PanduanItem(
                    nomor = 2,
                    icon = Icons.Default.Event,
                    judul = "Kegiatan Dusun",
                    deskripsi = "Gunakan menu Kegiatan Dusun untuk mencatat dan mengelola kegiatan yang diselenggarakan di wilayah dusun. Isi informasi kegiatan sesuai kolom yang tersedia, seperti nama kegiatan, tanggal, waktu, dan keterangan."
                )
            }

            item {
                PanduanItem(
                    nomor = 3,
                    icon = Icons.Default.Assignment,
                    judul = "Absen Kegiatan",
                    deskripsi = "Gunakan menu Absen Kegiatan untuk mencatat keikutsertaan dalam suatu kegiatan. Lengkapi kategori kegiatan, keterangan, foto dokumentasi, dan lokasi GPS sesuai instruksi aplikasi."
                )
            }

            item {
                PanduanItem(
                    nomor = 4,
                    icon = Icons.Default.CheckCircle,
                    judul = "Absen Pulang",
                    deskripsi = "Lakukan presensi pulang setelah menyelesaikan kegiatan atau tugas pada hari tersebut. Pastikan foto dan lokasi GPS berhasil direkam sebelum mengirimkan presensi."
                )
            }

            item {
                PanduanItem(
                    nomor = 5,
                    icon = Icons.Default.History,
                    judul = "Riwayat Kehadiran",
                    deskripsi = "Gunakan menu riwayat untuk melihat catatan presensi yang telah dilakukan. Periksa kembali tanggal, jenis presensi, dan informasi yang tercantum."
                )
            }

            item {
                PanduanItem(
                    nomor = 6,
                    icon = Icons.Default.CalendarMonth,
                    judul = "Rekap Kehadiran",
                    deskripsi = "Gunakan menu rekap untuk melihat ringkasan data kehadiran apabila fitur tersebut tersedia pada akun Anda. Perhatikan periode dan informasi yang ditampilkan."
                )
            }

            item {
                Text(
                    text = "Tips Penggunaan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 1.dp
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PanduanTipsRow(
                            icon = Icons.Default.LocationOn,
                            teks = "Aktifkan GPS dan pastikan lokasi perangkat terdeteksi dengan benar."
                        )

                        HorizontalDivider()

                        PanduanTipsRow(
                            icon = Icons.Default.Assignment,
                            teks = "Pastikan izin kamera aktif dan foto dapat diambil dengan jelas."
                        )

                        HorizontalDivider()

                        PanduanTipsRow(
                            icon = Icons.Default.Schedule,
                            teks = "Lakukan presensi sesuai jadwal dan ketentuan yang berlaku."
                        )

                        HorizontalDivider()

                        PanduanTipsRow(
                            icon = Icons.Default.CheckCircle,
                            teks = "Pastikan muncul pemberitahuan bahwa presensi berhasil dikirim."
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HelpOutline,
                            contentDescription = "Bantuan",
                            modifier = Modifier.size(26.dp)
                        )

                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Butuh Bantuan?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "Jika mengalami kendala saat menggunakan aplikasi, silakan hubungi administrator SI ABSEN melalui kontak resmi yang diberikan oleh pihak Kalurahan.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanduanItem(
    nomor: Int,
    icon: ImageVector,
    judul: String,
    deskripsi: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = nomor.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = judul,
                        modifier = Modifier.size(20.dp)
                    )

                    Text(
                        text = judul,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = deskripsi,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PanduanTipsRow(
    icon: ImageVector,
    teks: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp)
        )

        Text(
            text = teks,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
