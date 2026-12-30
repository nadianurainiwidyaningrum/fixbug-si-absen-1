```php
<?php

// =====================================================
// SI ABSEN - UPDATE PROFIL PEGAWAI
// =====================================================

ob_start();

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

require_once __DIR__ . "/config/database.php";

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
// AMBIL AUTHORIZATION HEADER
// =====================================================

function getAuthorizationHeader()
{
    $headers = function_exists("getallheaders")
        ? getallheaders()
        : [];

    foreach ($headers as $key => $value) {
        if (strtolower($key) === "authorization") {
            return $value;
        }
    }

    return $_SERVER["HTTP_AUTHORIZATION"]
        ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
        ?? "";
}

// =====================================================
// PANJANG STRING
// =====================================================

function panjangTeks($value)
{
    return function_exists("mb_strlen")
        ? mb_strlen($value, "UTF-8")
        : strlen($value);
}

// =====================================================
// PROSES UTAMA
// =====================================================

$pdo = null;

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    if ($_SERVER["REQUEST_METHOD"] !== "POST") {
        responseJson(
            false,
            "Method tidak diizinkan.",
            null,
            405
        );
    }

    // =================================================
    // 2. KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    // =================================================
    // 3. VALIDASI TOKEN
    // =================================================

    $authorization = getAuthorizationHeader();

    if (!preg_match('/^Bearer\s+(\S+)$/i', trim($authorization), $matches)) {
        responseJson(
            false,
            "Token autentikasi tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        responseJson(
            false,
            "Token tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 4. AMBIL PENGATURAN MASA SESI
    // =================================================

    $stmtSetting = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmtSetting->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $setting = $stmtSetting->fetch(PDO::FETCH_ASSOC);

    $masaSesi = (int) ($setting["nilai"] ?? 7);

    if ($masaSesi < 1 || $masaSesi > 365) {
        $masaSesi = 7;
    }

    // =================================================
    // 5. VALIDASI SESI PENGGUNA
    // =================================================

    $stmtSession = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND us.last_activity_at >= DATE_SUB(
              NOW(),
              INTERVAL :masa_sesi DAY
          )
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmtSession->bindValue(":token_hash", $tokenHash);
    $stmtSession->bindValue(":masa_sesi", $masaSesi, PDO::PARAM_INT);

    $stmtSession->execute();

    $session = $stmtSession->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    $userId = (int) $session["user_id"];
    $sessionId = (int) $session["session_id"];

    // =================================================
    // 6. BACA INPUT JSON
    // =================================================

    $rawInput = file_get_contents("php://input");
    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        responseJson(
            false,
            "Format data tidak valid.",
            null,
            400
        );
    }

    // Pastikan input berupa string
    foreach (["nama_lengkap", "nomor_whatsapp", "email"] as $field) {
        if (
            isset($input[$field]) &&
            !is_string($input[$field])
        ) {
            responseJson(
                false,
                "Format data profil tidak valid.",
                null,
                400
            );
        }
    }

    $namaLengkap = trim($input["nama_lengkap"] ?? "");
    $nomorWhatsapp = trim($input["nomor_whatsapp"] ?? "");
    $email = trim($input["email"] ?? "");

    // =================================================
    // 7. VALIDASI NAMA LENGKAP
    // =================================================

    if ($namaLengkap === "") {
        responseJson(
            false,
            "Nama lengkap wajib diisi.",
            null,
            422
        );
    }

    if (panjangTeks($namaLengkap) > 120) {
        responseJson(
            false,
            "Nama lengkap maksimal 120 karakter.",
            null,
            422
        );
    }

    // =================================================
    // 8. VALIDASI NOMOR WHATSAPP
    // =================================================

    if ($nomorWhatsapp !== "") {

        if (panjangTeks($nomorWhatsapp) > 20) {
            responseJson(
                false,
                "Nomor WhatsApp maksimal 20 karakter.",
                null,
                422
            );
        }

        if (!preg_match('/^[0-9+\-\s().]+$/', $nomorWhatsapp)) {
            responseJson(
                false,
                "Format nomor WhatsApp tidak valid.",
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

    // =================================================
    // 9. VALIDASI EMAIL
    // =================================================

    if ($email !== "") {

        if (panjangTeks($email) > 150) {
            responseJson(
                false,
                "Email maksimal 150 karakter.",
                null,
                422
            );
        }

        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            responseJson(
                false,
                "Format email tidak valid.",
                null,
                422
            );
        }
    }

    // =================================================
    // 10. UPDATE PROFIL DAN SESI
    // =================================================

    $emailValue = $email === "" ? null : $email;

    $nomorWhatsappValue = $nomorWhatsapp === ""
        ? null
        : $nomorWhatsapp;

    $pdo->beginTransaction();

    // Update profil
    $stmtUpdate = $pdo->prepare("
        UPDATE users
        SET
            nama_lengkap = :nama_lengkap,
            nomor_whatsapp = :nomor_whatsapp,
            email = :email,
            updated_at = NOW()
        WHERE id = :user_id
          AND status = 'aktif'
    ");

    $stmtUpdate->execute([
        ":nama_lengkap" => $namaLengkap,
        ":nomor_whatsapp" => $nomorWhatsappValue,
        ":email" => $emailValue,
        ":user_id" => $userId
    ]);

    // Perbarui sesi
    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(
                NOW(),
                INTERVAL :masa_sesi DAY
            )
        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
    ");

    $updateSession->bindValue(":masa_sesi", $masaSesi, PDO::PARAM_INT);
    $updateSession->bindValue(":session_id", $sessionId, PDO::PARAM_INT);
    $updateSession->bindValue(":token_hash", $tokenHash);

    $updateSession->execute();

    // =================================================
    // 11. AMBIL PROFIL TERBARU
    // =================================================

    $stmtProfile = $pdo->prepare("
        SELECT
            nik,
            nama_lengkap,
            nomor_whatsapp,
            email
        FROM users
        WHERE id = :user_id
          AND status = 'aktif'
        LIMIT 1
    ");

    $stmtProfile->execute([
        ":user_id" => $userId
    ]);

    $profil = $stmtProfile->fetch(PDO::FETCH_ASSOC);

    if (!$profil) {
        throw new RuntimeException("Profil pengguna tidak ditemukan setelah update.");
    }

    $pdo->commit();

    // =================================================
    // 12. RESPONSE BERHASIL
    // =================================================

    responseJson(
        true,
        "Profil berhasil diperbarui.",
        [
            "nik" => $profil["nik"] ?? "",
            "nama_lengkap" => $profil["nama_lengkap"] ?? "",
            "nomor_whatsapp" => $profil["nomor_whatsapp"] ?? "",
            "email" => $profil["email"] ?? ""
        ]
    );

} catch (PDOException $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log(
        "Update Profil Pengguna - Database Error: " . $e->getMessage()
    );

    responseJson(
        false,
        "Gagal menyimpan perubahan profil ke database.",
        null,
        500
    );

} catch (Throwable $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log(
        "Update Profil Pengguna - Server Error: " . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
```