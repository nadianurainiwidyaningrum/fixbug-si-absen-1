
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

require_once __DIR__ . '/config/database.php';

// =====================================================
// KONFIGURASI MONITORING LOKASI
// =====================================================

$latitudeKantor = -7.649075;
$longitudeKantor = 110.3923238;

// =====================================================
// RESPONSE JSON
// =====================================================

function jsonResponse($success, $message, $data = null, $httpCode = 200)
{
    http_response_code($httpCode);

    echo json_encode([
        'success' => $success,
        'message' => $message,
        'data' => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// MEMBACA TOKEN BEARER
// =====================================================

function getAuthorizationHeader()
{
    if (function_exists('getallheaders')) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower((string) $key) === 'authorization') {
                return trim((string) $value);
            }
        }
    }

    return trim(
        (string) (
            $_SERVER['HTTP_AUTHORIZATION']
            ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
            ?? ''
        )
    );
}

// =====================================================
// MENGHITUNG JARAK GPS
// =====================================================

function hitungJarakMeter($lat1, $lon1, $lat2, $lon2)
{
    $earthRadius = 6371000;

    $dLat = deg2rad($lat2 - $lat1);
    $dLon = deg2rad($lon2 - $lon1);

    $a = sin($dLat / 2) ** 2
        + cos(deg2rad($lat1))
        * cos(deg2rad($lat2))
        * sin($dLon / 2) ** 2;

    $c = 2 * atan2(sqrt($a), sqrt(1 - $a));

    return $earthRadius * $c;
}

// =====================================================
// MEMBACA PENGATURAN SISTEM
// =====================================================

function ambilPengaturan(PDO $pdo)
{
    $stmt = $pdo->query(
        'SELECT kunci, nilai
         FROM pengaturan_sistem'
    );

    $pengaturan = [];

    while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
        $pengaturan[$row['kunci']] = $row['nilai'];
    }

    return $pengaturan;
}

function nilaiPengaturan(array $pengaturan, $kunci, $default)
{
    if (
        !isset($pengaturan[$kunci]) ||
        trim((string) $pengaturan[$kunci]) === ''
    ) {
        return $default;
    }

    return trim((string) $pengaturan[$kunci]);
}

// =====================================================
// HANYA MENGIZINKAN REQUEST GET
// =====================================================

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    jsonResponse(false, 'Gunakan metode GET.', null, 405);
}

