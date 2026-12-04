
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
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// Mengambil nama kegiatan dari kolom keterangan
function ambilNamaKegiatan($keterangan)
{
    if (empty($keterangan)) {
        return "";
    }

    if (preg_match('/Nama kegiatan:\s*(.*?)(?:\s*\|\s*Keterangan:|$)/i', $keterangan, $matches)) {
        return trim($matches[1]);
    }

    return trim($keterangan);
}

try {

    // =====================================================
    // 1. KONEKSI DATABASE
    // =====================================================

    $conn = new mysqli("localhost", "root", "", "si_absen");
    $conn->set_charset("utf8mb4");

    // =====================================================
    // 2. VALIDASI METHOD
    // =====================================================

    if ($_SERVER["REQUEST_METHOD"] !== "GET") {
        responseJson(false, "Method harus GET.", null, 405);
    }

    // =====================================================
    // 3. AMBIL TOKEN BEARER
    // =====================================================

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
        responseJson(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);

    if ($token === "") {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash("sha256", $token);

    // =====================================================
    // 4. VALIDASI SESI DAN PENGGUNA
    // =====================================================

    $sqlUser = "
        SELECT
            u.id AS user_id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS role
        FROM user_sessions s
        INNER JOIN users u ON s.user_id = u.id
        INNER JOIN roles r ON u.role_id = r.id
        WHERE
            s.token_hash = ?
            AND s.revoked_at IS NULL
            AND s.expires_at > NOW()
            AND s.last_activity_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)
        LIMIT 1
    ";

    $stmtUser = $conn->prepare($sqlUser);
    $stmtUser->bind_param("s", $tokenHash);
    $stmtUser->execute();

    $user = $stmtUser->get_result()->fetch_assoc();
    $stmtUser->close();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    $role = strtolower(trim($user["role"]));

    if (!in_array($role, ["pegawai", "dukuh"])) {
        responseJson(
            false,
            "Akun tidak memiliki akses ke riwayat kehadiran.",
            null,
            403
        );
    }

    $userId = (int) $user["user_id"];

    // =====================================================
    // 5. TENTUKAN PERIODE
    // =====================================================

    $periode = isset($_GET["periode"])
        ? trim($_GET["periode"])
        : date("Y-m");

    if (!preg_match('/^\d{4}-(0[1-9]|1[0-2])$/', $periode)) {
        responseJson(
            false,
            "Format periode tidak valid. Gunakan YYYY-MM.",
            null,
            400
        );
    }

    $tanggalMulai = $periode . "-01";

    $tanggalSelesai = date(
        "Y-m-d",
        strtotime($tanggalMulai . " +1 month")
    );

    // =====================================================
    // 6. REKAP KEHADIRAN BULANAN
    // =====================================================

    $sqlRekap = "
        SELECT
            COUNT(DISTINCT CASE
                WHEN jenis_absensi = 'masuk'
                THEN tanggal
            END) AS total_hari_hadir,

            SUM(CASE
                WHEN jenis_absensi = 'masuk'
                THEN 1 ELSE 0
            END) AS total_masuk,

            SUM(CASE
                WHEN jenis_absensi = 'pulang'
                THEN 1 ELSE 0
            END) AS total_pulang,

            SUM(CASE
                WHEN jenis_absensi = 'kegiatan'
                THEN 1 ELSE 0
            END) AS total_kegiatan

        FROM absensi
        WHERE
            user_id = ?
            AND tanggal >= ?
            AND tanggal < ?
    ";

    $stmtRekap = $conn->prepare($sqlRekap);

    $stmtRekap->bind_param(
        "iss",
        $userId,
        $tanggalMulai,
        $tanggalSelesai
    );

    $stmtRekap->execute();
    $rekap = $stmtRekap->get_result()->fetch_assoc();
    $stmtRekap->close();

    // =====================================================
    // 7. RIWAYAT ABSENSI HARIAN
    // =====================================================

    $sqlAbsensi = "
        SELECT
            tanggal,

            MAX(CASE
                WHEN jenis_absensi = 'masuk'
                THEN waktu_absensi
                ELSE NULL
            END) AS jam_masuk,

            MAX(CASE
                WHEN jenis_absensi = 'pulang'
                THEN waktu_absensi
                ELSE NULL
            END) AS jam_pulang,

            MAX(status_verifikasi) AS status_verifikasi,

            SUM(CASE
                WHEN jenis_absensi = 'kegiatan'
                THEN 1 ELSE 0
            END) AS total_kegiatan

        FROM absensi
        WHERE
            user_id = ?
            AND tanggal >= ?
            AND tanggal < ?

        GROUP BY tanggal
        ORDER BY tanggal DESC
        LIMIT 100
    ";

    $stmtAbsensi = $conn->prepare($sqlAbsensi);

    $stmtAbsensi->bind_param(
        "iss",
        $userId,
        $tanggalMulai,
        $tanggalSelesai
    );

    $stmtAbsensi->execute();

    $resultAbsensi = $stmtAbsensi->get_result();
    $riwayatAbsensi = [];

    while ($row = $resultAbsensi->fetch_assoc()) {
        $riwayatAbsensi[] = [
            "tanggal" => $row["tanggal"],
            "jam_masuk" => $row["jam_masuk"],
            "jam_pulang" => $row["jam_pulang"],
            "status" => $row["status_verifikasi"],
            "total_kegiatan" => (int) $row["total_kegiatan"]
        ];
    }

    $stmtAbsensi->close();

    // =====================================================
    // 8. RIWAYAT KEGIATAN
    // =====================================================

    // Menggunakan nama kolom sesuai database:
    // latitude, longitude, akurasi_lokasi

    $sqlKegiatan = "
        SELECT
            id,
            tanggal,
            waktu_absensi,
            keterangan,
            status_verifikasi,
            foto_path,
            latitude,
            longitude,
            akurasi_lokasi

        FROM absensi

        WHERE
            user_id = ?
            AND jenis_absensi = 'kegiatan'
            AND tanggal >= ?
            AND tanggal < ?

        ORDER BY tanggal DESC, waktu_absensi DESC
        LIMIT 100
    ";

    $stmtKegiatan = $conn->prepare($sqlKegiatan);

    $stmtKegiatan->bind_param(
        "iss",
        $userId,
        $tanggalMulai,
        $tanggalSelesai
    );

    $stmtKegiatan->execute();

    $resultKegiatan = $stmtKegiatan->get_result();
    $riwayatKegiatan = [];

    while ($row = $resultKegiatan->fetch_assoc()) {

        $keterangan = $row["keterangan"] ?? "";

        $riwayatKegiatan[] = [
            "id" => (int) $row["id"],
            "id_absensi" => (int) $row["id"],
            "tanggal" => $row["tanggal"],
            "waktu" => $row["waktu_absensi"],
            "waktu_absensi" => $row["waktu_absensi"],

            // Nama kegiatan diambil dari keterangan
            "nama_kegiatan" => ambilNamaKegiatan($keterangan),
            "kategori_kegiatan" => ambilNamaKegiatan($keterangan),

            "keterangan" => $keterangan,
            "status" => $row["status_verifikasi"],
            "status_verifikasi" => $row["status_verifikasi"],
            "foto_path" => $row["foto_path"],

            "latitude" => $row["latitude"] !== null
                ? (float) $row["latitude"]
                : null,

            "longitude" => $row["longitude"] !== null
                ? (float) $row["longitude"]
                : null,

            "akurasi_lokasi" => $row["akurasi_lokasi"] !== null
                ? (float) $row["akurasi_lokasi"]
                : null
        ];
    }

    $stmtKegiatan->close();

    // =====================================================
    // 9. PERBARUI AKTIVITAS SESI
    // =====================================================

    $sqlUpdateSession = "
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL 7 DAY)
        WHERE token_hash = ?
    ";

    $stmtUpdate = $conn->prepare($sqlUpdateSession);
    $stmtUpdate->bind_param("s", $tokenHash);
    $stmtUpdate->execute();
    $stmtUpdate->close();

    // =====================================================
    // 10. FORMAT DATA REKAP
    // =====================================================

    $rekapBulanan = [
        "total_hari_hadir" => (int) $rekap["total_hari_hadir"],
        "total_masuk" => (int) $rekap["total_masuk"],
        "total_pulang" => (int) $rekap["total_pulang"],
        "total_kegiatan" => (int) $rekap["total_kegiatan"]
    ];

    // =====================================================
    // 11. RESPONSE
    // =====================================================

    responseJson(
        true,
        "Data riwayat kehadiran berhasil diambil.",
        [
            "pengguna" => [
                "user_id" => $user["user_id"],
                "nik" => $user["nik"],
                "nama_lengkap" => $user["nama_lengkap"],
                "role" => $user["role"]
            ],

            "periode" => $periode,
            "rekap_bulanan" => $rekapBulanan,
            "riwayat_absensi" => $riwayatAbsensi,
            "riwayat_kegiatan" => $riwayatKegiatan
        ]
    );

} catch (mysqli_sql_exception $e) {

    responseJson(
        false,
        "Terjadi kesalahan database: " . $e->getMessage(),
        null,
        500
    );

} catch (Throwable $e) {

    responseJson(
        false,
        "Terjadi kesalahan server: " . $e->getMessage(),
        null,
        500
    );

}
