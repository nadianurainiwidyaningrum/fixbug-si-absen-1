
<?php

// =====================================================
// SI ABSEN - DETAIL DUKUH (ADMIN)
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=UTF-8");

// =====================================================
// RESPONSE JSON
// =====================================================

function response(
    bool $success,
    string $message,
    $data = null,
    int $code = 200
): void {
    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    http_response_code($code);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

// =====================================================
// VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    header("Allow: GET");

    response(
        false,
        "Metode request tidak diizinkan.",
        null,
        405
    );
}

// =====================================================
// VALIDASI ID DUKUH
// =====================================================

$idDukuh = filter_input(
    INPUT_GET,
    "id",
    FILTER_VALIDATE_INT
);

if (!$idDukuh || $idDukuh <= 0) {
    response(
        false,
        "ID Dukuh tidak valid.",
        null,
        400
    );
}

// =====================================================
// HEADER TOKEN
// =====================================================

$headers = function_exists("getallheaders")
    ? getallheaders()
    : [];

$authorization = "";

foreach ($headers as $key => $value) {
    if (strtolower($key) === "authorization") {
        $authorization = trim($value);
        break;
    }
}

if ($authorization === "") {
    $authorization = trim(
        $_SERVER["HTTP_AUTHORIZATION"]
        ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
        ?? ""
    );
}

if (!preg_match('/^Bearer\s+(.+)$/i', $authorization, $matches)) {
    response(
        false,
        "Token autentikasi tidak ditemukan.",
        null,
        401
    );
}

$token = trim($matches[1]);

if ($token === "") {
    response(
        false,
        "Token autentikasi tidak valid.",
        null,
        401
    );
}

// =====================================================
// KONEKSI DATABASE
// =====================================================

try {

    require_once __DIR__ . "/config/database.php";

    $database = new Database();
    $connection = $database->getConnection();

    if (!$connection instanceof PDO) {
        throw new RuntimeException(
            "Koneksi database PDO tidak tersedia."
        );
    }

    $connection->setAttribute(
        PDO::ATTR_ERRMODE,
        PDO::ERRMODE_EXCEPTION
    );

    $connection->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    $connection->exec("SET time_zone = '+07:00'");

    // =================================================
    // 1. VALIDASI SESSION ADMIN
    // =================================================

    $tokenHash = hash("sha256", $token);

    $stmtSesi = $connection->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id,
            u.status
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND u.status = 'aktif'
          AND u.role_id = 1
        LIMIT 1
    ");

    $stmtSesi->execute([
        ":token_hash" => $tokenHash
    ]);

    $sesi = $stmtSesi->fetch(PDO::FETCH_ASSOC);

    if (!$sesi) {
        response(
            false,
            "Sesi Admin tidak valid atau telah berakhir.",
            null,
            401
        );
    }

    // =================================================
    // 2. AMBIL PROFIL DUKUH
    // =================================================

    $stmtProfil = $connection->prepare("
        SELECT
            id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            jabatan,
            wilayah,
            alamat,
            status,
            created_at
        FROM users
        WHERE id = :id
          AND role_id = 3
        LIMIT 1
    ");

    $stmtProfil->execute([
        ":id" => $idDukuh
    ]);

    $profil = $stmtProfil->fetch(PDO::FETCH_ASSOC);

    if (!$profil) {
        response(
            false,
            "Data Dukuh tidak ditemukan.",
            null,
            404
        );
    }

    // =================================================
    // 3. AMBIL RIWAYAT ABSENSI DUKUH
    // =================================================

    $stmtRiwayat = $connection->prepare("
        SELECT
            id,
            jenis_absensi,
            tanggal,
            waktu_absensi,
            keterangan,
            status_verifikasi,
            catatan_admin
        FROM absensi
        WHERE user_id = :user_id
        ORDER BY waktu_absensi DESC, id DESC
    ");

    $stmtRiwayat->execute([
        ":user_id" => $idDukuh
    ]);

    $rowsRiwayat = $stmtRiwayat->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // 4. FORMAT RIWAYAT UNTUK ANDROID
    // =================================================

    $riwayat = [];

    foreach ($rowsRiwayat as $row) {

        $riwayat[] = [
            "id" => (string) $row["id"],

            "jenis_absensi" =>
                $row["jenis_absensi"] ?? "",

            // Tidak ada kolom kategori_kegiatan
            "kategori_kegiatan" => "",

            "tanggal" =>
                $row["tanggal"] ?? "",

            "waktu_absensi" =>
                $row["waktu_absensi"] ?? "",

            "keterangan" =>
                $row["keterangan"] ?? "",

            "status_verifikasi" =>
                $row["status_verifikasi"] ?? "",

            "catatan_admin" =>
                $row["catatan_admin"] ?? ""
        ];
    }

    // =================================================
    // 5. PERBARUI AKTIVITAS SESSION ADMIN
    // =================================================

    $stmtUpdate = $connection->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
          AND revoked_at IS NULL
    ");

    $stmtUpdate->execute([
        ":session_id" => $sesi["session_id"]
    ]);

    // =================================================
    // 6. RESPONSE DETAIL DUKUH
    // =================================================

    response(
        true,
        "Detail Dukuh berhasil ditemukan.",
        [
            "dukuh" => [
                "id" => (string) $profil["id"],
                "nik" => $profil["nik"] ?? "",
                "nama_lengkap" => $profil["nama_lengkap"] ?? "",
                "nomor_whatsapp" => $profil["nomor_whatsapp"] ?? "",
                "jabatan" => $profil["jabatan"] ?? "",
                "wilayah" => $profil["wilayah"] ?? "",
                "alamat" => $profil["alamat"] ?? "",
                "status" => $profil["status"] ?? "",
                "created_at" => $profil["created_at"] ?? ""
            ],

            "riwayat" => $riwayat,

            "total_riwayat" => count($riwayat)
        ]
    );

} catch (PDOException $e) {

    error_log(
        "SI ABSEN DETAIL DUKUH DATABASE ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "SI ABSEN DETAIL DUKUH SERVER ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