try {

    // =================================================
    // KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    if (!$pdo instanceof PDO) {
        jsonResponse(
            false,
            'Koneksi database gagal.',
            null,
            500
        );
    }

    // =================================================
    // MEMBACA PENGATURAN SISTEM
    // =================================================

    $pengaturan = ambilPengaturan($pdo);

    // Radius Pegawai mengikuti pengaturan database.
    $radiusPegawai = (float) nilaiPengaturan(
        $pengaturan,
        'radius_absensi_meter',
        '25'
    );

    if ($radiusPegawai < 0) {
        $radiusPegawai = 25;
    }

    // Mengetahui apakah validasi GPS sedang diaktifkan.
    $validasiGps = nilaiPengaturan(
        $pengaturan,
        'validasi_gps',
        '1'
    ) === '1';

    // =================================================
    // VALIDASI TOKEN
    // =================================================

    $authorization = getAuthorizationHeader();

    if (!preg_match('/^Bearer\s+(.+)$/i', $authorization, $matches)) {
        jsonResponse(false, 'Token tidak ditemukan.', null, 401);
    }

    $token = trim($matches[1]);

    if ($token === '') {
        jsonResponse(false, 'Token tidak valid.', null, 401);
    }

    $tokenHash = hash('sha256', $token);

    // =================================================
    // VALIDASI SESI
    // =================================================

    $stmtSesi = $pdo->prepare(
        'SELECT user_id
         FROM user_sessions
         WHERE token_hash = :token_hash
         AND revoked_at IS NULL
         AND expires_at > NOW()
         LIMIT 1'
    );

    $stmtSesi->execute([
        ':token_hash' => $tokenHash
    ]);

    $sesi = $stmtSesi->fetch(PDO::FETCH_ASSOC);

    if (!$sesi) {
        jsonResponse(
            false,
            'Sesi tidak ditemukan atau sudah kedaluwarsa.',
            null,
            401
        );
    }

    $userId = (int) $sesi['user_id'];

    // =================================================
    // VALIDASI HAK AKSES ADMIN
    // =================================================

    $stmtAdmin = $pdo->prepare(
        'SELECT
            u.id,
            u.nama_lengkap,
            r.nama_role
         FROM users u
         INNER JOIN roles r ON r.id = u.role_id
         WHERE u.id = :user_id
         LIMIT 1'
    );

    $stmtAdmin->execute([
        ':user_id' => $userId
    ]);

    $admin = $stmtAdmin->fetch(PDO::FETCH_ASSOC);

    if (!$admin) {
        jsonResponse(false, 'Data pengguna tidak ditemukan.', null, 404);
    }

    if (strtolower(trim($admin['nama_role'])) !== 'admin') {
        jsonResponse(
            false,
            'Hanya Admin yang dapat mengakses monitoring lokasi.',
            null,
            403
        );
    }

    // =================================================
    // MENGAMBIL LOKASI PRESENSI TERAKHIR
    // =================================================

    $query = '
        SELECT
            u.id AS user_id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS jabatan,

            a.id AS absensi_id,
            a.jenis_absensi,
            a.waktu_absensi,
            a.latitude,
            a.longitude,
            a.akurasi_lokasi

        FROM users u

        INNER JOIN roles r
            ON r.id = u.role_id

        LEFT JOIN absensi a
            ON a.id = (
                SELECT a2.id
                FROM absensi a2
                WHERE a2.user_id = u.id
                  AND a2.latitude IS NOT NULL
                  AND a2.longitude IS NOT NULL
                ORDER BY a2.waktu_absensi DESC, a2.id DESC
                LIMIT 1
            )

        WHERE LOWER(r.nama_role) IN ("pegawai", "dukuh")

        ORDER BY u.nama_lengkap ASC
    ';

    $stmt = $pdo->prepare($query);
    $stmt->execute();

    $hasil = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // MENYIAPKAN DATA LOKASI
    // =================================================

    $lokasi = [];

    $dalamRadius = 0;
    $luarRadius = 0;
    $belumAdaLokasi = 0;

    foreach ($hasil as $item) {

        $latitude = $item['latitude'];
        $longitude = $item['longitude'];

        $jarak = null;
        $status = 'Belum Ada Lokasi';

        // ---------------------------------------------
        // MENGHITUNG JARAK JIKA KOORDINAT TERSEDIA
        // ---------------------------------------------

        if (
            $latitude !== null &&
            $longitude !== null
        ) {

            $jarak = hitungJarakMeter(
                $latitudeKantor,
                $longitudeKantor,
                (float) $latitude,
                (float) $longitude
            );

            if (
                strtolower(trim($item['jabatan'])) === 'pegawai'
            ) {

                if (!$validasiGps) {

                    // Validasi radius sedang dinonaktifkan.
                    $status = 'Lokasi Terdeteksi';

                } elseif ($jarak <= $radiusPegawai) {

                    $status = 'Dalam Radius';
                    $dalamRadius++;

                } else {

                    $status = 'Luar Radius';
                    $luarRadius++;
                }

            } else {

                // Dukuh tidak menggunakan validasi radius Pegawai.
                $status = 'Lokasi Terdeteksi';
            }

        } else {

            $belumAdaLokasi++;
        }

        // ---------------------------------------------
        // DATA LOKASI UNTUK APLIKASI ANDROID
        // ---------------------------------------------

        $lokasi[] = [
            'user_id' => (string) $item['user_id'],
            'nik' => $item['nik'],
            'nama_lengkap' => $item['nama_lengkap'],
            'jabatan' => $item['jabatan'],

            'absensi_id' => $item['absensi_id'],
            'jenis_absensi' => $item['jenis_absensi'],
            'waktu_absensi' => $item['waktu_absensi'],

            'latitude' => $latitude !== null
                ? (string) $latitude
                : '',

            'longitude' => $longitude !== null
                ? (string) $longitude
                : '',

            'akurasi_lokasi' => $item['akurasi_lokasi'],

            'jarak_meter' => $jarak !== null
                ? round($jarak, 2)
                : null,

            'status_lokasi' => $status
        ];
    }

    // =================================================
    // RESPONSE BERHASIL
    // =================================================

    jsonResponse(true, 'Data monitoring lokasi berhasil diambil.', [
        'ringkasan' => [
            'total_pengguna' => count($lokasi),
            'dalam_radius' => $dalamRadius,
            'luar_radius' => $luarRadius,
            'belum_ada_lokasi' => $belumAdaLokasi
        ],

        'radius_pegawai_meter' => $radiusPegawai,
        'validasi_gps' => $validasiGps,

        'lokasi' => $lokasi
    ]);

} catch (PDOException $e) {

    error_log('Monitoring Lokasi PDOException: ' . $e->getMessage());

    jsonResponse(
        false,
        'Terjadi kesalahan saat mengambil data monitoring lokasi.',
        null,
        500
    );

} catch (Throwable $e) {

    error_log('Monitoring Lokasi Error: ' . $e->getMessage());

    jsonResponse(
        false,
        'Terjadi kesalahan pada server.',
        null,
        500
    );
}
