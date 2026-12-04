
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

require_once __DIR__ . '/config/database.php';

/*
|--------------------------------------------------------------------------
| SI ABSEN - TAMBAH KEGIATAN DUSUN
|--------------------------------------------------------------------------
| - Khusus akun Dukuh.
| - Data disimpan ke tabel kegiatan_dusun.
| - Status awal otomatis menunggu.
| - Foto dokumentasi bersifat opsional.
| - Lokasi dan koordinat bersifat opsional.
| - Menggunakan autentikasi Bearer Token.
|--------------------------------------------------------------------------
*/

function jsonResponse(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {
    http_response_code($httpCode);

    echo json_encode(
        [
            'success' => $success,
            'message' => $message,
            'data' => $data
        ],
        JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
    );

    exit;
}

function getAuthorizationHeader(): string
{
    if (function_exists('getallheaders')) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower((string) $key) === 'authorization') {
                return trim((string) $value);
            }
        }
    }

    return trim(
        (string) (
            $_SERVER['HTTP_AUTHORIZATION']
            ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
            ?? ''
        )
    );
}

function validTanggal(string $tanggal): bool
{
    $date = DateTime::createFromFormat('!Y-m-d', $tanggal);

    return $date !== false
        && $date->format('Y-m-d') === $tanggal;
}

/*
|--------------------------------------------------------------------------
| VALIDASI METHOD
|--------------------------------------------------------------------------
*/

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    jsonResponse(
        false,
        'Method tidak diizinkan. Gunakan POST.',
        null,
        405
    );
}

$pdo = null;
$pathFoto = null;
$pathRelatifFoto = null;

$folderFoto = __DIR__
    . DIRECTORY_SEPARATOR . 'uploads'
    . DIRECTORY_SEPARATOR . 'kegiatan_dusun'
    . DIRECTORY_SEPARATOR;

$batasFoto = 5 * 1024 * 1024;

