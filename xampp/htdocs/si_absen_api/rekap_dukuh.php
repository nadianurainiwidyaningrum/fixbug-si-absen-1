
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

/*
|--------------------------------------------------------------------------
| SI ABSEN - REKAP DUKUH
|--------------------------------------------------------------------------
| - Data hanya milik Dukuh yang sedang login.
| - Role Dukuh menggunakan role_id = 3.
| - Periode dapat dikirim melalui parameter bulan (YYYY-MM).
| - Hari hadir dihitung dari tanggal unik dengan presensi masuk.
| - Kegiatan dihitung dari presensi jenis kegiatan.
| - Tidak menghitung keterlambatan Pegawai.
| - Tidak membuat data izin atau persentase fiktif.
|--------------------------------------------------------------------------
*/

function jsonResponse(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {
    http_response_code($httpCode);

    echo json_encode(
        [
            'success' => $success,
            'message' => $message,
            'data' => $data
        ],
        JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
    );

    exit;
}

function getAuthorizationHeader(): string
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

/*
|--------------------------------------------------------------------------
| VALIDASI METHOD
|--------------------------------------------------------------------------
*/

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    jsonResponse(
        false,
        'Method tidak diizinkan. Gunakan GET.',
        null,
        405
    );
}

/*
|--------------------------------------------------------------------------
| KONEKSI DATABASE
|--------------------------------------------------------------------------
*/

$host = 'localhost';
$dbname = 'si_absen';
$dbUser = 'root';
$dbPassword = '';

