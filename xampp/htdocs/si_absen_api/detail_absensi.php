
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

// =====================================================
// FUNGSI RESPONSE JSON
// =====================================================

function jsonResponse(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {
    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// 1. VALIDASI METHOD
// =====================================================

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    header('Allow: GET');
    jsonResponse(false, "Method tidak diizinkan.", null, 405);
}

// =====================================================
// 2. KONEKSI DATABASE TERPUSAT
// =====================================================

require_once __DIR__ . "/config/database.php";

try {
    $database = new Database();
    $pdo = $database->getConnection();

    $pdo->setAttribute(PDO::ATTR_EMULATE_PREPARES, false);

} catch (Throwable $e) {

    error_log("API detail absensi - Koneksi database: " . $e->getMessage());

    jsonResponse(false, "Koneksi database gagal.", null, 500);
}

// =====================================================
// 3. PENGATURAN MASA SESI
// =====================================================

try {
    $inactiveDays = 7;

    $settingStmt = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE nama_pengaturan = :nama_pengaturan
        LIMIT 1
    ");

    $settingStmt->execute([
        ':nama_pengaturan' => 'masa_sesi_tidak_aktif'
    ]);

    $settingValue = $settingStmt->fetchColumn();

    if (
        $settingValue !== false &&
        is_numeric($settingValue) &&
        (int)$settingValue >= 1 &&
        (int)$settingValue <= 365
    ) {
        $inactiveDays = (int)$settingValue;
    }

} catch (PDOException $e) {

    error_log("API detail absensi - Pengaturan sesi: " . $e->getMessage());

    jsonResponse(false, "Gagal membaca pengaturan sesi.", null, 500);
}

$now = date('Y-m-d H:i:s');

$inactiveLimit = date(
    'Y-m-d H:i:s',
    strtotime("-{$inactiveDays} days")
);

$newExpiresAt = date(
    'Y-m-d H:i:s',
    strtotime("+{$inactiveDays} days")
);

// =====================================================
// 4. VALIDASI TOKEN
// =====================================================

$headers = function_exists('getallheaders')
    ? getallheaders()
    : [];

$authorization = '';

foreach ($headers as $key => $value) {
    if (strtolower($key) === 'authorization') {
        $authorization = $value;
        break;
    }
}

if (
    $authorization === '' &&
    isset($_SERVER['HTTP_AUTHORIZATION'])
) {
    $authorization = $_SERVER['HTTP_AUTHORIZATION'];
}

if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
    jsonResponse(
        false,
        "Token autentikasi tidak ditemukan.",
        null,
        401
    );
}

$token = trim($matches[1]);

if ($token === '') {
    jsonResponse(false, "Token tidak valid.", null, 401);
}

$tokenHash = hash('sha256', $token);

// =====================================================
// 5. VALIDASI SESSION
// =====================================================

try {
    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            us.last_activity_at,
            us.expires_at
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :inactive_limit
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ':token_hash' => $tokenHash,
        ':now' => $now,
        ':inactive_limit' => $inactiveLimit
    ]);

    $session = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        jsonResponse(
            false,
            "Sesi tidak valid atau telah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    $userId = (int)$session['user_id'];

} catch (PDOException $e) {

    error_log("API detail absensi - Validasi sesi: " . $e->getMessage());

    jsonResponse(false, "Gagal memeriksa sesi pengguna.", null, 500);
}

// =====================================================
// 6. AMBIL DATA PENGGUNA DAN ROLE
// =====================================================

try {
    $stmt = $pdo->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.role_id,
            r.nama_role AS role
        FROM users u
        INNER JOIN roles r ON r.id = u.role_id
        WHERE u.id = :user_id
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ':user_id' => $userId
    ]);

    $user = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$user) {
        jsonResponse(
            false,
            "Data pengguna tidak ditemukan.",
            null,
            404
        );
    }

    $role = strtolower(trim($user['role']));

    if (!in_array($role, ['pegawai', 'dukuh'], true)) {
        jsonResponse(
            false,
            "Role pengguna tidak memiliki akses ke detail absensi.",
            null,
            403
        );
    }

} catch (PDOException $e) {

    error_log("API detail absensi - Data pengguna: " . $e->getMessage());

    jsonResponse(false, "Gagal mengambil data pengguna.", null, 500);
}

