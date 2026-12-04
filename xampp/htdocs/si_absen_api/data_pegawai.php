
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

    // Validasi token
    $headers = getallheaders();
    $authorization = $headers["Authorization"]
        ?? $headers["authorization"]
        ?? "";

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        response(false, "Token tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id
        FROM user_sessions us
        JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
    ]);

    $session = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        response(false, "Sesi tidak valid atau sudah berakhir.", null, 401);
    }

    if ((int) $session["role_id"] !== 1) {
        response(false, "Akses hanya untuk Admin.", null, 403);
    }

    // Perbarui aktivitas sesi
    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :id
    ");

    $updateSession->execute([
        ":id" => $session["session_id"]
    ]);

    // Pencarian
    $search = trim($_GET["search"] ?? "");

    $sql = "
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.nomor_whatsapp,
            u.email,
            u.jabatan,
            u.wilayah,
            u.alamat,
            u.status,
            u.created_at
        FROM users u
        WHERE u.role_id = 2
    ";

    $params = [];

    if ($search !== "") {
        $sql .= "
            AND (
                u.nama_lengkap LIKE :nama
                OR u.nik LIKE :nik
                OR u.jabatan LIKE :jabatan
            )
        ";

        $keyword = "%" . $search . "%";

        $params[":nama"] = $keyword;
        $params[":nik"] = $keyword;
        $params[":jabatan"] = $keyword;
    }

    $sql .= " ORDER BY u.nama_lengkap ASC";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $pegawai = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // Total seluruh Pegawai
    $totalStmt = $pdo->prepare("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 2
    ");

    $totalStmt->execute();
    $total = (int) $totalStmt->fetchColumn();

    response(true, "Data Pegawai berhasil diambil.", [
        "total" => $total,
        "jumlah_ditemukan" => count($pegawai),
        "pegawai" => $pegawai
    ]);

} catch (PDOException $e) {
    response(false, "Terjadi kesalahan database: " . $e->getMessage(), null, 500);

} catch (Throwable $e) {
    response(false, "Terjadi kesalahan server: " . $e->getMessage(), null, 500);
}
