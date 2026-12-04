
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

if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    response(false, "Metode request tidak diizinkan.", null, 405);
}

try {

    $database = new Database();
    $connection = $database->getConnection();

    $connection->exec("SET time_zone = '+07:00'");

    $input = json_decode(file_get_contents("php://input"), true);

    if (!is_array($input)) {
        response(false, "Format JSON tidak valid.", null, 400);
    }

    $nik = trim($input["nik"] ?? "");
    $password = $input["password"] ?? "";
    $deviceId = trim($input["device_id"] ?? "");

    if ($nik === "" || $password === "" || $deviceId === "") {
        response(
            false,
            "NIK, password, dan device_id wajib diisi.",
            null,
            400
        );
    }

    $connection->beginTransaction();

    // =====================================================
    // 1. AMBIL DATA AKUN
    // =====================================================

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
        LEFT JOIN roles r ON r.id = u.role_id
        WHERE u.nik = :nik
        LIMIT 1
        FOR UPDATE
    ");

    $stmt->execute([
        ":nik" => $nik
    ]);

    $user = $stmt->fetch(PDO::FETCH_ASSOC);

    // =====================================================
    // 2. VALIDASI NIK DAN PASSWORD
    // =====================================================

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

    // =====================================================
    // 3. VALIDASI STATUS AKUN
    // =====================================================

    if (strtolower(trim($user["status"] ?? "")) !== "aktif") {
        $connection->rollBack();

        response(
            false,
            "Akun tidak aktif. Silakan hubungi admin.",
            null,
            403
        );
    }

    // =====================================================
    // 4. VALIDASI ROLE
    // =====================================================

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

    // =====================================================
    // 5. AMBIL PENGATURAN MASA SESI
    // =====================================================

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

    $masaSesi = ($setting !== false)
        ? (int) $setting
        : 7;

    if ($masaSesi < 1 || $masaSesi > 365) {
        $masaSesi = 7;
    }

    // =====================================================
    // 6. HITUNG BATAS WAKTU SESI
    // =====================================================

    $now = new DateTime(
        "now",
        new DateTimeZone("Asia/Jakarta")
    );

    $inactiveLimit = clone $now;
    $inactiveLimit->modify("-" . $masaSesi . " days");

    $expiresAt = clone $now;
    $expiresAt->modify("+" . $masaSesi . " days");

    $nowString = $now->format("Y-m-d H:i:s");
    $inactiveString = $inactiveLimit->format("Y-m-d H:i:s");
    $expiresString = $expiresAt->format("Y-m-d H:i:s");

    // =====================================================
    // 7. NONAKTIFKAN SESI KEDALUWARSA
    // =====================================================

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

    // =====================================================
    // 8. GANTI SESI LAMA PADA PERANGKAT YANG SAMA
    // =====================================================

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

    // =====================================================
    // 9. HITUNG JUMLAH PERANGKAT AKTIF
    // =====================================================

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

    $jumlahSesi = (int) $stmtCount->fetchColumn();

    // =====================================================
    // 10. BATAS MAKSIMAL DUA PERANGKAT
    // =====================================================

    if ($jumlahSesi >= 2) {
        $connection->rollBack();

        response(
            false,
            "Batas maksimal 2 perangkat sudah tercapai. Logout dari perangkat lain terlebih dahulu.",
            null,
            403
        );
    }

    // =====================================================
    // 11. BUAT TOKEN LOGIN
    // =====================================================

    $token = bin2hex(random_bytes(32));

    $tokenHash = hash("sha256", $token);

    // =====================================================
    // 12. SIMPAN SESI KE DATABASE
    // =====================================================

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

    // =====================================================
    // 13. SELESAIKAN TRANSAKSI
    // =====================================================

    $connection->commit();

    // =====================================================
    // 14. KIRIM RESPONS KE ANDROID
    // =====================================================

    response(true, "Login berhasil.", [
        "user_id" => (string) $user["id"],
        "nik" => $user["nik"],
        "nama_lengkap" => $user["nama_lengkap"],
        "role" => $role,
        "token" => $token,
        "expires_at" => $expiresString,
        "masa_sesi_tidak_aktif" => $masaSesi
    ]);

} catch (PDOException $e) {

    if (
        isset($connection) &&
        $connection->inTransaction()
    ) {
        $connection->rollBack();
    }

    error_log("SI ABSEN LOGIN DATABASE ERROR: " . $e->getMessage());

    response(
        false,
        "Terjadi kesalahan database. Silakan coba kembali.",
        null,
        500
    );

} catch (Throwable $e) {

    if (
        isset($connection) &&
        $connection->inTransaction()
    ) {
        $connection->rollBack();
    }

    error_log("SI ABSEN LOGIN ERROR: " . $e->getMessage());

    response(
        false,
        "Terjadi kesalahan server. Silakan coba kembali.",
        null,
        500
    );
}
