
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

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

    // =====================================================
    // KONEKSI DATABASE
    // =====================================================

    $pdo = new PDO(
        "mysql:host=localhost;dbname=si_absen;charset=utf8mb4",
        "root",
        "",
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC
        ]
    );

    // =====================================================
    // VALIDASI METHOD
    // =====================================================

    if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
        responseJson(false, "Method tidak diizinkan.", null, 405);
    }

    // =====================================================
    // AMBIL TOKEN
    // =====================================================

    $authorization = getAuthorizationHeader();

    if (!preg_match('/Bearer\s+(\S+)/i', $authorization, $matches)) {
        responseJson(
            false,
            "Token autentikasi tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === '') {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash('sha256', $token);

    // =====================================================
    // VALIDASI SESI LOGIN + AMBIL PROFIL
    // =====================================================

    $stmt = $pdo->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.nomor_whatsapp,
            u.email
        FROM user_sessions s
        INNER JOIN users u ON u.id = s.user_id
        WHERE s.token_hash = :token_hash
          AND s.revoked_at IS NULL
          AND s.expires_at > NOW()
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ':token_hash' => $tokenHash
    ]);

    $user = $stmt->fetch();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    // =====================================================
    // PERBARUI AKTIVITAS SESI
    // =====================================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE token_hash = :token_hash
    ");

    $updateSession->execute([
        ':token_hash' => $tokenHash
    ]);

    // =====================================================
    // KIRIM DATA PROFIL
    // =====================================================

    responseJson(
        true,
        "Data profil berhasil diambil.",
        [
            "user_id" => $user['id'],
            "nik" => $user['nik'],
            "nama_lengkap" => $user['nama_lengkap'],
            "jabatan" => $user['jabatan'] ?? '',
            "nomor_whatsapp" => $user['nomor_whatsapp'] ?? '',
            "email" => $user['email'] ?? ''
        ]
    );

} catch (PDOException $e) {

    error_log("PROFIL PEGAWAI ERROR: " . $e->getMessage());

    responseJson(
        false,
        "Terjadi kesalahan pada database.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log("PROFIL PEGAWAI ERROR: " . $e->getMessage());

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
