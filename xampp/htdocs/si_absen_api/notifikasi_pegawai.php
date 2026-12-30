<?php

// =====================================================
// SI ABSEN - DAFTAR NOTIFIKASI PENGGUNA
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/config/database.php";

// =====================================================
// RESPONSE JSON
// =====================================================

function responseJson(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {

    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    http_response_code($httpCode);

    echo json_encode(
        [
            "success" => $success,
            "message" => $message,
            "data" => $data
        ],
        JSON_UNESCAPED_UNICODE |
        JSON_UNESCAPED_SLASHES |
        JSON_INVALID_UTF8_SUBSTITUTE
    );

    exit;
}

// =====================================================
// KONEKSI DATABASE PDO
// =====================================================

function getConnection(): PDO
{
    $database = new Database();

    return $database->getConnection();
}

// =====================================================
// MEMBACA TOKEN BEARER
// =====================================================

function getAuthorizationHeader(): string
{
    if (function_exists("getallheaders")) {

        $headers = getallheaders();

        foreach ($headers as $key => $value) {

            if (strtolower((string)$key) === "authorization") {
                return trim((string)$value);
            }
        }
    }

    return trim(
        (string)(
            $_SERVER["HTTP_AUTHORIZATION"]
            ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
            ?? ""
        )
    );
}

// =====================================================
// MENGAMBIL MASA SESI
// =====================================================

function ambilMasaSesi(PDO $conn): int
{
    $masaSesi = 7;

    $stmt = $conn->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmt->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $row = $stmt->fetch(PDO::FETCH_ASSOC);

    if (
        $row &&
        is_numeric($row["nilai"]) &&
        (int)$row["nilai"] >= 1 &&
        (int)$row["nilai"] <= 365
    ) {
        $masaSesi = (int)$row["nilai"];
    }

    return $masaSesi;
}

// =====================================================
// VALIDASI SESI DAN PENGGUNA
// =====================================================

function getAuthenticatedUser(
    PDO $conn,
    int $masaSesi
): array {

    $authorization = getAuthorizationHeader();

    if (
        !preg_match(
            '/^Bearer\s+(\S+)$/i',
            $authorization,
            $matches
        )
    ) {
        responseJson(
            false,
            "Token autentikasi tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        responseJson(
            false,
            "Token autentikasi tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    $now = date("Y-m-d H:i:s");

    $batasAktivitas = date(
        "Y-m-d H:i:s",
        strtotime("-{$masaSesi} days")
    );

    // ---------------------------------------------
    // VALIDASI TOKEN DAN SESI
    // ---------------------------------------------

    $stmt = $conn->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            us.created_at,
            us.last_activity_at,
            us.expires_at,

            u.nik,
            u.nama_lengkap,
            u.status,
            u.role_id

        FROM user_sessions us

        INNER JOIN users u
            ON u.id = us.user_id

        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :waktu_sekarang
          AND COALESCE(
                us.last_activity_at,
                us.created_at
              ) > :batas_aktivitas
          AND u.status = 'aktif'

        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash,
        ":waktu_sekarang" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $user = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    // ---------------------------------------------
    // PERBARUI AKTIVITAS DAN MASA BERLAKU SESI
    // ---------------------------------------------

    $masaBerlakuBaru = date(
        "Y-m-d H:i:s",
        strtotime("+{$masaSesi} days")
    );

    $update = $conn->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :aktivitas,
            expires_at = :kedaluwarsa

        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > :waktu_sekarang
          AND COALESCE(
                last_activity_at,
                created_at
              ) > :batas_aktivitas
    ");

    $update->execute([
        ":aktivitas" => $now,
        ":kedaluwarsa" => $masaBerlakuBaru,
        ":session_id" => (int)$user["session_id"],
        ":token_hash" => $tokenHash,
        ":waktu_sekarang" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    if ($update->rowCount() === 0) {
        responseJson(
            false,
            "Sesi sudah tidak berlaku. Silakan login kembali.",
            null,
            401
        );
    }

    return $user;
}

// =====================================================
// PROGRAM UTAMA
// =====================================================

$conn = null;

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    if ($_SERVER["REQUEST_METHOD"] !== "GET") {

        header("Allow: GET");

        responseJson(
            false,
            "Gunakan metode GET.",
            null,
            405
        );
    }

    // =================================================
    // 2. KONEKSI DATABASE
    // =================================================

    $conn = getConnection();

    // =================================================
    // 3. AMBIL PENGATURAN MASA SESI
    // =================================================

    $masaSesi = ambilMasaSesi($conn);

    // =================================================
    // 4. VALIDASI PENGGUNA
    // =================================================

    $user = getAuthenticatedUser(
        $conn,
        $masaSesi
    );

    $userId = (int)$user["user_id"];

    // =================================================
    // 5. AMBIL DAFTAR NOTIFIKASI
    // =================================================

    $stmt = $conn->prepare("
        SELECT
            n.id,
            n.judul,
            n.pesan,

            DATE_FORMAT(
                n.created_at,
                '%d %b %Y'
            ) AS tanggal,

            DATE_FORMAT(
                n.created_at,
                '%H:%i'
            ) AS waktu,

            n.tipe,

            CASE
                WHEN nd.id IS NULL THEN 0
                ELSE 1
            END AS sudah_dibaca

        FROM notifikasi n

        LEFT JOIN notifikasi_dibaca nd
            ON nd.notifikasi_id = n.id
            AND nd.user_id = :user_id_baca

        WHERE n.user_id IS NULL
           OR n.user_id = :user_id_notifikasi

        ORDER BY
            n.created_at DESC,
            n.id DESC
    ");

    $stmt->execute([
        ":user_id_baca" => $userId,
        ":user_id_notifikasi" => $userId
    ]);

    // =================================================
    // 6. SIAPKAN DATA NOTIFIKASI
    // =================================================

    $daftarNotifikasi = [];

    $jumlahBelumDibaca = 0;

    while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {

        $sudahDibaca = (
            (int)$row["sudah_dibaca"] === 1
        );

        if (!$sudahDibaca) {
            $jumlahBelumDibaca++;
        }

        $daftarNotifikasi[] = [

            "id" => (string)$row["id"],

            "judul" => $row["judul"],

            "pesan" => $row["pesan"],

            "tanggal" => $row["tanggal"],

            "waktu" => $row["waktu"] . " WIB",

            "tipe" => $row["tipe"],

            "sudah_dibaca" => $sudahDibaca
        ];
    }

  $stmt = null;

    // =================================================
    // 7. RESPONSE BERHASIL
    // =================================================

    responseJson(
        true,
        "Notifikasi berhasil diambil.",
        [
            "notifikasi" => $daftarNotifikasi,

            "jumlah_notifikasi" => count(
                $daftarNotifikasi
            ),

            "jumlah_belum_dibaca" => $jumlahBelumDibaca
        ]
    );

} catch (PDOException $e) {

    error_log(
        "SI ABSEN NOTIFIKASI DATABASE ERROR: "
        . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan database saat mengambil notifikasi.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "SI ABSEN NOTIFIKASI SERVER ERROR: "
        . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );

} finally {

    $conn = null;
}