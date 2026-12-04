
<?php
// daftar_verifikasi_kegiatan.php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

ini_set('display_errors', '0');
error_reporting(E_ALL);

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    http_response_code($httpCode);

    echo json_encode([
        'success' => $success,
        'message' => $message,
        'data' => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

try {

    // =========================================
    // VALIDASI METHOD
    // =========================================

    if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
        responseJson(false, 'Metode request tidak diizinkan.', null, 405);
    }

    // =========================================
    // KONEKSI DATABASE
    // =========================================

    $pdo = new PDO(
        'mysql:host=localhost;dbname=si_absen;charset=utf8mb4',
        'root',
        '',
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false
        ]
    );

    // =========================================
    // AMBIL BEARER TOKEN
    // =========================================

    $headers = function_exists('getallheaders')
        ? getallheaders()
        : [];

    $authorization = '';

    foreach ($headers as $key => $value) {
        if (strtolower($key) === 'authorization') {
            $authorization = $value;
            break;
        }
    }

    if ($authorization === '' && isset($_SERVER['HTTP_AUTHORIZATION'])) {
        $authorization = $_SERVER['HTTP_AUTHORIZATION'];
    }

    if ($authorization === '' && isset($_SERVER['REDIRECT_HTTP_AUTHORIZATION'])) {
        $authorization = $_SERVER['REDIRECT_HTTP_AUTHORIZATION'];
    }

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        responseJson(false, 'Token tidak ditemukan.', null, 401);
    }

    $token = trim($matches[1]);

    if ($token === '') {
        responseJson(false, 'Token tidak valid.', null, 401);
    }

    $tokenHash = hash('sha256', $token);

    // =========================================
    // VALIDASI SESI ADMIN
    // =========================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            u.id AS user_id,
            u.nama_lengkap,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        'token_hash' => $tokenHash
    ]);

    $admin = $stmt->fetch();

    if (!$admin) {
        responseJson(
            false,
            'Sesi tidak valid atau sudah berakhir. Silakan login kembali.',
            null,
            401
        );
    }

    if (strtolower(trim($admin['nama_role'])) !== 'admin') {
        responseJson(
            false,
            'Akses hanya diperbolehkan untuk Admin.',
            null,
            403
        );
    }

    // =========================================
    // PERBARUI AKTIVITAS SESI
    // =========================================

    $stmt = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL 7 DAY)
        WHERE id = :session_id
    ");

    $stmt->execute([
        'session_id' => $admin['session_id']
    ]);

    // =========================================
    // AMBIL DATA ABSENSI KEGIATAN
    // =========================================

    $stmt = $pdo->prepare("
        SELECT
            a.id,
            a.user_id,
            u.nama_lengkap,
            u.nik,
            u.jabatan,
            r.nama_role,
            a.tanggal,
            a.waktu_absensi,
            a.keterangan,
            a.foto_path,
            a.latitude,
            a.longitude,
            a.akurasi_lokasi,
            a.jarak_meter,
            a.status_verifikasi,
            a.catatan_admin,
            a.created_at
        FROM absensi a
        INNER JOIN users u
            ON u.id = a.user_id
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE a.jenis_absensi = 'kegiatan'
        ORDER BY
            a.waktu_absensi DESC,
            a.id DESC
    ");

    $stmt->execute();

    $rows = $stmt->fetchAll();

    // =========================================
    // FORMAT DATA UNTUK ANDROID
    // =========================================

    $data = [];

    foreach ($rows as $row) {
        $data[] = [
            'id' => (string) $row['id'],
            'user_id' => (string) $row['user_id'],
            'nama_lengkap' => $row['nama_lengkap'] ?? '',
            'nik' => $row['nik'] ?? '',
            'jabatan' => $row['jabatan'] ?? '',
            'nama_role' => $row['nama_role'] ?? '',
            'tanggal' => $row['tanggal'] ?? '',
            'waktu_absensi' => $row['waktu_absensi'] ?? '',
            'keterangan' => $row['keterangan'] ?? '',
            'foto_path' => $row['foto_path'] ?? '',
            'latitude' => $row['latitude'] !== null
                ? (string) $row['latitude']
                : '',
            'longitude' => $row['longitude'] !== null
                ? (string) $row['longitude']
                : '',
            'akurasi_lokasi' => $row['akurasi_lokasi'] !== null
                ? (string) $row['akurasi_lokasi']
                : '',
            'jarak_meter' => $row['jarak_meter'] !== null
                ? (string) $row['jarak_meter']
                : '',
            'status_verifikasi' => $row['status_verifikasi'] ?? 'menunggu',
            'catatan_admin' => $row['catatan_admin'] ?? '',
            'created_at' => $row['created_at'] ?? ''
        ];
    }

    // =========================================
    // RESPONSE
    // =========================================

    responseJson(
        true,
        'Data validasi absensi berhasil diambil.',
        $data
    );

} catch (PDOException $e) {

    error_log(
        '[DAFTAR VERIFIKASI KEGIATAN][DATABASE] ' .
        $e->getMessage()
    );

    responseJson(
        false,
        'Terjadi kesalahan database saat mengambil data validasi absensi.',
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        '[DAFTAR VERIFIKASI KEGIATAN][SERVER] ' .
        $e->getMessage()
    );

    responseJson(
        false,
        'Terjadi kesalahan server saat mengambil data validasi absensi.',
        null,
        500
    );
}