try {

    /*
    |--------------------------------------------------------------------------
    | KONEKSI DATABASE
    |--------------------------------------------------------------------------
    */

    $database = new Database();
    $pdo = $database->getConnection();

    /*
    |--------------------------------------------------------------------------
    | PENGATURAN MASA SESI
    |--------------------------------------------------------------------------
    */

    $stmtPengaturan = $pdo->prepare(
        'SELECT nilai
         FROM pengaturan_sistem
         WHERE kunci = :kunci
         LIMIT 1'
    );

    $stmtPengaturan->execute([
        ':kunci' => 'masa_sesi_tidak_aktif'
    ]);

    $pengaturan = $stmtPengaturan->fetch();

    $masaSesi = (int) ($pengaturan['nilai'] ?? 7);

    if ($masaSesi < 1) {
        $masaSesi = 7;
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI TOKEN BEARER
    |--------------------------------------------------------------------------
    */

    $authorization = getAuthorizationHeader();

    if (!preg_match('/^Bearer\s+(.+)$/i', $authorization, $matches)) {
        jsonResponse(
            false,
            'Token tidak ditemukan.',
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === '') {
        jsonResponse(
            false,
            'Token tidak valid.',
            null,
            401
        );
    }

    $tokenHash = hash('sha256', $token);

    /*
    |--------------------------------------------------------------------------
    | VALIDASI SESI PENGGUNA
    |--------------------------------------------------------------------------
    */

    $stmtSesi = $pdo->prepare(
        'SELECT user_id
         FROM user_sessions
         WHERE token_hash = :token_hash
           AND revoked_at IS NULL
           AND expires_at > NOW()
         LIMIT 1'
    );

    $stmtSesi->execute([
        ':token_hash' => $tokenHash
    ]);

    $sesi = $stmtSesi->fetch();

    if (!$sesi) {
        jsonResponse(
            false,
            'Sesi tidak ditemukan atau sudah kedaluwarsa.',
            null,
            401
        );
    }

    $userId = (int) $sesi['user_id'];

    /*
    |--------------------------------------------------------------------------
    | DATA PENGGUNA DAN ROLE
    |--------------------------------------------------------------------------
    */

    $stmtUser = $pdo->prepare(
        'SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS role
         FROM users u
         INNER JOIN roles r ON r.id = u.role_id
         WHERE u.id = :id
           AND u.status = :status
         LIMIT 1'
    );

    $stmtUser->execute([
        ':id' => $userId,
        ':status' => 'aktif'
    ]);

    $user = $stmtUser->fetch();

    if (!$user) {
        jsonResponse(
            false,
            'Data pengguna tidak ditemukan atau tidak aktif.',
            null,
            404
        );
    }

    $role = strtolower(trim((string) $user['role']));

    if ($role !== 'dukuh') {
        jsonResponse(
            false,
            'Hanya akun Dukuh yang dapat mengajukan Kegiatan Dusun.',
            null,
            403
        );
    }

    /*
    |--------------------------------------------------------------------------
    | DATA FORM
    |--------------------------------------------------------------------------
    */

    $namaKegiatan = trim(
        (string) ($_POST['nama_kegiatan'] ?? '')
    );

    $tanggalKegiatan = trim(
        (string) ($_POST['tanggal_kegiatan'] ?? '')
    );

    $lokasi = trim(
        (string) ($_POST['lokasi'] ?? '')
    );

    $deskripsi = trim(
        (string) ($_POST['deskripsi'] ?? '')
    );

    $latitudeInput = $_POST['latitude'] ?? null;
    $longitudeInput = $_POST['longitude'] ?? null;

    /*
    |--------------------------------------------------------------------------
    | VALIDASI NAMA KEGIATAN
    |--------------------------------------------------------------------------
    */

    if ($namaKegiatan === '') {
        jsonResponse(
            false,
            'Nama kegiatan wajib diisi.',
            null,
            422
        );
    }

    if (mb_strlen($namaKegiatan) > 150) {
        jsonResponse(
            false,
            'Nama kegiatan maksimal 150 karakter.',
            null,
            422
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI TANGGAL
    |--------------------------------------------------------------------------
    */

    if (
        $tanggalKegiatan === '' ||
        !validTanggal($tanggalKegiatan)
    ) {
        jsonResponse(
            false,
            'Tanggal kegiatan tidak valid. Gunakan format YYYY-MM-DD.',
            null,
            422
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI DESKRIPSI
    |--------------------------------------------------------------------------
    */

    if ($deskripsi === '') {
        jsonResponse(
            false,
            'Deskripsi kegiatan wajib diisi.',
            null,
            422
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI LOKASI
    |--------------------------------------------------------------------------
    */

    if (mb_strlen($lokasi) > 255) {
        jsonResponse(
            false,
            'Lokasi maksimal 255 karakter.',
            null,
            422
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI KOORDINAT
    |--------------------------------------------------------------------------
    */

    $latitude = null;
    $longitude = null;

    $adaLatitude = (
        $latitudeInput !== null &&
        $latitudeInput !== ''
    );

    $adaLongitude = (
        $longitudeInput !== null &&
        $longitudeInput !== ''
    );

    if ($adaLatitude !== $adaLongitude) {
        jsonResponse(
            false,
            'Latitude dan longitude harus diisi bersamaan.',
            null,
            422
        );
    }

    if ($adaLatitude && $adaLongitude) {

        if (
            !is_numeric($latitudeInput) ||
            !is_numeric($longitudeInput)
        ) {
            jsonResponse(
                false,
                'Format koordinat tidak valid.',
                null,
                422
            );
        }

        $latitude = (float) $latitudeInput;
        $longitude = (float) $longitudeInput;

        if (
            $latitude < -90 || $latitude > 90 ||
            $longitude < -180 || $longitude > 180
        ) {
            jsonResponse(
                false,
                'Koordinat lokasi tidak valid.',
                null,
                422
            );
        }
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI FOTO - OPSIONAL
    |--------------------------------------------------------------------------
    */

    $pathRelatifFoto = null;

    if (
        isset($_FILES['foto']) &&
        is_array($_FILES['foto'])
    ) {

        $foto = $_FILES['foto'];

        $kodeUpload = (int) (
            $foto['error'] ?? UPLOAD_ERR_NO_FILE
        );

        if ($kodeUpload !== UPLOAD_ERR_NO_FILE) {

            if ($kodeUpload !== UPLOAD_ERR_OK) {
                jsonResponse(
                    false,
                    'Upload foto gagal.',
                    ['kode_upload' => $kodeUpload],
                    422
                );
            }

            if (
                !isset($foto['tmp_name']) ||
                !is_uploaded_file($foto['tmp_name']) ||
                (int) ($foto['size'] ?? 0) <= 0
            ) {
                jsonResponse(
                    false,
                    'File foto tidak valid.',
                    null,
                    422
                );
            }

            if ((int) $foto['size'] > $batasFoto) {
                jsonResponse(
                    false,
                    'Ukuran foto maksimal 5 MB.',
                    null,
                    422
                );
            }

            $finfo = new finfo(FILEINFO_MIME_TYPE);
            $mime = $finfo->file($foto['tmp_name']);

            $ekstensiMap = [
                'image/jpeg' => 'jpg',
                'image/png' => 'png',
                'image/webp' => 'webp'
            ];

            if (!isset($ekstensiMap[$mime])) {
                jsonResponse(
                    false,
                    'Format foto harus JPG, PNG, atau WEBP.',
                    null,
                    422
                );
            }

            if (
                !is_dir($folderFoto) &&
                !mkdir($folderFoto, 0775, true) &&
                !is_dir($folderFoto)
            ) {
                jsonResponse(
                    false,
                    'Folder foto kegiatan tidak dapat dibuat.',
                    null,
                    500
                );
            }

            $ekstensi = $ekstensiMap[$mime];

            $namaFoto = 'dusun_' . $userId . '_'
                . date('Ymd_His') . '_'
                . bin2hex(random_bytes(4))
                . '.' . $ekstensi;

            $pathFoto = $folderFoto . $namaFoto;

            $pathRelatifFoto = 'uploads/kegiatan_dusun/'
                . $namaFoto;
        }
    }

    /*
    |--------------------------------------------------------------------------
    | MULAI TRANSAKSI
    |--------------------------------------------------------------------------
    */

    $pdo->beginTransaction();

    /*
    |--------------------------------------------------------------------------
    | SIMPAN FOTO JIKA ADA
    |--------------------------------------------------------------------------
    */

    if ($pathFoto !== null) {

        if (!move_uploaded_file($foto['tmp_name'], $pathFoto)) {
            throw new RuntimeException(
                'Foto kegiatan gagal disimpan.'
            );
        }
    }

    /*
    |--------------------------------------------------------------------------
    | SIMPAN KE TABEL KEGIATAN_DUSUN
    |--------------------------------------------------------------------------
    */

    $stmtInsert = $pdo->prepare(
        'INSERT INTO kegiatan_dusun (
            user_id,
            nama_kegiatan,
            tanggal_kegiatan,
            lokasi,
            latitude,
            longitude,
            deskripsi,
            foto_path,
            status
        ) VALUES (
            :user_id,
            :nama_kegiatan,
            :tanggal_kegiatan,
            :lokasi,
            :latitude,
            :longitude,
            :deskripsi,
            :foto_path,
            :status
        )'
    );

    $stmtInsert->execute([
        ':user_id' => $userId,
        ':nama_kegiatan' => $namaKegiatan,
        ':tanggal_kegiatan' => $tanggalKegiatan,
        ':lokasi' => $lokasi !== '' ? $lokasi : null,
        ':latitude' => $latitude,
        ':longitude' => $longitude,
        ':deskripsi' => $deskripsi,
        ':foto_path' => $pathRelatifFoto,
        ':status' => 'menunggu'
    ]);

    $kegiatanId = (int) $pdo->lastInsertId();

    /*
    |--------------------------------------------------------------------------
    | PERBARUI AKTIVITAS SESI
    |--------------------------------------------------------------------------
    */

    $stmtUpdateSesi = $pdo->prepare(
        "UPDATE user_sessions
         SET last_activity_at = NOW(),
             expires_at = DATE_ADD(
                 NOW(),
                 INTERVAL {$masaSesi} DAY
             )
         WHERE token_hash = :token_hash"
    );

    $stmtUpdateSesi->execute([
        ':token_hash' => $tokenHash
    ]);

    /*
    |--------------------------------------------------------------------------
    | COMMIT
    |--------------------------------------------------------------------------
    */

    $pdo->commit();

    $pathFoto = null;

    /*
    |--------------------------------------------------------------------------
    | RESPONSE BERHASIL
    |--------------------------------------------------------------------------
    */

    jsonResponse(
        true,
        'Pengajuan Kegiatan Dusun berhasil disimpan dan menunggu pemeriksaan Admin.',
        [
            'id' => $kegiatanId,
            'user_id' => $userId,
            'nama_lengkap' => $user['nama_lengkap'],
            'role' => $user['role'],
            'nama_kegiatan' => $namaKegiatan,
            'tanggal_kegiatan' => $tanggalKegiatan,
            'lokasi' => $lokasi,
            'latitude' => $latitude,
            'longitude' => $longitude,
            'deskripsi' => $deskripsi,
            'foto_path' => $pathRelatifFoto,
            'status' => 'menunggu'
        ]
    );

} catch (PDOException $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    if ($pathFoto !== null && is_file($pathFoto)) {
        @unlink($pathFoto);
    }

    error_log(
        'TAMBAH KEGIATAN DUSUN PDOException: '
        . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan database saat menyimpan kegiatan dusun.',
        null,
        500
    );

} catch (Throwable $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    if ($pathFoto !== null && is_file($pathFoto)) {
        @unlink($pathFoto);
    }

    error_log(
        'TAMBAH KEGIATAN DUSUN ERROR: '
        . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan server saat menyimpan kegiatan dusun.',
        null,
        500
    );
}
