
<?php

// =====================================================
// SI ABSEN - LOGOUT
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=UTF-8");

// =====================================================
// RESPONSE JSON
// =====================================================

function response(
    bool $success,
    string $message,
    $data = null,
    int $code = 200
): void {
    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    http_response_code($code);

    echo json_encode(
        [
            "success" => $success,
            "message" => $message,
            "data" => $data
        ],
        JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE
    );

    exit;
}

// =====================================================
// VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    header("Allow: POST");

    response(
        false,
        "Metode request tidak diizinkan.",
        null,
        405
    );
}

// =====================================================
// AMBIL HEADER AUTHORIZATION
// =====================================================

function getAuthorizationHeader(): string
{
    if (function_exists("getallheaders")) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower((string)$key) === "authorization") {
                return trim((string)$value);
            }
        }
    }

    return trim(
        (string)(
            $_SERVER["HTTP_AUTHORIZATION"]
            ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
            ?? ""
        )
    );
}

// =====================================================
// VALIDASI TOKEN BEARER
// =====================================================

$authorization = getAuthorizationHeader();

if (
    !preg_match(
        '/^Bearer\s+(\S+)$/i',
        $authorization,
        $matches
    )
) {
    response(
        false,
        "Token sesi tidak ditemukan.",
        null,
        401
    );
}

$token = trim($matches[1]);

if ($token === "") {
    response(
        false,
        "Token sesi tidak valid.",
        null,
        401
    );
}

// =====================================================
// KONEKSI DATABASE
// =====================================================

require_once __DIR__ . "/config/database.php";

try {

    $database = new Database();
    $conn = $database->getConnection();

    $conn->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    // =================================================
    // HASH TOKEN
    // =================================================

    $tokenHash = hash("sha256", $token);

    // =================================================
    // CABUT SESI AKTIF
    // =================================================

    $now = date("Y-m-d H:i:s");

    $stmt = $conn->prepare("
        UPDATE user_sessions
        SET revoked_at = :revoked_at
        WHERE token_hash = :token_hash
          AND revoked_at IS NULL
    ");

    $stmt->execute([
        ":revoked_at" => $now,
        ":token_hash" => $tokenHash
    ]);

    // =================================================
    // RESPONSE LOGOUT
    // =================================================

    if ($stmt->rowCount() > 0) {
        response(
            true,
            "Logout berhasil. Token sesi telah dicabut.",
            [
                "revoked" => true
            ]
        );
    }

    response(
        true,
        "Sesi sudah tidak aktif.",
        [
            "revoked" => true
        ]
    );

} catch (PDOException $e) {

    error_log(
        "SI ABSEN LOGOUT DATABASE ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database saat logout.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "SI ABSEN LOGOUT SERVER ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
