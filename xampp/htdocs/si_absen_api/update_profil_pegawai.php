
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

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        responseJson(false, "Method tidak diizinkan.", null, 405);
    }

    // =====================================================
    // VALIDASI TOKEN
    // =====================================================

    $authorization = getAuthorizationHeader();

    if (!preg_match('/Bearer\s+(\S+)/i', $authorization, $matches)) {
        responseJson(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);

    if ($token === '') {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash('sha256', $token);

    $stmt = $pdo->prepare("
        SELECT u.id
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

    $userId = $user['id'];

    // =====================================================
    // BACA REQUEST JSON
    // =====================================================

    $input = json_decode(file_get_contents('php://input'), true);

    if (!is_array($input)) {
        responseJson(false, "Format data tidak valid.", null, 400);
    }

    $namaLengkap = trim($input['nama_lengkap'] ?? '');
    $nomorWhatsapp = trim($input['nomor_whatsapp'] ?? '');
    $email = trim($input['email'] ?? '');

    // =====================================================
    // VALIDASI NAMA
    // =====================================================

    if ($namaLengkap === '') {
        responseJson(false, "Nama lengkap wajib diisi.", null, 422);
    }

    if (mb_strlen($namaLengkap) > 120) {
        responseJson(false, "Nama lengkap maksimal 120 karakter.", null, 422);
    }

    // =====================================================
    // VALIDASI NOMOR WHATSAPP
    // =====================================================

    if ($nomorWhatsapp !== '') {

        if (!preg_match('/^[0-9+\-\s()]+$/', $nomorWhatsapp)) {
            responseJson(
                false,
                "Nomor WhatsApp hanya boleh berisi angka dan tanda nomor yang valid.",
                null,
                422
            );
        }

        $nomorAngka = preg_replace('/\D/', '', $nomorWhatsapp);

        if (strlen($nomorAngka) < 8 || strlen($nomorAngka) > 20) {
            responseJson(
                false,
                "Nomor WhatsApp harus memiliki 8 sampai 20 digit.",
                null,
                422
            );
        }
    }

    // =====================================================
    // VALIDASI EMAIL
    // =====================================================

    if ($email !== '') {

        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            responseJson(
                false,
                "Format email tidak valid.",
                null,
                422
            );
        }

        if (mb_strlen($email) > 150) {
            responseJson(
                false,
                "Email maksimal 150 karakter.",
                null,
                422
            );
        }
    }

    // =====================================================
    // UPDATE DATA PROFIL
    // =====================================================

    $stmt = $pdo->prepare("
        UPDATE users
        SET
            nama_lengkap = :nama_lengkap,
            nomor_whatsapp = :nomor_whatsapp,
            email = :email
        WHERE id = :user_id
        LIMIT 1
    ");

    $stmt->execute([
        ':nama_lengkap' => $namaLengkap,
        ':nomor_whatsapp' => $nomorWhatsapp !== ''
            ? $nomorWhatsapp
            : null,
        ':email' => $email !== ''
            ? $email
            : null,
        ':user_id' => $userId
    ]);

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
    // AMBIL DATA TERBARU
    // =====================================================

    $stmt = $pdo->prepare("
        SELECT
            nik,
            nama_lengkap,
            nomor_whatsapp,
            email
        FROM users
        WHERE id = :user_id
        LIMIT 1
    ");

    $stmt->execute([
        ':user_id' => $userId
    ]);

    $profil = $stmt->fetch();

    if (!$profil) {
        responseJson(false, "Profil tidak ditemukan.", null, 404);
    }

    responseJson(
        true,
        "Profil berhasil diperbarui.",
        [
            "nik" => $profil['nik'],
            "nama_lengkap" => $profil['nama_lengkap'],
            "nomor_whatsapp" => $profil['nomor_whatsapp'] ?? '',
            "email" => $profil['email'] ?? ''
        ]
    );

} catch (PDOException $e) {

    error_log("UPDATE PROFIL ERROR: " . $e->getMessage());

    responseJson(
        false,
        "Gagal menyimpan perubahan profil ke database.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log("UPDATE PROFIL ERROR: " . $e->getMessage());

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
