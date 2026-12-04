
<?php

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

require_once __DIR__ . "/config/database.php";

function response($success, $message, $data = null, $code = 200)
{
    http_response_code($code);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE);

    exit;
}

try {
    $database = new Database();
    $pdo = $database->getConnection();

    // =====================================
    // VALIDASI TOKEN
    // =====================================

    $headers = getallheaders();
    $authorization = "";

    foreach ($headers as $key => $value) {
        if (strtolower($key) === "authorization") {
            $authorization = $value;
            break;
        }
    }

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        response(false, "Token tidak ditemukan. Silakan login kembali.", null, 401);
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    // =====================================
    // VALIDASI SESI ADMIN
    // =====================================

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
        response(false, "Akses ditolak. Fitur ini hanya untuk Admin.", null, 403);
    }

    // =====================================
    // PERBARUI AKTIVITAS SESI
    // =====================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :session_id
    ");

    $updateSession->execute([
        ":session_id" => $session["session_id"]
    ]);

    // =====================================
    // VALIDASI PERIODE
    // Format: YYYY-MM
    // =====================================

    $periode = trim($_GET["periode"] ?? date("Y-m"));

    $tanggalPeriode = DateTimeImmutable::createFromFormat(
        "!Y-m",
        $periode
    );

    $dateErrors = DateTimeImmutable::getLastErrors();

    if (
        !$tanggalPeriode ||
        ($dateErrors !== false &&
            ($dateErrors["warning_count"] > 0 || $dateErrors["error_count"] > 0)) ||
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

    // =====================================
    // VALIDASI JENIS LAPORAN
    // =====================================

    $jenisLaporan = trim($_GET["jenis_laporan"] ?? "semua_data");

    $pilihanLaporan = [
        "semua_data",
        "semua_pegawai",
        "per_pegawai",
        "semua_dukuh",
        "per_dukuh"
    ];

    if (!in_array($jenisLaporan, $pilihanLaporan, true)) {
        response(false, "Jenis laporan tidak valid.", null, 400);
    }

    // =====================================
    // VALIDASI ID PENGGUNA
    // =====================================

    $userId = null;

    if (isset($_GET["user_id"]) && $_GET["user_id"] !== "") {
        $userId = filter_var(
            $_GET["user_id"],
            FILTER_VALIDATE_INT
        );

        if ($userId === false || $userId <= 0) {
            response(false, "ID pengguna tidak valid.", null, 400);
        }
    }

    if (
        ($jenisLaporan === "per_pegawai" ||
         $jenisLaporan === "per_dukuh") &&
        !$userId
    ) {
        response(
            false,
            "ID pengguna wajib diisi untuk laporan per orang.",
            null,
            400
        );
    }

    // =====================================
    // SUSUN FILTER LAPORAN
    // =====================================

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
        $params[":user_id"] = $userId;
    }

    $whereSql = implode(" AND ", $where);

    // =====================================
    // AMBIL DATA ABSENSI
    // KATEGORI KEGIATAN SUDAH DIHAPUS
    // =====================================

    $sql = "
        SELECT
            a.id,
            a.user_id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.wilayah,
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
        INNER JOIN users u ON u.id = a.user_id
        INNER JOIN roles r ON r.id = u.role_id
        WHERE $whereSql
        ORDER BY
            a.tanggal DESC,
            a.waktu_absensi DESC,
            a.id DESC
    ";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $laporan = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =====================================
    // HITUNG STATISTIK ABSENSI
    // =====================================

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

    // =====================================
    // HITUNG TOTAL AKUN AKTIF
    // =====================================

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

    // =====================================
    // RESPONSE
    // =====================================

    response(true, "Data laporan berhasil diambil.", [
        "filter" => [
            "periode" => $periode,
            "tanggal_mulai" => $tanggalMulai,
            "tanggal_akhir" => $tanggalAkhir,
            "jenis_laporan" => $jenisLaporan,
            "user_id" => $userId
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
    ]);

} catch (PDOException $e) {
    response(
        false,
        "Terjadi kesalahan database: " . $e->getMessage(),
        null,
        500
    );

} catch (Throwable $e) {
    response(
        false,
        "Terjadi kesalahan server: " . $e->getMessage(),
        null,
        500
    );
}
