
<?php

// =====================================================
// SI ABSEN - DAFTAR KEGIATAN DUSUN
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

function jsonResponse(
    bool $success,
    string $message,
    array $data = [],
    int $httpCode = 200
): void {
    if (ob_get_length()) {
        ob_clean();
    }

    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// HEADER TOKEN
// =====================================================

function getAuthorizationHeader(): string
{
    if (function_exists("getallheaders")) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower($key) === "authorization") {
                return trim($value);
            }
        }
    }

    return trim($_SERVER["HTTP_AUTHORIZATION"] ?? "");
}

// =====================================================
// METHOD REQUEST
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    jsonResponse(
        false,
        "Metode request tidak diizinkan.",
        [],
        405
    );
}

// =====================================================
// VALIDASI TOKEN
// =====================================================

$authorization = getAuthorizationHeader();

if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
    jsonResponse(
        false,
        "Token autentikasi tidak ditemukan.",
        [],
        401
    );
}

$token = trim($matches[1]);

if ($token === "") {
    jsonResponse(
        false,
        "Token autentikasi tidak valid.",
        [],
        401
    );
}

// =====================================================
// KONEKSI DATABASE
// =====================================================

try {
    require_once __DIR__ . "/config/database.php";

    $database = new Database();
    $db = $database->getConnection();

    if (!$db instanceof PDO) {
        throw new RuntimeException("Koneksi database PDO tidak tersedia.");
    }

    // =================================================
    // VALIDASI SESSION
    // =================================================

    $tokenHash = hash("sha256", $token);

    $querySession = "
        SELECT
            us.user_id,
            u.role_id,
            u.status
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
        LIMIT 1
    ";

    $stmtSession = $db->prepare($querySession);

    $stmtSession->execute([
        ":token_hash" => $tokenHash
    ]);

    $session = $stmtSession->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        jsonResponse(
            false,
            "Sesi login tidak valid atau telah berakhir.",
            [],
            401
        );
    }

    // =================================================
    // VALIDASI ROLE DUKUH
    // =================================================

    if ((int)$session["role_id"] !== 3) {
        jsonResponse(
            false,
            "Akses hanya diberikan kepada akun Dukuh.",
            [],
            403
        );
    }

    if (
        isset($session["status"]) &&
        strtolower((string)$session["status"]) !== "aktif"
    ) {
        jsonResponse(
            false,
            "Akun Dukuh tidak aktif.",
            [],
            403
        );
    }

    // =================================================
    // UPDATE AKTIVITAS SESSION
    // =================================================

    $updateSession = $db->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE token_hash = :token_hash
    ");

    $updateSession->execute([
        ":token_hash" => $tokenHash
    ]);

    // =================================================
    // AMBIL DAFTAR KEGIATAN DUSUN
    // =================================================

    $query = "
        SELECT
            id,
            nama_kegiatan,
            tanggal_kegiatan,
            lokasi,
            latitude,
            longitude,
            deskripsi,
            foto_path,
            status
        FROM kegiatan_dusun
        WHERE user_id = :user_id
        ORDER BY tanggal_kegiatan DESC, id DESC
    ";

    $stmt = $db->prepare($query);

    $stmt->execute([
        ":user_id" => (int)$session["user_id"]
    ]);

    $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // FORMAT DATA UNTUK ANDROID
    // =================================================

    $daftarKegiatan = [];

    foreach ($rows as $row) {
        $daftarKegiatan[] = [
            "id" => (int)$row["id"],
            "nama_kegiatan" => $row["nama_kegiatan"],
            "tanggal_kegiatan" => $row["tanggal_kegiatan"],
            "lokasi" => $row["lokasi"],
            "latitude" => $row["latitude"] !== null
                ? (float)$row["latitude"]
                : null,
            "longitude" => $row["longitude"] !== null
                ? (float)$row["longitude"]
                : null,
            "deskripsi" => $row["deskripsi"] ?? "",
            "foto_path" => $row["foto_path"] ?? "",
            "status" => $row["status"] ?? ""
        ];
    }

    // =================================================
    // RESPONSE SUKSES
    // =================================================

    jsonResponse(
        true,
        count($daftarKegiatan) > 0
            ? "Daftar kegiatan dusun berhasil diambil."
            : "Belum ada kegiatan dusun.",
        [
            "kegiatan" => $daftarKegiatan,
            "jumlah" => count($daftarKegiatan)
        ],
        200
    );

} catch (PDOException $e) {

    error_log(
        "Daftar Kegiatan Dusun PDO Error: " . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan saat mengambil data kegiatan dusun.",
        [],
        500
    );

} catch (Throwable $e) {

    error_log(
        "Daftar Kegiatan Dusun Error: " . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan pada server.",
        [],
        500
    );
}
