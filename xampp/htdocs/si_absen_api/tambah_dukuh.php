
<?php

// =====================================================
// SI ABSEN - TAMBAH AKUN DUKUH
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=UTF-8");

function response($success, $message, $data = null, $code = 200)
{
    if (ob_get_length()) {
        ob_clean();
    }

    http_response_code($code);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// AMBIL TOKEN BEARER
// =====================================================

function ambilTokenBearer()
{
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

    if (
        empty($authorization) &&
        isset($_SERVER["REDIRECT_HTTP_AUTHORIZATION"])
    ) {
        $authorization = $_SERVER["REDIRECT_HTTP_AUTHORIZATION"];
    }

    if (
        !preg_match(
            '/^Bearer\s+(.+)$/i',
            trim($authorization),
            $matches
        )
    ) {
        return null;
    }

    $token = trim($matches[1]);

    return $token !== "" ? $token : null;
}

// =====================================================
// PROSES UTAMA
// =====================================================

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    if ($_SERVER["REQUEST_METHOD"] !== "POST") {
        header("Allow: POST");

        response(
            false,
            "Method tidak diizinkan.",
            null,
            405
        );
    }

    // =================================================
    // 2. KONEKSI DATABASE
    // =================================================

    require_once __DIR__ . "/config/database.php";

    $database = new Database();
    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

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

    $pengaturan = $stmtPengaturan->fetch(PDO::FETCH_ASSOC);

    if (
        $pengaturan &&
        is_numeric($pengaturan["nilai"])
    ) {
        $masaSesi = (int) $pengaturan["nilai"];
    }

    $masaSesi = max(1, min(365, $masaSesi));

    // =================================================
    // 4. VALIDASI TOKEN
    // =================================================

    $token = ambilTokenBearer();

    if ($token === null) {
        response(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 5. VALIDASI SESI DAN ADMIN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            us.last_activity_at,
            us.expires_at,

            u.role_id,
            u.status

        FROM user_sessions us

        INNER JOIN users u
            ON u.id = us.user_id

        WHERE
            us.token_hash = :token_hash
            AND us.revoked_at IS NULL

        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
    ]);

    $admin = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$admin) {
        response(
            false,
            "Sesi tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    // =================================================
    // 6. VALIDASI MASA BERLAKU SESI
    // =================================================

    $waktuSekarang = time();

    $waktuTerakhirAktif = strtotime(
        $admin["last_activity_at"]
    );

    $waktuKedaluwarsa = strtotime(
        $admin["expires_at"]
    );

    if (
        $waktuTerakhirAktif === false ||
        $waktuKedaluwarsa === false
    ) {
        response(
            false,
            "Data sesi tidak valid. Silakan login kembali.",
            null,
            401
        );
    }

    $batasTidakAktif = $waktuSekarang - (
        $masaSesi * 86400
    );

    if (
        $waktuKedaluwarsa <= $waktuSekarang ||
        $waktuTerakhirAktif < $batasTidakAktif
    ) {

        $cabutSesi = $pdo->prepare("
            UPDATE user_sessions
            SET revoked_at = NOW()
            WHERE id = :session_id
              AND token_hash = :token_hash
              AND revoked_at IS NULL
        ");

        $cabutSesi->execute([
            ":session_id" => $admin["session_id"],
            ":token_hash" => $tokenHash
        ]);

        response(
            false,
            "Sesi telah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    // =================================================
    // 7. VALIDASI STATUS ADMIN
    // =================================================

    if ($admin["status"] !== "aktif") {
        response(
            false,
            "Akun Admin tidak aktif.",
            null,
            403
        );
    }

    // =================================================
    // 8. VALIDASI ROLE ADMIN
    // =================================================

    if ((int) $admin["role_id"] !== 1) {
        response(
            false,
            "Akses ditolak. Hanya Admin yang dapat menambahkan Dukuh.",
            null,
            403
        );
    }

    // =================================================
    // 9. AMBIL INPUT JSON
    // =================================================

    $input = json_decode(
        file_get_contents("php://input"),
        true
    );

    if (!is_array($input)) {
        response(
            false,
            "Format JSON tidak valid.",
            null,
            400
        );
    }

    $nik = trim((string) ($input["nik"] ?? ""));
    $nama = trim((string) ($input["nama_lengkap"] ?? ""));
    $nomorWhatsapp = trim((string) ($input["nomor_whatsapp"] ?? ""));
    $wilayah = trim((string) ($input["wilayah"] ?? ""));
    $alamat = trim((string) ($input["alamat"] ?? ""));
    $jabatan = trim((string) ($input["jabatan"] ?? "Dukuh"));
    $password = (string) ($input["password"] ?? "");

    // =================================================
    // 10. VALIDASI INPUT
    // =================================================

    if (
        $nik === "" ||
        $nama === "" ||
        $wilayah === "" ||
        $password === ""
    ) {
        response(
            false,
            "NIK, nama lengkap, wilayah, dan password wajib diisi.",
            null,
            422
        );
    }

    if (strlen($nik) > 32) {
        response(
            false,
            "NIK maksimal 32 karakter.",
            null,
            422
        );
    }

    if (strlen($nama) > 120) {
        response(
            false,
            "Nama lengkap maksimal 120 karakter.",
            null,
            422
        );
    }

    if (strlen($wilayah) > 100) {
        response(
            false,
            "Nama wilayah maksimal 100 karakter.",
            null,
            422
        );
    }

    if (strlen($password) < 12) {
        response(
            false,
            "Password minimal 12 karakter.",
            null,
            422
        );
    }

    if (strlen($nomorWhatsapp) > 20) {
        response(
            false,
            "Nomor WhatsApp maksimal 20 karakter.",
            null,
            422
        );
    }

    if (strlen($jabatan) > 100) {
        response(
            false,
            "Jabatan maksimal 100 karakter.",
            null,
            422
        );
    }

    if ($jabatan === "") {
        response(
            false,
            "Jabatan wajib diisi.",
            null,
            422
        );
    }

    // =================================================
    // 11. BUAT HASH PASSWORD
    // =================================================

    $passwordHash = password_hash(
        $password,
        PASSWORD_DEFAULT
    );

    if ($passwordHash === false) {
        throw new RuntimeException(
            "Gagal membuat hash password."
        );
    }

    // =================================================
    // 12. TRANSAKSI PEMBUATAN AKUN
    // =================================================

    $pdo->beginTransaction();

    // Cek NIK duplikat.
    $checkNik = $pdo->prepare("
        SELECT id
        FROM users
        WHERE nik = :nik
        LIMIT 1
        FOR UPDATE
    ");

    $checkNik->execute([
        ":nik" => $nik
    ]);

    if ($checkNik->fetch()) {
        $pdo->rollBack();

        response(
            false,
            "NIK sudah terdaftar.",
            null,
            409
        );
    }

    // Cek nomor WhatsApp duplikat.
    if ($nomorWhatsapp !== "") {

        $checkWhatsapp = $pdo->prepare("
            SELECT id
            FROM users
            WHERE nomor_whatsapp = :nomor
            LIMIT 1
            FOR UPDATE
        ");

        $checkWhatsapp->execute([
            ":nomor" => $nomorWhatsapp
        ]);

        if ($checkWhatsapp->fetch()) {
            $pdo->rollBack();

            response(
                false,
                "Nomor WhatsApp sudah digunakan akun lain.",
                null,
                409
            );
        }
    }

    // Buat akun Dukuh.
    $insert = $pdo->prepare("
        INSERT INTO users (
            role_id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            password_hash,
            jabatan,
            wilayah,
            alamat,
            status
        ) VALUES (
            3,
            :nik,
            :nama,
            :nomor,
            :password_hash,
            :jabatan,
            :wilayah,
            :alamat,
            'aktif'
        )
    ");

    $insert->execute([
        ":nik" => $nik,
        ":nama" => $nama,
        ":nomor" => $nomorWhatsapp !== ""
            ? $nomorWhatsapp
            : null,
        ":password_hash" => $passwordHash,
        ":jabatan" => $jabatan,
        ":wilayah" => $wilayah,
        ":alamat" => $alamat !== ""
            ? $alamat
            : null
    ]);

    $dukuhId = (int) $pdo->lastInsertId();

    // =================================================
    // 13. CATAT LOG AKTIVITAS
    // =================================================

    try {

        $log = $pdo->prepare("
            INSERT INTO log_aktivitas (
                user_id,
                aktivitas,
                created_at
            ) VALUES (
                :user_id,
                :aktivitas,
                NOW()
            )
        ");

        $log->execute([
            ":user_id" => $admin["user_id"],
            ":aktivitas" => "Menambahkan akun Dukuh: " . $nama
        ]);

    } catch (Throwable $logError) {

        // Log gagal tidak membatalkan pembuatan akun.
        error_log(
            "Gagal mencatat log tambah Dukuh: " .
            $logError->getMessage()
        );
    }

    // =================================================
    // 14. PERBARUI AKTIVITAS SESI ADMIN
    // =================================================

    $waktuAktivitasBaru = date("Y-m-d H:i:s");

    $waktuKedaluwarsaBaru = date(
        "Y-m-d H:i:s",
        time() + ($masaSesi * 86400)
    );

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity,
            expires_at = :expires_at
        WHERE
            id = :session_id
            AND token_hash = :token_hash
            AND revoked_at IS NULL
    ");

    $updateSession->execute([
        ":last_activity" => $waktuAktivitasBaru,
        ":expires_at" => $waktuKedaluwarsaBaru,
        ":session_id" => $admin["session_id"],
        ":token_hash" => $tokenHash
    ]);

    // =================================================
    // 15. SIMPAN TRANSAKSI
    // =================================================

    $pdo->commit();

    // =================================================
    // 16. RESPONSE
    // =================================================

    response(
        true,
        "Akun Dukuh berhasil ditambahkan.",
        [
            "id" => $dukuhId,
            "nik" => $nik,
            "nama_lengkap" => $nama,
            "nomor_whatsapp" => $nomorWhatsapp,
            "jabatan" => $jabatan,
            "wilayah" => $wilayah,
            "status" => "aktif"
        ],
        201
    );

} catch (Throwable $e) {

    if (
        isset($pdo) &&
        $pdo instanceof PDO &&
        $pdo->inTransaction()
    ) {
        $pdo->rollBack();
    }

    error_log(
        "Error tambah akun Dukuh: " . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan saat menambahkan akun Dukuh.",
        null,
        500
    );
}
