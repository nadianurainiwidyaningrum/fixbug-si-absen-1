
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

mysqli_report(MYSQLI_REPORT_OFF);

function responseJson($success, $message, $data = null, $statusCode = 200)
{
    http_response_code($statusCode);

    echo json_encode([
        'success' => $success,
        'message' => $message,
        'data' => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

// =====================================================
// METHOD
// =====================================================

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    responseJson(false, 'Metode request tidak diizinkan.', null, 405);
}

// =====================================================
// DATABASE
// =====================================================

$conn = new mysqli('localhost', 'root', '', 'si_absen');

if ($conn->connect_error) {
    responseJson(false, 'Koneksi database gagal: ' . $conn->connect_error, null, 500);
}

$conn->set_charset('utf8mb4');

// =====================================================
// TOKEN
// =====================================================

$headers = function_exists('getallheaders') ? getallheaders() : [];

$authorization = '';

foreach ($headers as $key => $value) {
    if (strtolower($key) === 'authorization') {
        $authorization = $value;
        break;
    }
}

if (empty($authorization)) {
    $authorization = $_SERVER['HTTP_AUTHORIZATION']
        ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
        ?? '';
}

if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
    responseJson(false, 'Token autentikasi tidak ditemukan.', null, 401);
}

$tokenHash = hash('sha256', trim($matches[1]));

// =====================================================
// VALIDASI SESI DUKUH
// =====================================================

$sqlSession = "
    SELECT
        us.user_id,
        r.nama_role
    FROM user_sessions us
    INNER JOIN users u ON u.id = us.user_id
    INNER JOIN roles r ON r.id = u.role_id
    WHERE us.token_hash = ?
      AND us.revoked_at IS NULL
      AND us.expires_at > NOW()
      AND u.status = 'aktif'
      AND LOWER(r.nama_role) = 'dukuh'
    LIMIT 1
";

$stmtSession = $conn->prepare($sqlSession);

if (!$stmtSession) {
    responseJson(false, 'Gagal menyiapkan validasi sesi: ' . $conn->error, null, 500);
}

$stmtSession->bind_param('s', $tokenHash);
$stmtSession->execute();

$resultSession = $stmtSession->get_result();

if (!$resultSession || $resultSession->num_rows === 0) {
    $stmtSession->close();
    responseJson(false, 'Sesi tidak valid atau akun bukan Dukuh. Silakan login kembali.', null, 401);
}

$user = $resultSession->fetch_assoc();
$userId = (int) $user['user_id'];

$stmtSession->close();

// =====================================================
// UPDATE AKTIVITAS SESI
// =====================================================

$stmtActivity = $conn->prepare("
    UPDATE user_sessions
    SET last_activity_at = NOW()
    WHERE token_hash = ?
      AND revoked_at IS NULL
");

if ($stmtActivity) {
    $stmtActivity->bind_param('s', $tokenHash);
    $stmtActivity->execute();
    $stmtActivity->close();
}

// =====================================================
// INPUT JSON
// =====================================================

$input = json_decode(file_get_contents('php://input'), true);

if (!is_array($input)) {
    responseJson(false, 'Format JSON tidak valid.', null, 400);
}

$nomorWhatsapp = trim($input['nomor_whatsapp'] ?? '');
$email = trim($input['email'] ?? '');

if ($nomorWhatsapp === '') {
    responseJson(false, 'Nomor WhatsApp wajib diisi.', null, 400);
}

if (!preg_match('/^[0-9+\s().-]{8,20}$/', $nomorWhatsapp)) {
    responseJson(false, 'Format nomor WhatsApp tidak valid.', null, 400);
}

if ($email !== '' && !filter_var($email, FILTER_VALIDATE_EMAIL)) {
    responseJson(false, 'Format email tidak valid.', null, 400);
}

// =====================================================
// UPDATE PROFIL
// =====================================================

$sqlUpdate = "
    UPDATE users
    SET nomor_whatsapp = ?, email = ?
    WHERE id = ?
";

$stmtUpdate = $conn->prepare($sqlUpdate);

if (!$stmtUpdate) {
    responseJson(
        false,
        'Gagal menyiapkan query update: ' . $conn->error,
        null,
        500
    );
}

$stmtUpdate->bind_param(
    'ssi',
    $nomorWhatsapp,
    $email,
    $userId
);

if (!$stmtUpdate->execute()) {
    $error = $stmtUpdate->error;
    $errorCode = $stmtUpdate->errno;

    $stmtUpdate->close();

    responseJson(
        false,
        'Gagal memperbarui profil. Kode: ' . $errorCode . '. Detail: ' . $error,
        null,
        500
    );
}

$stmtUpdate->close();

// =====================================================
// AMBIL PROFIL TERBARU
// =====================================================

$sqlProfile = "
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
    INNER JOIN roles r ON r.id = u.role_id
    WHERE u.id = ?
    LIMIT 1
";

$stmtProfile = $conn->prepare($sqlProfile);

if (!$stmtProfile) {
    responseJson(
        true,
        'Profil berhasil diperbarui, tetapi gagal mengambil data terbaru: ' . $conn->error,
        null
    );
}

$stmtProfile->bind_param('i', $userId);
$stmtProfile->execute();

$resultProfile = $stmtProfile->get_result();
$profile = $resultProfile ? $resultProfile->fetch_assoc() : null;

$stmtProfile->close();
$conn->close();

// =====================================================
// RESPONSE
// =====================================================

if (!$profile) {
    responseJson(true, 'Profil berhasil diperbarui.', null);
}

responseJson(true, 'Profil Dukuh berhasil diperbarui.', [
    'id' => (string) $profile['id'],
    'nik' => $profile['nik'] ?? '',
    'nama_lengkap' => $profile['nama_lengkap'] ?? '',
    'nomor_whatsapp' => $profile['nomor_whatsapp'] ?? '',
    'email' => $profile['email'] ?? '',
    'jabatan' => $profile['jabatan'] ?? '',
    'wilayah' => $profile['wilayah'] ?? '',
    'alamat' => $profile['alamat'] ?? '',
    'foto_profil' => $profile['foto_profil'] ?? '',
    'status' => $profile['status'] ?? '',
    'nama_role' => $profile['nama_role'] ?? ''
]);

