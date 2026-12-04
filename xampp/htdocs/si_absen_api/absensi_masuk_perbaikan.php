
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

/*
|--------------------------------------------------------------------------
| SI ABSEN - PRESENSI MASUK
|--------------------------------------------------------------------------
| - Mendukung Pegawai dan Dukuh.
| - Waktu presensi menggunakan waktu asli dari perangkat.
| - Pegawai mengikuti jam masuk dan radius kantor.
| - Dukuh memiliki jam masuk fleksibel dan tanpa radius.
| - Foto mengikuti pengaturan wajib_foto.
| - Mendukung sinkronisasi offline.
| - sync_key bersifat idempotent untuk mencegah data ganda.
|--------------------------------------------------------------------------
*/

function jsonResponse(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {
    http_response_code($httpCode);

    echo json_encode([
        'success' => $success,
        'message' => $message,
        'data' => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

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

function hitungJarakMeter(
    float $lat1,
    float $lon1,
    float $lat2,
    float $lon2
): float {
    $earthRadius = 6371000.0;

    $dLat = deg2rad($lat2 - $lat1);
    $dLon = deg2rad($lon2 - $lon1);

    $a = sin($dLat / 2) ** 2
        + cos(deg2rad($lat1))
        * cos(deg2rad($lat2))
        * sin($dLon / 2) ** 2;

    $c = 2 * atan2(sqrt($a), sqrt(1 - $a));

    return $earthRadius * $c;
}

function ambilPengaturan(PDO $pdo): array
{
    $stmt = $pdo->query(
        'SELECT kunci, nilai FROM pengaturan_sistem'
    );

    $hasil = [];

    while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
        $hasil[(string) $row['kunci']] = trim((string) $row['nilai']);
    }

    return $hasil;
}

function nilaiPengaturan(
    array $pengaturan,
    string $kunci,
    string $default
): string {
    if (
        !array_key_exists($kunci, $pengaturan)
        || trim((string) $pengaturan[$kunci]) === ''
    ) {
        return $default;
    }

    return trim((string) $pengaturan[$kunci]);
}

function hapusFotoJikaAda(?string $pathFoto): void
{
    if (
        $pathFoto !== null
        && $pathFoto !== ''
        && is_file($pathFoto)
    ) {
        @unlink($pathFoto);
    }
}

function validasiWaktuPresensi(string $waktu): ?DateTime
{
    $tanggalWaktu = DateTime::createFromFormat(
        '!Y-m-d H:i:s',
        $waktu,
        new DateTimeZone('Asia/Jakarta')
    );

    $errors = DateTime::getLastErrors();

    if (
        $tanggalWaktu === false
        || (
            $errors !== false
            && (
                $errors['warning_count'] > 0
                || $errors['error_count'] > 0
            )
        )
        || $tanggalWaktu->format('Y-m-d H:i:s') !== $waktu
    ) {
        return null;
    }

    return $tanggalWaktu;
}

function normalisasiJam(string $jam): ?string
{
    $jam = trim($jam);

    if (!preg_match('/^([01]\d|2[0-3]):([0-5]\d)(:[0-5]\d)?$/', $jam)) {
        return null;
    }

    return strlen($jam) === 5 ? $jam . ':00' : $jam;
}

/*
|--------------------------------------------------------------------------
| VALIDASI METHOD
|--------------------------------------------------------------------------
*/

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    jsonResponse(
        false,
        'Method tidak diizinkan. Gunakan POST.',
        null,
        405
    );
}

/*
|--------------------------------------------------------------------------
| KONFIGURASI DATABASE DAN LOKASI KANTOR
|--------------------------------------------------------------------------
*/

$host = 'localhost';
$dbname = 'si_absen';
$dbUser = 'root';
$dbPassword = '';

$latitudeKantor = -7.649075;
$longitudeKantor = 110.3923238;

$batasFoto = 5 * 1024 * 1024;

$folderFoto = __DIR__
    . DIRECTORY_SEPARATOR . 'uploads'
    . DIRECTORY_SEPARATOR . 'absensi'
    . DIRECTORY_SEPARATOR;

$pdo = null;
$pathFoto = null;
$pathRelatifFoto = null;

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
    | PENGATURAN SISTEM
    |--------------------------------------------------------------------------
    */

    $pengaturan = ambilPengaturan($pdo);

    $radiusPegawai = (float) nilaiPengaturan(
        $pengaturan,
        'radius_absensi_meter',
        '100'
    );

    if ($radiusPegawai < 0) {
        $radiusPegawai = 100;
    }

    $validasiGps = (
        nilaiPengaturan($pengaturan, 'validasi_gps', '1') === '1'
    );

    $wajibFoto = (
        nilaiPengaturan($pengaturan, 'wajib_foto', '1') === '1'
    );

    $masaSesi = (int) nilaiPengaturan(
        $pengaturan,
        'masa_sesi_tidak_aktif',
        '7'
    );

    if ($masaSesi < 1) {
        $masaSesi = 7;
    }

    $masaSesi = min($masaSesi, 365);

    $jamMasukPegawai = nilaiPengaturan(
        $pengaturan,
        'jam_masuk_pegawai',
        nilaiPengaturan($pengaturan, 'jam_masuk', '08:00')
    );

    /*
    |--------------------------------------------------------------------------
    | VALIDASI TOKEN
    |--------------------------------------------------------------------------
    */

    $authorization = getAuthorizationHeader();

    if (!preg_match('/^Bearer\s+(.+)$/i', $authorization, $matches)) {
        jsonResponse(false, 'Token tidak ditemukan.', null, 401);
    }

    $token = trim($matches[1]);

    if ($token === '') {
        jsonResponse(false, 'Token tidak valid.', null, 401);
    }

    $tokenHash = hash('sha256', $token);

    /*
    |--------------------------------------------------------------------------
    | VALIDASI SESI
    |--------------------------------------------------------------------------
    */

    $stmtSesi = $pdo->prepare(
        'SELECT user_id, token_hash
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
            'Sesi tidak ditemukan atau sudah kedaluwarsa.',
            null,
            401
        );
    }

    $userId = (int) $sesi['user_id'];

    /*
    |--------------------------------------------------------------------------
    | DATA PENGGUNA
    |--------------------------------------------------------------------------
    */

    $stmtUser = $pdo->prepare(
        'SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS role
         FROM users u
         INNER JOIN roles r ON r.id = u.role_id
         WHERE u.id = :id
         LIMIT 1'
    );

    $stmtUser->execute([
        ':id' => $userId
    ]);

    $user = $stmtUser->fetch();

    if (!$user) {
        jsonResponse(
            false,
            'Data pengguna tidak ditemukan.',
            null,
            404
        );
    }

    $role = strtolower(trim((string) $user['role']));

    if (!in_array($role, ['pegawai', 'dukuh'], true)) {
        jsonResponse(
            false,
            'Akun tidak memiliki akses presensi masuk.',
            null,
            403
        );
    }

    /*
    |--------------------------------------------------------------------------
    | DATA FORM PRESENSI
    |--------------------------------------------------------------------------
    */

    $syncKey = trim((string) ($_POST['sync_key'] ?? ''));

    $latitudeInput = $_POST['latitude'] ?? null;
    $longitudeInput = $_POST['longitude'] ?? null;
    $akurasiInput = $_POST['akurasi_lokasi'] ?? null;

    $keterangan = trim((string) ($_POST['keterangan'] ?? ''));

    $waktuPresensiInput = trim(
        (string) ($_POST['waktu_presensi'] ?? '')
    );

    /*
    |--------------------------------------------------------------------------
    | VALIDASI SYNC KEY
    |--------------------------------------------------------------------------
    */

    if (
        $syncKey === ''
        || strlen($syncKey) !== 36
        || !preg_match(
            '/^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$/',
            $syncKey
        )
    ) {
        jsonResponse(
            false,
            'Format sync key tidak valid.',
            null,
            422
        );
    }

    /*
    |--------------------------------------------------------------------------
    | CEK DATA DUPLIKAT
    |--------------------------------------------------------------------------
    */

    $stmtDuplikat = $pdo->prepare(
        'SELECT
            id,
            sync_key,
            user_id,
            jenis_absensi,
            tanggal,
            waktu_absensi,
            status_verifikasi,
            foto_path
         FROM absensi
         WHERE sync_key = :sync_key
         LIMIT 1'
    );

    $stmtDuplikat->execute([
        ':sync_key' => $syncKey
    ]);

    $dataDuplikat = $stmtDuplikat->fetch();

    if ($dataDuplikat) {

        if (
            (int) $dataDuplikat['user_id'] !== $userId
            || $dataDuplikat['jenis_absensi'] !== 'masuk'
        ) {
            jsonResponse(
                false,
                'Sync key sudah digunakan oleh data presensi lain.',
                null,
                409
            );
        }

        $waktuTersimpan = new DateTime(
            $dataDuplikat['waktu_absensi'],
            new DateTimeZone('Asia/Jakarta')
        );

        jsonResponse(
            true,
            'Presensi masuk sudah tersimpan sebelumnya.',
            [
                'absensi_id' => (int) $dataDuplikat['id'],
                'sync_key' => $dataDuplikat['sync_key'],
                'user_id' => $userId,
                'jenis_absensi' => 'masuk',
                'tanggal' => $dataDuplikat['tanggal'],
                'waktu' => $waktuTersimpan->format('H:i:s'),
                'waktu_presensi' => $waktuTersimpan->format('Y-m-d H:i:s'),
                'status_verifikasi' => $dataDuplikat['status_verifikasi'],
                'foto_path' => $dataDuplikat['foto_path'],
                'sudah_tersimpan' => true
            ]
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI WAKTU ASLI PRESENSI
    |--------------------------------------------------------------------------
    */

    if ($waktuPresensiInput === '') {
        jsonResponse(
            false,
            'Waktu asli presensi wajib dikirim oleh aplikasi.',
            null,
            422
        );
    }

    $tanggalWaktuPresensi = validasiWaktuPresensi(
        $waktuPresensiInput
    );

    if ($tanggalWaktuPresensi === null) {
        jsonResponse(
            false,
            'Format waktu presensi tidak valid. Gunakan YYYY-MM-DD HH:MM:SS.',
            null,
            422
        );
    }

    $waktuServer = new DateTime(
        'now',
        new DateTimeZone('Asia/Jakarta')
    );

    if (
        $tanggalWaktuPresensi->getTimestamp()
        > $waktuServer->getTimestamp() + 300
    ) {
        jsonResponse(
            false,
            'Waktu presensi tidak boleh lebih dari 5 menit di masa depan.',
            null,
            422
        );
    }

    $tanggalPresensi = $tanggalWaktuPresensi->format('Y-m-d');
    $waktuPresensi = $tanggalWaktuPresensi->format('H:i:s');

    /*
    |--------------------------------------------------------------------------
    | VALIDASI JAM MASUK PEGAWAI
    |--------------------------------------------------------------------------
    */

    if ($role === 'pegawai') {

        $jamMasukNormal = normalisasiJam($jamMasukPegawai);

        if ($jamMasukNormal === null) {
            jsonResponse(
                false,
                'Pengaturan jam masuk Pegawai tidak valid.',
                null,
                500
            );
        }

        if ($waktuPresensi < $jamMasukNormal) {
            jsonResponse(
                false,
                'Presensi masuk Pegawai hanya dapat dilakukan mulai pukul '
                    . $jamMasukNormal . ' WIB.',
                [
                    'waktu_presensi' => $waktuPresensi,
                    'jam_mulai' => $jamMasukNormal
                ],
                403
            );
        }
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI GPS
    |--------------------------------------------------------------------------
    */

    if (
        $latitudeInput === null
        || $longitudeInput === null
        || $latitudeInput === ''
        || $longitudeInput === ''
        || !is_numeric($latitudeInput)
        || !is_numeric($longitudeInput)
    ) {
        jsonResponse(
            false,
            'Latitude dan longitude wajib diisi dengan format yang valid.',
            null,
            422
        );
    }

    $latitude = (float) $latitudeInput;
    $longitude = (float) $longitudeInput;

    if (
        $latitude < -90
        || $latitude > 90
        || $longitude < -180
        || $longitude > 180
    ) {
        jsonResponse(
            false,
            'Koordinat GPS tidak valid.',
            null,
            422
        );
    }

    if (
        $akurasiInput !== null
        && $akurasiInput !== ''
        && !is_numeric($akurasiInput)
    ) {
        jsonResponse(
            false,
            'Format akurasi lokasi tidak valid.',
            null,
            422
        );
    }

    $akurasiLokasi = (
        $akurasiInput !== null
        && $akurasiInput !== ''
    ) ? (float) $akurasiInput : null;

    if (
        $akurasiLokasi !== null
        && $akurasiLokasi < 0
    ) {
        jsonResponse(
            false,
            'Akurasi lokasi tidak valid.',
            null,
            422
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI RADIUS
    |--------------------------------------------------------------------------
    */

    $jarakDariKantor = hitungJarakMeter(
        $latitude,
        $longitude,
        $latitudeKantor,
        $longitudeKantor
    );

    if (
        $role === 'pegawai'
        && $validasiGps
        && $jarakDariKantor > $radiusPegawai
    ) {
        jsonResponse(
            false,
            'Lokasi berada di luar radius presensi kantor.',
            [
                'jarak_meter' => round($jarakDariKantor, 2),
                'radius_maksimal_meter' => $radiusPegawai
            ],
            403
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI FOTO
    |--------------------------------------------------------------------------
    */

    $foto = $_FILES['foto'] ?? null;
    $ekstensiFoto = null;

    if ($wajibFoto) {

        if (!is_array($foto)) {
            jsonResponse(
                false,
                'Foto presensi wajib diunggah.',
                null,
                422
            );
        }

        $errorFoto = (int) ($foto['error'] ?? UPLOAD_ERR_NO_FILE);

        if ($errorFoto === UPLOAD_ERR_NO_FILE) {
            jsonResponse(
                false,
                'Foto presensi wajib diunggah.',
                null,
                422
            );
        }

        if ($errorFoto !== UPLOAD_ERR_OK) {
            jsonResponse(
                false,
                'Upload foto gagal.',
                ['kode_upload' => $errorFoto],
                422
            );
        }

        if (
            !isset($foto['tmp_name'])
            || !is_uploaded_file($foto['tmp_name'])
            || (int) ($foto['size'] ?? 0) <= 0
        ) {
            jsonResponse(
                false,
                'File foto tidak valid.',
                null,
                422
            );
        }

        if ((int) $foto['size'] > $batasFoto) {
            jsonResponse(
                false,
                'Ukuran foto maksimal 5 MB.',
                null,
                422
            );
        }

        if (!class_exists('finfo')) {
            jsonResponse(
                false,
                'Server belum mendukung pemeriksaan format foto.',
                null,
                500
            );
        }

        $finfo = new finfo(FILEINFO_MIME_TYPE);
        $mime = $finfo->file($foto['tmp_name']);

        $ekstensiMap = [
            'image/jpeg' => 'jpg',
            'image/png' => 'png',
            'image/webp' => 'webp'
        ];

        if (!isset($ekstensiMap[$mime])) {
            jsonResponse(
                false,
                'Format foto harus JPG, PNG, atau WEBP.',
                null,
                422
            );
        }

        $ekstensiFoto = $ekstensiMap[$mime];

    } else {

        if (
            is_array($foto)
            && (int) ($foto['error'] ?? UPLOAD_ERR_NO_FILE)
                !== UPLOAD_ERR_NO_FILE
        ) {
            if (
                (int) $foto['error'] !== UPLOAD_ERR_OK
                || !isset($foto['tmp_name'])
                || !is_uploaded_file($foto['tmp_name'])
            ) {
                jsonResponse(
                    false,
                    'File foto tidak valid.',
                    null,
                    422
                );
            }

            $finfo = new finfo(FILEINFO_MIME_TYPE);
            $mime = $finfo->file($foto['tmp_name']);

            $ekstensiMap = [
                'image/jpeg' => 'jpg',
                'image/png' => 'png',
                'image/webp' => 'webp'
            ];

            if (!isset($ekstensiMap[$mime])) {
                jsonResponse(
                    false,
                    'Format foto harus JPG, PNG, atau WEBP.',
                    null,
                    422
                );
            }

            $ekstensiFoto = $ekstensiMap[$mime];
        }
    }

    /*
    |--------------------------------------------------------------------------
    | CEK PRESENSI MASUK HARIAN
    |--------------------------------------------------------------------------
    */

    $stmtMasuk = $pdo->prepare(
        'SELECT id
         FROM absensi
         WHERE user_id = :user_id
           AND tanggal = :tanggal
           AND jenis_absensi = :jenis_absensi
         LIMIT 1'
    );

    $stmtMasuk->execute([
        ':user_id' => $userId,
        ':tanggal' => $tanggalPresensi,
        ':jenis_absensi' => 'masuk'
    ]);

    if ($stmtMasuk->fetch()) {
        jsonResponse(
            false,
            'Kamu sudah melakukan presensi masuk pada tanggal tersebut.',
            [
                'tanggal' => $tanggalPresensi,
                'jenis_absensi' => 'masuk'
            ],
            409
        );
    }

    /*
    |--------------------------------------------------------------------------
    | PERSIAPAN FOTO
    |--------------------------------------------------------------------------
    */

    if ($ekstensiFoto !== null) {

        if (
            !is_dir($folderFoto)
            && !mkdir($folderFoto, 0775, true)
            && !is_dir($folderFoto)
        ) {
            jsonResponse(
                false,
                'Folder foto tidak dapat dibuat.',
                null,
                500
            );
        }

        $namaFoto = 'masuk_' . $userId . '_'
            . date('Ymd_His') . '_'
            . bin2hex(random_bytes(4)) . '.'
            . $ekstensiFoto;

        $pathFoto = $folderFoto . $namaFoto;
        $pathRelatifFoto = 'uploads/absensi/' . $namaFoto;
    }

    /*
    |--------------------------------------------------------------------------
    | SIMPAN PRESENSI
    |--------------------------------------------------------------------------
    */

    $pdo->beginTransaction();

    if ($ekstensiFoto !== null) {
        if (!move_uploaded_file($foto['tmp_name'], $pathFoto)) {
            $pdo->rollBack();
            $pathFoto = null;

            jsonResponse(
                false,
                'Foto gagal disimpan ke server.',
                null,
                500
            );
        }
    }

    /*
    |--------------------------------------------------------------------------
    | INSERT SESUAI STRUKTUR TABEL ABSENSI
    |--------------------------------------------------------------------------
    | Tidak menggunakan kategori_kegiatan karena kolom tersebut
    | memang tidak tersedia di database.
    |--------------------------------------------------------------------------
    */

    $queryInsert = '
        INSERT INTO absensi (
            sync_key,
            user_id,
            tanggal,
            waktu_absensi,
            jenis_absensi,
            keterangan,
            foto_path,
            latitude,
            longitude,
            akurasi_lokasi,
            jarak_meter,
            status_verifikasi
        ) VALUES (
            :sync_key,
            :user_id,
            :tanggal,
            :waktu_absensi,
            :jenis_absensi,
            :keterangan,
            :foto_path,
            :latitude,
            :longitude,
            :akurasi_lokasi,
            :jarak_meter,
            :status_verifikasi
        )
    ';

    $stmtInsert = $pdo->prepare($queryInsert);

    $stmtInsert->execute([
        ':sync_key' => $syncKey,
        ':user_id' => $userId,
        ':tanggal' => $tanggalPresensi,
        ':waktu_absensi' => $tanggalWaktuPresensi->format('Y-m-d H:i:s'),
        ':jenis_absensi' => 'masuk',
        ':keterangan' => ($keterangan !== '') ? $keterangan : null,
        ':foto_path' => $pathRelatifFoto ?? '',
        ':latitude' => $latitude,
        ':longitude' => $longitude,
        ':akurasi_lokasi' => $akurasiLokasi,
        ':jarak_meter' => round($jarakDariKantor, 2),
        ':status_verifikasi' => 'valid'
    ]);

    $absensiId = (int) $pdo->lastInsertId();

    /*
    |--------------------------------------------------------------------------
    | PERBARUI MASA SESI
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

    $pdo->commit();

    /*
    |--------------------------------------------------------------------------
    | RESPONS BERHASIL
    |--------------------------------------------------------------------------
    */

    jsonResponse(
        true,
        'Presensi masuk berhasil disimpan.',
        [
            'absensi_id' => $absensiId,
            'sync_key' => $syncKey,
            'user_id' => $userId,
            'nik' => $user['nik'] ?? null,
            'nama_lengkap' => $user['nama_lengkap'] ?? null,
            'role' => $user['role'],
            'jenis_absensi' => 'masuk',
            'tanggal' => $tanggalPresensi,
            'waktu' => $waktuPresensi,
            'waktu_presensi' => $tanggalWaktuPresensi->format('Y-m-d H:i:s'),
            'latitude' => $latitude,
            'longitude' => $longitude,
            'akurasi_lokasi' => $akurasiLokasi,
            'jarak_dari_kantor_meter' => round($jarakDariKantor, 2),
            'validasi_gps_aktif' => $validasiGps,
            'radius_maksimal_meter' => (
                $role === 'pegawai' && $validasiGps
            ) ? $radiusPegawai : null,
            'wajib_foto' => $wajibFoto,
            'foto_path' => $pathRelatifFoto,
            'status_verifikasi' => 'valid',
            'sudah_tersimpan' => true
        ]
    );

} catch (PDOException $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    hapusFotoJikaAda($pathFoto);

    error_log(
        'SI ABSEN MASUK PDOException: ' . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan saat menyimpan presensi. Periksa struktur database.',
        null,
        500
    );

} catch (Throwable $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    hapusFotoJikaAda($pathFoto);

    error_log(
        'SI ABSEN MASUK Throwable: ' . $e->getMessage()
    );

    jsonResponse(
        false,
        'Terjadi kesalahan pada server saat memproses presensi.',
        null,
        500
    );
}
