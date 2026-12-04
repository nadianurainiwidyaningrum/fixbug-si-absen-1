
<?php

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

require_once __DIR__ . "/config/database.php";

// =====================================================
// RESPONSE JSON
// =====================================================

function response($success, $message, $data = null, $code = 200)
{
    http_response_code($code);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ]);

    exit;
}

// =====================================================
// VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    response(false, "Method tidak diizinkan.", null, 405);
}

// =====================================================
// AMBIL TOKEN BEARER
// =====================================================

$headers = function_exists("getallheaders") ? getallheaders() : [];

$authorization = $headers["Authorization"]
    ?? $headers["authorization"]
    ?? $_SERVER["HTTP_AUTHORIZATION"]
    ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
    ?? "";

if (!preg_match('/Bearer\s+(\S+)/i', $authorization, $matches)) {
    response(false, "Token sesi tidak ditemukan.", null, 401);
}

$token = trim($matches[1]);

if ($token === "") {
    response(false, "Token sesi tidak valid.", null, 401);
}

// =====================================================
// CABUT SESI
// =====================================================

try {
    $database = new Database();
    $conn = $database->getConnection();

    $tokenHash = hash("sha256", $token);

    $stmt = $conn->prepare("
        UPDATE user_sessions
        SET revoked_at = NOW()
        WHERE token_hash = :token_hash
          AND revoked_at IS NULL
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
    ]);

    response(true, "Logout berhasil. Token sesi telah dicabut.", [
        "revoked" => true
    ]);

} catch (PDOException $e) {
    response(false, "Terjadi kesalahan saat logout.", null, 500);
}
