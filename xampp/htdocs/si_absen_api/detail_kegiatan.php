
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

// =====================================================
// FUNGSI RESPONSE JSON
// =====================================================

function responseJson(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {
    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// FUNGSI HEADER AUTHORIZATION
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
// FUNGSI MEMBUAT URL FOTO
// =====================================================

function buatFotoUrl($fotoPath, string $baseUrl): ?string
{
    if (empty($fotoPath)) {
        return null;
    }

    $path = str_replace('\\', '/', trim((string)$fotoPath));

    // Tolak URL eksternal dan path yang tidak aman.
    if (
        preg_match('/^[a-z][a-z0-9+.-]*:/i', $path) ||
        strpos($path, '//') === 0
    ) {
        return null;
    }

    $segments = explode('/', ltrim($path, '/'));

    foreach ($segments as $segment) {
        if (
            $segment === '' ||
            $segment === '.' ||
            $segment === '..'
        ) {
            return null;
        }
    }

    $encodedSegments = array_map('rawurlencode', $segments);

    return $baseUrl . implode('/', $encodedSegments);
}

// =====================================================
// 1. VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    header("Allow: GET");

    responseJson(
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
        "API detail kegiatan - Koneksi database: "
        . $e->getMessage()
    );

    responseJson(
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
            "Token tidak valid.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 5. VALIDASI SESSION DAN AKUN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :batas_aktivitas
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
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    $sessionId = (int)$session["session_id"];
    $userId = (int)$session["user_id"];

    $roleId = (int)$session["role_id"];

    // Hanya Pegawai dan Dukuh yang dapat melihat detail
    // kegiatan milik akun yang sedang login.
    if (!in_array($roleId, [2, 3], true)) {
        responseJson(
            false,
            "Role pengguna tidak memiliki akses ke detail kegiatan.",
            null,
            403
        );
    }

    // =================================================
    // 6. VALIDASI ID KEGIATAN
    // =================================================

    $id = filter_input(
        INPUT_GET,
        "id",
        FILTER_VALIDATE_INT
    );

    if ($id === false || $id === null || $id <= 0) {
        responseJson(
            false,
            "ID kegiatan tidak valid.",
            null,
            400
        );
    }

    // =================================================
    // 7. AMBIL DETAIL KEGIATAN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            a.id,
            a.user_id,
            a.tanggal,
            a.waktu_absensi,
            a.keterangan,
            a.foto_path,
            a.latitude,
            a.longitude,
            a.akurasi_lokasi,
            a.status_verifikasi,
            u.nama_lengkap,
            u.jabatan,
            r.nama_role
        FROM absensi a
        INNER JOIN users u
            ON u.id = a.user_id
        LEFT JOIN roles r
            ON r.id = u.role_id
        WHERE a.id = :id
          AND a.user_id = :user_id
          AND a.jenis_absensi = 'kegiatan'
        LIMIT 1
    ");

    $stmt->execute([
        ":id" => $id,
        ":user_id" => $userId
    ]);

    $row = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$row) {
        responseJson(
            false,
            "Data kegiatan tidak ditemukan.",
            null,
            404
        );
    }

    // =================================================
    // 8. FORMAT NAMA DAN KETERANGAN KEGIATAN
    // =================================================

    $keteranganAsli = trim(
        (string)($row["keterangan"] ?? "")
    );

    $namaKegiatan = "Kegiatan";

    $isiKeterangan = $keteranganAsli;

    if (
        preg_match(
            '/Nama kegiatan:\s*(.*?)\s*\|\s*Keterangan:\s*(.*)/s',
            $keteranganAsli,
            $matches
        )
    ) {
        $namaKegiatan = trim($matches[1]);

        $isiKeterangan = trim($matches[2]);
    }

    // =================================================
    // 9. URL FOTO
    // =================================================

    $isHttps = (
        isset($_SERVER["HTTPS"]) &&
        $_SERVER["HTTPS"] !== "" &&
        strtolower($_SERVER["HTTPS"]) !== "off"
    );

    $scheme = $isHttps ? "https" : "http";

    $host = $_SERVER["HTTP_HOST"] ?? "";

    if (
        $host === "" ||
        !preg_match(
            '/^[a-zA-Z0-9.-]+(?::[0-9]{1,5})?$/',
            $host
        )
    ) {
        error_log("API detail kegiatan - HTTP_HOST tidak valid.");

        responseJson(
            false,
            "Alamat server tidak valid.",
            null,
            500
        );
    }

    $scriptDirectory = str_replace(
        '\\',
        '/',
        dirname($_SERVER["SCRIPT_NAME"] ?? "/")
    );

    $scriptDirectory = rtrim($scriptDirectory, "/");

    $baseUrl = $scheme . "://" . $host . $scriptDirectory . "/";

    $fotoUrl = buatFotoUrl(
        $row["foto_path"],
        $baseUrl
    );

    // =================================================
    // 10. PERBARUI AKTIVITAS SESSION
    // =================================================

    $update = $pdo->prepare("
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

    $update->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $masaBerlakuBaru,
        ":session_id" => $sessionId,
        ":token_hash" => $tokenHash,
        ":current_time" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 11. RESPONSE DETAIL KEGIATAN
    // =================================================

    responseJson(
        true,
        "Detail kegiatan berhasil diambil.",
        [
            "id" => (int)$row["id"],

            "nama_kegiatan" => $namaKegiatan,

            "tanggal" => $row["tanggal"],

            "waktu" => $row["waktu_absensi"],

            // Kategori formal/nonformal sudah tidak digunakan.
            // Key dipertahankan untuk kompatibilitas Android.
            "kategori_kegiatan" => null,

            "keterangan" => $isiKeterangan,

            "nama_lengkap" => $row["nama_lengkap"],

            "jabatan" => $row["nama_role"],

            "status_verifikasi" => $row["status_verifikasi"],

            "foto_url" => $fotoUrl,

            "latitude" => $row["latitude"] !== null
                ? (float)$row["latitude"]
                : null,

            "longitude" => $row["longitude"] !== null
                ? (float)$row["longitude"]
                : null,

            "akurasi_lokasi" => $row["akurasi_lokasi"] !== null
                ? (float)$row["akurasi_lokasi"]
                : null
        ]
    );

} catch (PDOException $e) {

    error_log(
        "API detail kegiatan - Database error: "
        . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan database saat mengambil detail kegiatan.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "API detail kegiatan - Server error: "
        . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
