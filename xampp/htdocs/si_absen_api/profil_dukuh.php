
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

function getConnection()
{
    $conn = new mysqli(
        "localhost",
        "root",
        "",
        "si_absen"
    );

    $conn->set_charset("utf8mb4");

    return $conn;
}

function getAuthenticatedUser($conn)
{
    $headers = getallheaders();

    $authorization = $headers['Authorization']
        ?? $headers['authorization']
        ?? '';

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        responseJson(
            false,
            "Token autentikasi tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === '') {
        responseJson(
            false,
            "Token autentikasi tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash('sha256', $token);

    $stmt = $conn->prepare("
        SELECT
            us.user_id
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = ?
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->bind_param("s", $tokenHash);
    $stmt->execute();

    $result = $stmt->get_result();
    $user = $result->fetch_assoc();

    $stmt->close();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    $update = $conn->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE token_hash = ?
    ");

    $update->bind_param("s", $tokenHash);
    $update->execute();
    $update->close();

    return $user;
}

try {

    if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
        responseJson(
            false,
            "Metode request tidak diizinkan.",
            null,
            405
        );
    }

    $conn = getConnection();

    // Validasi akun berdasarkan token login
    $user = getAuthenticatedUser($conn);

    $userId = (int) $user['user_id'];

    // Ambil profil berdasarkan akun yang sedang login
    $stmt = $conn->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.nomor_whatsapp,
            u.email,
            u.jabatan,
            u.wilayah,
            u.alamat,
            u.foto_profil,
            u.status,
            r.nama_role
        FROM users u
        LEFT JOIN roles r ON r.id = u.role_id
        WHERE u.id = ?
        LIMIT 1
    ");

    $stmt->bind_param("i", $userId);
    $stmt->execute();

    $result = $stmt->get_result();
    $profil = $result->fetch_assoc();

    $stmt->close();

    if (!$profil) {
        responseJson(
            false,
            "Data profil pengguna tidak ditemukan.",
            null,
            404
        );
    }

    responseJson(
        true,
        "Profil berhasil diambil.",
        [
            "id" => (string) $profil['id'],
            "nik" => $profil['nik'],
            "nama_lengkap" => $profil['nama_lengkap'],
            "nomor_whatsapp" => $profil['nomor_whatsapp'],
            "email" => $profil['email'],
            "jabatan" => $profil['jabatan'],
            "wilayah" => $profil['wilayah'],
            "alamat" => $profil['alamat'],
            "foto_profil" => $profil['foto_profil'],
            "status" => $profil['status'],
            "nama_role" => $profil['nama_role']
        ]
    );

    $conn->close();

} catch (Throwable $e) {

    responseJson(
        false,
        "Terjadi kesalahan saat mengambil profil: " . $e->getMessage(),
        null,
        500
    );
}
