
<?php

// =====================================================
// SI ABSEN - LAPORAN ABSENSI ADMIN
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
// HEADER AUTHORIZATION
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
// 1. VALIDASI METHOD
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
// 2. KONEKSI DATABASE TERPUSAT
// =====================================================

require_once __DIR__ . "/config/database.php";

try {
    $database = new Database();
    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

} catch (Throwable $e) {

    error_log(
        "Laporan Admin - Koneksi database: "
        . $e->getMessage()
    );

    response(
        false,
        "Koneksi database gagal.",
        null,
        500
    );
}

try {

    // =================================================
    // 3. AMBIL PENGATURAN MASA SESI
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

    // =================================================
    // 6. VALIDASI PERIODE
    // Format: YYYY-MM
    // =================================================

    $periode = trim(
        (string)($_GET["periode"] ?? date("Y-m"))
    );

    $tanggalPeriode = DateTimeImmutable::createFromFormat(
        "!Y-m",
        $periode
    );

    $dateErrors = DateTimeImmutable::getLastErrors();

    if (
        !$tanggalPeriode ||
        (
            $dateErrors !== false &&
            (
                $dateErrors["warning_count"] > 0 ||
                $dateErrors["error_count"] > 0
            )
        ) ||
        $tanggalPeriode->format("Y-m") !== $periode
    ) {
        response(
            false,
            "Format periode tidak valid. Gunakan format YYYY-MM.",
            null,
            400
        );
    }

    $tanggalMulai = $tanggalPeriode->format("Y-m-01");

    $tanggalAkhir = $tanggalPeriode
        ->modify("+1 month")
        ->format("Y-m-01");

    // =================================================
    // 7. VALIDASI JENIS LAPORAN
    // =================================================

    $jenisLaporan = trim(
        (string)($_GET["jenis_laporan"] ?? "semua_data")
    );

    $pilihanLaporan = [
        "semua_data",
        "semua_pegawai",
        "per_pegawai",
        "semua_dukuh",
        "per_dukuh"
    ];

    if (!in_array($jenisLaporan, $pilihanLaporan, true)) {
        response(
            false,
            "Jenis laporan tidak valid.",
            null,
            400
        );
    }

    // =================================================
    // 8. VALIDASI ID PENGGUNA
    // =================================================

    $pegawaiId = null;

    if (
        isset($_GET["user_id"]) &&
        $_GET["user_id"] !== ""
    ) {
        $pegawaiId = filter_var(
            $_GET["user_id"],
            FILTER_VALIDATE_INT
        );

        if ($pegawaiId === false || $pegawaiId <= 0) {
            response(
                false,
                "ID pengguna tidak valid.",
                null,
                400
            );
        }
    }

    if (
        in_array(
            $jenisLaporan,
            ["per_pegawai", "per_dukuh"],
            true
        ) &&
        $pegawaiId === null
    ) {
        response(
            false,
            "ID pengguna wajib diisi untuk laporan per orang.",
            null,
            400
        );
    }

    // =================================================
    // 9. SUSUN FILTER LAPORAN
    // =================================================

    $where = [
        "a.tanggal >= :tanggal_mulai",
        "a.tanggal < :tanggal_akhir",
        "u.role_id IN (2, 3)"
    ];

    $params = [
        ":tanggal_mulai" => $tanggalMulai,
        ":tanggal_akhir" => $tanggalAkhir
    ];

    if (
        $jenisLaporan === "semua_pegawai" ||
        $jenisLaporan === "per_pegawai"
    ) {
        $where[] = "u.role_id = 2";
    }

    if (
        $jenisLaporan === "semua_dukuh" ||
        $jenisLaporan === "per_dukuh"
    ) {
        $where[] = "u.role_id = 3";
    }

    if (
        $jenisLaporan === "per_pegawai" ||
        $jenisLaporan === "per_dukuh"
    ) {
        $where[] = "u.id = :user_id";

        $params[":user_id"] = $pegawaiId;
    }

    $whereSql = implode(" AND ", $where);

    // =================================================
    // 10. AMBIL DATA ABSENSI
    // KATEGORI KEGIATAN SUDAH DIHAPUS
    // =================================================

    $sql = "
        SELECT
            a.id,
            a.user_id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.role_id,
            r.nama_role,
            a.jenis_absensi,
            a.tanggal,
            a.waktu_absensi,
            a.keterangan,
            a.foto_path,
            a.latitude,
            a.longitude,
            a.akurasi_lokasi,
            a.jarak_meter,
            a.status_verifikasi,
            a.catatan_admin,
            a.created_at
        FROM absensi a
        INNER JOIN users u
            ON u.id = a.user_id
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE $whereSql
        ORDER BY
            a.tanggal DESC,
            a.waktu_absensi DESC,
            a.id DESC
    ";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $laporan = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // 11. HITUNG STATISTIK ABSENSI
    // =================================================

    $totalKehadiran = count($laporan);

    $totalMasuk = 0;
    $totalPulang = 0;
    $totalKegiatan = 0;

    foreach ($laporan as $item) {

        switch ($item["jenis_absensi"]) {

            case "masuk":
                $totalMasuk++;
                break;

            case "pulang":
                $totalPulang++;
                break;

            case "kegiatan":
                $totalKegiatan++;
                break;
        }
    }

    // =================================================
    // 12. HITUNG TOTAL AKUN AKTIF
    // =================================================

    $totalPegawaiStmt = $pdo->prepare("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 2
          AND status = 'aktif'
    ");

    $totalPegawaiStmt->execute();

    $totalPegawai = (int)$totalPegawaiStmt->fetchColumn();

    $totalDukuhStmt = $pdo->prepare("
        SELECT COUNT(*)
        FROM users
        WHERE role_id = 3
          AND status = 'aktif'
    ");

    $totalDukuhStmt->execute();

    $totalDukuh = (int)$totalDukuhStmt->fetchColumn();

    // =================================================
    // 13. PERBARUI AKTIVITAS SESI
    // =================================================

    $updateSession = $pdo->prepare("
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

    $updateSession->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $masaBerlakuBaru,
        ":session_id" => (int)$session["session_id"],
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 14. RESPONSE
    // =================================================

    response(
        true,
        "Data laporan berhasil diambil.",
        [
            "filter" => [
                "periode" => $periode,
                "tanggal_mulai" => $tanggalMulai,
                "tanggal_akhir" => $tanggalAkhir,
                "jenis_laporan" => $jenisLaporan,
                "user_id" => $pegawaiId
            ],

            "ringkasan" => [
                "total_pegawai" => $totalPegawai,
                "total_dukuh" => $totalDukuh,
                "total_kehadiran" => $totalKehadiran,
                "total_masuk" => $totalMasuk,
                "total_pulang" => $totalPulang,
                "total_kegiatan" => $totalKegiatan
            ],

            "total_data" => $totalKehadiran,

            "laporan" => $laporan
        ]
    );

} catch (PDOException $e) {

    error_log(
        "Laporan Admin - Database error: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database saat mengambil laporan.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "Laporan Admin - Server error: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
