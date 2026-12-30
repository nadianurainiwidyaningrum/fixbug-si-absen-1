
<?php

// =====================================================
// SI ABSEN - UPLOAD ABSEN KEGIATAN
// Pegawai dan Dukuh
// =====================================================

ob_start();

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

ini_set('display_errors', '0');
ini_set('log_errors', '1');
error_reporting(E_ALL);

mysqli_report(MYSQLI_REPORT_OFF);

// =====================================================
// RESPONS JSON
// =====================================================

function jsonResponse(
    $success,
    $message,
    $data = null,
    $httpCode = 200
) {
    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    http_response_code($httpCode);

    echo json_encode([
        'success' => $success,
        'message' => $message,
        'data' => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// VALIDASI WAKTU PRESENSI
// =====================================================

function validWaktuPresensi($waktu)
{
    if (!is_string($waktu)) {
        return false;
    }

    $tanggal = DateTime::createFromFormat(
        '!Y-m-d H:i:s',
        $waktu,
        new DateTimeZone('Asia/Jakarta')
    );

    if (!$tanggal) {
        return false;
    }

    return $tanggal->format('Y-m-d H:i:s') === $waktu;
}

// =====================================================
// MENGAMBIL TOKEN BEARER
// =====================================================

function getBearerToken()
{
    $authorization = '';

    if (function_exists('getallheaders')) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower($key) === 'authorization') {
                $authorization = $value;
                break;
            }
        }
    }

    if ($authorization === '') {
        $authorization = $_SERVER['HTTP_AUTHORIZATION']
            ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
            ?? '';
    }

    if (
        !preg_match(
            '/Bearer\s+(\S+)/i',
            $authorization,
            $matches
        )
    ) {
        return null;
    }

    return trim($matches[1]);
}

// =====================================================
// VALIDASI REQUEST
// =====================================================

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    jsonResponse(
        false,
        'Metode request tidak diizinkan.',
        null,
        405
    );
}

// =====================================================
// AMBIL TOKEN
// =====================================================

$token = getBearerToken();

if (!$token) {
    jsonResponse(
        false,
        'Token autentikasi tidak ditemukan.',
        null,
        401
    );
}

// =====================================================
// AMBIL DATA DARI ANDROID
// =====================================================

$syncKey = trim($_POST['sync_key'] ?? '');

$waktuPresensiInput = trim(
    (string) ($_POST['waktu_presensi'] ?? '')
);

$tanggalKegiatan = trim(
    $_POST['tanggal_kegiatan'] ?? ''
);

$namaKegiatan = trim(
    $_POST['nama_kegiatan'] ?? ''
);

$latitudeInput = trim(
    $_POST['latitude'] ?? ''
);

$longitudeInput = trim(
    $_POST['longitude'] ?? ''
);

$akurasiInput = trim(
    $_POST['akurasi_lokasi'] ?? ''
);

// =====================================================
// VALIDASI SYNC KEY
// =====================================================

if (
    !preg_match(
        '/^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/',
        $syncKey
    )
) {
    jsonResponse(
        false,
        'Kode sinkronisasi tidak valid.',
        null,
        422
    );
}

// =====================================================
// VALIDASI NAMA KEGIATAN
// =====================================================

if ($namaKegiatan === '') {
    jsonResponse(
        false,
        'Nama kegiatan wajib diisi.',
        null,
        422
    );
}

if (mb_strlen($namaKegiatan, 'UTF-8') > 150) {
    jsonResponse(
        false,
        'Nama kegiatan maksimal 150 karakter.',
        null,
        422
    );
}

// =====================================================
// VALIDASI TANGGAL KEGIATAN
// =====================================================

if (
    !preg_match(
        '/^\d{4}-\d{2}-\d{2}$/',
        $tanggalKegiatan
    )
) {
    jsonResponse(
        false,
        'Format tanggal kegiatan tidak valid.',
        null,
        422
    );
}

$tanggalObjek = DateTime::createFromFormat(
    '!Y-m-d',
    $tanggalKegiatan,
    new DateTimeZone('Asia/Jakarta')
);

if (
    !$tanggalObjek ||
    $tanggalObjek->format('Y-m-d') !== $tanggalKegiatan
) {
    jsonResponse(
        false,
        'Tanggal kegiatan tidak valid.',
        null,
        422
    );
}

// =====================================================
// VALIDASI WAKTU PRESENSI ASLI PERANGKAT
// =====================================================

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

// =====================================================
// VALIDASI WAKTU MASA DEPAN
// =====================================================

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

