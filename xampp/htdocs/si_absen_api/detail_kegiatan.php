
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

try {
    $pdo = new PDO(
        "mysql:host=localhost;dbname=si_absen;charset=utf8mb4",
        "root",
        "",
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC
        ]
    );

    if ($_SERVER["REQUEST_METHOD"] !== "GET") {
        responseJson(false, "Metode request tidak diizinkan.", null, 405);
    }

    // Ambil token
    $headers = function_exists("getallheaders") ? getallheaders() : [];

    $authorization = $headers["Authorization"]
        ?? $headers["authorization"]
        ?? $_SERVER["HTTP_AUTHORIZATION"]
        ?? "";

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        responseJson(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    // Validasi sesi
    $stmt = $pdo->prepare("
        SELECT user_id
        FROM user_sessions
        WHERE token_hash = ?
          AND revoked_at IS NULL
          AND expires_at > NOW()
        LIMIT 1
    ");

    $stmt->execute([$tokenHash]);
    $session = $stmt->fetch();

    if (!$session) {
        responseJson(false, "Sesi tidak ditemukan atau sudah kedaluwarsa.", null, 401);
    }

    $userId = (int) $session["user_id"];

    // Validasi ID kegiatan
    $id = filter_input(INPUT_GET, "id", FILTER_VALIDATE_INT);

    if (!$id || $id <= 0) {
        responseJson(false, "ID kegiatan tidak valid.", null, 400);
    }

    // Ambil detail kegiatan milik pengguna yang sedang login
    $stmt = $pdo->prepare("
        SELECT
            a.id,
            a.user_id,
            a.tanggal,
            a.waktu_absensi,
            a.kategori_kegiatan,
            a.keterangan,
            a.foto_path,
            a.latitude,
            a.longitude,
            a.akurasi_lokasi,
            a.status_verifikasi,
            u.nama_lengkap,
            r.nama_role
        FROM absensi a
        INNER JOIN users u ON u.id = a.user_id
        LEFT JOIN roles r ON r.id = u.role_id
        WHERE a.id = ?
          AND a.user_id = ?
          AND a.jenis_absensi = 'kegiatan'
        LIMIT 1
    ");

    $stmt->execute([$id, $userId]);
    $row = $stmt->fetch();

    if (!$row) {
        responseJson(false, "Data kegiatan tidak ditemukan.", null, 404);
    }

    // Baca nama kegiatan dari format keterangan yang disimpan
    $keteranganAsli = $row["keterangan"] ?? "";

    $namaKegiatan = "Kegiatan Pegawai";
    $isiKeterangan = $keteranganAsli;

    if (preg_match(
        '/Nama kegiatan:\s*(.*?)\s*\|\s*Keterangan:\s*(.*)/s',
        $keteranganAsli,
        $matches
    )) {
        $namaKegiatan = trim($matches[1]);
        $isiKeterangan = trim($matches[2]);
    }

    // URL foto
    $fotoUrl = null;

    if (!empty($row["foto_path"])) {
        $fotoUrl = "http://192.168.1.5/si_absen_api/"
            . ltrim($row["foto_path"], "/");
    }

    // Perbarui aktivitas sesi
    $update = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL 7 DAY)
        WHERE token_hash = ?
    ");

    $update->execute([$tokenHash]);

    responseJson(true, "Detail kegiatan berhasil diambil.", [
        "id" => (int) $row["id"],
        "nama_kegiatan" => $namaKegiatan,
        "tanggal" => $row["tanggal"],
        "waktu" => $row["waktu_absensi"],
        "kategori_kegiatan" => $row["kategori_kegiatan"],
        "keterangan" => $isiKeterangan,
        "nama_lengkap" => $row["nama_lengkap"],
        "jabatan" => $row["nama_role"],
        "status_verifikasi" => $row["status_verifikasi"],
        "foto_url" => $fotoUrl,
        "latitude" => $row["latitude"] !== null
            ? (float) $row["latitude"] : null,
        "longitude" => $row["longitude"] !== null
            ? (float) $row["longitude"] : null,
        "akurasi_lokasi" => $row["akurasi_lokasi"] !== null
            ? (float) $row["akurasi_lokasi"] : null
    ]);

} catch (PDOException $e) {
    responseJson(false, "Kesalahan database: " . $e->getMessage(), null, 500);

} catch (Throwable $e) {
    responseJson(false, "Terjadi kesalahan: " . $e->getMessage(), null, 500);
}
