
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

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :id
    ");

    $updateSession->execute([
        ":id" => $session["session_id"]
    ]);

    // Ambil input JSON
    $input = json_decode(file_get_contents("php://input"), true);

    if (!is_array($input)) {
        response(false, "Format data tidak valid.", null, 400);
    }

    $nik = trim($input["nik"] ?? "");
    $namaLengkap = trim($input["nama_lengkap"] ?? "");
    $nomorWhatsapp = trim($input["nomor_whatsapp"] ?? "");
    $email = trim($input["email"] ?? "");
    $jabatan = trim($input["jabatan"] ?? "");
    $wilayah = trim($input["wilayah"] ?? "");
    $alamat = trim($input["alamat"] ?? "");
    $password = $input["password"] ?? "";

    if ($nik === "") {
        response(false, "NIK wajib diisi.", null, 400);
    }

    if ($namaLengkap === "") {
        response(false, "Nama lengkap wajib diisi.", null, 400);
    }

    if ($jabatan === "") {
        response(false, "Jabatan wajib diisi.", null, 400);
    }

    if ($password === "") {
        response(false, "Password wajib diisi.", null, 400);
    }

    if (strlen($password) < 6) {
        response(false, "Password minimal 6 karakter.", null, 400);
    }

    // Pastikan NIK belum digunakan
    $check = $pdo->prepare("
        SELECT id
        FROM users
        WHERE nik = :nik
        LIMIT 1
    ");

    $check->execute([
        ":nik" => $nik
    ]);

    if ($check->fetch()) {
        response(false, "NIK sudah terdaftar.", null, 409);
    }

    // Simpan akun Pegawai
    $passwordHash = password_hash($password, PASSWORD_DEFAULT);

    $insert = $pdo->prepare("
        INSERT INTO users (
            role_id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            email,
            password_hash,
            jabatan,
            wilayah,
            alamat,
            status,
            created_at,
            updated_at
        ) VALUES (
            2,
            :nik,
            :nama_lengkap,
            :nomor_whatsapp,
            :email,
            :password_hash,
            :jabatan,
            :wilayah,
            :alamat,
            'aktif',
            NOW(),
            NOW()
        )
    ");

    $insert->execute([
        ":nik" => $nik,
        ":nama_lengkap" => $namaLengkap,
        ":nomor_whatsapp" => $nomorWhatsapp,
        ":email" => $email,
        ":password_hash" => $passwordHash,
        ":jabatan" => $jabatan,
        ":wilayah" => $wilayah,
        ":alamat" => $alamat
    ]);

    response(true, "Akun Pegawai berhasil ditambahkan.", [
        "id" => (string) $pdo->lastInsertId(),
        "nik" => $nik,
        "nama_lengkap" => $namaLengkap,
        "role" => "Pegawai",
        "status" => "aktif"
    ], 201);

} catch (PDOException $e) {
    response(false, "Terjadi kesalahan database: " . $e->getMessage(), null, 500);

} catch (Throwable $e) {
    response(false, "Terjadi kesalahan server: " . $e->getMessage(), null, 500);
}
