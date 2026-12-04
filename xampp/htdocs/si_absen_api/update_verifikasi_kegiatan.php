
<?php
// update_verifikasi_kegiatan.php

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

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        responseJson(false, 'Metode request tidak diizinkan.', null, 405);
    }

    // Koneksi database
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

    // Ambil token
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

    // Validasi Admin
    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            u.id AS user_id,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        INNER JOIN roles r ON r.id = u.role_id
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
        responseJson(false, 'Akses hanya untuk Admin.', null, 403);
    }

    // Baca JSON
    $input = json_decode(file_get_contents('php://input'), true);

    if (!is_array($input)) {
        responseJson(false, 'Format data tidak valid.', null, 400);
    }

    $idAbsensi = filter_var(
        $input['id_absensi'] ?? null,
        FILTER_VALIDATE_INT
    );

    $status = strtolower(trim((string)($input['status_verifikasi'] ?? '')));
    $catatanAdmin = trim((string)($input['catatan_admin'] ?? ''));

    if (!$idAbsensi || $idAbsensi <= 0) {
        responseJson(false, 'ID absensi tidak valid.', null, 400);
    }

    // Kompatibilitas status lama
    if ($status === 'disetujui') {
        $status = 'valid';
    }

    // Status mengikuti enum database
    $statusDiizinkan = [
        'menunggu',
        'valid',
        'ditolak'
    ];

    if (!in_array($status, $statusDiizinkan, true)) {
        responseJson(
            false,
            'Status verifikasi tidak valid. Gunakan menunggu, valid, atau ditolak.',
            null,
            400
        );
    }

    if ($status === 'ditolak' && $catatanAdmin === '') {
        responseJson(
            false,
            'Catatan Admin wajib diisi jika absensi ditolak.',
            null,
            400
        );
    }

    // Pastikan data merupakan absensi kegiatan
    $stmt = $pdo->prepare("
        SELECT id
        FROM absensi
        WHERE id = :id_absensi
          AND jenis_absensi = 'kegiatan'
        LIMIT 1
    ");

    $stmt->execute([
        'id_absensi' => $idAbsensi
    ]);

    if (!$stmt->fetch()) {
        responseJson(
            false,
            'Data absensi kegiatan tidak ditemukan.',
            null,
            404
        );
    }

    // Update status
    $stmt = $pdo->prepare("
        UPDATE absensi
        SET
            status_verifikasi = :status_verifikasi,
            catatan_admin = :catatan_admin
        WHERE id = :id_absensi
          AND jenis_absensi = 'kegiatan'
    ");

    $stmt->execute([
        'status_verifikasi' => $status,
        'catatan_admin' => $catatanAdmin !== '' ? $catatanAdmin : null,
        'id_absensi' => $idAbsensi
    ]);

    // Perbarui sesi Admin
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

    responseJson(
        true,
        'Status verifikasi berhasil diperbarui.',
        [
            'id_absensi' => $idAbsensi,
            'status_verifikasi' => $status,
            'catatan_admin' => $catatanAdmin
        ]
    );

} catch (PDOException $e) {

    error_log('[UPDATE VERIFIKASI KEGIATAN][DATABASE] ' . $e->getMessage());

    responseJson(
        false,
        'Terjadi kesalahan database saat memperbarui verifikasi.',
        null,
        500
    );

} catch (Throwable $e) {

    error_log('[UPDATE VERIFIKASI KEGIATAN][SERVER] ' . $e->getMessage());

    responseJson(
        false,
        'Terjadi kesalahan server saat memperbarui verifikasi.',
        null,
        500
    );
}
