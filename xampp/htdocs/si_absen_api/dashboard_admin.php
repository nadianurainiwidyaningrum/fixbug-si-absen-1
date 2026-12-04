
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

require_once __DIR__ . '/config/database.php';

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

function getAuthorizationHeader()
{
    if (function_exists('getallheaders')) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower($key) === 'authorization') {
                return $value;
            }
        }
    }

    return $_SERVER['HTTP_AUTHORIZATION']
        ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
        ?? '';
}

try {

    // KONEKSI DATABASE
    $database = new Database();
    $pdo = $database->getConnection();

    // VALIDASI METHOD
    if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
        responseJson(false, "Method tidak diizinkan.", null, 405);
    }

    // AMBIL TOKEN
    $authorization = getAuthorizationHeader();

    if (!preg_match('/Bearer\s+(\S+)/i', $authorization, $matches)) {
        responseJson(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);

    if ($token === '') {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash('sha256', $token);

    // VALIDASI SESI DAN ROLE ADMIN
    $stmt = $pdo->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.role_id
        FROM user_sessions s
        INNER JOIN users u ON u.id = s.user_id
        WHERE s.token_hash = :token_hash
          AND s.revoked_at IS NULL
          AND s.expires_at > NOW()
          AND u.status = 'aktif'
          AND u.role_id = 1
        LIMIT 1
    ");

    $stmt->execute([
        ':token_hash' => $tokenHash
    ]);

    $admin = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$admin) {
        responseJson(
            false,
            "Akses ditolak. Sesi tidak valid atau akun bukan Admin.",
            null,
            401
        );
    }

    // PERBARUI AKTIVITAS SESI
    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE token_hash = :token_hash
    ");

    $updateSession->execute([
        ':token_hash' => $tokenHash
    ]);

    // TANGGAL HARI INI
    $tanggalHariIni = date('Y-m-d');

    // HITUNG TOTAL PEGAWAI AKTIF
    $stmtPegawai = $pdo->prepare("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 2
          AND status = 'aktif'
    ");

    $stmtPegawai->execute();
    $totalPegawai = (int) $stmtPegawai->fetchColumn();

    // HITUNG TOTAL DUKUH AKTIF
    $stmtDukuh = $pdo->prepare("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 3
          AND status = 'aktif'
    ");

    $stmtDukuh->execute();
    $totalDukuh = (int) $stmtDukuh->fetchColumn();

    // HITUNG PENGGUNA YANG SUDAH ABSEN MASUK HARI INI
    $stmtHadir = $pdo->prepare("
        SELECT COUNT(DISTINCT a.user_id)
        FROM absensi a
        INNER JOIN users u ON u.id = a.user_id
        WHERE a.tanggal = :tanggal
          AND a.jenis_absensi = 'masuk'
          AND a.status_verifikasi = 'valid'
          AND u.status = 'aktif'
          AND u.role_id IN (2, 3)
    ");

    $stmtHadir->execute([
        ':tanggal' => $tanggalHariIni
    ]);

    $hadirHariIni = (int) $stmtHadir->fetchColumn();

    // DATA DASHBOARD
    responseJson(
        true,
        "Data dashboard Admin berhasil diambil.",
        [
            "admin" => [
                "user_id" => $admin['id'],
                "nik" => $admin['nik'],
                "nama_lengkap" => $admin['nama_lengkap']
            ],
            "statistik" => [
                "total_pegawai" => $totalPegawai,
                "total_dukuh" => $totalDukuh,
                "hadir_hari_ini" => $hadirHariIni
            ],
            "tanggal" => $tanggalHariIni
        ]
    );

} catch (PDOException $e) {

    error_log("DASHBOARD ADMIN DATABASE ERROR: " . $e->getMessage());

    responseJson(
        false,
        "Terjadi kesalahan pada database.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log("DASHBOARD ADMIN ERROR: " . $e->getMessage());

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
