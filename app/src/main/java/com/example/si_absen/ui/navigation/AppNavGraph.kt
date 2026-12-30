
package com.example.si_absen.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

import com.example.si_absen.ui.Pegawai.AbsenKegiatanScreen
import com.example.si_absen.ui.Pegawai.AbsenMasukScreen
import com.example.si_absen.ui.Pegawai.AbsenPulangScreen
import com.example.si_absen.ui.Pegawai.DashboardPegawaiScreen

import com.example.si_absen.ui.admin.*
import com.example.si_absen.ui.auth.*
import com.example.si_absen.ui.dukuh.*
import com.example.si_absen.ui.screen.admin.DashboardAdminScreen

import com.example.siabsen.ui.Pegawai.DetailAbsensiScreen
import com.example.siabsen.ui.Pegawai.DetailKegiatanScreen
import com.example.siabsen.ui.Pegawai.EditProfilScreen
import com.example.siabsen.ui.Pegawai.JadwalKerjaScreen
import com.example.siabsen.ui.Pegawai.LokasiAbsensiScreen
import com.example.siabsen.ui.Pegawai.NotifikasiScreen
import com.example.siabsen.ui.Pegawai.PanduanScreen
import com.example.siabsen.ui.Pegawai.PengaturanAkunScreen
import com.example.siabsen.ui.Pegawai.ProfilScreen
import com.example.siabsen.ui.Pegawai.RekapKehadiranScreen
import com.example.siabsen.ui.Pegawai.RiwayatAbsensiScreen
import com.example.siabsen.ui.Pegawai.RiwayatKegiatanScreen
import com.example.siabsen.ui.Pegawai.TentangScreen
import com.example.siabsen.ui.admin.ProfilAdminScreen

