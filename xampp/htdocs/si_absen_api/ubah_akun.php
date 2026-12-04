
<?php

// =====================================================
// SI ABSEN - UBAH NAMA LENGKAP, NIK, DAN PASSWORD
// Role: Admin, Pegawai, Dukuh
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=UTF-8");

function response($success, $message, $data = null, $code = 200)
{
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

try {

    require_once __DIR__ . "/config/database.php";

    // =================================================
    // KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    if (!$pdo) {
        response(false, "Koneksi database gagal.", null, 500);
    }

    // =================================================
    // AMBIL TOKEN
    // =================================================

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
        empty($authorization) &&
        isset($_SERVER["HTTP_AUTHORIZATION"])
    ) {
        $authorization = $_SERVER["HTTP_AUTHORIZATION"];
    }

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        response(false, "Token tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    // =================================================
    // VALIDASI SESI
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nik,
            u.nama_lengkap,
            u.password_hash,
            u.role_id
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.expires_at > NOW()
          AND us.revoked_at IS NULL
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
    ]);

    $loginUser = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$loginUser) {
        response(
            false,
            "Sesi tidak valid atau sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    $loginUserId = (int)$loginUser["user_id"];
    $loginRoleId = (int)$loginUser["role_id"];

    // =================================================
    // BACA REQUEST JSON
    // =================================================

    $input = json_decode(file_get_contents("php://input"), true);

    if (!is_array($input)) {
        response(false, "Format data tidak valid.", null, 400);
    }

    $targetUserId = isset($input["target_user_id"])
        ? (int)$input["target_user_id"]
        : $loginUserId;

    $namaBaru = isset($input["nama_lengkap_baru"])
        ? trim((string)$input["nama_lengkap_baru"])
        : "";

    $nikBaru = isset($input["nik_baru"])
        ? trim((string)$input["nik_baru"])
        : "";

    $passwordLama = isset($input["password_lama"])
        ? (string)$input["password_lama"]
        : "";

    $passwordBaru = isset($input["password_baru"])
        ? (string)$input["password_baru"]
        : "";

    $ubahNama = $namaBaru !== "";
    $ubahNik = $nikBaru !== "";
    $ubahPassword = $passwordBaru !== "";

    if ($targetUserId <= 0) {
        response(false, "ID pengguna tidak valid.", null, 400);
    }

    if (!$ubahNama && !$ubahNik && !$ubahPassword) {
        response(
            false,
            "Tidak ada data yang akan diubah.",
            null,
            400
        );
    }

    // =================================================
    // CEK HAK AKSES
    // =================================================

    $isAdmin = ($loginRoleId === 1);
    $isSelf = ($targetUserId === $loginUserId);

    if (!$isAdmin && !$isSelf) {
        response(
            false,
            "Akses ditolak. Anda hanya dapat mengubah akun sendiri.",
            null,
            403
        );
    }

    // =================================================
    // AMBIL AKUN TARGET
    // =================================================

    $targetStmt = $pdo->prepare("
        SELECT
            id,
            nik,
            nama_lengkap,
            password_hash,
            role_id,
            status
        FROM users
        WHERE id = :id
        LIMIT 1
    ");

    $targetStmt->execute([
        ":id" => $targetUserId
    ]);

    $targetUser = $targetStmt->fetch(PDO::FETCH_ASSOC);

    if (!$targetUser) {
        response(false, "Akun pengguna tidak ditemukan.", null, 404);
    }

    $targetRoleId = (int)$targetUser["role_id"];

    // Admin hanya boleh mengubah akun sendiri,
    // Pegawai, atau Dukuh.

    if (
        $isAdmin &&
        !$isSelf &&
        !in_array($targetRoleId, [2, 3], true)
    ) {
        response(
            false,
            "Admin hanya dapat mengubah akun Pegawai dan Dukuh lain.",
            null,
            403
        );
    }

    if ($targetUser["status"] !== "aktif") {
        response(
            false,
            "Akun pengguna tidak aktif.",
            null,
            400
        );
    }

    // =================================================
    // VALIDASI NAMA LENGKAP
    // =================================================

    if ($ubahNama) {

        if (strlen($namaBaru) > 150) {
            response(
                false,
                "Nama lengkap maksimal 150 karakter.",
                null,
                400
            );
        }

        if (mb_strlen($namaBaru, "UTF-8") < 3) {
            response(
                false,
                "Nama lengkap minimal 3 karakter.",
                null,
                400
            );
        }
    }

    // =================================================
    // VALIDASI NIK
    // =================================================

    if ($ubahNik) {

        if (strlen($nikBaru) > 30) {
            response(false, "NIK terlalu panjang.", null, 400);
        }

        if (!preg_match('/^[0-9]+$/', $nikBaru)) {
            response(
                false,
                "NIK hanya boleh berisi angka.",
                null,
                400
            );
        }

        $cekNik = $pdo->prepare("
            SELECT id
            FROM users
            WHERE nik = :nik
              AND id <> :id
            LIMIT 1
        ");

        $cekNik->execute([
            ":nik" => $nikBaru,
            ":id" => $targetUserId
        ]);

        if ($cekNik->fetch(PDO::FETCH_ASSOC)) {
            response(
                false,
                "NIK sudah digunakan oleh akun lain.",
                null,
                409
            );
        }
    }

    // =================================================
    // VALIDASI PASSWORD
    // =================================================

    $passwordHashBaru = null;

    if ($ubahPassword) {

        if (strlen($passwordBaru) < 8) {
            response(
                false,
                "Password baru minimal 8 karakter.",
                null,
                400
            );
        }

        if (strlen($passwordBaru) > 72) {
            response(
                false,
                "Password baru terlalu panjang.",
                null,
                400
            );
        }

        // Jika mengubah password akun sendiri,
        // password lama wajib dimasukkan.

        if ($isSelf) {

            if ($passwordLama === "") {
                response(
                    false,
                    "Password lama wajib diisi.",
                    null,
                    400
                );
            }

            if (
                !password_verify(
                    $passwordLama,
                    $targetUser["password_hash"]
                )
            ) {
                response(
                    false,
                    "Password lama tidak sesuai.",
                    null,
                    400
                );
            }
        }

        $passwordHashBaru = password_hash(
            $passwordBaru,
            PASSWORD_DEFAULT
        );

        if (!$passwordHashBaru) {
            response(
                false,
                "Gagal membuat password baru.",
                null,
                500
            );
        }
    }

    // =================================================
    // SIMPAN PERUBAHAN
    // =================================================

    $pdo->beginTransaction();

    $fields = [];

    $params = [
        ":id" => $targetUserId
    ];

    if ($ubahNama) {
        $fields[] = "nama_lengkap = :nama_lengkap";
        $params[":nama_lengkap"] = $namaBaru;
    }

    if ($ubahNik) {
        $fields[] = "nik = :nik";
        $params[":nik"] = $nikBaru;
    }

    if ($ubahPassword) {
        $fields[] = "password_hash = :password_hash";
        $params[":password_hash"] = $passwordHashBaru;
    }

    if (!empty($fields)) {

        $sql = "
            UPDATE users
            SET " . implode(", ", $fields) . "
            WHERE id = :id
        ";

        $updateStmt = $pdo->prepare($sql);
        $updateStmt->execute($params);
    }

    // =================================================
    // CABUT SESI JIKA PASSWORD BERUBAH
    // =================================================

    if ($ubahPassword) {

        $revokeStmt = $pdo->prepare("
            UPDATE user_sessions
            SET revoked_at = NOW()
            WHERE user_id = :user_id
              AND revoked_at IS NULL
        ");

        $revokeStmt->execute([
            ":user_id" => $targetUserId
        ]);
    }

    $pdo->commit();

    // =================================================
    // RESPONSE
    // =================================================

    response(
        true,
        "Data akun berhasil diperbarui.",
        [
            "user_id" => $targetUserId,
            "nama_lengkap" => $ubahNama
                ? $namaBaru
                : $targetUser["nama_lengkap"],
            "nik" => $ubahNik
                ? $nikBaru
                : $targetUser["nik"],
            "nama_diubah" => $ubahNama,
            "nik_diubah" => $ubahNik,
            "password_diubah" => $ubahPassword,
            "perlu_login_ulang" => $ubahPassword
        ]
    );

} catch (PDOException $e) {

    if (isset($pdo) && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log("Ubah Akun Database Error: " . $e->getMessage());

    response(
        false,
        "Terjadi kesalahan database.",
        null,
        500
    );

} catch (Throwable $e) {

    if (isset($pdo) && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log("Ubah Akun Server Error: " . $e->getMessage());

    response(
        false,
        "Terjadi kesalahan server.",
        null,
        500
    );
}
