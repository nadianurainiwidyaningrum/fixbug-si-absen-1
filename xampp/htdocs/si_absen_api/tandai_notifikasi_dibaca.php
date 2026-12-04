
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

// =====================================================
// RESPONSE JSON
// =====================================================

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

// =====================================================
// KONEKSI DATABASE
// =====================================================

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

// =====================================================
// AUTENTIKASI PENGGUNA
// =====================================================

function getAuthenticatedUser($conn)
{
    $headers = function_exists('getallheaders')
        ? getallheaders()
        : [];

    $authorization = $headers['Authorization']
        ?? $headers['authorization']
        ?? $_SERVER['HTTP_AUTHORIZATION']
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
            "Token tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash('sha256', $token);

    $stmt = $conn->prepare("
        SELECT us.user_id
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

    $user = $stmt->get_result()->fetch_assoc();

    $stmt->close();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak valid atau sudah kedaluwarsa.",
            null,
            401
        );
    }

    // Perbarui aktivitas sesi.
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

// =====================================================
// PROSES UTAMA
// =====================================================

try {

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        responseJson(
            false,
            "Metode request tidak diizinkan.",
            null,
            405
        );
    }

    $conn = getConnection();

    $user = getAuthenticatedUser($conn);
    $userId = (int) $user['user_id'];

    // =============================================
    // BACA INPUT JSON
    // =============================================

    $rawInput = file_get_contents("php://input");
    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        responseJson(
            false,
            "Format JSON tidak valid.",
            null,
            400
        );
    }

    // Mendukung nama parameter Android.
    $idInput = $input['notifikasi_id']
        ?? $input['id_notifikasi']
        ?? null;

    if (
        is_array($idInput) ||
        is_object($idInput)
    ) {
        responseJson(
            false,
            "ID notifikasi tidak valid.",
            null,
            400
        );
    }

    $idNotifikasi = filter_var(
        $idInput,
        FILTER_VALIDATE_INT
    );

    if (
        $idNotifikasi === false ||
        $idNotifikasi === null ||
        $idNotifikasi <= 0
    ) {
        responseJson(
            false,
            "ID notifikasi wajib diisi dan harus valid.",
            null,
            400
        );
    }

    // =============================================
    // VALIDASI KEPEMILIKAN NOTIFIKASI
    // =============================================

    // Notifikasi harus bersifat global
    // atau khusus untuk pengguna yang sedang login.

    $cek = $conn->prepare("
        SELECT id
        FROM notifikasi
        WHERE id = ?
          AND (
              user_id IS NULL
              OR user_id = ?
          )
        LIMIT 1
    ");

    $cek->bind_param(
        "ii",
        $idNotifikasi,
        $userId
    );

    $cek->execute();

    $notifikasi = $cek->get_result()->fetch_assoc();

    $cek->close();

    if (!$notifikasi) {
        responseJson(
            false,
            "Notifikasi tidak ditemukan atau bukan milik akun Anda.",
            null,
            404
        );
    }

    // =============================================
    // SIMPAN STATUS DIBACA
    // =============================================

    // INSERT IGNORE mencegah data baca ganda
    // untuk notifikasi dan pengguna yang sama.

    $stmt = $conn->prepare("
        INSERT IGNORE INTO notifikasi_dibaca
            (
                notifikasi_id,
                user_id,
                dibaca_pada
            )
        VALUES (?, ?, NOW())
    ");

    $stmt->bind_param(
        "ii",
        $idNotifikasi,
        $userId
    );

    $stmt->execute();
    $stmt->close();

    // =============================================
    // RESPONSE BERHASIL
    // =============================================

    responseJson(
        true,
        "Notifikasi berhasil ditandai sudah dibaca.",
        [
            "id_notifikasi" => (string) $idNotifikasi,
            "sudah_dibaca" => true
        ]
    );

} catch (Throwable $e) {

    responseJson(
        false,
        "Terjadi kesalahan saat memperbarui notifikasi: "
        . $e->getMessage(),
        null,
        500
    );

}