// =====================================================
// 7. VALIDASI TANGGAL
// =====================================================

$tanggal = $_GET['tanggal'] ?? '';

$dateObject = DateTime::createFromFormat('!Y-m-d', $tanggal);

if (
    !$dateObject ||
    $dateObject->format('Y-m-d') !== $tanggal
) {
    jsonResponse(
        false,
        "Format tanggal harus YYYY-MM-DD.",
        null,
        400
    );
}

// =====================================================
// 8. FUNGSI HITUNG JARAK
// =====================================================

function hitungJarakMeter(
    float $lat1,
    float $lon1,
    float $lat2,
    float $lon2
): float {

    $earthRadius = 6371000;

    $lat1Rad = deg2rad($lat1);
    $lat2Rad = deg2rad($lat2);

    $deltaLat = deg2rad($lat2 - $lat1);
    $deltaLon = deg2rad($lon2 - $lon1);

    $a =
        sin($deltaLat / 2) * sin($deltaLat / 2) +
        cos($lat1Rad) * cos($lat2Rad) *
        sin($deltaLon / 2) * sin($deltaLon / 2);

    $c = 2 * atan2(sqrt($a), sqrt(1 - $a));

    return $earthRadius * $c;
}

// Koordinat Kantor Kalurahan Purwobinangun
$officeLatitude = -7.649075;
$officeLongitude = 110.3923238;

// =====================================================
// 9. URL FOTO
// =====================================================

// Mengikuti protokol koneksi server.
// HTTPS akan digunakan otomatis ketika hosting sudah memakai SSL.

$isHttps = (
    isset($_SERVER['HTTPS']) &&
    $_SERVER['HTTPS'] !== '' &&
    strtolower($_SERVER['HTTPS']) !== 'off'
);

$scheme = $isHttps ? 'https' : 'http';

$host = $_SERVER['HTTP_HOST'] ?? '';

if (
    $host === '' ||
    !preg_match('/^[a-zA-Z0-9.-]+(?::[0-9]{1,5})?$/', $host)
) {
    error_log("API detail absensi - HTTP_HOST tidak valid.");
    jsonResponse(false, "Alamat server tidak valid.", null, 500);
}

$scriptDirectory = str_replace(
    '\\',
    '/',
    dirname($_SERVER['SCRIPT_NAME'] ?? '/')
);

$scriptDirectory = rtrim($scriptDirectory, '/');

$baseUrl = $scheme . '://' . $host . $scriptDirectory . '/';

function buatFotoUrl($fotoPath, string $baseUrl): ?string
{
    if (empty($fotoPath)) {
        return null;
    }

    // Path foto harus berupa path relatif, bukan URL eksternal.
    $path = str_replace('\\', '/', trim($fotoPath));

    if (
        preg_match('/^[a-z][a-z0-9+.-]*:/i', $path) ||
        strpos($path, '//') === 0
    ) {
        return null;
    }

    $segments = explode('/', ltrim($path, '/'));

    foreach ($segments as $segment) {
        if ($segment === '' || $segment === '.' || $segment === '..') {
            return null;
        }
    }

    $encodedSegments = array_map('rawurlencode', $segments);

    return $baseUrl . implode('/', $encodedSegments);
}

// =====================================================
// 10. AMBIL DATA ABSENSI
// =====================================================

