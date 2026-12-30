
<?php

// =====================================================
// SI ABSEN - DAFTAR PEGAWAI ADMIN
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

function response($success, $message, $data = null, $code = 200)
{
    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    http_response_code($code);

    header("Content-Type: application/json; charset=UTF-8");

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

// =====================================================
// AMBIL BEARER TOKEN
// =====================================================

function getBearerToken()
{
    $headers = function_exists("getallheaders")
        ? getallheaders()
        : [];

    $authorization = "";

    foreach ($headers as $key => $value) {
        if (strtolower($key) === "authorization") {
            $authorization = $value;
            break;
        }
    }

    if (
        $authorization === "" &&
        isset($_SERVER["HTTP_AUTHORIZATION"])
    ) {
        $authorization = $_SERVER["HTTP_AUTHORIZATION"];
    }

    if (
        $authorization === "" &&
        isset($_SERVER["REDIRECT_HTTP_AUTHORIZATION"])
    ) {
        $authorization = $_SERVER["REDIRECT_HTTP_AUTHORIZATION"];
    }

    if (
        !preg_match(
            '/^Bearer\s+(.+)$/i',
            trim($authorization),
            $matches
        )
    ) {
        return null;
    }

    $token = trim($matches[1]);

    return $token !== "" ? $token : null;
}

// =====================================================
// PROSES UTAMA
// =====================================================

try {

    // -------------------------------------------------
    // 1. VALIDASI METODE REQUEST
    // -------------------------------------------------

    if ($_SERVER["REQUEST_METHOD"] !== "GET") {
        response(
            false,
            "Metode request tidak diizinkan.",
            null,
            405
        );
    }

    // -------------------------------------------------
    // 2. LOAD DATABASE
    // -------------------------------------------------

    require_once __DIR__ . "/config/database.php";

    if (!class_exists("Database")) {
        throw new RuntimeException(
            "Class Database tidak ditemukan."
        );
    }

    $database = new Database();
    $pdo = $database->getConnection();

    if (!$pdo instanceof PDO) {
        throw new RuntimeException(
            "Koneksi database tidak tersedia."
        );
    }

    $pdo->setAttribute(
        PDO::ATTR_ERRMODE,
        PDO::ERRMODE_EXCEPTION
    );

    $pdo->setAttribute(
        PDO::ATTR_DEFAULT_FETCH_MODE,
        PDO::FETCH_ASSOC
    );

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    // -------------------------------------------------
    // 3. AMBIL PENGATURAN MASA SESI
    // -------------------------------------------------

    $inactiveDays = 7;

    $settingStmt = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $settingStmt->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $settingValue = $settingStmt->fetchColumn();

    if (
        $settingValue !== false &&
        is_numeric($settingValue) &&
        (int) $settingValue >= 1 &&
        (int) $settingValue <= 365
    ) {
        $inactiveDays = (int) $settingValue;
    }

    $now = date("Y-m-d H:i:s");

    $inactiveLimit = date(
        "Y-m-d H:i:s",
        strtotime("-" . $inactiveDays . " days")
    );

    $newExpiresAt = date(
        "Y-m-d H:i:s",
        strtotime("+" . $inactiveDays . " days")
    );

    // -------------------------------------------------
    // 4. VALIDASI TOKEN
    // -------------------------------------------------

    $token = getBearerToken();

    if (!$token) {
        response(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // -------------------------------------------------
    // 5. VALIDASI SESI ADMIN
    // -------------------------------------------------

    $sessionStmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            us.last_activity_at,
            us.expires_at,
            u.role_id,
            u.status
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :inactive_limit
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $sessionStmt->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":inactive_limit" => $inactiveLimit
    ]);

    $session = $sessionStmt->fetch();

    if (!$session) {
        response(
            false,
            "Sesi tidak valid atau sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    // -------------------------------------------------
    // 6. VALIDASI ROLE ADMIN
    // -------------------------------------------------

    if ((int) $session["role_id"] !== 1) {
        response(
            false,
            "Akses hanya untuk Admin.",
            null,
            403
        );
    }

    // -------------------------------------------------
    // 7. PERBARUI AKTIVITAS SESI
    // -------------------------------------------------

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity_at,
            expires_at = :expires_at
        WHERE id = :session_id
          AND revoked_at IS NULL
          AND expires_at > :current_time
          AND last_activity_at > :inactive_limit
    ");

    $updateSession->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $newExpiresAt,
        ":session_id" => $session["session_id"],
        ":current_time" => $now,
        ":inactive_limit" => $inactiveLimit
    ]);

    // -------------------------------------------------
    // 8. VALIDASI PENCARIAN
    // -------------------------------------------------

    $search = trim((string) ($_GET["search"] ?? ""));

    if (strlen($search) > 100) {
        response(
            false,
            "Kata pencarian terlalu panjang.",
            null,
            400
        );
    }

    // -------------------------------------------------
    // 9. AMBIL DAFTAR PEGAWAI
    // -------------------------------------------------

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

        $params = [
            ":nama" => $keyword,
            ":nik" => $keyword,
            ":jabatan" => $keyword
        ];
    }

    $sql .= "
        ORDER BY u.nama_lengkap ASC
    ";

    $pegawaiStmt = $pdo->prepare($sql);
    $pegawaiStmt->execute($params);

    $pegawai = $pegawaiStmt->fetchAll();

    // -------------------------------------------------
    // 10. HITUNG TOTAL PEGAWAI
    // -------------------------------------------------

    $totalStmt = $pdo->prepare("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 2
    ");

    $totalStmt->execute();

    $total = (int) $totalStmt->fetchColumn();

    // -------------------------------------------------
    // 11. RESPONSE BERHASIL
    // -------------------------------------------------

    response(
        true,
        "Data Pegawai berhasil diambil.",
        [
            "total" => $total,
            "jumlah_ditemukan" => count($pegawai),
            "pegawai" => $pegawai
        ]
    );
} catch (PDOException $e) {

    error_log(
        "[DAFTAR PEGAWAI][DATABASE] " .
        $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan saat mengambil data Pegawai.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log("[DAFTAR PEGAWAI][SERVER] " .
        $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}