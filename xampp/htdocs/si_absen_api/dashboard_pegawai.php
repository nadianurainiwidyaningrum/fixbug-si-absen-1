
<?php

require_once __DIR__ . "/config/database.php";

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

/*
|--------------------------------------------------------------------------
| RESPONSE JSON
|--------------------------------------------------------------------------
*/

function response($success, $message, $data = null, $statusCode = 200)
{
    http_response_code($statusCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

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
| AMBIL TOKEN BEARER
|--------------------------------------------------------------------------
*/

$headers = function_exists("getallheaders")
    ? getallheaders()
    : [];

$authorization =
    $headers["Authorization"]
    ?? $headers["authorization"]
    ?? $_SERVER["HTTP_AUTHORIZATION"]
    ?? "";

if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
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

    $tokenHash = hash("sha256", $token);

    $now = date("Y-m-d H:i:s");

    $inactiveLimit = date(
        "Y-m-d H:i:s",
        strtotime("-7 days")
    );

    /*
    |--------------------------------------------------------------------------
    | VALIDASI SESSION DAN DATA PENGGUNA
    |--------------------------------------------------------------------------
    */

    $sessionQuery = "
        SELECT
            us.id AS session_id,
            us.user_id,
            us.last_activity_at,
            us.expires_at,
            u.nik,
            u.nama_lengkap,
            u.status AS status_akun,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        INNER JOIN roles r ON r.id = u.role_id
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
    | VALIDASI STATUS AKUN
    |--------------------------------------------------------------------------
    */

    if (strtolower(trim($user["status_akun"])) !== "aktif") {
        response(false, "Akun tidak aktif.", null, 403);
    }

    /*
    |--------------------------------------------------------------------------
    | VALIDASI ROLE
    |--------------------------------------------------------------------------
    */

    $role = strtolower(trim($user["nama_role"]));

    if ($role !== "pegawai" && $role !== "dukuh") {
        response(
            false,
            "Akses dashboard ini hanya untuk Pegawai dan Dukuh.",
            null,
            403
        );
    }

    /*
    |--------------------------------------------------------------------------
    | PERIODE TANGGAL
    |--------------------------------------------------------------------------
    */

    $today = date("Y-m-d");
    $monthStart = date("Y-m-01");
    $nextMonth = date("Y-m-d", strtotime("first day of next month"));

    /*
    |--------------------------------------------------------------------------
    | AMBIL REKAP ABSENSI
    |--------------------------------------------------------------------------
    */

    $summaryQuery = "
        SELECT

            COUNT(
                DISTINCT CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN tanggal
                END
            ) AS total_hari_hadir,

            SUM(
                CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN 1 ELSE 0
                END
            ) AS total_masuk,

            SUM(
                CASE
                    WHEN jenis_absensi = 'pulang'
                    THEN 1 ELSE 0
                END
            ) AS total_pulang,

            SUM(
                CASE
                    WHEN jenis_absensi = 'kegiatan'
                    THEN 1 ELSE 0
                END
            ) AS total_kegiatan,

            MAX(
                CASE
                    WHEN tanggal = :today_masuk
                     AND jenis_absensi = 'masuk'
                    THEN waktu_absensi
                END
            ) AS jam_masuk_hari_ini,

            MAX(
                CASE
                    WHEN tanggal = :today_pulang
                     AND jenis_absensi = 'pulang'
                    THEN waktu_absensi
                END
            ) AS jam_pulang_hari_ini,

            SUM(
                CASE
                    WHEN tanggal = :today_kegiatan
                     AND jenis_absensi = 'kegiatan'
                    THEN 1 ELSE 0
                END
            ) AS kegiatan_hari_ini

        FROM absensi

        WHERE user_id = :user_id
          AND tanggal >= :month_start
          AND tanggal < :next_month
    ";

    $summaryStatement = $connection->prepare($summaryQuery);

    $summaryStatement->execute([
        ":today_masuk" => $today,
        ":today_pulang" => $today,
        ":today_kegiatan" => $today,
        ":user_id" => $user["user_id"],
        ":month_start" => $monthStart,
        ":next_month" => $nextMonth
    ]);

    $summary = $summaryStatement->fetch(PDO::FETCH_ASSOC);

    /*
    |--------------------------------------------------------------------------
    | STATUS ABSENSI HARI INI
    |--------------------------------------------------------------------------
    */

    $sudahMasuk = !empty($summary["jam_masuk_hari_ini"]);
    $sudahPulang = !empty($summary["jam_pulang_hari_ini"]);

    $totalKegiatanHariIni = (int) (
        $summary["kegiatan_hari_ini"] ?? 0
    );

    /*
    |--------------------------------------------------------------------------
    | PERPANJANG SESSION
    |--------------------------------------------------------------------------
    */

    $updateSessionQuery = "
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity,
            expires_at = :expires_at
        WHERE id = :session_id
    ";

    $updateSessionStatement = $connection->prepare(
        $updateSessionQuery
    );

    $updateSessionStatement->execute([
        ":last_activity" => $now,
        ":expires_at" => date(
            "Y-m-d H:i:s",
            strtotime("+7 days")
        ),
        ":session_id" => $user["session_id"]
    ]);

    /*
    |--------------------------------------------------------------------------
    | RESPONSE DASHBOARD
    |--------------------------------------------------------------------------
    */

    response(true, "Data dashboard berhasil diambil.", [

        "pengguna" => [
            "user_id" => (int) $user["user_id"],
            "nik" => $user["nik"],
            "nama_lengkap" => $user["nama_lengkap"],
            "role" => $user["nama_role"]
        ],

        "tanggal_hari_ini" => $today,

        "absensi_hari_ini" => [
            "sudah_masuk" => $sudahMasuk,
            "jam_masuk" => $summary["jam_masuk_hari_ini"],

            "sudah_pulang" => $sudahPulang,
            "jam_pulang" => $summary["jam_pulang_hari_ini"],

            "total_kegiatan" => $totalKegiatanHariIni
        ],

        "rekap_bulanan" => [
            "periode" => date("Y-m"),

            "total_hari_hadir" => (int) (
                $summary["total_hari_hadir"] ?? 0
            ),

            "total_masuk" => (int) (
                $summary["total_masuk"] ?? 0
            ),

            "total_pulang" => (int) (
                $summary["total_pulang"] ?? 0
            ),

            "total_kegiatan" => (int) (
                $summary["total_kegiatan"] ?? 0
            )
        ],

        "waktu_server" => $now

    ]);

} catch (Throwable $exception) {

    error_log(
        "Dashboard Pegawai error: " . $exception->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