try {
    $stmt = $pdo->prepare("
        SELECT
            id,
            jenis_absensi,
            tanggal,
            waktu_absensi,
            keterangan,
            foto_path,
            latitude,
            longitude,
            akurasi_lokasi,
            jarak_meter,
            status_verifikasi
        FROM absensi
        WHERE user_id = :user_id
          AND tanggal = :tanggal
        ORDER BY waktu_absensi ASC
    ");

    $stmt->execute([
        ':user_id' => $userId,
        ':tanggal' => $tanggal
    ]);

    $records = $stmt->fetchAll(PDO::FETCH_ASSOC);

} catch (PDOException $e) {

    error_log("API detail absensi - Data absensi: " . $e->getMessage());

    jsonResponse(false, "Gagal mengambil detail absensi.", null, 500);
}

// =====================================================
// 11. FORMAT DATA ABSENSI
// =====================================================

$masuk = null;
$pulang = null;
$kegiatan = [];

foreach ($records as $record) {

    $latitude = $record['latitude'] !== null
        ? (float)$record['latitude']
        : null;

    $longitude = $record['longitude'] !== null
        ? (float)$record['longitude']
        : null;

    $jarakMeter = $record['jarak_meter'] !== null
        ? (float)$record['jarak_meter']
        : null;

    // Hitung jarak jika belum tersimpan di database.
    if (
        $jarakMeter === null &&
        $latitude !== null &&
        $longitude !== null
    ) {
        $jarakMeter = hitungJarakMeter(
            $officeLatitude,
            $officeLongitude,
            $latitude,
            $longitude
        );
    }

    $fotoPath = $record['foto_path'];

    $fotoUrl = buatFotoUrl($fotoPath, $baseUrl);

    $jenisAbsensi = $record['jenis_absensi'];

    $isPegawaiMasukPulang = (
        $role === 'pegawai' &&
        in_array($jenisAbsensi, ['masuk', 'pulang'], true)
    );

    $dalamRadius = null;

    if ($isPegawaiMasukPulang && $jarakMeter !== null) {
        $dalamRadius = $jarakMeter <= 25;
    }

    $item = [
        "id" => (int)$record['id'],

        "jenis_absensi" => $jenisAbsensi,

        // Dipertahankan agar kompatibel dengan aplikasi Android.
        // Kategori formal/nonformal sudah tidak digunakan.
        "kategori_kegiatan" => null,

        "tanggal" => $record['tanggal'],

        "waktu" => $record['waktu_absensi'],

        "keterangan" => $record['keterangan'],

        "foto_path" => $fotoPath,

        "foto_url" => $fotoUrl,

        "latitude" => $latitude,

        "longitude" => $longitude,

        "akurasi_lokasi" => $record['akurasi_lokasi'] !== null
            ? (float)$record['akurasi_lokasi']
            : null,

        "jarak_meter" => $jarakMeter !== null
            ? round($jarakMeter, 2)
            : null,

        "radius_maksimal_meter" => $isPegawaiMasukPulang
            ? 25
            : null,

        "dalam_radius" => $dalamRadius,

        "status_verifikasi" => $record['status_verifikasi']
    ];

    switch ($jenisAbsensi) {

        case 'masuk':
            $masuk = $item;
            break;

        case 'pulang':
            $pulang = $item;
            break;

        case 'kegiatan':
            $kegiatan[] = $item;
            break;
    }
}

// =====================================================
// 12. HITUNG DURASI KEHADIRAN
// =====================================================

$durasiMenit = null;

if ($masuk !== null && $pulang !== null) {

    $waktuMasuk = strtotime(
        $tanggal . ' ' . $masuk['waktu']
    );

    $waktuPulang = strtotime(
        $tanggal . ' ' . $pulang['waktu']
    );

    if (
        $waktuMasuk !== false &&
        $waktuPulang !== false
    ) {
        $selisih = $waktuPulang - $waktuMasuk;

        if ($selisih >= 0) {
            $durasiMenit = (int)floor($selisih / 60);
        }
    }
}

// =====================================================
// 13. PERBARUI SESSION
// =====================================================

try {
    $stmt = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity_at,
            expires_at = :expires_at
        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > :current_time
          AND last_activity_at > :inactive_limit
    ");

    $stmt->execute([
        ':last_activity_at' => $now,
        ':expires_at' => $newExpiresAt,
        ':session_id' => $session['session_id'],
        ':token_hash' => $tokenHash,
        ':current_time' => $now,
        ':inactive_limit' => $inactiveLimit
    ]);

} catch (PDOException $e) {

    error_log("API detail absensi - Update sesi: " . $e->getMessage());

    jsonResponse(false, "Gagal memperbarui sesi pengguna.", null, 500);
}

// =====================================================
// 14. RESPONSE
// =====================================================

jsonResponse(
    true,
    "Detail absensi berhasil diambil.",
    [
        "pengguna" => [
            "user_id" => (int)$user['id'],
            "nik" => $user['nik'],
            "nama_lengkap" => $user['nama_lengkap'],
            "role" => $user['role']
        ],

        "tanggal" => $tanggal,

        "durasi_menit" => $durasiMenit,

        "masuk" => $masuk,

        "pulang" => $pulang,

        "kegiatan" => $kegiatan
    ]
);
