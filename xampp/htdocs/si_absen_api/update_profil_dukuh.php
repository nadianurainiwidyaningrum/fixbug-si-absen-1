```php
<?php

// =====================================================
// SI ABSEN - UPDATE PROFIL DUKUH
// =====================================================

ob_start();

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

require_once __DIR__ . "/config/database.php";

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

// =====================================================
// RESPONSE JSON
// =====================================================

function responseJson($success, $message, $data = null, $statusCode = 200)
{
    if (ob_get_length()) {
        ob_clean();
    }

    http_response_code($statusCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

// =====================================================
// KONEKSI DATABASE
// =====================================================

function getConnection()
{
    $database = new Database();
    return $database->getMysqliConnection();
}

// =====================================================
// AUTENTIKASI DUKUH
// =====================================================

function getAuthenticatedDukuh($conn)
{
    $headers = function_exists("getallheaders")
        ? getallheaders()
        : [];

    $authorization =
        $headers["Authorization"]
        ?? $headers["authorization"]
        ?? $_SERVER["HTTP_AUTHORIZATION"]
        ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
        ?? "";

    if (!preg_match('/^Bearer\s+(.+)$/i', trim($authorization), $matches)) {
        responseJson(
            false,
            "Token autentikasi tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash("sha256", $token);

    // ---------------------------------------------
    // Ambil pengaturan masa sesi
    // ---------------------------------------------

    $stmtSetting = $conn->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = ?
        LIMIT 1
    ");

    $kunci = "masa_sesi_tidak_aktif";

    $stmtSetting->bind_param("s", $kunci);
    $stmtSetting->execute();

    $setting = $stmtSetting->get_result()->fetch_assoc();

    $stmtSetting->close();

    $masaSesi = (int) ($setting["nilai"] ?? 7);

    if ($masaSesi < 1 || $masaSesi > 365) {
        $masaSesi = 7;
    }

    // ---------------------------------------------
    // Validasi sesi, akun, dan role Dukuh
    // ---------------------------------------------

    $stmt = $conn->prepare("
        SELECT
            us.id AS session_id,
            us.user_id
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        INNER JOIN roles r ON r.id = u.role_id
        WHERE us.token_hash = ?
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND us.last_activity_at >= DATE_SUB(
              NOW(),
              INTERVAL ? DAY
          )
          AND u.status = 'aktif'
          AND LOWER(r.nama_role) = 'dukuh'
        LIMIT 1
    ");

    $stmt->bind_param("si", $tokenHash, $masaSesi);
    $stmt->execute();

    $user = $stmt->get_result()->fetch_assoc();

    $stmt->close();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak valid atau akun bukan Dukuh. Silakan login kembali.",
            null,
            401
        );
    }

    // ---------------------------------------------
    // Perbarui aktivitas dan masa berlaku sesi
    // ---------------------------------------------

    $updateSession = $conn->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL ? DAY)
        WHERE id = ?
          AND token_hash = ?
          AND revoked_at IS NULL
    ");

    $updateSession->bind_param(
        "iis",
        $masaSesi,
        $user["session_id"],
        $tokenHash
    );

    $updateSession->execute();
    $updateSession->close();

    return (int) $user["user_id"];
}

// =====================================================
// PROSES UTAMA
// =====================================================

$conn = null;

try {

    // ---------------------------------------------
    // 1. Validasi method
    // ---------------------------------------------

    if ($_SERVER["REQUEST_METHOD"] !== "POST") {
        responseJson(
            false,
            "Metode request tidak diizinkan.",
            null,
            405
        );
    }

    // ---------------------------------------------
    // 2. Koneksi database
    // ---------------------------------------------

    $conn = getConnection();

    // ---------------------------------------------
    // 3. Autentikasi Dukuh
    // ---------------------------------------------

    $userId = getAuthenticatedDukuh($conn);

    // ---------------------------------------------
    // 4. Baca input JSON
    // ---------------------------------------------

    $rawInput = file_get_contents("php://input");
    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        responseJson(
            false,
            "Format JSON tidak valid.",
            null,
            400
        );
    }

    // ---------------------------------------------
    // 5. Ambil input
    // ---------------------------------------------

    $nomorWhatsapp = trim(
        (string) ($input["nomor_whatsapp"] ?? "")
    );

    $email = trim(
        (string) ($input["email"] ?? "")
    );

    // ---------------------------------------------
    // 6. Validasi nomor WhatsApp
    // ---------------------------------------------

    if ($nomorWhatsapp === "") {
        responseJson(
            false,
            "Nomor WhatsApp wajib diisi.",
            null,
            400
        );
    }

    if (strlen($nomorWhatsapp) > 20) {
        responseJson(
            false,
            "Nomor WhatsApp maksimal 20 karakter.",
            null,
            400
        );
    }

    if (!preg_match('/^[0-9+\s().-]{8,20}$/', $nomorWhatsapp)) {
        responseJson(
            false,
            "Format nomor WhatsApp tidak valid.",
            null,
            400
        );
    }

    // ---------------------------------------------
    // 7. Validasi email
    // ---------------------------------------------

    if (strlen($email) > 150) {
        responseJson(
            false,
            "Email maksimal 150 karakter.",
            null,
            400
        );
    }

    if ($email !== "" && !filter_var($email, FILTER_VALIDATE_EMAIL)) {
        responseJson(
            false,
            "Format email tidak valid.",
            null,
            400
        );
    }

    // ---------------------------------------------
    // 8. Update profil milik pengguna yang login
    // ---------------------------------------------

    $emailValue = $email === "" ? null : $email;

    $stmtUpdate = $conn->prepare("
        UPDATE users
        SET
            nomor_whatsapp = ?,
            email = ?,
            updated_at = NOW()
        WHERE id = ?
          AND status = 'aktif'
    ");

    $stmtUpdate->bind_param(
        "ssi",
        $nomorWhatsapp,
        $emailValue,
        $userId
    );

    $stmtUpdate->execute();

    $stmtUpdate->close();

    // ---------------------------------------------
    // 9. Ambil profil terbaru
    // ---------------------------------------------

    $stmtProfile = $conn->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.nomor_whatsapp,
            u.email,
            u.jabatan,
            u.wilayah,
            u.alamat,
            u.foto_profil,
            u.status,
            r.nama_role
        FROM users u
        INNER JOIN roles r ON r.id = u.role_id
        WHERE u.id = ?
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmtProfile->bind_param("i", $userId);
    $stmtProfile->execute();

    $profile = $stmtProfile->get_result()->fetch_assoc();

    $stmtProfile->close();

    if (!$profile) {
        responseJson(
            false,
            "Profil tidak ditemukan.",
            null,
            404
        );
    }

    // ---------------------------------------------
    // 10. Response berhasil
    // ---------------------------------------------

    responseJson(
        true,
        "Profil Dukuh berhasil diperbarui.",
        [
            "id" => (string) $profile["id"],
            "nik" => $profile["nik"] ?? "",
            "nama_lengkap" => $profile["nama_lengkap"] ?? "",
            "nomor_whatsapp" => $profile["nomor_whatsapp"] ?? "",
            "email" => $profile["email"] ?? "",
            "jabatan" => $profile["jabatan"] ?? "",
            "wilayah" => $profile["wilayah"] ?? "",
            "alamat" => $profile["alamat"] ?? "",
            "foto_profil" => $profile["foto_profil"] ?? "",
            "status" => $profile["status"] ?? "",
            "nama_role" => $profile["nama_role"] ?? ""
        ]
    );

} catch (Throwable $e) {

    error_log(
        "Update Profil Dukuh Error: " . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan saat memperbarui profil.",
        null,
        500
    );

} finally {

    if ($conn instanceof mysqli) {
        $conn->close();
    }
}
```