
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
        responseJson(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);

    if ($token === '') {
        responseJson(false, "Token autentikasi tidak valid.", null, 401);
    }

    $tokenHash = hash('sha256', $token);

    $stmt = $conn->prepare("
        SELECT
            us.user_id,
            u.nik,
            u.nama_lengkap,
            u.status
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
        responseJson(false, "Metode request tidak diizinkan.", null, 405);
    }

    $conn = getConnection();

    $user = getAuthenticatedUser($conn);
    $userId = (int) $user['user_id'];

    $stmt = $conn->prepare("
        SELECT
            n.id,
            n.judul,
            n.pesan,
            DATE_FORMAT(n.created_at, '%d %b %Y') AS tanggal,
            DATE_FORMAT(n.created_at, '%H:%i') AS waktu,
            n.tipe,
            CASE
                WHEN nd.id IS NULL THEN 0
                ELSE 1
            END AS sudah_dibaca
        FROM notifikasi n
        LEFT JOIN notifikasi_dibaca nd
            ON nd.notifikasi_id = n.id
            AND nd.user_id = ?
        WHERE n.user_id IS NULL
           OR n.user_id = ?
        ORDER BY n.created_at DESC, n.id DESC
    ");

    $stmt->bind_param("ii", $userId, $userId);
    $stmt->execute();

    $result = $stmt->get_result();

    $daftarNotifikasi = [];
    $jumlahBelumDibaca = 0;

    while ($row = $result->fetch_assoc()) {
        $sudahDibaca = ((int) $row['sudah_dibaca'] === 1);

        if (!$sudahDibaca) {
            $jumlahBelumDibaca++;
        }

        $daftarNotifikasi[] = [
            "id" => (string) $row['id'],
            "judul" => $row['judul'],
            "pesan" => $row['pesan'],
            "tanggal" => $row['tanggal'],
            "waktu" => $row['waktu'] . " WIB",
            "tipe" => $row['tipe'],
            "sudah_dibaca" => $sudahDibaca
        ];
    }

    $stmt->close();

    responseJson(
        true,
        "Notifikasi berhasil diambil.",
        [
            "notifikasi" => $daftarNotifikasi,
            "jumlah_notifikasi" => count($daftarNotifikasi),
            "jumlah_belum_dibaca" => $jumlahBelumDibaca
        ]
    );

} catch (Throwable $e) {
    responseJson(
        false,
        "Terjadi kesalahan saat mengambil notifikasi: " . $e->getMessage(),
        null,
        500
    );
}