@Composable
fun AppNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
        modifier = modifier
    ) {

        // =====================================================
        // AUTH
        // =====================================================

        composable(Screen.Splash.route) {
            SplashScreen(navController)
        }

        composable(Screen.Login.route) {
            LoginScreen(navController)
        }

        // =====================================================
        // ADMIN
        // =====================================================

        composable(Screen.DashboardAdmin.route) {
            DashboardAdminScreen(navController)
        }



        // ROUTE LAMA TETAP DIPERTAHANKAN
        composable(Screen.DataPegawai.route) {
            DataPegawaiScreen(navController)
        }

        composable(
            route = Screen.DetailPegawai.route,
            arguments = listOf(
                navArgument("id") {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->

            val id = backStackEntry.arguments?.getInt("id") ?: 0

            DetailPegawaiScreen(
                navController = navController,
                id = id
            )
        }

        composable(Screen.DataDukuh.route) {
            DataDukuhScreen(navController)
        }

        composable(
            route = Screen.DetailDukuh.route,
            arguments = listOf(
                navArgument("id") {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->

            val id = backStackEntry.arguments?.getInt("id") ?: 1

            DetailDukuhScreen(
                navController = navController,
                id = id
            )
        }

        composable(Screen.MonitoringAbsensi.route) {
            MonitoringAbsensiScreen()
        }

        composable(Screen.MonitoringLokasi.route) {
            MonitoringLokasiScreen()
        }

        composable(Screen.ValidasiAbsensi.route) {
            ValidasiAbsensiScreen()
        }

        composable(Screen.Statistik.route) {
            StatistikScreen()
        }

        composable(Screen.Laporan.route) {
            LaporanScreen(navController)
        }

        composable(Screen.PengumumanAdmin.route) {
            PengumumanAdminScreen(navController)
        }

        composable(Screen.TambahPengumuman.route) {
            TambahPengumumanScreen()
        }

        composable(Screen.ProfilAdmin.route) {
            ProfilAdminScreen(navController)
        }

        composable(Screen.PengaturanAdmin.route) {
            PengaturanAdminScreen(navController)
        }

        composable(Screen.PengaturanSistem.route) {
            PengaturanSistemScreen()
        }

        composable(Screen.ManajemenRole.route) {
            ManajemenRoleScreen()
        }

        composable(Screen.LogAktivitas.route) {
            LogAktivitasScreen()
        }

        // =====================================================
        // DUKUH
        // =====================================================

        composable(Screen.DashboardDukuh.route) {
            DashboardDukuhScreen(navController)
        }

        composable(Screen.AbsenMasukDukuh.route) {
            AbsenMasukDukuhScreen()
        }

        composable(Screen.AbsenPulangDukuh.route) {
            AbsenPulangDukuhScreen()
        }

        // KEGIATAN DUSUN

        composable(Screen.KegiatanDusun.route) {
            KegiatanDusunScreen(navController)
        }

        composable(Screen.TambahKegiatanDusun.route) {
            TambahKegiatanDusunScreen(navController)
        }

        composable(Screen.DetailKegiatanDusun.route) {
            DetailKegiatanDusunScreen()
        }

        composable(Screen.RiwayatKegiatanDusun.route) {
            RiwayatKegiatanDusunScreen()
        }

        // ABSEN KEGIATAN DUKUH

        composable(Screen.AbsenKegiatanDukuh.route) {
            AbsenKegiatanDukuhScreen(navController)
        }

        composable(Screen.MonitoringWilayah.route) {
            MonitoringWilayahScreen()
        }

        composable(Screen.RekapDusun.route) {
            RekapDusunScreen()
        }

        composable(Screen.NotifikasiDukuh.route) {
            NotifikasiDukuhScreen()
        }

        composable(Screen.ProfilDukuh.route) {
            ProfilDukuhScreen()
        }

        composable(Screen.PengaturanAkunDukuh.route) {
            PengaturanAkunDukuhScreen(
                navController = navController
            )
        }

        composable(Screen.PanduanDukuh.route) {
            PanduanDukuhScreen()
        }

        composable(Screen.TentangDukuh.route) {
            TentangDukuhScreen()
        }

        // =====================================================
        // PEGAWAI
        // =====================================================

        composable(Screen.DashboardPegawai.route) {
            DashboardPegawaiScreen(navController)
        }

        composable(Screen.AbsenMasuk.route) {
            AbsenMasukScreen()
        }

        composable(Screen.AbsenPulang.route) {
            AbsenPulangScreen()
        }

        composable(Screen.LokasiAbsensi.route) {
            LokasiAbsensiScreen()
        }

        composable(Screen.AbsenKegiatan.route) {
            AbsenKegiatanScreen()
        }

        // DETAIL KEGIATAN BERDASARKAN ID ABSENSI

        composable(
            route = Screen.DetailKegiatan.route,
            arguments = listOf(
                navArgument("id") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->

            val id = backStackEntry.arguments
                ?.getString("id")
                .orEmpty()

            DetailKegiatanScreen(
                navController = navController,
                idAbsensi = id
            )
        }

        composable(Screen.RiwayatKegiatan.route) {
            RiwayatKegiatanScreen(navController)
        }

        composable(Screen.RiwayatAbsensi.route) {
            RiwayatAbsensiScreen(navController)
        }

        // DETAIL ABSENSI BERDASARKAN TANGGAL

        composable(
            route = "${Screen.DetailAbsensi.route}/{tanggal}",
            arguments = listOf(
                navArgument("tanggal") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->

            val tanggal = backStackEntry.arguments
                ?.getString("tanggal")
                .orEmpty()

            DetailAbsensiScreen(
                navController = navController,
                tanggal = tanggal
            )
        }

        composable(Screen.RekapKehadiran.route) {
            RekapKehadiranScreen()
        }

        composable(Screen.JadwalKerja.route) {
            JadwalKerjaScreen()
        }

        composable(Screen.Notifikasi.route) {
            NotifikasiScreen()
        }

        composable(Screen.Profil.route) {
            ProfilScreen(navController)
        }

        composable(Screen.EditProfil.route) {
            EditProfilScreen()
        }

        composable(Screen.PengaturanAkun.route) {
            PengaturanAkunScreen(navController)
        }

        composable(Screen.Panduan.route) {
            PanduanScreen()
        }

        composable(Screen.Tentang.route) {
            TentangScreen()
        }
    }
}
