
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

function response($success, $message, $data = null, $code = 200)
{
    // Bersihkan output yang mungkin berasal dari file lain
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

try {

    require_once __DIR__ . "/config/database.php";

    // =================================================
    // KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    if (!$pdo) {
        response(false, "Koneksi database gagal.", null, 500);
    }

    // =================================================
    // VALIDASI TOKEN
    // =================================================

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

    if (
        empty($authorization) &&
        isset($_SERVER["HTTP_AUTHORIZATION"])
    ) {
        $authorization = $_SERVER["HTTP_AUTHORIZATION"];
    }

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        response(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    // =================================================
    // CEK SESI ADMIN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nama_lengkap,
            u.role_id,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        INNER JOIN roles r ON r.id = u.role_id
        WHERE us.token_hash = :token_hash
          AND us.expires_at > NOW()
          AND us.revoked_at IS NULL
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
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

    // =================================================
    // PERBARUI AKTIVITAS SESI
    // =================================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
    ");

    $updateSession->execute([
        ":session_id" => $session["session_id"]
    ]);

    // =================================================
    // VALIDASI ID PEGAWAI
    // =================================================

    $pegawaiId = filter_input(
        INPUT_GET,
        "id",
        FILTER_VALIDATE_INT
    );

    if (!$pegawaiId || $pegawaiId <= 0) {
        response(
            false,
            "ID Pegawai tidak valid.",
            null,
            400
        );
    }

    // =================================================
    // AMBIL DETAIL PEGAWAI
    // Kolom wilayah dihilangkan karena tidak ada
    // dalam struktur tabel users yang digunakan.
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
    // AMBIL RIWAYAT ABSENSI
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
        ORDER BY tanggal DESC, waktu_absensi DESC, id DESC
        LIMIT 100
    ");

    $riwayatStmt->execute([
        ":user_id" => $pegawaiId
    ]);

    $riwayat = $riwayatStmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // TOTAL RIWAYAT ABSENSI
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
    // RESPONSE BERHASIL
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
        "Detail Pegawai Database Error: " . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database. Periksa konfigurasi dan struktur tabel.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "Detail Pegawai Server Error: " . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan server.",
        null,
        500
    );
}
