
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

/*
|--------------------------------------------------------------------------
| SI ABSEN - DASHBOARD DUKUH
|--------------------------------------------------------------------------
| - Data berdasarkan akun Dukuh yang sedang login.
| - Role Dukuh menggunakan role_id = 3.
| - Profil diambil dari tabel users.
| - Statistik diambil dari tabel absensi.
| - Tidak menggunakan kategori Formal/Nonformal.
| - Nama kegiatan dibaca dari kolom keterangan.
| - Tidak menerapkan aturan keterlambatan Pegawai.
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
| EKSTRAK NAMA KEGIATAN
|--------------------------------------------------------------------------
| Mendukung format baru:
| Nama kegiatan: Rapat Kalurahan
|
| Mendukung format lama:
| Nama kegiatan: Rapat Kalurahan | Keterangan: ...
|--------------------------------------------------------------------------
*/

function ekstrakNamaKegiatan(?string $keterangan): string
{
    $teks = trim((string) $keterangan);

    if ($teks === '') {
        return '';
    }

    $teks = preg_replace(
        '/^Nama kegiatan:\s*/i',
        '',
        $teks
    );

    $teks = preg_replace(
        '/\s*\|\s*Keterangan:.*$/is',
        '',
        $teks
    );

    return trim($teks);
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
| KONFIGURASI DATABASE
|--------------------------------------------------------------------------
*/

$host = 'localhost';
$dbname = 'si_absen';
$dbUser = 'root';
$dbPassword = '';

$pdo = null;

try {

    /*
    |--------------------------------------------------------------------------
    | KONEKSI DATABASE
    |--------------------------------------------------------------------------
    */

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
    | AMBIL PENGATURAN MASA SESI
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
    | VALIDASI SESI PENGGUNA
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
    | AMBIL PROFIL DUKUH
    |--------------------------------------------------------------------------
    |
    | wilayah sementara dikirim NULL karena belum dipastikan
    | tersedia sebagai kolom pada tabel users.
    |--------------------------------------------------------------------------
    */

    $stmtUser = $pdo->prepare(
        'SELECT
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
    | TANGGAL DAN PERIODE
    |--------------------------------------------------------------------------
    */

    $tanggalHariIni = date('Y-m-d');
    $bulanIni = date('Y-m');

    $awalBulan = date('Y-m-01');

    $awalBulanBerikutnya = date(
        'Y-m-d',
        strtotime('first day of next month')
    );

    $labelBulan = date('F Y');

    $namaBulanIndonesia = [
        'January' => 'Januari',
        'February' => 'Februari',
        'March' => 'Maret',
        'April' => 'April',
        'May' => 'Mei',
        'June' => 'Juni',
        'July' => 'Juli',
        'August' => 'Agustus',
        'September' => 'September',
        'October' => 'Oktober',
        'November' => 'November',
        'December' => 'Desember'
    ];

    $labelBulan = str_replace(
        array_keys($namaBulanIndonesia),
        array_values($namaBulanIndonesia),
        $labelBulan
    );

    /*
    |--------------------------------------------------------------------------
    | STATISTIK KEHADIRAN BULAN INI
    |--------------------------------------------------------------------------
    */

    $stmtKehadiran = $pdo->prepare(
        "SELECT COUNT(DISTINCT tanggal)
         FROM absensi
         WHERE user_id = :user_id
           AND jenis_absensi = 'masuk'
           AND tanggal >= :awal_bulan
           AND tanggal < :akhir_bulan"
    );

    $stmtKehadiran->execute([
        ':user_id' => $userId,
        ':awal_bulan' => $awalBulan,
        ':akhir_bulan' => $awalBulanBerikutnya
    ]);

    $jumlahHariHadir = (int) $stmtKehadiran->fetchColumn();

    /*
    |--------------------------------------------------------------------------
    | STATISTIK KEGIATAN BULAN INI
    |--------------------------------------------------------------------------
    */

    $stmtJumlahKegiatan = $pdo->prepare(
        "SELECT COUNT(*)
         FROM absensi
         WHERE user_id = :user_id
           AND jenis_absensi = 'kegiatan'
           AND tanggal >= :awal_bulan
           AND tanggal < :akhir_bulan"
    );

    $stmtJumlahKegiatan->execute([
        ':user_id' => $userId,
        ':awal_bulan' => $awalBulan,
        ':akhir_bulan' => $awalBulanBerikutnya
    ]);

    $jumlahKegiatan = (int) $stmtJumlahKegiatan->fetchColumn();

    /*
    |--------------------------------------------------------------------------
    | ABSENSI HARI INI
    |--------------------------------------------------------------------------
    */

    $stmtAbsensiHariIni = $pdo->prepare(
        "SELECT
            jenis_absensi,
            waktu_absensi,
            status_verifikasi
         FROM absensi
         WHERE user_id = :user_id
           AND tanggal = :tanggal
           AND jenis_absensi IN ('masuk', 'pulang')
         ORDER BY waktu_absensi ASC"
    );

    $stmtAbsensiHariIni->execute([
        ':user_id' => $userId,
        ':tanggal' => $tanggalHariIni
    ]);

    $daftarAbsensiHariIni = $stmtAbsensiHariIni->fetchAll();

    $jamMasukHariIni = null;
    $jamPulangHariIni = null;

    foreach ($daftarAbsensiHariIni as $absensi) {

        $jenis = strtolower(
            trim((string) $absensi['jenis_absensi'])
        );

        $waktu = (string) $absensi['waktu_absensi'];

        if (
            $jenis === 'masuk' &&
            $jamMasukHariIni === null
        ) {
            $jamMasukHariIni = date(
                'H:i',
                strtotime($waktu)
            );
        }

        if ($jenis === 'pulang') {
            $jamPulangHariIni = date(
                'H:i',
                strtotime($waktu)
            );
        }
    }

    $statusAbsensiHariIni = (
        $jamMasukHariIni !== null
    ) ? 'Hadir' : 'Belum presensi';

    /*
    |--------------------------------------------------------------------------
    | KEGIATAN TERAKHIR
    |--------------------------------------------------------------------------
    |
    | Tidak lagi mengambil kategori_kegiatan.
    |--------------------------------------------------------------------------
    */

    $stmtKegiatanTerakhir = $pdo->prepare(
        "SELECT
            id,
            tanggal,
            waktu_absensi,
            keterangan,
            foto_path,
            latitude,
            longitude,
            status_verifikasi
         FROM absensi
         WHERE user_id = :user_id
           AND jenis_absensi = 'kegiatan'
         ORDER BY waktu_absensi DESC
         LIMIT 5"
    );

    $stmtKegiatanTerakhir->execute([
        ':user_id' => $userId
    ]);

    $daftarKegiatan = [];

    foreach ($stmtKegiatanTerakhir->fetchAll() as $kegiatan) {

        $keterangan = (string) (
            $kegiatan['keterangan'] ?? ''
        );

        $namaKegiatan = ekstrakNamaKegiatan($keterangan);

        $daftarKegiatan[] = [
            'id' => (string) $kegiatan['id'],
            'tanggal' => (string) $kegiatan['tanggal'],
            'waktu' => date(
                'H:i',
                strtotime($kegiatan['waktu_absensi'])
            ),
            'waktu_absensi' => (string) $kegiatan['waktu_absensi'],
            'nama_kegiatan' => $namaKegiatan,
            'keterangan' => $keterangan,
            'foto_path' => $kegiatan['foto_path'],
            'latitude' => $kegiatan['latitude'],
            'longitude' => $kegiatan['longitude'],
            'status_verifikasi' => $kegiatan['status_verifikasi']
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
             expires_at = DATE_ADD(
                 NOW(),
                 INTERVAL {$masaSesi} DAY
             )
         WHERE token_hash = :token_hash"
    );

    $stmtUpdateSesi->execute([
        ':token_hash' => $tokenHash
    ]);

    /*
    |--------------------------------------------------------------------------
    | SUSUN DATA DASHBOARD
    |--------------------------------------------------------------------------
    */

    $dataDashboard = [

        'profil' => [
            'user_id' => (string) $user['id'],
            'nik' => $user['nik'],
            'nama_lengkap' => $user['nama_lengkap'],
            'nomor_whatsapp' => $user['nomor_whatsapp'],
            'email' => $user['email'],
            'jabatan' => $user['jabatan'],
            'wilayah' => $user['wilayah'],
            'alamat' => $user['alamat'],
            'foto_profil' => $user['foto_profil'],
            'role_id' => (int) $user['role_id'],
            'role' => $user['nama_role'],
            'status' => $user['status']
        ],

        'ringkasan' => [
            'bulan' => $bulanIni,
            'label_bulan' => $labelBulan,
            'jumlah_hari_hadir' => $jumlahHariHadir,
            'jumlah_kegiatan' => $jumlahKegiatan
        ],

        'absensi_hari_ini' => [
            'tanggal' => $tanggalHariIni,
            'status' => $statusAbsensiHariIni,
            'jam_masuk' => $jamMasukHariIni,
            'jam_pulang' => $jamPulangHariIni
        ],

        'kegiatan_terakhir' => $daftarKegiatan,

        'jumlah_kegiatan_terakhir' => count($daftarKegiatan)
    ];

    /*
    |--------------------------------------------------------------------------
    | RESPONSE BERHASIL
    |--------------------------------------------------------------------------
    */

    jsonResponse(
        true,
        'Data dashboard Dukuh berhasil diambil.',
        $dataDashboard
    );

} catch (PDOException $e) {

    error_log(
        'SI ABSEN DASHBOARD DUKUH PDOException: '
        . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan database saat mengambil dashboard Dukuh.',
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        'SI ABSEN DASHBOARD DUKUH Throwable: '
        . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan pada server saat mengambil dashboard Dukuh.',
        null,
        500
    );
}
