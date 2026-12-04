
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

    // ==============================
    // VALIDASI TOKEN
    // ==============================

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

    // ==============================
    // CEK SESI ADMIN
    // ==============================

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
        response(false, "Sesi tidak ditemukan atau sudah berakhir. Silakan login kembali.", null, 401);
    }

    if ((int)$session["role_id"] !== 1) {
        response(false, "Akses ditolak. Fitur ini hanya untuk Admin.", null, 403);
    }

    // ==============================
    // PERBARUI AKTIVITAS SESI
    // ==============================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
    ");

    $updateSession->execute([
        ":session_id" => $session["session_id"]
    ]);

    // ==============================
    // PENCARIAN DUKUH
    // ==============================

    $search = trim($_GET["search"] ?? "");

    $sql = "
        SELECT
            id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            jabatan,
            wilayah,
            alamat,
            status,
            created_at
        FROM users
        WHERE role_id = 3
    ";

    $params = [];

    if ($search !== "") {
        $sql .= "
            AND (
                nama_lengkap LIKE :nama
                OR nik LIKE :nik
                OR nomor_whatsapp LIKE :nomor
                OR wilayah LIKE :wilayah
            )
        ";

        $keyword = "%" . $search . "%";

        $params = [
            ":nama" => $keyword,
            ":nik" => $keyword,
            ":nomor" => $keyword,
            ":wilayah" => $keyword
        ];
    }

    $sql .= " ORDER BY nama_lengkap ASC";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $dukuhList = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // ==============================
    // TOTAL DUKUH
    // ==============================

    $totalStmt = $pdo->query("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 3
    ");

    $totalDukuh = (int)$totalStmt->fetchColumn();

    // ==============================
    // RESPONSE
    // ==============================

    response(true, "Data Dukuh berhasil diambil.", [
        "total" => $totalDukuh,
        "jumlah_ditemukan" => count($dukuhList),
        "dukuh" => $dukuhList
    ]);

} catch (PDOException $e) {
    response(false, "Terjadi kesalahan database: " . $e->getMessage(), null, 500);

} catch (Throwable $e) {
    response(false, "Terjadi kesalahan server: " . $e->getMessage(), null, 500);
}
