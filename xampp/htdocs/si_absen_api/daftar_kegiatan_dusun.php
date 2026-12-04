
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
            us.user_id,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        LEFT JOIN roles r ON r.id = u.role_id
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

    // Validasi token akun yang sedang login
    $user = getAuthenticatedUser($conn);

    $userId = (int) $user['user_id'];

    // Pastikan hanya akun Dukuh yang dapat mengakses endpoint ini
    if (strtolower(trim($user['nama_role'] ?? '')) !== 'dukuh') {
        responseJson(
            false,
            "Akses ditolak. Endpoint ini khusus untuk akun Dukuh.",
            null,
            403
        );
    }

    // Ambil daftar kegiatan milik Dukuh yang sedang login
    $stmt = $conn->prepare("
        SELECT
            id,
            user_id,
            nama_kegiatan,
            tanggal_kegiatan,
            lokasi,
            latitude,
            longitude,
            deskripsi,
            foto_path,
            status
        FROM kegiatan_dusun
        WHERE user_id = ?
        ORDER BY tanggal_kegiatan DESC, created_at DESC, id DESC
    ");

    $stmt->bind_param("i", $userId);
    $stmt->execute();

    $result = $stmt->get_result();

    $daftarKegiatan = [];

    while ($row = $result->fetch_assoc()) {

        $daftarKegiatan[] = [
            "id" => (int) $row['id'],
            "user_id" => (int) $row['user_id'],
            "nama_kegiatan" => $row['nama_kegiatan'],
            "tanggal_kegiatan" => $row['tanggal_kegiatan'],
            "lokasi" => $row['lokasi'],
            "latitude" => $row['latitude'] !== null
                ? (float) $row['latitude']
                : null,
            "longitude" => $row['longitude'] !== null
                ? (float) $row['longitude']
                : null,
            "deskripsi" => $row['deskripsi'],
            "foto_path" => $row['foto_path'],
            "status" => $row['status']
        ];
    }

    $stmt->close();
    $conn->close();

    responseJson(
        true,
        "Daftar kegiatan dusun berhasil diambil.",
        [
            "kegiatan" => $daftarKegiatan
        ]
    );

} catch (Throwable $e) {

    responseJson(
        false,
        "Terjadi kesalahan saat mengambil daftar kegiatan dusun: "
            . $e->getMessage(),
        null,
        500
    );
}
