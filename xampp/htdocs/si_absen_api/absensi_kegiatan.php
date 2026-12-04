/*
|--------------------------------------------------------------------------
| WAKTU PENCATATAN ASLI
|--------------------------------------------------------------------------
| Waktu presensi mengikuti waktu saat kegiatan dicatat,
| bukan harus sama dengan tanggal kegiatan yang dipilih.
|--------------------------------------------------------------------------
*/

$waktuPresensiInput = trim(
    (string) ($_POST['waktu_presensi'] ?? '')
);

if ($waktuPresensiInput === '') {
    $waktuPresensi = date('Y-m-d H:i:s');
} else {
    if (!validWaktuPresensi($waktuPresensiInput)) {
        jsonResponse(
            false,
            'Format waktu presensi tidak valid. Gunakan YYYY-MM-DD HH:MM:SS.',
            null,
            422
        );
    }

    $waktuPresensi = $waktuPresensiInput;
}

/*
|--------------------------------------------------------------------------
| VALIDASI WAKTU MASA DEPAN
|--------------------------------------------------------------------------
*/

$timestampPresensi = strtotime($waktuPresensi);

if ($timestampPresensi === false) {
    jsonResponse(
        false,
        'Waktu presensi tidak valid.',
        null,
        422
    );
}

if ($timestampPresensi > time() + 300) {
    jsonResponse(
        false,
        'Waktu presensi tidak boleh lebih dari 5 menit di masa depan.',
        null,
        422
    );
}