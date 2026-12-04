
package com.example.si_absen.ui.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.si_absen.data.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class AttendanceSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {

        val userId = SessionManager.getUserId(applicationContext)
        val token = SessionManager.getToken(applicationContext)

        // Tunggu sampai pengguna login kembali.
        if (userId.isBlank() || token.isBlank()) {
            return@withContext Result.retry()
        }

        val db = AttendanceQueueDbHelper(applicationContext)

        try {
            // Ambil antrean PENDING milik akun yang sedang login.
            val antrean = db.ambilPending(
                userId = userId,
                batas = 50
            )

            if (antrean.isEmpty()) {
                return@withContext Result.success()
            }

            var perluCobaLagi = false

            for (item in antrean) {

                // Berhenti jika WorkManager menghentikan pekerjaan.
                if (isStopped) {
                    return@withContext Result.retry()
                }

                // Pastikan akun tidak berubah selama proses sinkronisasi.
                val userIdSekarang =
                    SessionManager.getUserId(applicationContext)

                val tokenSekarang =
                    SessionManager.getToken(applicationContext)

                if (
                    userIdSekarang != userId ||
                    tokenSekarang.isBlank()
                ) {
                    return@withContext Result.retry()
                }

                // Pastikan antrean hanya dikirim oleh pemiliknya.
                if (item.userId != userId) {
                    continue
                }

                // Validasi jenis presensi.
                val jenis = item.jenisAbsensi.trim().lowercase()

                if (jenis !in listOf("masuk", "pulang", "kegiatan")) {
                    db.tandaiError(
                        item.syncKey,
                        "Jenis presensi tidak dikenali."
                    )
                    continue
                }

                // Pastikan foto masih tersedia.
                val foto = File(item.fotoPath)

                if (!foto.exists() || !foto.isFile || foto.length() <= 0L) {
                    db.tandaiError(
                        item.syncKey,
                        "File foto antrean tidak ditemukan atau kosong."
                    )
                    continue
                }

                // Akurasi GPS wajib tersedia dan valid.
                val akurasi = item.akurasiLokasi?.toFloat()

                if (
                    akurasi == null ||
                    !akurasi.isFinite() ||
                    akurasi < 0f
                ) {
                    db.tandaiError(
                        item.syncKey,
                        "Akurasi GPS tidak tersedia atau tidak valid."
                    )
                    continue
                }

                // Validasi koordinat GPS.
                if (
                    !item.latitude.isFinite() ||
                    item.latitude !in -90.0..90.0 ||
                    !item.longitude.isFinite() ||
                    item.longitude !in -180.0..180.0
                ) {
                    db.tandaiError(
                        item.syncKey,
                        "Koordinat GPS tidak valid."
                    )
                    continue
                }

                try {

                    val response = when (jenis) {

                        "masuk" -> {
                            ApiService.uploadAbsenMasuk(
                                context = applicationContext,
                                fotoFile = foto,
                                latitude = item.latitude,
                                longitude = item.longitude,
                                akurasiLokasi = akurasi,
                                keterangan = item.keterangan,
                                syncKey = item.syncKey,
                                waktuPresensi = item.waktuPresensi
                            )
                        }

                        "pulang" -> {
                            ApiService.uploadAbsenPulang(
                                context = applicationContext,
                                fotoFile = foto,
                                latitude = item.latitude,
                                longitude = item.longitude,
                                akurasiLokasi = akurasi,
                                keterangan = item.keterangan,
                                syncKey = item.syncKey,
                                waktuPresensi = item.waktuPresensi
                            )
                        }

                        // Untuk Absen Kegiatan Pegawai dan Kegiatan Dukuh.
                        // Bukan untuk fitur Kegiatan Dusun.
                        "kegiatan" -> {
                            ApiService.uploadAbsenKegiatan(
                                context = applicationContext,
                                fotoFile = foto,
                                latitude = item.latitude,
                                longitude = item.longitude,
                                akurasiLokasi = akurasi,
                                tanggalKegiatan = item.tanggal,
                                namaKegiatan = item.namaKegiatan,
                                kategoriKegiatan = "",
                                keterangan = item.keterangan,
                                syncKey = item.syncKey,
                                waktuPresensi = item.waktuPresensi
                            )
                        }

                        else -> {
                            continue
                        }
                    }

                    if (response.success) {

                        // Tandai berhasil hanya setelah server mengonfirmasi.
                        db.tandaiSynced(item.syncKey)

                    } else {

                        val pesan = response.message.ifBlank {
                            "Server belum berhasil menyimpan presensi."
                        }

                        // Tetap PENDING agar dapat dicoba kembali.
                        db.catatKegagalan(
                            item.syncKey,
                            pesan
                        )

                        perluCobaLagi = true
                    }

                } catch (e: CancellationException) {
                    throw e

                } catch (e: Exception) {

                    // Gangguan sementara: data tetap PENDING.
                    db.catatKegagalan(
                        item.syncKey,
                        e.message ?: "Gagal menyinkronkan presensi."
                    )

                    perluCobaLagi = true
                }
            }

            if (perluCobaLagi) {
                Result.retry()
            } else {
                Result.success()
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            Result.retry()

        } finally {
            db.close()
        }
    }

    companion object {

        private const val UNIQUE_WORK_NAME =
            "si_absen_attendance_sync"

        /**
         * Menjadwalkan sinkronisasi ketika internet tersedia.
         */
        fun jadwalkan(context: Context) {

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request =
                OneTimeWorkRequestBuilder<AttendanceSyncWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        30,
                        TimeUnit.SECONDS
                    )
                    .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    request
                )
        }
    }
}
