
<?php

// =====================================================
// SI ABSEN - REKAP DUKUH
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

function jsonResponse(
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
// AMBIL HEADER AUTHORIZATION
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
// AMBIL MASA SESI
// =====================================================

function getMasaSesi(PDO $pdo): int
{
    $masaSesi = 7;

    $stmt = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmt->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $nilai = $stmt->fetchColumn();

    if (
        $nilai !== false &&
        is_numeric($nilai) &&
        (int)$nilai >= 1 &&
        (int)$nilai <= 365
    ) {
        $masaSesi = (int)$nilai;
    }

    return $masaSesi;
}

// =====================================================
// VALIDASI BULAN
// =====================================================

function validasiBulan(string $bulan): bool
{
    if (!preg_match('/^\d{4}-(0[1-9]|1[0-2])$/', $bulan)) {
        return false;
    }

    $tanggal = DateTime::createFromFormat(
        "!Y-m",
        $bulan
    );

    return $tanggal !== false
        && $tanggal->format("Y-m") === $bulan;
}

// =====================================================
// PROGRAM UTAMA
// =====================================================

$pdo = null;

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    $method = strtoupper(
        $_SERVER["REQUEST_METHOD"] ?? "GET"
    );

    if ($method !== "GET") {

        header("Allow: GET");

        jsonResponse(
            false,
            "Method tidak diizinkan. Gunakan GET.",
            null,
            405
        );
    }

    // =================================================
    // 2. KONEKSI DATABASE TERPUSAT
    // =================================================

    $database = new Database();

    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    // =================================================
    // 3. VALIDASI TOKEN
    // =================================================

    $authorization = getAuthorizationHeader();

    if (
        !preg_match(
            '/^Bearer\s+(\S+)$/i',
            $authorization,
            $matches
        )
    ) {
        jsonResponse(
            false,
            "Token tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        jsonResponse(
            false,
            "Token tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 4. AMBIL PENGATURAN MASA SESI
    // =================================================

    $masaSesi = getMasaSesi($pdo);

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
    // 5. VALIDASI SESI DAN AKUN DUKUH
    // =================================================

    $stmtSesi = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :batas_aktivitas
          AND u.status = 'aktif'
          AND u.role_id = 3
        LIMIT 1
    ");

    $stmtSesi->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $sesi = $stmtSesi->fetch(PDO::FETCH_ASSOC);

    if (!$sesi) {
        jsonResponse(
            false,
            "Sesi tidak valid atau akun Dukuh tidak aktif. Silakan login kembali.",
            null,
            401
        );
    }

    $userId = (int)$sesi["user_id"];

    $sessionId = (int)$sesi["session_id"];

    // =================================================
    // 6. PERBARUI AKTIVITAS SESI
    // =================================================

    $stmtUpdateSesi = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity_at,
            expires_at = :expires_at
        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > :now
          AND last_activity_at > :batas_aktivitas
    ");

    $stmtUpdateSesi->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $masaBerlakuBaru,
        ":session_id" => $sessionId,
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 7. AMBIL PROFIL DUKUH
    // =================================================

    $stmtUser = $pdo->prepare("
        SELECT
            u.id,
            u.nik,
            u.nama_lengkap,
            u.nomor_whatsapp,
            u.email,
            u.jabatan,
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
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmtUser->execute([
        ":user_id" => $userId
    ]);

    $user = $stmtUser->fetch(PDO::FETCH_ASSOC);

    if (!$user) {
        jsonResponse(
            false,
            "Data profil Dukuh tidak ditemukan.",
            null,
            403
        );
    }

    // =================================================
    // 8. PERIODE REKAP
    // =================================================

    $bulan = trim(
        (string)($_GET["bulan"] ?? date("Y-m"))
    );

    if (!validasiBulan($bulan)) {
        jsonResponse(
            false,
            "Format bulan tidak valid. Gunakan format YYYY-MM.",
            null,
            400
        );
    }

    $tanggalAwal = $bulan . "-01";

    $tanggalAkhir = date(
        "Y-m-d",
        strtotime($tanggalAwal . " +1 month")
    );

    $timestampBulan = strtotime($tanggalAwal);

    $namaBulan = [
        "Januari",
        "Februari",
        "Maret",
        "April",
        "Mei",
        "Juni",
        "Juli",
        "Agustus",
        "September",
        "Oktober",
        "November",
        "Desember"
    ];

    $labelBulan = $namaBulan[
        (int)date("n", $timestampBulan) - 1
    ] . " " . date("Y", $timestampBulan);

    // =================================================
    // 9. HITUNG HARI HADIR
    // =================================================

    $stmtHadir = $pdo->prepare("
        SELECT COUNT(DISTINCT tanggal)
        FROM absensi
        WHERE user_id = :user_id
          AND jenis_absensi = 'masuk'
          AND tanggal >= :tanggal_awal
          AND tanggal < :tanggal_akhir
    ");

    $stmtHadir->execute([
        ":user_id" => $userId,
        ":tanggal_awal" => $tanggalAwal,
        ":tanggal_akhir" => $tanggalAkhir
    ]);

    $jumlahHariHadir = (int)$stmtHadir->fetchColumn();

    // =================================================
    // 10. HITUNG KEGIATAN
    // =================================================

    $stmtKegiatan = $pdo->prepare("
        SELECT COUNT(*)
        FROM absensi
        WHERE user_id = :user_id
          AND jenis_absensi = 'kegiatan'
          AND tanggal >= :tanggal_awal
          AND tanggal < :tanggal_akhir
    ");

    $stmtKegiatan->execute([
        ":user_id" => $userId,
        ":tanggal_awal" => $tanggalAwal,
        ":tanggal_akhir" => $tanggalAkhir
    ]);

    $jumlahKegiatan = (int)$stmtKegiatan->fetchColumn();

    // =================================================
    // 11. AMBIL RIWAYAT PRESENSI
    // =================================================

    $stmtRiwayat = $pdo->prepare("
        SELECT
            tanggal,

            MIN(
                CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN TIME(waktu_absensi)
                    ELSE NULL
                END
            ) AS jam_masuk,

            MAX(
                CASE
                    WHEN jenis_absensi = 'pulang'
                    THEN TIME(waktu_absensi)
                    ELSE NULL
                END
            ) AS jam_pulang,

            SUM(
                CASE
                    WHEN jenis_absensi = 'kegiatan'
                    THEN 1
                    ELSE 0
                END
            ) AS jumlah_kegiatan,

            SUM(
                CASE
                    WHEN jenis_absensi = 'masuk'
                    THEN 1
                    ELSE 0
                END
            ) AS jumlah_presensi_masuk

        FROM absensi

        WHERE user_id = :user_id
          AND tanggal >= :tanggal_awal
          AND tanggal < :tanggal_akhir

        GROUP BY tanggal
        ORDER BY tanggal DESC
    ");

    $stmtRiwayat->execute([
        ":user_id" => $userId,
        ":tanggal_awal" => $tanggalAwal,
        ":tanggal_akhir" => $tanggalAkhir
    ]);

    $daftarRiwayat = [];

    foreach ($stmtRiwayat->fetchAll(PDO::FETCH_ASSOC) as $item) {

        $jumlahMasuk = (int)$item["jumlah_presensi_masuk"];

        $jumlahKegiatanTanggal = (int)$item["jumlah_kegiatan"];

        if ($jumlahMasuk > 0) {
            $statusHari = "Hadir";
        } elseif ($jumlahKegiatanTanggal > 0) {
            $statusHari = "Kegiatan";
        } else {
            $statusHari = "Tercatat";
        }

        $jamMasuk = $item["jam_masuk"] !== null
            ? date("H:i", strtotime($item["jam_masuk"]))
            : null;

        $jamPulang = $item["jam_pulang"] !== null
            ? date("H:i", strtotime($item["jam_pulang"]))
            : null;

        $daftarRiwayat[] = [
            "tanggal" => (string)$item["tanggal"],
            "status" => $statusHari,
            "jam_masuk" => $jamMasuk,
            "jam_pulang" => $jamPulang,
            "jumlah_kegiatan" => $jumlahKegiatanTanggal
        ];
    }

    // =================================================
    // 12. SUSUN DATA REKAP
    // =================================================

    $dataRekap = [

        "profil" => [
            "user_id" => (string)$user["id"],
            "nik" => $user["nik"],
            "nama_lengkap" => $user["nama_lengkap"],
            "nomor_whatsapp" => $user["nomor_whatsapp"],
            "email" => $user["email"],
            "jabatan" => $user["jabatan"],

            // Kolom wilayah tidak tersedia di users.
            "wilayah" => null,

            "alamat" => $user["alamat"],
            "foto_profil" => $user["foto_profil"],
            "role_id" => (int)$user["role_id"],
            "role" => $user["nama_role"]
        ],

        "ringkasan" => [
            "bulan" => $bulan,
            "label_bulan" => $labelBulan,
            "jumlah_hari_hadir" => $jumlahHariHadir,
            "jumlah_kegiatan" => $jumlahKegiatan
        ],

        "riwayat" => $daftarRiwayat,

        "jumlah_riwayat" => count($daftarRiwayat)
    ];

    // =================================================
    // 13. RESPONSE BERHASIL
    // =================================================

    jsonResponse(
        true,
        "Rekap kehadiran Dukuh berhasil diambil.",
        $dataRekap
    );

} catch (PDOException $e) {

    error_log(
        "SI ABSEN REKAP DUKUH PDO ERROR: "
        . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan database saat mengambil rekap Dukuh.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "SI ABSEN REKAP DUKUH SERVER ERROR: "
        . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan server saat mengambil rekap Dukuh.",
        null,
        500
    );
}
