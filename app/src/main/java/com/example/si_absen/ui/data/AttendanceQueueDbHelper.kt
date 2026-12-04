
package com.example.si_absen.ui.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class PresensiPending(
    val id: Long = 0,
    val syncKey: String,
    val userId: String,
    val jenisAbsensi: String,
    val tanggal: String,
    val waktuPresensi: String,
    val namaKegiatan: String = "",
    val keterangan: String = "",
    val fotoPath: String,
    val latitude: Double,
    val longitude: Double,
    val akurasiLokasi: Double? = null,
    val jarakMeter: Double? = null,
    val status: String = "PENDING",
    val jumlahPercobaan: Int = 0,
    val pesanError: String = ""
)

class AttendanceQueueDbHelper(
    private val context: Context
) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        private const val DATABASE_NAME = "si_absen_offline.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_QUEUE = "attendance_queue"

        private const val COL_ID = "id"
        private const val COL_SYNC_KEY = "sync_key"
        private const val COL_USER_ID = "user_id"
        private const val COL_JENIS = "jenis_absensi"
        private const val COL_TANGGAL = "tanggal"
        private const val COL_WAKTU = "waktu_presensi"
        private const val COL_NAMA_KEGIATAN = "nama_kegiatan"
        private const val COL_KETERANGAN = "keterangan"
        private const val COL_FOTO = "foto_path"
        private const val COL_LATITUDE = "latitude"
        private const val COL_LONGITUDE = "longitude"
        private const val COL_AKURASI = "akurasi_lokasi"
        private const val COL_JARAK = "jarak_meter"
        private const val COL_STATUS = "status"
        private const val COL_ATTEMPT = "jumlah_percobaan"
        private const val COL_ERROR = "pesan_error"
        private const val COL_CREATED = "created_at"

        const val STATUS_PENDING = "PENDING"
        const val STATUS_SYNCED = "SYNCED"
        const val STATUS_ERROR = "ERROR"

        private val UUID_REGEX = Regex(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-" +
                    "[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-" +
                    "[0-9a-fA-F]{12}$"
        )

        /**
         * Menyalin foto ke penyimpanan permanen aplikasi.
         * Foto antrean tidak disimpan di cache.
         */
        fun simpanFotoPermanen(
            context: Context,
            sumberPath: String,
            syncKey: String
        ): String {

            require(syncKey.matches(UUID_REGEX)) {
                "Kode sinkronisasi harus berupa UUID."
            }

            val sumber = File(sumberPath)

            require(
                sumber.exists() &&
                        sumber.isFile &&
                        sumber.length() > 0L
            ) {
                "File foto tidak ditemukan atau kosong."
            }

            val folderTujuan = File(
                context.applicationContext.filesDir,
                "attendance_pending"
            )

            if (!folderTujuan.exists()) {
                check(folderTujuan.mkdirs()) {
                    "Folder penyimpanan foto gagal dibuat."
                }
            }

            val namaAman = syncKey.replace(
                Regex("[^A-Za-z0-9_-]"),
                "_"
            )

            val tujuan = File(
                folderTujuan,
                "${namaAman}_${sumber.name}"
            )

            if (sumber.absolutePath == tujuan.absolutePath) {
                return tujuan.absolutePath
            }

            if (tujuan.exists() && tujuan.length() > 0L) {
                return tujuan.absolutePath
            }

            val fileSementara = File(
                folderTujuan,
                "${namaAman}.tmp"
            )

            try {
                FileInputStream(sumber).use { input ->
                    FileOutputStream(fileSementara).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                }

                if (tujuan.exists()) {
                    check(tujuan.delete()) {
                        "Salinan foto lama gagal dihapus."
                    }
                }

                check(fileSementara.renameTo(tujuan)) {
                    "Foto gagal dipindahkan ke penyimpanan permanen."
                }

                return tujuan.absolutePath

            } catch (e: Exception) {
                fileSementara.delete()
                throw e
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE $TABLE_QUEUE (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_SYNC_KEY TEXT NOT NULL UNIQUE,
                $COL_USER_ID TEXT NOT NULL,
                $COL_JENIS TEXT NOT NULL,
                $COL_TANGGAL TEXT NOT NULL,
                $COL_WAKTU TEXT NOT NULL,
                $COL_NAMA_KEGIATAN TEXT NOT NULL DEFAULT '',
                $COL_KETERANGAN TEXT NOT NULL DEFAULT '',
                $COL_FOTO TEXT NOT NULL,
                $COL_LATITUDE REAL NOT NULL,
                $COL_LONGITUDE REAL NOT NULL,
                $COL_AKURASI REAL,
                $COL_JARAK REAL,
                $COL_STATUS TEXT NOT NULL DEFAULT 'PENDING',
                $COL_ATTEMPT INTEGER NOT NULL DEFAULT 0,
                $COL_ERROR TEXT NOT NULL DEFAULT '',
                $COL_CREATED TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX idx_attendance_queue_status
            ON $TABLE_QUEUE ($COL_STATUS, $COL_USER_ID)
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Jangan menghapus antrean presensi saat versi database berubah.
    }

    /**
     * Menyimpan presensi ke antrean lokal.
     * Foto disalin ke filesDir agar tidak hilang saat cache dibersihkan.
     */
    fun simpanPending(item: PresensiPending): Long {

        require(item.userId.isNotBlank()) {
            "User ID tidak boleh kosong."
        }

        require(item.syncKey.matches(UUID_REGEX)) {
            "Kode sinkronisasi harus berupa UUID."
        }

        require(
            item.jenisAbsensi in listOf("masuk", "pulang", "kegiatan")
        ) {
            "Jenis presensi tidak valid."
        }

        require(item.tanggal.isNotBlank()) {
            "Tanggal presensi tidak boleh kosong."
        }

        require(item.waktuPresensi.isNotBlank()) {
            "Waktu presensi tidak boleh kosong."
        }

        require(item.fotoPath.isNotBlank()) {
            "Path foto tidak boleh kosong."
        }

        require(
            item.latitude.isFinite() &&
                    item.latitude in -90.0..90.0 &&
                    item.longitude.isFinite() &&
                    item.longitude in -180.0..180.0
        ) {
            "Koordinat GPS tidak valid."
        }

        val akurasi = item.akurasiLokasi

        require(
            akurasi != null &&
                    akurasi.isFinite() &&
                    akurasi >= 0.0
        ) {
            "Akurasi GPS tidak tersedia atau tidak valid."
        }

        require(
            item.jarakMeter == null ||
                    (item.jarakMeter.isFinite() && item.jarakMeter >= 0.0)
        ) {
            "Jarak presensi tidak valid."
        }

        val db = writableDatabase
        var fotoPermanen: String? = null

        db.beginTransaction()

        try {

            db.query(
                TABLE_QUEUE,
                arrayOf(COL_ID),
                "$COL_SYNC_KEY = ?",
                arrayOf(item.syncKey),
                null,
                null,
                null
            ).use { cursor ->

                if (cursor.moveToFirst()) {
                    val idLama = cursor.getLong(0)
                    db.setTransactionSuccessful()
                    return idLama
                }
            }

            fotoPermanen = simpanFotoPermanen(
                context = context,
                sumberPath = item.fotoPath,
                syncKey = item.syncKey
            )

            val values = ContentValues().apply {
                put(COL_SYNC_KEY, item.syncKey)
                put(COL_USER_ID, item.userId)
                put(COL_JENIS, item.jenisAbsensi)
                put(COL_TANGGAL, item.tanggal)
                put(COL_WAKTU, item.waktuPresensi)
                put(COL_NAMA_KEGIATAN, item.namaKegiatan)
                put(COL_KETERANGAN, item.keterangan)
                put(COL_FOTO, fotoPermanen)
                put(COL_LATITUDE, item.latitude)
                put(COL_LONGITUDE, item.longitude)
                put(COL_AKURASI, akurasi)

                if (item.jarakMeter == null) {
                    putNull(COL_JARAK)
                } else {
                    put(COL_JARAK, item.jarakMeter)
                }

                put(COL_STATUS, STATUS_PENDING)
                put(COL_ATTEMPT, 0)
                put(COL_ERROR, "")
            }

            val id = db.insertOrThrow(
                TABLE_QUEUE,
                null,
                values
            )

            db.setTransactionSuccessful()

            return id

        } catch (e: Exception) {

            fotoPermanen?.let { path ->
                if (path != item.fotoPath) {
                    File(path).delete()
                }
            }

            throw e

        } finally {
            db.endTransaction()
        }
    }

    /**
     * Mengambil antrean PENDING milik akun yang sedang login.
     */
    fun ambilPending(
        userId: String,
        batas: Int = 50
    ): List<PresensiPending> {

        if (userId.isBlank()) return emptyList()

        val hasil = mutableListOf<PresensiPending>()

        readableDatabase.query(
            TABLE_QUEUE,
            null,
            "$COL_STATUS = ? AND $COL_USER_ID = ?",
            arrayOf(STATUS_PENDING, userId),
            null,
            null,
            "$COL_ID ASC",
            batas.coerceAtLeast(1).toString()
        ).use { cursor ->

            while (cursor.moveToNext()) {

                val indexAkurasi =
                    cursor.getColumnIndexOrThrow(COL_AKURASI)

                val indexJarak =
                    cursor.getColumnIndexOrThrow(COL_JARAK)

                hasil.add(
                    PresensiPending(
                        id = cursor.getLong(
                            cursor.getColumnIndexOrThrow(COL_ID)
                        ),
                        syncKey = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_SYNC_KEY)
                        ),
                        userId = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_USER_ID)
                        ),
                        jenisAbsensi = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_JENIS)
                        ),
                        tanggal = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_TANGGAL)
                        ),
                        waktuPresensi = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_WAKTU)
                        ),
                        namaKegiatan = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_NAMA_KEGIATAN)
                        ),
                        keterangan = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_KETERANGAN)
                        ),
                        fotoPath = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_FOTO)
                        ),
                        latitude = cursor.getDouble(
                            cursor.getColumnIndexOrThrow(COL_LATITUDE)
                        ),
                        longitude = cursor.getDouble(
                            cursor.getColumnIndexOrThrow(COL_LONGITUDE)
                        ),
                        akurasiLokasi = if (cursor.isNull(indexAkurasi)) {
                            null
                        } else {
                            cursor.getDouble(indexAkurasi)
                        },
                        jarakMeter = if (cursor.isNull(indexJarak)) {
                            null
                        } else {
                            cursor.getDouble(indexJarak)
                        },
                        status = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_STATUS)
                        ),
                        jumlahPercobaan = cursor.getInt(
                            cursor.getColumnIndexOrThrow(COL_ATTEMPT)
                        ),
                        pesanError = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_ERROR)
                        )
                    )
                )
            }
        }

        return hasil
    }

    /**
     * Dipanggil setelah server mengonfirmasi presensi berhasil tersimpan.
     */
    fun tandaiSynced(syncKey: String) {

        val values = ContentValues().apply {
            put(COL_STATUS, STATUS_SYNCED)
            put(COL_ERROR, "")
        }

        writableDatabase.update(
            TABLE_QUEUE,
            values,
            "$COL_SYNC_KEY = ? AND $COL_STATUS = ?",
            arrayOf(syncKey, STATUS_PENDING)
        )
    }

    /**
     * Mencatat kegagalan sementara.
     * Data tetap PENDING agar dapat dicoba kembali.
     */
    fun catatKegagalan(
        syncKey: String,
        pesan: String
    ) {

        writableDatabase.execSQL(
            """
            UPDATE $TABLE_QUEUE
            SET $COL_ATTEMPT = $COL_ATTEMPT + 1,
                $COL_ERROR = ?
            WHERE $COL_SYNC_KEY = ?
              AND $COL_STATUS = 'PENDING'
            """.trimIndent(),
            arrayOf(pesan, syncKey)
        )
    }

    /**
     * Menandai kegagalan permanen.
     * Data ERROR tidak akan diambil oleh Worker otomatis.
     */
    fun tandaiError(
        syncKey: String,
        pesan: String
    ) {

        val values = ContentValues().apply {
            put(COL_STATUS, STATUS_ERROR)
            put(COL_ATTEMPT, 1)
            put(COL_ERROR, pesan)
        }

        writableDatabase.update(
            TABLE_QUEUE,
            values,
            "$COL_SYNC_KEY = ? AND $COL_STATUS = ?",
            arrayOf(syncKey, STATUS_PENDING)
        )
    }

    /**
     * Mengembalikan data ERROR ke PENDING agar bisa dicoba lagi.
     */
    fun kembalikanKePending(
        syncKey: String,
        userId: String
    ) {

        if (syncKey.isBlank() || userId.isBlank()) return

        val values = ContentValues().apply {
            put(COL_STATUS, STATUS_PENDING)
            put(COL_ATTEMPT, 0)
            put(COL_ERROR, "")
        }

        writableDatabase.update(
            TABLE_QUEUE,
            values,
            "$COL_SYNC_KEY = ? AND $COL_USER_ID = ? AND $COL_STATUS = ?",
            arrayOf(syncKey, userId, STATUS_ERROR)
        )
    }

    /**
     * Menghitung antrean PENDING milik akun.
     */
    fun hitungPending(userId: String): Int {

        if (userId.isBlank()) return 0

        readableDatabase.rawQuery(
            """
            SELECT COUNT(*)
            FROM $TABLE_QUEUE
            WHERE $COL_STATUS = ?
              AND $COL_USER_ID = ?
            """.trimIndent(),
            arrayOf(STATUS_PENDING, userId)
        ).use { cursor ->

            return if (cursor.moveToFirst()) {
                cursor.getInt(0)
            } else {
                0
            }
        }
    }

    /**
     * Menghitung data ERROR milik akun.
     */
    fun hitungError(userId: String): Int {

        if (userId.isBlank()) return 0

        readableDatabase.rawQuery(
            """
            SELECT COUNT(*)
            FROM $TABLE_QUEUE
            WHERE $COL_STATUS = ?
              AND $COL_USER_ID = ?
            """.trimIndent(),
            arrayOf(STATUS_ERROR, userId)
        ).use { cursor ->

            return if (cursor.moveToFirst()) {
                cursor.getInt(0)
            } else {
                0
            }
        }
    }

    /**
     * Menghapus antrean dan foto lokal setelah sinkronisasi berhasil.
     * Gunakan hanya jika riwayat lokal tidak lagi diperlukan.
     */
    fun hapusSynced(syncKey: String) {

        val db = writableDatabase
        var fotoPath: String? = null

        db.query(
            TABLE_QUEUE,
            arrayOf(COL_FOTO),
            "$COL_SYNC_KEY = ? AND $COL_STATUS = ?",
            arrayOf(syncKey, STATUS_SYNCED),
            null,
            null,
            null
        ).use { cursor ->

            if (cursor.moveToFirst()) {
                fotoPath = cursor.getString(0)
            }
        }

        db.delete(
            TABLE_QUEUE,
            "$COL_SYNC_KEY = ? AND $COL_STATUS = ?",
            arrayOf(syncKey, STATUS_SYNCED)
        )

        fotoPath?.let { path ->
            runCatching {
                File(path).delete()
            }
        }
    }
}