// =====================================================
// VALIDASI KOORDINAT GPS
// =====================================================

if (
    !is_numeric($latitudeInput) ||
    !is_numeric($longitudeInput)
) {
    jsonResponse(
        false,
        'Koordinat GPS tidak valid.',
        null,
        422
    );
}

$latitude = (float) $latitudeInput;
$longitude = (float) $longitudeInput;

if (
    $latitude < -90 ||
    $latitude > 90 ||
    $longitude < -180 ||
    $longitude > 180
) {
    jsonResponse(
        false,
        'Koordinat GPS berada di luar batas yang valid.',
        null,
        422
    );
}

// =====================================================
// VALIDASI AKURASI GPS
// =====================================================

if (
    $akurasiInput === '' ||
    !is_numeric($akurasiInput)
) {
    jsonResponse(
        false,
        'Akurasi GPS tidak valid.',
        null,
        422
    );
}

$akurasiLokasi = (float) $akurasiInput;

if (
    !is_finite($akurasiLokasi) ||
    $akurasiLokasi < 0
) {
    jsonResponse(
        false,
        'Akurasi GPS tidak valid.',
        null,
        422
    );
}

// =====================================================
// VALIDASI FOTO
// =====================================================

if (
    !isset($_FILES['foto']) ||
    !is_array($_FILES['foto'])
) {
    jsonResponse(
        false,
        'Foto kegiatan wajib diunggah.',
        null,
        422
    );
}

if ($_FILES['foto']['error'] !== UPLOAD_ERR_OK) {
    jsonResponse(
        false,
        'Upload foto gagal. Silakan ambil foto kembali.',
        null,
        422
    );
}

$fotoTmp = $_FILES['foto']['tmp_name'];

if (
    !is_uploaded_file($fotoTmp) ||
    !file_exists($fotoTmp)
) {
    jsonResponse(
        false,
        'File foto tidak valid.',
        null,
        422
    );
}

$ukuranFoto = filesize($fotoTmp);

if ($ukuranFoto === false || $ukuranFoto <= 0) {
    jsonResponse(
        false,
        'File foto kosong.',
        null,
        422
    );
}

if ($ukuranFoto > 10 * 1024 * 1024) {
    jsonResponse(
        false,
        'Ukuran foto maksimal 10 MB.',
        null,
        422
    );
}

$infoFoto = @getimagesize($fotoTmp);

if (
    $infoFoto === false ||
    ($infoFoto['mime'] ?? '') !== 'image/jpeg'
) {
    jsonResponse(
        false,
        'Foto harus menggunakan format JPEG.',
        null,
        422
    );
}

// =====================================================
// KONEKSI DATABASE
// =====================================================

require_once __DIR__ . '/config/database.php';

$pdo = null;
$fotoTujuan = null;

