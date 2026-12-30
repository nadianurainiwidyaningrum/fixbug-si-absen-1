
<?php

// =====================================================
// SI ABSEN - LOGIN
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
// KONEKSI DATABASE TERPUSAT
// =====================================================

require_once __DIR__ . "/config/database.php";

$connection = null;

try {

    $database = new Database();
    $connection = $database->getConnection();

    $connection->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    $connection->exec("SET time_zone = '+07:00'");

    // =================================================
    // 1. AMBIL INPUT JSON
    // =================================================

    $rawInput = file_get_contents("php://input");

    $input = json_decode($rawInput, true);

    if (
        !is_array($input) ||
        json_last_error() !== JSON_ERROR_NONE
    ) {
        response(
            false,
            "Format JSON tidak valid.",
            null,
            400
        );
    }

    $nik = trim((string)($input["nik"] ?? ""));
    $password = $input["password"] ?? "";
    $deviceId = trim((string)($input["device_id"] ?? ""));

    if (
        $nik === "" ||
        !is_string($password) ||
        $password === "" ||
        $deviceId === ""
    ) {
        response(
            false,
            "NIK, password, dan device_id wajib diisi.",
            null,
            400
        );
    }

    // =================================================
    // 2. MULAI TRANSAKSI
    // =================================================

    $connection->beginTransaction();

    // =================================================
    // 3. AMBIL DATA AKUN
    // Kunci baris user untuk mencegah login bersamaan
    // melewati batas maksimal perangkat.
    // =================================================

    $stmt = $connection->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.password_hash,
            u.status,
            u.role_id,
            r.nama_role AS role
        FROM users u
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE u.nik = :nik
        LIMIT 1
        FOR UPDATE
    ");

    $stmt->execute([
        ":nik" => $nik
    ]);

    $user = $stmt->fetch(PDO::FETCH_ASSOC);

    // =================================================
    // 4. VALIDASI NIK DAN PASSWORD
    // =================================================

    if (
        !$user ||
        empty($user["password_hash"]) ||
        !password_verify($password, $user["password_hash"])
    ) {
        $connection->rollBack();

        response(
            false,
            "NIK atau password salah.",
            null,
            401
        );
    }

    // =================================================
    // 5. VALIDASI STATUS AKUN
    // =================================================

    if (
        strtolower(trim($user["status"] ?? "")) !== "aktif"
    ) {
        $connection->rollBack();

        response(
            false,
            "Akun tidak aktif. Silakan hubungi admin.",
            null,
            403
        );
    }

    // =================================================
    // 6. VALIDASI ROLE
    // =================================================

    $role = strtolower(trim($user["role"] ?? ""));

    $allowedRoles = [
        "admin",
        "pegawai",
        "dukuh"
    ];

    if (!in_array($role, $allowedRoles, true)) {
        $connection->rollBack();

        response(
            false,
            "Role akun tidak valid. Silakan hubungi admin.",
            null,
            403
        );
    }

    // =================================================
    // 7. AMBIL PENGATURAN MASA SESI
    // =================================================

    $stmtSetting = $connection->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmtSetting->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $setting = $stmtSetting->fetchColumn();

    $masaSesi = 7;

    if (
        $setting !== false &&
        is_numeric($setting) &&
        (int)$setting >= 1 &&
        (int)$setting <= 365
    ) {
        $masaSesi = (int)$setting;
    }

    // =================================================
    // 8. HITUNG BATAS WAKTU SESI
    // =================================================

    $now = new DateTime(
        "now",
        new DateTimeZone("Asia/Jakarta")
    );

    $inactiveLimit = clone $now;
    $inactiveLimit->modify("-{$masaSesi} days");

    $expiresAt = clone $now;
    $expiresAt->modify("+{$masaSesi} days");

    $nowString = $now->format("Y-m-d H:i:s");

    $inactiveString = $inactiveLimit->format("Y-m-d H:i:s");

    $expiresString = $expiresAt->format("Y-m-d H:i:s");

    // =================================================
    // 9. NONAKTIFKAN SESI KEDALUWARSA
    // =================================================

    $stmtClean = $connection->prepare("
        UPDATE user_sessions
        SET revoked_at = :revoked_at
        WHERE user_id = :user_id
          AND revoked_at IS NULL
          AND (
              expires_at <= :now_exp
              OR last_activity_at IS NULL
              OR last_activity_at <= :inactive_limit
          )
    ");

    $stmtClean->execute([
        ":revoked_at" => $nowString,
        ":user_id" => $user["id"],
        ":now_exp" => $nowString,
        ":inactive_limit" => $inactiveString
    ]);

    // =================================================
    // 10. GANTI SESI LAMA PADA PERANGKAT YANG SAMA
    // =================================================

    $stmtSameDevice = $connection->prepare("
        UPDATE user_sessions
        SET revoked_at = :revoked_at
        WHERE user_id = :user_id
          AND device_id = :device_id
          AND revoked_at IS NULL
    ");

    $stmtSameDevice->execute([
        ":revoked_at" => $nowString,
        ":user_id" => $user["id"],
        ":device_id" => $deviceId
    ]);

    // =================================================
    // 11. HITUNG PERANGKAT AKTIF
    // =================================================

    $stmtCount = $connection->prepare("
        SELECT COUNT(*)
        FROM user_sessions
        WHERE user_id = :user_id
          AND revoked_at IS NULL
          AND expires_at > :now
          AND last_activity_at > :inactive_limit
    ");

    $stmtCount->execute([
        ":user_id" => $user["id"],
        ":now" => $nowString,
        ":inactive_limit" => $inactiveString
    ]);

    $jumlahSesi = (int)$stmtCount->fetchColumn();

    // =================================================
    // 12. BATAS MAKSIMAL DUA PERANGKAT
    // =================================================

    if ($jumlahSesi >= 2) {
        $connection->rollBack();

        response(
            false,
            "Batas maksimal 2 perangkat sudah tercapai. Logout dari perangkat lain terlebih dahulu.",
            null,
            403
        );
    }

    // =================================================
    // 13. BUAT TOKEN LOGIN
    // =================================================

    $token = bin2hex(random_bytes(32));

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 14. SIMPAN SESI
    // =================================================

    $stmtInsert = $connection->prepare("
        INSERT INTO user_sessions (
            user_id,
            token_hash,
            device_id,
            created_at,
            last_activity_at,
            expires_at,
            revoked_at
        ) VALUES (
            :user_id,
            :token_hash,
            :device_id,
            :created_at,
            :last_activity_at,
            :expires_at,
            NULL
        )
    ");

    $stmtInsert->execute([
        ":user_id" => $user["id"],
        ":token_hash" => $tokenHash,
        ":device_id" => $deviceId,
        ":created_at" => $nowString,
        ":last_activity_at" => $nowString,
        ":expires_at" => $expiresString
    ]);

    // =================================================
    // 15. SELESAIKAN TRANSAKSI
    // =================================================

    $connection->commit();

    // =================================================
    // 16. RESPONSE KE ANDROID
    // =================================================

    response(
        true,
        "Login berhasil.",
        [
            "user_id" => (string)$user["id"],
            "nik" => $user["nik"],
            "nama_lengkap" => $user["nama_lengkap"],
            "role" => $role,
            "token" => $token,
            "expires_at" => $expiresString,
            "masa_sesi_tidak_aktif" => $masaSesi
        ]
    );

} catch (PDOException $e) {

    if (
        $connection instanceof PDO &&
        $connection->inTransaction()
    ) {
        $connection->rollBack();
    }

    error_log(
        "SI ABSEN LOGIN DATABASE ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database. Silakan coba kembali.",
        null,
        500
    );

} catch (Throwable $e) {

    if (
        $connection instanceof PDO &&
        $connection->inTransaction()
    ) {
        $connection->rollBack();
    }

    error_log(
        "SI ABSEN LOGIN SERVER ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server. Silakan coba kembali.",
        null,
        500
    );
}
