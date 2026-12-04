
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
    response(false, "Method tidak diizinkan.", null, 405);
}

try {
    $database = new Database();
    $pdo = $database->getConnection();

    // VALIDASI TOKEN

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

    $tokenHash = hash("sha256", trim($matches[1]));

    // CEK SESI

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            u.id AS user_id,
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

    $admin = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$admin) {
        response(false, "Sesi tidak ditemukan atau sudah berakhir.", null, 401);
    }

    if ((int)$admin["role_id"] !== 1) {
        response(false, "Akses ditolak. Hanya Admin yang dapat menambahkan Dukuh.", null, 403);
    }

    // PERBARUI AKTIVITAS SESI

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
    ");

    $updateSession->execute([
        ":session_id" => $admin["session_id"]
    ]);

    // AMBIL INPUT

    $input = json_decode(file_get_contents("php://input"), true);

    if (!is_array($input)) {
        response(false, "Format JSON tidak valid.", null, 400);
    }

    $nik = trim($input["nik"] ?? "");
    $nama = trim($input["nama_lengkap"] ?? "");
    $nomorWhatsapp = trim($input["nomor_whatsapp"] ?? "");
    $wilayah = trim($input["wilayah"] ?? "");
    $alamat = trim($input["alamat"] ?? "");
    $jabatan = trim($input["jabatan"] ?? "Dukuh");
    $password = $input["password"] ?? "";

    // VALIDASI

    if ($nik === "" || $nama === "" || $wilayah === "" || $password === "") {
        response(false, "NIK, nama lengkap, wilayah, dan password wajib diisi.", null, 422);
    }

    if (strlen($nik) > 32) {
        response(false, "NIK maksimal 32 karakter.", null, 422);
    }

    if (strlen($nama) > 120) {
        response(false, "Nama lengkap maksimal 120 karakter.", null, 422);
    }

    if (strlen($wilayah) > 100) {
        response(false, "Nama wilayah maksimal 100 karakter.", null, 422);
    }

    if (strlen($password) < 8) {
        response(false, "Password minimal 8 karakter.", null, 422);
    }

    if (strlen($nomorWhatsapp) > 20) {
        response(false, "Nomor WhatsApp maksimal 20 karakter.", null, 422);
    }

    if (strlen($jabatan) > 100) {
        response(false, "Jabatan maksimal 100 karakter.", null, 422);
    }

    // CEK NIK DUPLIKAT

    $checkNik = $pdo->prepare("
        SELECT id FROM users
        WHERE nik = :nik
        LIMIT 1
    ");

    $checkNik->execute([
        ":nik" => $nik
    ]);

    if ($checkNik->fetch()) {
        response(false, "NIK sudah terdaftar.", null, 409);
    }

    // CEK NOMOR WHATSAPP DUPLIKAT

    if ($nomorWhatsapp !== "") {
        $checkWhatsapp = $pdo->prepare("
            SELECT id FROM users
            WHERE nomor_whatsapp = :nomor
            LIMIT 1
        ");

        $checkWhatsapp->execute([
            ":nomor" => $nomorWhatsapp
        ]);

        if ($checkWhatsapp->fetch()) {
            response(false, "Nomor WhatsApp sudah digunakan akun lain.", null, 409);
        }
    }

    // BUAT AKUN DUKUH

    $passwordHash = password_hash($password, PASSWORD_DEFAULT);

    $insert = $pdo->prepare("
        INSERT INTO users (
            role_id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            password_hash,
            jabatan,
            wilayah,
            alamat,
            status
        ) VALUES (
            3,
            :nik,
            :nama,
            :nomor,
            :password_hash,
            :jabatan,
            :wilayah,
            :alamat,
            'aktif'
        )
    ");

    $insert->execute([
        ":nik" => $nik,
        ":nama" => $nama,
        ":nomor" => $nomorWhatsapp !== "" ? $nomorWhatsapp : null,
        ":password_hash" => $passwordHash,
        ":jabatan" => $jabatan,
        ":wilayah" => $wilayah,
        ":alamat" => $alamat !== "" ? $alamat : null
    ]);

    $dukuhId = (int)$pdo->lastInsertId();

    // CATAT LOG AKTIVITAS

    try {
        $log = $pdo->prepare("
            INSERT INTO log_aktivitas (
                user_id,
                aktivitas,
                created_at
            ) VALUES (
                :user_id,
                :aktivitas,
                NOW()
            )
        ");

        $log->execute([
            ":user_id" => $admin["user_id"],
            ":aktivitas" => "Menambahkan akun Dukuh: " . $nama
        ]);
    } catch (Throwable $logError) {
        // Akun tetap berhasil dibuat meskipun pencatatan log gagal.
    }

    response(true, "Akun Dukuh berhasil ditambahkan.", [
        "id" => $dukuhId,
        "nik" => $nik,
        "nama_lengkap" => $nama,
        "nomor_whatsapp" => $nomorWhatsapp,
        "jabatan" => $jabatan,
        "wilayah" => $wilayah,
        "status" => "aktif"
    ], 201);

} catch (PDOException $e) {
    response(false, "Terjadi kesalahan database: " . $e->getMessage(), null, 500);

} catch (Throwable $e) {
    response(false, "Terjadi kesalahan server: " . $e->getMessage(), null, 500);
}
