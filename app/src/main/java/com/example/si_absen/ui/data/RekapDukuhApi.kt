
package com.example.si_absen.ui.data

data class RekapDukuhRingkasanApi(
    val bulan: String,
    val labelBulan: String,
    val jumlahHariHadir: Int,
    val jumlahKegiatan: Int
)

data class RiwayatRekapDukuhApi(
    val tanggal: String,
    val jamMasuk: String,
    val jamPulang: String,
    val jumlahKegiatan: Int,
    val status: String
)

data class RekapDukuhResponse(
    val ringkasan: RekapDukuhRingkasanApi,
    val riwayat: List<RiwayatRekapDukuhApi>
)
