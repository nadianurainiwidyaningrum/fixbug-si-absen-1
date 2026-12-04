
<?php

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

require_once __DIR__ . "/config/database.php";

function response($success, $message, $data = null, $code = 200)
{
    http_response_code($code);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

try {
    $database = new Database();
    $pdo = $database->getConnection();

    // =====================================
    // VALIDASI TOKEN
    // =====================================

    $headers = getallheaders();
    $authorization = "";

    foreach ($headers as $key => $value) {
        if (strtolower($key) === "authorization") {
            $authorization = $value;
            break;
        }
    }

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        response(false, "Token tidak ditemukan. Silakan login kembali.", null, 401);
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    // =====================================
    // VALIDASI SESI ADMIN
    // =====================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nama_lengkap,
            u.role_id,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        INNER JOIN roles r ON r.id = u.role_id
        WHERE us.token_hash = :token_hash
          AND us.expires_at > NOW()
          AND us.revoked_at IS NULL
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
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
        response(false, "Akses ditolak. Fitur ini hanya untuk Admin.", null, 403);
    }

    // =====================================
    // PERBARUI AKTIVITAS SESI
    // =====================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
    ");

    $updateSession->execute([
        ":session_id" => $session["session_id"]
    ]);

    // =====================================
    // VALIDASI FILTER
    // =====================================

    $limit = filter_var(
        $_GET["limit"] ?? 100,
        FILTER_VALIDATE_INT
    );

    if ($limit === false || $limit < 1 || $limit > 500) {
        response(
            false,
            "Limit tidak valid. Gunakan angka 1 sampai 500.",
            null,
            400
        );
    }

    $userId = null;

    if (isset($_GET["user_id"]) && $_GET["user_id"] !== "") {
        $userId = filter_var(
            $_GET["user_id"],
            FILTER_VALIDATE_INT
        );

        if ($userId === false || $userId <= 0) {
            response(false, "ID pengguna tidak valid.", null, 400);
        }
    }

    // =====================================
    // AMBIL DATA LOG AKTIVITAS
    // =====================================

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
        LEFT JOIN users u ON u.id = la.user_id
        LEFT JOIN roles r ON r.id = u.role_id
        $whereSql
        ORDER BY
            la.created_at DESC,
            la.id DESC
        LIMIT :limit
    ";

    $stmt = $pdo->prepare($sql);

    foreach ($params as $key => $value) {
        $stmt->bindValue($key, $value, PDO::PARAM_INT);
    }

    $stmt->bindValue(":limit", $limit, PDO::PARAM_INT);

    $stmt->execute();

    $logs = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =====================================
    // RESPONSE
    // =====================================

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
    response(
        false,
        "Terjadi kesalahan database: " . $e->getMessage(),
        null,
        500
    );

} catch (Throwable $e) {
    response(
        false,
        "Terjadi kesalahan server: " . $e->getMessage(),
        null,
        500
    );
}