try {

    $pdo = new PDO(
        "mysql:host={$host};dbname={$dbname};charset=utf8mb4",
        $dbUser,
        $dbPassword,
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false
        ]
    );

    /*
    |--------------------------------------------------------------------------
    | PENGATURAN MASA SESI
    |--------------------------------------------------------------------------
    */

    $stmtPengaturan = $pdo->prepare(
        'SELECT nilai
         FROM pengaturan_sistem
         WHERE kunci = :kunci
         LIMIT 1'
    );

    $stmtPengaturan->execute([
        ':kunci' => 'masa_sesi_tidak_aktif'
    ]);

    $masaSesi = (int) (
        $stmtPengaturan->fetchColumn() ?: 7
    );

    if ($masaSesi < 1) {
        $masaSesi = 7;
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI BEARER TOKEN
    |--------------------------------------------------------------------------
    */

    $authorization = getAuthorizationHeader();

    if (
        !preg_match(
            '/^Bearer\s+(.+)$/i',
            $authorization,
            $matches
        )
    ) {
        jsonResponse(
            false,
            'Token tidak ditemukan.',
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === '') {
        jsonResponse(
            false,
            'Token tidak valid.',
            null,
            401
        );
    }

    $tokenHash = hash('sha256', $token);

    /*
    |--------------------------------------------------------------------------
    | VALIDASI SESI
    |--------------------------------------------------------------------------
    */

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

    $sesi = $stmtSesi->fetch();

    if (!$sesi) {
        jsonResponse(
            false,
            'Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.',
            null,
            401
        );
    }

    $userId = (int) $sesi['user_id'];

    /*
    |--------------------------------------------------------------------------
    | VALIDASI AKUN DUKUH
    |--------------------------------------------------------------------------
    */

    $stmtUser = $pdo->prepare(
        'SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.wilayah,
            u.status,
            u.role_id,
            r.nama_role
         FROM users u
         INNER JOIN roles r
            ON r.id = u.role_id
         WHERE u.id = :user_id
           AND u.role_id = 3
           AND u.status = :status
         LIMIT 1'
    );

    $stmtUser->execute([
        ':user_id' => $userId,
        ':status' => 'aktif'
    ]);

    $user = $stmtUser->fetch();

    if (!$user) {
        jsonResponse(
            false,
            'Akun Dukuh tidak ditemukan, tidak aktif, atau tidak memiliki akses.',
            null,
            403
        );
    }

    /*
    |--------------------------------------------------------------------------
    | PERIODE REKAP
    |--------------------------------------------------------------------------
    */

    $bulan = trim((string) ($_GET['bulan'] ?? date('Y-m')));

    if (!preg_match('/^\d{4}-(0[1-9]|1[0-2])$/', $bulan)) {
        jsonResponse(
            false,
            'Format bulan tidak valid. Gunakan format YYYY-MM.',
            null,
            400
        );
    }

    $tanggalAwal = $bulan . '-01';

    $tanggalAkhir = date(
        'Y-m-d',
        strtotime($tanggalAwal . ' +1 month')
    );

    $timestampBulan = strtotime($tanggalAwal);

    $labelBulan = [
        'Januari', 'Februari', 'Maret', 'April',
        'Mei', 'Juni', 'Juli', 'Agustus',
        'September', 'Oktober', 'November', 'Desember'
    ][(int) date('n', $timestampBulan) - 1]
        . ' ' . date('Y', $timestampBulan);

    /*
    |--------------------------------------------------------------------------
    | JUMLAH HARI HADIR
    |--------------------------------------------------------------------------
    */

    $stmtHadir = $pdo->prepare(
        "SELECT COUNT(DISTINCT tanggal)
         FROM absensi
         WHERE user_id = :user_id
           AND jenis_absensi = 'masuk'
           AND tanggal >= :tanggal_awal
           AND tanggal < :tanggal_akhir"
    );

    $stmtHadir->execute([
        ':user_id' => $userId,
        ':tanggal_awal' => $tanggalAwal,
        ':tanggal_akhir' => $tanggalAkhir
    ]);

    $jumlahHariHadir = (int) $stmtHadir->fetchColumn();

    /*
    |--------------------------------------------------------------------------
    | JUMLAH KEGIATAN
    |--------------------------------------------------------------------------
    */

    $stmtKegiatan = $pdo->prepare(
        "SELECT COUNT(*)
         FROM absensi
         WHERE user_id = :user_id
           AND jenis_absensi = 'kegiatan'
           AND tanggal >= :tanggal_awal
           AND tanggal < :tanggal_akhir"
    );

    $stmtKegiatan->execute([
        ':user_id' => $userId,
        ':tanggal_awal' => $tanggalAwal,
        ':tanggal_akhir' => $tanggalAkhir
    ]);

    $jumlahKegiatan = (int) $stmtKegiatan->fetchColumn();

    /*
    |--------------------------------------------------------------------------
    | RIWAYAT PRESENSI BULAN TERPILIH
    |--------------------------------------------------------------------------
    */

    $stmtRiwayat = $pdo->prepare(
        "SELECT
            tanggal,

            MIN(
                CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN TIME(waktu_absensi)
                    ELSE NULL
                END
            ) AS jam_masuk,

            MAX(
                CASE
                    WHEN jenis_absensi = 'pulang'
                    THEN TIME(waktu_absensi)
                    ELSE NULL
                END
            ) AS jam_pulang,

            SUM(
                CASE
                    WHEN jenis_absensi = 'kegiatan'
                    THEN 1
                    ELSE 0
                END
            ) AS jumlah_kegiatan,

            SUM(
                CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN 1
                    ELSE 0
                END
            ) AS jumlah_presensi_masuk

         FROM absensi

         WHERE user_id = :user_id
           AND tanggal >= :tanggal_awal
           AND tanggal < :tanggal_akhir

         GROUP BY tanggal
         ORDER BY tanggal DESC"
    );

    $stmtRiwayat->execute([
        ':user_id' => $userId,
        ':tanggal_awal' => $tanggalAwal,
        ':tanggal_akhir' => $tanggalAkhir
    ]);

    $daftarRiwayat = [];

    foreach ($stmtRiwayat->fetchAll() as $item) {

        $jumlahMasuk = (int) $item['jumlah_presensi_masuk'];
        $jumlahKegiatanTanggal = (int) $item['jumlah_kegiatan'];

        if ($jumlahMasuk > 0) {
            $statusHari = 'Hadir';
        } elseif ($jumlahKegiatanTanggal > 0) {
            $statusHari = 'Kegiatan';
        } else {
            $statusHari = 'Tercatat';
        }

        $jamMasuk = $item['jam_masuk'] !== null
            ? date('H:i', strtotime($item['jam_masuk']))
            : null;

        $jamPulang = $item['jam_pulang'] !== null
            ? date('H:i', strtotime($item['jam_pulang']))
            : null;

        $daftarRiwayat[] = [
            'tanggal' => (string) $item['tanggal'],
            'status' => $statusHari,
            'jam_masuk' => $jamMasuk,
            'jam_pulang' => $jamPulang,
            'jumlah_kegiatan' => $jumlahKegiatanTanggal
        ];
    }

    /*
    |--------------------------------------------------------------------------
    | PERBARUI AKTIVITAS SESI
    |--------------------------------------------------------------------------
    */

    $stmtUpdateSesi = $pdo->prepare(
        "UPDATE user_sessions
         SET last_activity_at = NOW(),
             expires_at = DATE_ADD(NOW(), INTERVAL {$masaSesi} DAY)
         WHERE token_hash = :token_hash"
    );

    $stmtUpdateSesi->execute([
        ':token_hash' => $tokenHash
    ]);

    /*
    |--------------------------------------------------------------------------
    | DATA REKAP
    |--------------------------------------------------------------------------
    */

    $dataRekap = [
        'profil' => [
            'user_id' => (string) $user['id'],
            'nik' => $user['nik'],
            'nama_lengkap' => $user['nama_lengkap'],
            'jabatan' => $user['jabatan'],
            'wilayah' => $user['wilayah'],
            'role' => $user['nama_role']
        ],

        'ringkasan' => [
            'bulan' => $bulan,
            'label_bulan' => $labelBulan,
            'jumlah_hari_hadir' => $jumlahHariHadir,
            'jumlah_kegiatan' => $jumlahKegiatan
        ],

        'riwayat' => $daftarRiwayat,

        'jumlah_riwayat' => count($daftarRiwayat)
    ];

    jsonResponse(
        true,
        'Rekap kehadiran Dukuh berhasil diambil.',
        $dataRekap
    );

} catch (PDOException $e) {

    error_log(
        'SI ABSEN REKAP DUKUH PDOException: '
        . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan database saat mengambil rekap Dukuh.',
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        'SI ABSEN REKAP DUKUH Throwable: '
        . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan pada server saat mengambil rekap Dukuh.',
        null,
        500
    );
}
