
<?php

// =====================================================
// SI ABSEN - DETAIL PEGAWAI ADMIN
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

function response($success, $message, $data = null, $code = 200)
{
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
// AMBIL HEADER AUTHORIZATION
// =====================================================

function getAuthorizationHeader()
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

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    if ($_SERVER["REQUEST_METHOD"] !== "GET") {
        header("Allow: GET");

        response(
            false,
            "Metode request tidak diizinkan.",
            null,
            405
        );
    }

    // =================================================
    // 2. KONEKSI DATABASE TERPUSAT
    // =================================================

    require_once __DIR__ . "/config/database.php";

    $database = new Database();
    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    // =================================================
    // 3. PENGATURAN MASA SESI
    // =================================================

    $masaSesi = 7;

    $stmtPengaturan = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmtPengaturan->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $nilaiMasaSesi = $stmtPengaturan->fetchColumn();

    if (
        $nilaiMasaSesi !== false &&
        is_numeric($nilaiMasaSesi) &&
        (int)$nilaiMasaSesi >= 1 &&
        (int)$nilaiMasaSesi <= 365
    ) {
        $masaSesi = (int)$nilaiMasaSesi;
    }

    $now = date("Y-m-d H:i:s");

    $batasAktivitas = date(
        "Y-m-d H:i:s",
        strtotime("-{$masaSesi} days")
    );

    $masaBerlakuBaru = date(
        "Y-m-d H:i:s",
        strtotime("+{$masaSesi} days")
    );

    // =================================================
    // 4. VALIDASI TOKEN
    // =================================================

    $authorization = getAuthorizationHeader();

    if (
        !preg_match(
            '/^Bearer\s+(.+)$/i',
            $authorization,
            $matches
        )
    ) {
        response(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        response(
            false,
            "Token tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 5. VALIDASI SESI ADMIN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nama_lengkap,
            u.role_id,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE us.token_hash = :token_hash
          AND us.expires_at > :now
          AND us.last_activity_at > :batas_aktivitas
          AND us.revoked_at IS NULL
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $session = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        response(
            false,
            "Sesi tidak ditemukan atau sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    if ((int)$session["role_id"] !== 1) {
        response(
            false,
            "Akses ditolak. Fitur ini hanya untuk Admin.",
            null,
            403
        );
    }

    $sessionId = (int)$session["session_id"];

    // =================================================
    // 6. VALIDASI ID PEGAWAI
    // =================================================

    $pegawaiId = filter_input(
        INPUT_GET,
        "id",
        FILTER_VALIDATE_INT
    );

    if (
        $pegawaiId === false ||
        $pegawaiId === null ||
        $pegawaiId <= 0
    ) {
        response(
            false,
            "ID Pegawai tidak valid.",
            null,
            400
        );
    }

    // =================================================
    // 7. AMBIL DETAIL PEGAWAI
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            email,
            jabatan,
            alamat,
            foto_profil,
            status,
            created_at
        FROM users
        WHERE id = :id
          AND role_id = 2
        LIMIT 1
    ");

    $stmt->execute([
        ":id" => $pegawaiId
    ]);

    $pegawai = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$pegawai) {
        response(
            false,
            "Data Pegawai tidak ditemukan.",
            null,
            404
        );
    }

    // =================================================
    // 8. AMBIL RIWAYAT ABSENSI
    // =================================================

    $riwayatStmt = $pdo->prepare("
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
            status_verifikasi,
            catatan_admin,
            created_at
        FROM absensi
        WHERE user_id = :user_id
        ORDER BY
            tanggal DESC,
            waktu_absensi DESC,
            id DESC
        LIMIT 100
    ");

    $riwayatStmt->execute([
        ":user_id" => $pegawaiId
    ]);

    $riwayat = $riwayatStmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // 9. TOTAL RIWAYAT ABSENSI
    // =================================================

    $totalStmt = $pdo->prepare("
        SELECT COUNT(*)
        FROM absensi
        WHERE user_id = :user_id
    ");

    $totalStmt->execute([
        ":user_id" => $pegawaiId
    ]);

    $totalRiwayat = (int)$totalStmt->fetchColumn();

    // =================================================
    // 10. PERBARUI AKTIVITAS SESI ADMIN
    // =================================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity_at,
            expires_at = :expires_at
        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > :current_time
          AND last_activity_at > :batas_aktivitas
    ");

    $updateSession->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $masaBerlakuBaru,
        ":session_id" => $sessionId,
        ":token_hash" => $tokenHash,
        ":current_time" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 11. RESPONSE BERHASIL
    // =================================================

    response(
        true,
        "Detail Pegawai berhasil diambil.",
        [
            "pegawai" => $pegawai,
            "total_riwayat" => $totalRiwayat,
            "riwayat" => $riwayat
        ]
    );

} catch (PDOException $e) {

    error_log(
        "Detail Pegawai Database Error: "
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
        "Detail Pegawai Server Error: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan server.",
        null,
        500
    );
}
