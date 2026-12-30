
<?php

// =====================================================
// SI ABSEN - LOG AKTIVITAS ADMIN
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

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

// =====================================================
// HEADER AUTHORIZATION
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
// 1. VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    header("Allow: GET");

    response(
        false,
        "Metode request tidak diizinkan.",
        null,
        405
    );
}

// =====================================================
// 2. KONEKSI DATABASE TERPUSAT
// =====================================================

require_once __DIR__ . "/config/database.php";

try {
    $database = new Database();
    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

} catch (Throwable $e) {

    error_log(
        "Log Aktivitas Admin - Koneksi database: "
        . $e->getMessage()
    );

    response(
        false,
        "Koneksi database gagal.",
        null,
        500
    );
}

try {

    // =================================================
    // 3. AMBIL PENGATURAN MASA SESI
    // =================================================

    $masaSesi = 7;

    $stmtPengaturan = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmtPengaturan->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $nilaiMasaSesi = $stmtPengaturan->fetchColumn();

    if (
        $nilaiMasaSesi !== false &&
        is_numeric($nilaiMasaSesi) &&
        (int)$nilaiMasaSesi >= 1 &&
        (int)$nilaiMasaSesi <= 365
    ) {
        $masaSesi = (int)$nilaiMasaSesi;
    }

    $now = date("Y-m-d H:i:s");

    $batasAktivitas = date(
        "Y-m-d H:i:s",
        strtotime("-{$masaSesi} days")
    );

    $masaBerlakuBaru = date(
        "Y-m-d H:i:s",
        strtotime("+{$masaSesi} days")
    );

    // =================================================
    // 4. VALIDASI TOKEN
    // =================================================

    $authorization = getAuthorizationHeader();

    if (
        !preg_match(
            '/^Bearer\s+(.+)$/i',
            $authorization,
            $matches
        )
    ) {
        response(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        response(
            false,
            "Token tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 5. VALIDASI SESI ADMIN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nama_lengkap,
            u.role_id,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE us.token_hash = :token_hash
          AND us.expires_at > :now
          AND us.last_activity_at > :batas_aktivitas
          AND us.revoked_at IS NULL
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $session = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        response(
            false,
            "Sesi tidak ditemukan atau sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    if ((int)$session["role_id"] !== 1) {
        response(
            false,
            "Akses ditolak. Fitur ini hanya untuk Admin.",
            null,
            403
        );
    }

    // =================================================
    // 6. VALIDASI LIMIT
    // =================================================

    $limit = filter_var(
        $_GET["limit"] ?? 100,
        FILTER_VALIDATE_INT
    );

    if (
        $limit === false ||
        $limit === null ||
        $limit < 1 ||
        $limit > 500
    ) {
        response(
            false,
            "Limit tidak valid. Gunakan angka 1 sampai 500.",
            null,
            400
        );
    }

    // =================================================
    // 7. VALIDASI USER ID
    // =================================================

    $userId = null;

    if (
        isset($_GET["user_id"]) &&
        $_GET["user_id"] !== ""
    ) {
        $userId = filter_var(
            $_GET["user_id"],
            FILTER_VALIDATE_INT
        );

        if ($userId === false || $userId <= 0) {
            response(
                false,
                "ID pengguna tidak valid.",
                null,
                400
            );
        }
    }

    // =================================================
    // 8. SUSUN FILTER LOG AKTIVITAS
    // =================================================

    $where = [];
    $params = [];

    if ($userId !== null) {
        $where[] = "la.user_id = :user_id";

        $params[":user_id"] = $userId;
    }

    $whereSql = "";

    if (!empty($where)) {
        $whereSql = "WHERE " . implode(" AND ", $where);
    }

    // =================================================
    // 9. AMBIL LOG AKTIVITAS
    // =================================================

    $sql = "
        SELECT
            la.id,
            la.user_id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.role_id,
            r.nama_role,
            la.aktivitas,
            la.detail,
            la.alamat_ip,
            la.created_at
        FROM log_aktivitas la
        LEFT JOIN users u
            ON u.id = la.user_id
        LEFT JOIN roles r
            ON r.id = u.role_id
        $whereSql
        ORDER BY
            la.created_at DESC,
            la.id DESC
        LIMIT :limit
    ";

    $stmt = $pdo->prepare($sql);

    foreach ($params as $key => $value) {
        $stmt->bindValue(
            $key,
            $value,
            PDO::PARAM_INT
        );
    }

    $stmt->bindValue(
        ":limit",
        $limit,
        PDO::PARAM_INT
    );

    $stmt->execute();

    $logs = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // 10. PERBARUI AKTIVITAS SESI
    // =================================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity_at,
            expires_at = :expires_at
        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > :now
          AND last_activity_at > :batas_aktivitas
    ");

    $updateSession->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $masaBerlakuBaru,
        ":session_id" => (int)$session["session_id"],
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 11. RESPONSE
    // =================================================

    response(
        true,
        "Data log aktivitas berhasil diambil.",
        [
            "total_data" => count($logs),

            "limit" => $limit,

            "filter" => [
                "user_id" => $userId
            ],

            "log_aktivitas" => $logs
        ]
    );

} catch (PDOException $e) {

    error_log(
        "Log Aktivitas Admin - Database error: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database saat mengambil log aktivitas.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "Log Aktivitas Admin - Server error: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
