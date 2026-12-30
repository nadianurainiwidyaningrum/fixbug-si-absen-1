
<?php

require_once __DIR__ . "/config/database.php";

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

/*
|--------------------------------------------------------------------------
| SI ABSEN - DASHBOARD DUKUH
|--------------------------------------------------------------------------
| - Khusus akun Dukuh (role_id = 3).
| - Profil dari tabel users.
| - Absensi masuk dan pulang dari tabel absensi.
| - Jumlah kegiatan dan kegiatan terakhir dari kegiatan_dusun.
| - Tidak menggunakan data dummy.
| - Validasi token dan masa sesi tetap diterapkan.
|--------------------------------------------------------------------------
*/

function response($success, $message, $data = null, $statusCode = 200)
{
    http_response_code($statusCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

/*
|--------------------------------------------------------------------------
| VALIDASI METHOD
|--------------------------------------------------------------------------
*/

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    response(false, "Gunakan metode GET.", null, 405);
}

/*
|--------------------------------------------------------------------------
| AMBIL TOKEN
|--------------------------------------------------------------------------
*/

$headers = function_exists("getallheaders")
    ? getallheaders()
    : [];

$authorization = "";

foreach ($headers as $key => $value) {
    if (strtolower($key) === "authorization") {
        $authorization = $value;
        break;
    }
}

if ($authorization === "") {
    $authorization = $_SERVER["HTTP_AUTHORIZATION"]
        ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
        ?? "";
}

if (!preg_match('/Bearer\s+(\S+)/i', $authorization, $matches)) {
    response(false, "Token autentikasi tidak ditemukan.", null, 401);
}

$token = trim($matches[1]);

if ($token === "") {
    response(false, "Token tidak valid.", null, 401);
}

/*
|--------------------------------------------------------------------------
| PROSES DASHBOARD
|--------------------------------------------------------------------------
*/

try {

    $database = new Database();
    $connection = $database->getConnection();

    $connection->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    /*
    |--------------------------------------------------------------------------
    | PENGATURAN MASA SESI
    |--------------------------------------------------------------------------
    */

    $inactiveDays = 7;

    $settingQuery = "
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ";

    $settingStatement = $connection->prepare($settingQuery);

    $settingStatement->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $setting = $settingStatement->fetch(PDO::FETCH_ASSOC);

    if ($setting && is_numeric($setting["nilai"])) {

        $configuredDays = (int) $setting["nilai"];

        if ($configuredDays >= 1 && $configuredDays <= 365) {
            $inactiveDays = $configuredDays;
        }
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI TOKEN DAN AKUN DUKUH
    |--------------------------------------------------------------------------
    */

    $tokenHash = hash("sha256", $token);

    $now = date("Y-m-d H:i:s");

    $inactiveLimit = date(
        "Y-m-d H:i:s",
        strtotime("-{$inactiveDays} days")
    );

    $sessionQuery = "
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nik,
            u.nama_lengkap,
            u.nomor_whatsapp,
            u.email,
            u.jabatan,
            u.wilayah,
            u.alamat,
            u.foto_profil,
            u.role_id,
            r.nama_role AS role,
            u.status

        FROM user_sessions us

        INNER JOIN users u
            ON u.id = us.user_id

        INNER JOIN roles r
            ON r.id = u.role_id

        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :inactive_limit

        LIMIT 1
    ";

    $sessionStatement = $connection->prepare($sessionQuery);

    $sessionStatement->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":inactive_limit" => $inactiveLimit
    ]);

    $user = $sessionStatement->fetch(PDO::FETCH_ASSOC);

    if (!$user) {
        response(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI STATUS DAN ROLE
    |--------------------------------------------------------------------------
    */

    if (strtolower(trim($user["status"])) !== "aktif") {
        response(false, "Akun Dukuh tidak aktif.", null, 403);
    }

    if ((int) $user["role_id"] !== 3) {
        response(
            false,
            "Akses dashboard hanya diperbolehkan untuk akun Dukuh.",
            null,
            403
        );
    }

    /*
    |--------------------------------------------------------------------------
    | DATA PROFIL
    |--------------------------------------------------------------------------
    */

    $profil = [
        "user_id" => (string) $user["user_id"],
        "nik" => (string) ($user["nik"] ?? ""),
        "nama_lengkap" => (string) ($user["nama_lengkap"] ?? ""),
        "nomor_whatsapp" => (string) ($user["nomor_whatsapp"] ?? ""),
        "email" => (string) ($user["email"] ?? ""),
        "jabatan" => (string) ($user["jabatan"] ?? ""),
        "wilayah" => (string) ($user["wilayah"] ?? ""),
        "alamat" => (string) ($user["alamat"] ?? ""),
        "foto_profil" => (string) ($user["foto_profil"] ?? ""),
        "role_id" => (int) $user["role_id"],
        "role" => (string) $user["role"],
        "status" => (string) $user["status"]
    ];

    /*
    |--------------------------------------------------------------------------
    | PERIODE ABSENSI
    |--------------------------------------------------------------------------
    */

    $today = date("Y-m-d");

    $monthStart = date("Y-m-01");

    $nextMonth = date(
        "Y-m-d",
        strtotime("first day of next month")
    );

    /*
    |--------------------------------------------------------------------------
    | REKAP ABSENSI MASUK DAN PULANG
    |--------------------------------------------------------------------------
    */

    $summaryQuery = "
        SELECT

            COUNT(
                DISTINCT CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN tanggal
                END
            ) AS jumlah_hari_hadir,

            MAX(
                CASE
                    WHEN tanggal = :tanggal_masuk
                     AND jenis_absensi = 'masuk'
                    THEN waktu_absensi
                END
            ) AS jam_masuk,

            MAX(
                CASE
                    WHEN tanggal = :tanggal_pulang
                     AND jenis_absensi = 'pulang'
                    THEN waktu_absensi
                END
            ) AS jam_pulang

        FROM absensi

        WHERE user_id = :user_id
          AND tanggal >= :month_start
          AND tanggal < :next_month
    ";

    $summaryStatement = $connection->prepare($summaryQuery);

    $summaryStatement->execute([
        ":tanggal_masuk" => $today,
        ":tanggal_pulang" => $today,
        ":user_id" => $user["user_id"],
        ":month_start" => $monthStart,
        ":next_month" => $nextMonth
    ]);

    $summary = $summaryStatement->fetch(PDO::FETCH_ASSOC);

    /*
    |--------------------------------------------------------------------------
    | JUMLAH KEGIATAN BULANAN
    |--------------------------------------------------------------------------
    | Data kegiatan berasal dari tabel kegiatan_dusun.
    |--------------------------------------------------------------------------
    */

    $activityCountQuery = "
        SELECT COUNT(*) AS jumlah_kegiatan

        FROM kegiatan_dusun

        WHERE user_id = :user_id
          AND tanggal_kegiatan >= :month_start
          AND tanggal_kegiatan < :next_month
    ";

    $activityCountStatement = $connection->prepare(
        $activityCountQuery
    );

    $activityCountStatement->execute([
        ":user_id" => $user["user_id"],
        ":month_start" => $monthStart,
        ":next_month" => $nextMonth
    ]);

    $activityCount = $activityCountStatement->fetch(PDO::FETCH_ASSOC);

    /*
    |--------------------------------------------------------------------------
    | STATUS ABSENSI HARI INI
    |--------------------------------------------------------------------------
    */

    $jamMasuk = $summary["jam_masuk"] ?? null;
    $jamPulang = $summary["jam_pulang"] ?? null;

    if (!empty($jamPulang)) {
        $statusAbsensi = "Sudah Pulang";
    } elseif (!empty($jamMasuk)) {
        $statusAbsensi = "Sudah Masuk";
    } else {
        $statusAbsensi = "Belum Absen";
    }

    $absensiHariIni = [
        "tanggal" => $today,
        "status" => $statusAbsensi,
        "jam_masuk" => $jamMasuk,
        "jam_pulang" => $jamPulang
    ];

    /*
    |--------------------------------------------------------------------------
    | REKAP BULANAN
    |--------------------------------------------------------------------------
    */

    $namaBulan = [
        1 => "Januari",
        2 => "Februari",
        3 => "Maret",
        4 => "April",
        5 => "Mei",
        6 => "Juni",
        7 => "Juli",
        8 => "Agustus",
        9 => "September",
        10 => "Oktober",
        11 => "November",
        12 => "Desember"
    ];

    $bulan = (int) date("n");

    $ringkasan = [
        "bulan" => date("Y-m"),
        "label_bulan" => $namaBulan[$bulan] . " " . date("Y"),
        "jumlah_hari_hadir" => (int) (
            $summary["jumlah_hari_hadir"] ?? 0
        ),
        "jumlah_kegiatan" => (int) (
            $activityCount["jumlah_kegiatan"] ?? 0
        )
    ];

    /*
    |--------------------------------------------------------------------------
    | KEGIATAN TERAKHIR
    |--------------------------------------------------------------------------
    | Data diambil dari tabel kegiatan_dusun.
    |
    | Kolom database:
    | id
    | user_id
    | nama_kegiatan
    | tanggal_kegiatan
    | lokasi
    | latitude
    | longitude
    | deskripsi
    | foto_path
    | status
    | catatan_admin
    | created_at
    | updated_at
    |--------------------------------------------------------------------------
    */

    $activityQuery = "
        SELECT
            id,
            nama_kegiatan,
            tanggal_kegiatan,
            lokasi,
            latitude,
            longitude,
            deskripsi,
            foto_path,
            status,
            created_at

        FROM kegiatan_dusun

        WHERE user_id = :user_id

        ORDER BY tanggal_kegiatan DESC, created_at DESC

        LIMIT 5
    ";

    $activityStatement = $connection->prepare($activityQuery);

    $activityStatement->execute([
        ":user_id" => $user["user_id"]
    ]);

    $activityRows = $activityStatement->fetchAll(PDO::FETCH_ASSOC);

    $kegiatanTerakhir = [];

    foreach ($activityRows as $activity) {

        $createdAt = $activity["created_at"] ?? "";

        $waktu = "";

        if (!empty($createdAt)) {
            $timestamp = strtotime($createdAt);

            if ($timestamp !== false) {
                $waktu = date("H:i:s", $timestamp);
            }
        }

        $kegiatanTerakhir[] = [
            "id" => (string) $activity["id"],

            "tanggal" => (string) (
                $activity["tanggal_kegiatan"] ?? ""
            ),

            "waktu" => $waktu,

            "waktu_absensi" => (string) $createdAt,

            "nama_kegiatan" => (string) (
                $activity["nama_kegiatan"] ?? ""
            ),

            "kategori_kegiatan" => "",

            "keterangan" => (string) (
                $activity["deskripsi"] ?? ""
            ),

            "foto_path" => (string) (
                $activity["foto_path"] ?? ""
            ),

            "latitude" => (string) (
                $activity["latitude"] ?? ""
            ),

            "longitude" => (string) (
                $activity["longitude"] ?? ""
            ),

            "status_verifikasi" => (string) (
                $activity["status"] ?? ""
            )
        ];
    }

    /*
    |--------------------------------------------------------------------------
    | PERBARUI SESSION
    |--------------------------------------------------------------------------
    */

    $newExpiresAt = date(
        "Y-m-d H:i:s",
        strtotime("+{$inactiveDays} days")
    );

    $updateSessionQuery = "
        UPDATE user_sessions

        SET
            last_activity_at = NOW(),
            expires_at = :expires_at

        WHERE id = :session_id
          AND revoked_at IS NULL
          AND expires_at > :now
          AND last_activity_at > :inactive_limit
    ";

    $updateSessionStatement = $connection->prepare(
        $updateSessionQuery
    );

    $updateSessionStatement->execute([
        ":expires_at" => $newExpiresAt,
        ":session_id" => $user["session_id"],
        ":now" => $now,
        ":inactive_limit" => $inactiveLimit
    ]);

    if ($updateSessionStatement->rowCount() < 1) {
        response(
            false,
            "Sesi sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    /*
    |--------------------------------------------------------------------------
    | RESPONSE DASHBOARD DUKUH
    |--------------------------------------------------------------------------
    */

    response(
        true,
        "Data dashboard Dukuh berhasil diambil.",
        [
            "profil" => $profil,

            "ringkasan" => $ringkasan,

            "absensi_hari_ini" => $absensiHariIni,

            "kegiatan_terakhir" => $kegiatanTerakhir,

            "jumlah_kegiatan_terakhir" => count($kegiatanTerakhir)
        ]
    );

} catch (PDOException $exception) {

    error_log(
        "Dashboard Dukuh PDO error: " .
        $exception->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada database.",
        null,
        500
    );

} catch (Throwable $exception) {

    error_log(
        "Dashboard Dukuh server error: " .
        $exception->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
