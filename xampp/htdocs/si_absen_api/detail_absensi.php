
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

function jsonResponse(bool $success, string $message, $data = null, int $httpCode = 200): void
{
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
    jsonResponse(false, "Method tidak diizinkan.", null, 405);
}

// =====================================================
// 2. KONEKSI DATABASE
// =====================================================

$host = "localhost";
$dbname = "si_absen";
$username = "root";
$password = "";

try {
    $pdo = new PDO(
        "mysql:host={$host};dbname={$dbname};charset=utf8mb4",
        $username,
        $password,
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC
        ]
    );
} catch (PDOException $e) {
    jsonResponse(false, "Koneksi database gagal.", null, 500);
}

// =====================================================
// 3. VALIDASI TOKEN
// =====================================================

$headers = function_exists('getallheaders') ? getallheaders() : [];

$authorization = $headers['Authorization']
    ?? $headers['authorization']
    ?? '';

if (!$authorization && isset($_SERVER['HTTP_AUTHORIZATION'])) {
    $authorization = $_SERVER['HTTP_AUTHORIZATION'];
}

if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
    jsonResponse(false, "Token autentikasi tidak ditemukan.", null, 401);
}

$token = trim($matches[1]);

if ($token === '') {
    jsonResponse(false, "Token tidak valid.", null, 401);
}

$tokenHash = hash('sha256', $token);

// =====================================================
// 4. CEK SESSION
// =====================================================

try {
    $stmt = $pdo->prepare("
        SELECT
            user_id,
            token_hash
        FROM user_sessions
        WHERE token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > NOW()
          AND last_activity_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)
        LIMIT 1
    ");

    $stmt->execute([
        ':token_hash' => $tokenHash
    ]);

    $session = $stmt->fetch();

    if (!$session) {
        jsonResponse(
            false,
            "Sesi tidak valid atau telah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    $userId = (int) $session['user_id'];

} catch (PDOException $e) {
    jsonResponse(false, "Gagal memeriksa sesi pengguna.", null, 500);
}

// =====================================================
// 5. AMBIL DATA PENGGUNA DAN ROLE
// =====================================================

try {
    $stmt = $pdo->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS role
        FROM users u
        INNER JOIN roles r ON r.id = u.role_id
        WHERE u.id = :user_id
        LIMIT 1
    ");

    $stmt->execute([
        ':user_id' => $userId
    ]);

    $user = $stmt->fetch();

    if (!$user) {
        jsonResponse(false, "Data pengguna tidak ditemukan.", null, 404);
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
    jsonResponse(false, "Gagal mengambil data pengguna.", null, 500);
}

// =====================================================
// 6. VALIDASI TANGGAL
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
// 7. FUNGSI HITUNG JARAK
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

// Titik resmi Kantor Kalurahan Purwobinangun
$officeLatitude = -7.649075;
$officeLongitude = 110.3923238;

$baseUrl = "http://" . $_SERVER['HTTP_HOST'] . "/si_absen_api/";

// =====================================================
// 8. AMBIL DATA ABSENSI BERDASARKAN TANGGAL
// =====================================================

try {
    $stmt = $pdo->prepare("
        SELECT
            id,
            jenis_absensi,
            kategori_kegiatan,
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

    $records = $stmt->fetchAll();

} catch (PDOException $e) {
    jsonResponse(false, "Gagal mengambil detail absensi.", null, 500);
}

// =====================================================
// 9. FORMAT DATA ABSENSI
// =====================================================

$masuk = null;
$pulang = null;
$kegiatan = [];

foreach ($records as $record) {

    $latitude = $record['latitude'] !== null
        ? (float) $record['latitude']
        : null;

    $longitude = $record['longitude'] !== null
        ? (float) $record['longitude']
        : null;

    $jarakMeter = $record['jarak_meter'] !== null
        ? (float) $record['jarak_meter']
        : null;

    // Jika jarak belum tersimpan, hitung dari koordinat.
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

    $fotoUrl = null;

    if (!empty($fotoPath)) {
        $fotoUrl = $baseUrl . ltrim($fotoPath, '/');
    }

    $dalamRadius = null;

    if (
        $role === 'pegawai' &&
        in_array($record['jenis_absensi'], ['masuk', 'pulang'], true) &&
        $jarakMeter !== null
    ) {
        $dalamRadius = $jarakMeter <= 25;
    }

    $item = [
        "id" => (int) $record['id'],
        "jenis_absensi" => $record['jenis_absensi'],
        "kategori_kegiatan" => $record['kategori_kegiatan'],
        "tanggal" => $record['tanggal'],
        "waktu" => $record['waktu_absensi'],
        "keterangan" => $record['keterangan'],
        "foto_path" => $fotoPath,
        "foto_url" => $fotoUrl,
        "latitude" => $latitude,
        "longitude" => $longitude,
        "akurasi_lokasi" => $record['akurasi_lokasi'] !== null
            ? (float) $record['akurasi_lokasi']
            : null,
        "jarak_meter" => $jarakMeter !== null
            ? round($jarakMeter, 2)
            : null,
        "radius_maksimal_meter" => (
            $role === 'pegawai' &&
            in_array($record['jenis_absensi'], ['masuk', 'pulang'], true)
        ) ? 25 : null,
        "dalam_radius" => $dalamRadius,
        "status_verifikasi" => $record['status_verifikasi']
    ];

    switch ($record['jenis_absensi']) {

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
// 10. HITUNG DURASI KEHADIRAN
// =====================================================

$durasiMenit = null;

if ($masuk !== null && $pulang !== null) {

    $waktuMasuk = strtotime($masuk['waktu']);
    $waktuPulang = strtotime($pulang['waktu']);

    if ($waktuMasuk !== false && $waktuPulang !== false) {

        $selisih = $waktuPulang - $waktuMasuk;

        if ($selisih >= 0) {
            $durasiMenit = (int) floor($selisih / 60);
        }
    }
}

// =====================================================
// 11. UPDATE SESSION
// =====================================================

try {
    $stmt = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL 7 DAY)
        WHERE token_hash = :token_hash
    ");

    $stmt->execute([
        ':token_hash' => $tokenHash
    ]);

} catch (PDOException $e) {
    jsonResponse(false, "Gagal memperbarui sesi pengguna.", null, 500);
}

// =====================================================
// 12. RESPONSE
// =====================================================

jsonResponse(
    true,
    "Detail absensi berhasil diambil.",
    [
        "pengguna" => [
            "user_id" => (int) $user['id'],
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