try {

    $database = new Database();
    $pdo = $database->getConnection();

    if (!$pdo instanceof PDO) {
        throw new RuntimeException(
            'Koneksi database tidak tersedia.'
        );
    }

    // =================================================
    // VALIDASI TOKEN DAN SESI PENGGUNA
    // =================================================

    $tokenHash = hash('sha256', $token);

    $querySesi = "
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id,
            u.nama_lengkap,
            u.status
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
        LIMIT 1
    ";

    $stmtSesi = $pdo->prepare($querySesi);

    $stmtSesi->execute([
        ':token_hash' => $tokenHash
    ]);

    $pengguna = $stmtSesi->fetch(PDO::FETCH_ASSOC);

    if (!$pengguna) {
        jsonResponse(
            false,
            'Sesi tidak valid atau sudah kedaluwarsa. Silakan login kembali.',
            null,
            401
        );
    }

    if ($pengguna['status'] !== 'aktif') {
        jsonResponse(
            false,
            'Akun sudah tidak aktif.',
            null,
            403
        );
    }

    // Pegawai = 2
    // Dukuh = 3

    if (!in_array(
        (int) $pengguna['role_id'],
        [2, 3],
        true
    )) {
        jsonResponse(
            false,
            'Akun tidak memiliki akses untuk melakukan Absen Kegiatan.',
            null,
            403
        );
    }

    $userId = (int) $pengguna['user_id'];

    // =================================================
    // PERBARUI AKTIVITAS SESI
    // =================================================

    $stmtUpdateSesi = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
    ");

    $stmtUpdateSesi->execute([
        ':session_id' => $pengguna['session_id']
    ]);

    // =================================================
    // CEK DUPLIKASI SYNC KEY
    // =================================================

    $stmtDuplikat = $pdo->prepare("
        SELECT id, user_id
        FROM absensi
        WHERE sync_key = :sync_key
        LIMIT 1
    ");

    $stmtDuplikat->execute([
        ':sync_key' => $syncKey
    ]);

    $dataDuplikat = $stmtDuplikat->fetch(PDO::FETCH_ASSOC);

    if ($dataDuplikat) {

        if ((int) $dataDuplikat['user_id'] !== $userId) {
            jsonResponse(
                false,
                'Kode sinkronisasi sudah digunakan oleh akun lain.',
                null,
                409
            );
        }

        jsonResponse(
            true,
            'Absen Kegiatan sudah pernah tersimpan.',
            [
                'id' => (int) $dataDuplikat['id'],
                'sync_key' => $syncKey,
                'jenis_absensi' => 'kegiatan',
                'duplikat' => true
            ]
        );
    }

    // =================================================
    // SIAPKAN DIREKTORI FOTO
    // =================================================

    $direktoriFoto = __DIR__ . '/uploads/absen_kegiatan/';

    if (
        !is_dir($direktoriFoto) &&
        !mkdir($direktoriFoto, 0755, true)
    ) {
        throw new RuntimeException(
            'Direktori penyimpanan foto tidak dapat dibuat.'
        );
    }

    if (!is_writable($direktoriFoto)) {
        throw new RuntimeException(
            'Direktori penyimpanan foto tidak memiliki izin tulis.'
        );
    }

    // =================================================
    // NAMA FILE FOTO
    // =================================================

    $namaFileFoto = $syncKey . '.jpg';

    $fotoTujuan = $direktoriFoto . $namaFileFoto;

    $fotoPathDatabase =
        'uploads/absen_kegiatan/' . $namaFileFoto;

    if (file_exists($fotoTujuan)) {
        throw new RuntimeException(
            'File foto dengan kode tersebut sudah tersedia.'
        );
    }

    // =================================================
    // SIMPAN FOTO
    // =================================================

    if (!move_uploaded_file($fotoTmp, $fotoTujuan)) {
        throw new RuntimeException(
            'Foto kegiatan gagal disimpan.'
        );
    }

    // =================================================
    // SIMPAN DATA ABSENSI KE DATABASE
    // =================================================

    $keterangan = 'Nama kegiatan: ' . $namaKegiatan;

    $queryInsert = "
        INSERT INTO absensi (
            user_id,
            sync_key,
            jenis_absensi,
            tanggal,
            waktu_absensi,
            keterangan,
            foto_path,
            latitude,
            longitude,
            akurasi_lokasi,
            jarak_meter,
            status_verifikasi
        ) VALUES (
            :user_id,
            :sync_key,
            'kegiatan',
            :tanggal,
            :waktu_absensi,
            :keterangan,
            :foto_path,
            :latitude,
            :longitude,
            :akurasi_lokasi,
            NULL,
            'menunggu'
        )
    ";

    $stmtInsert = $pdo->prepare($queryInsert);

    $stmtInsert->execute([
        ':user_id' => $userId,
        ':sync_key' => $syncKey,
        ':tanggal' => $tanggalKegiatan,
        ':waktu_absensi' => $waktuPresensi,
        ':keterangan' => $keterangan,
        ':foto_path' => $fotoPathDatabase,
        ':latitude' => $latitude,
        ':longitude' => $longitude,
        ':akurasi_lokasi' => $akurasiLokasi
    ]);

    $absensiId = (int) $pdo->lastInsertId();

    // =================================================
    // RESPONS BERHASIL
    // =================================================

    jsonResponse(
        true,
        'Absen Kegiatan berhasil dikirim dan menunggu verifikasi.',
        [
            'id' => $absensiId,
            'sync_key' => $syncKey,
            'jenis_absensi' => 'kegiatan',
            'nama_kegiatan' => $namaKegiatan,
            'tanggal' => $tanggalKegiatan,
            'waktu_absensi' => $waktuPresensi,
            'status_verifikasi' => 'menunggu'
        ],
        200
    );

} catch (PDOException $e) {

    if ($fotoTujuan !== null && file_exists($fotoTujuan)) {
        @unlink($fotoTujuan);
    }

    error_log(
        'Database Absen Kegiatan: ' . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan saat menyimpan Absen Kegiatan.',
        null,
        500
    );

} catch (Throwable $e) {

    if ($fotoTujuan !== null && file_exists($fotoTujuan)) {
        @unlink($fotoTujuan);
    }

    error_log(
        'Absen Kegiatan: ' . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan pada server Absen Kegiatan.',
        null,
        500
    );
}
