```php
<?php

// =====================================================
// SI ABSEN - TANDAI NOTIFIKASI SUDAH DIBACA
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

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    if (ob_get_length()) {
        ob_clean();
    }

    http_response_code($httpCode);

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
// AUTENTIKASI PENGGUNA
// =====================================================

function getAuthenticatedUser($conn)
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
        responseJson(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);

    if ($token === "") {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash("sha256", $token);

    // ---------------------------------------------
    // Ambil masa sesi tidak aktif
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
    // Validasi sesi dan akun pengguna
    // ---------------------------------------------

    $stmt = $conn->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = ?
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND us.last_activity_at >= DATE_SUB(
              NOW(),
              INTERVAL ? DAY
          )
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->bind_param("si", $tokenHash, $masaSesi);
    $stmt->execute();

    $user = $stmt->get_result()->fetch_assoc();

    $stmt->close();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak valid atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    // ---------------------------------------------
    // Perbarui aktivitas sesi
    // ---------------------------------------------

    $update = $conn->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL ? DAY)
        WHERE id = ?
          AND token_hash = ?
          AND revoked_at IS NULL
    ");

    $update->bind_param(
        "iis",
        $masaSesi,
        $user["session_id"],
        $tokenHash
    );

    $update->execute();
    $update->close();

    return $user;
}

// =====================================================
// PROSES UTAMA
// =====================================================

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
    // 3. Autentikasi pengguna
    // ---------------------------------------------

    $user = getAuthenticatedUser($conn);

    $userId = (int) $user["user_id"];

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

    // Mendukung dua nama parameter Android.
    $idInput = $input["notifikasi_id"]
        ?? $input["id_notifikasi"]
        ?? null;

    if (
        is_array($idInput) ||
        is_object($idInput) ||
        is_bool($idInput)
    ) {
        responseJson(
            false,
            "ID notifikasi tidak valid.",
            null,
            400
        );
    }

    $idNotifikasi = filter_var(
        $idInput,
        FILTER_VALIDATE_INT,
        [
            "options" => [
                "min_range" => 1
            ]
        ]
    );

    if ($idNotifikasi === false || $idNotifikasi === null) {
        responseJson(
            false,
            "ID notifikasi wajib diisi dan harus valid.",
            null,
            400
        );
    }

    // ---------------------------------------------
    // 5. Validasi kepemilikan notifikasi
    // ---------------------------------------------

    $cek = $conn->prepare("
        SELECT id
        FROM notifikasi
        WHERE id = ?
          AND (
              user_id IS NULL
              OR user_id = ?
          )
        LIMIT 1
    ");

    $cek->bind_param(
        "ii",
        $idNotifikasi,
        $userId
    );

    $cek->execute();

    $notifikasi = $cek->get_result()->fetch_assoc();

    $cek->close();

    if (!$notifikasi) {
        responseJson(
            false,
            "Notifikasi tidak ditemukan atau bukan milik akun Anda.",
            null,
            404
        );
    }

    // ---------------------------------------------
    // 6. Simpan status sudah dibaca
    // ---------------------------------------------

    $stmt = $conn->prepare("
        INSERT IGNORE INTO notifikasi_dibaca (
            notifikasi_id,
            user_id,
            dibaca_pada
        )
        VALUES (?, ?, NOW())
    ");

    $stmt->bind_param(
        "ii",
        $idNotifikasi,
        $userId
    );

    $stmt->execute();

    $stmt->close();

    // ---------------------------------------------
    // 7. Response berhasil
    // ---------------------------------------------

    responseJson(
        true,
        "Notifikasi berhasil ditandai sudah dibaca.",
        [
            "id_notifikasi" => (string) $idNotifikasi,
            "sudah_dibaca" => true
        ]
    );

} catch (Throwable $e) {

    error_log(
        "Tandai Notifikasi Dibaca Error: " . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan saat memperbarui notifikasi.",
        null,
        500
    );
}
```