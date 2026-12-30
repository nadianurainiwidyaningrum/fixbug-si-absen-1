
<?php

// =====================================================
// SI ABSEN - TAMBAH AKUN PEGAWAI DAN DUKUH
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
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

// =====================================================
// HELPER
// =====================================================

function panjangTeks($value)
{
    return function_exists("mb_strlen")
        ? mb_strlen($value, "UTF-8")
        : strlen($value);
}

function inputOpsional($value)
{
    $value = trim((string) $value);
    return $value === "" ? null : $value;
}

function getAuthorizationHeader()
{
    if (function_exists("getallheaders")) {
        $headers = getallheaders();

        foreach ($headers as $key => $value) {
            if (strtolower((string) $key) === "authorization") {
                return trim((string) $value);
            }
        }
    }

    return trim(
        (string) (
            $_SERVER["HTTP_AUTHORIZATION"]
            ?? $_SERVER["REDIRECT_HTTP_AUTHORIZATION"]
            ?? ""
        )
    );
}

// =====================================================
// PROGRAM UTAMA
// =====================================================

$pdo = null;

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    if ($_SERVER["REQUEST_METHOD"] !== "POST") {
        header("Allow: POST");

        response(
            false,
            "Method tidak diizinkan. Gunakan POST.",
            null,
            405
        );
    }

    // =================================================
    // 2. KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    // =================================================
    // 3. VALIDASI TOKEN BEARER
    // =================================================

    $authorization = getAuthorizationHeader();

    if (!preg_match('/^Bearer\s+(\S+)$/i', $authorization, $matches)) {
        response(false, "Token autentikasi tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);

    if ($token === "") {
        response(false, "Token autentikasi tidak valid.", null, 401);
    }

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 4. AMBIL PENGATURAN MASA SESI
    // =================================================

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

    $masaSesi = is_numeric($nilaiMasaSesi)
        ? (int) $nilaiMasaSesi
        : 7;

    if ($masaSesi < 1 || $masaSesi > 365) {
        $masaSesi = 7;
    }

    // =================================================
    // 5. VALIDASI SESI ADMIN
    // =================================================

    $waktuSekarang = date("Y-m-d H:i:s");

    $batasAktivitas = date(
        "Y-m-d H:i:s",
        strtotime("-" . $masaSesi . " days")
    );

    $stmtSession = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id,
            u.status AS user_status
        FROM user_sessions us
        INNER JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :waktu_sekarang
          AND COALESCE(us.last_activity_at, us.created_at) >= :batas_aktivitas
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmtSession->execute([
        ":token_hash" => $tokenHash,
        ":waktu_sekarang" => $waktuSekarang,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $session = $stmtSession->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        response(
            false,
            "Sesi tidak valid atau sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    if ((int) $session["role_id"] !== 1) {
        response(false, "Akses hanya untuk Admin.", null, 403);
    }

    // =================================================
    // 6. AMBIL INPUT JSON
    // =================================================

    $rawInput = file_get_contents("php://input");
    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        response(false, "Format data tidak valid.", null, 400);
    }

    // =================================================
    // 7. TENTUKAN JENIS AKUN
    // =================================================

    $jenisAkun = strtolower(
        trim((string) ($input["jenis_akun"] ?? ""))
    );

    if (!in_array($jenisAkun, ["pegawai", "dukuh"], true)) {
        response(
            false,
            "Jenis akun tidak valid. Gunakan pegawai atau dukuh.",
            null,
            400
        );
    }

    $roleId = ($jenisAkun === "pegawai") ? 2 : 3;

    $namaRole = ($jenisAkun === "pegawai") ? "Pegawai" : "Dukuh";

    // =================================================
    // 8. AMBIL DATA
    // =================================================

    $nik = trim((string) ($input["nik"] ?? ""));

    $namaLengkap = trim(
        (string) ($input["nama_lengkap"] ?? "")
    );

    $nomorWhatsapp = inputOpsional(
        $input["nomor_whatsapp"] ?? ""
    );

    $email = inputOpsional(
        $input["email"] ?? ""
    );

    $jabatan = trim(
        (string) ($input["jabatan"] ?? "")
    );

    $wilayah = inputOpsional(
        $input["wilayah"] ?? ""
    );

    $alamat = inputOpsional(
        $input["alamat"] ?? ""
    );

    $password = $input["password"] ?? "";

    // =================================================
    // 9. VALIDASI INPUT WAJIB
    // =================================================

    if ($nik === "") {
        response(false, "NIK wajib diisi.", null, 400);
    }

    if ($namaLengkap === "") {
        response(false, "Nama lengkap wajib diisi.", null, 400);
    }

    if ($jabatan === "") {
        response(false, "Jabatan wajib diisi.", null, 400);
    }

    if (!is_string($password) || $password === "") {
        response(false, "Password wajib diisi.", null, 400);
    }

    if ($jenisAkun === "pegawai" && $nomorWhatsapp === null) {
        response(false, "Nomor WhatsApp wajib diisi.", null, 400);
    }

    if ($jenisAkun === "dukuh" && $wilayah === null) {
        response(false, "Wilayah Dukuh wajib diisi.", null, 400);
    }

    // =================================================
    // 10. VALIDASI PANJANG INPUT
    // =================================================

    if (panjangTeks($nik) > 32) {
        response(false, "NIK maksimal 32 karakter.", null, 400);
    }

    if (panjangTeks($namaLengkap) > 120) {
        response(false, "Nama lengkap maksimal 120 karakter.", null, 400);
    }

    if ($nomorWhatsapp !== null && panjangTeks($nomorWhatsapp) > 20) {
        response(false, "Nomor WhatsApp maksimal 20 karakter.", null, 400);
    }

    if ($email !== null) {
        if (panjangTeks($email) > 150) {
            response(false, "Email maksimal 150 karakter.", null, 400);
        }

        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            response(false, "Format email tidak valid.", null, 400);
        }
    }

    if (panjangTeks($jabatan) > 100) {
        response(false, "Jabatan maksimal 100 karakter.", null, 400);
    }

    if ($wilayah !== null && panjangTeks($wilayah) > 100) {
        response(false, "Wilayah maksimal 100 karakter.", null, 400);
    }

    if ($alamat !== null && panjangTeks($alamat) > 5000) {
        response(false, "Alamat terlalu panjang.", null, 400);
    }

    // =================================================
    // 11. VALIDASI PASSWORD
    // =================================================

    if (strlen($password) < 12) {
        response(false, "Password minimal 12 karakter.", null, 400);
    }

    if (strlen($password) > 72) {
        response(false, "Password maksimal 72 byte.", null, 400);
    }

    // =================================================
    // 12. CEK NIK DUPLIKAT
    // =================================================

    $checkNik = $pdo->prepare("
        SELECT id
        FROM users
        WHERE nik = :nik
        LIMIT 1
    ");

    $checkNik->execute([
        ":nik" => $nik
    ]);

    if ($checkNik->fetch(PDO::FETCH_ASSOC)) {
        response(false, "NIK sudah terdaftar.", null, 409);
    }

    // =================================================
    // 13. HASH PASSWORD
    // =================================================

    $passwordHash = password_hash(
        $password,
        PASSWORD_DEFAULT
    );

    if ($passwordHash === false) {
        throw new RuntimeException("Gagal membuat password hash.");
    }

    // =================================================
    // 14. HITUNG MASA BERLAKU SESI
    // =================================================

    $masaBerlakuBaru = date(
        "Y-m-d H:i:s",
        strtotime("+" . $masaSesi . " days")
    );

    // =================================================
    // 15. SIMPAN AKUN SESUAI ROLE
    // =================================================

    $pdo->beginTransaction();

    $insert = $pdo->prepare("
        INSERT INTO users (
            role_id,
            nik,
            nama_lengkap,
            nomor_whatsapp,
            email,
            password_hash,
            jabatan,
            wilayah,
            alamat,
            status,
            created_at,
            updated_at
        ) VALUES (
            :role_id,
            :nik,
            :nama_lengkap,
            :nomor_whatsapp,
            :email,
            :password_hash,
            :jabatan,
            :wilayah,
            :alamat,
            'aktif',
            NOW(),
            NOW()
        )
    ");

    $insert->execute([
        ":role_id" => $roleId,
        ":nik" => $nik,
        ":nama_lengkap" => $namaLengkap,
        ":nomor_whatsapp" => $nomorWhatsapp,
        ":email" => $email,
        ":password_hash" => $passwordHash,
        ":jabatan" => $jabatan,
        ":wilayah" => $wilayah,
        ":alamat" => $alamat
    ]);

    $userId = $pdo->lastInsertId();

    // =================================================
    // 16. PERBARUI SESI ADMIN
    // =================================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :aktivitas,
            expires_at = :kedaluwarsa
        WHERE id = :session_id
          AND token_hash = :token_hash
          AND revoked_at IS NULL
          AND expires_at > :waktu_sekarang
    ");

    $updateSession->execute([
        ":aktivitas" => $waktuSekarang,
        ":kedaluwarsa" => $masaBerlakuBaru,
        ":session_id" => $session["session_id"],
        ":token_hash" => $tokenHash,
        ":waktu_sekarang" => $waktuSekarang
    ]);

    // =================================================
    // 17. COMMIT TRANSAKSI
    // =================================================

    $pdo->commit();

    // =================================================
    // 18. RESPONSE BERHASIL
    // =================================================

    response(
        true,
        "Akun " . $namaRole . " berhasil ditambahkan.",
        [
            "id" => (string) $userId,
            "nik" => $nik,
            "nama_lengkap" => $namaLengkap,
            "role_id" => $roleId,
            "role" => $namaRole,
            "status" => "aktif"
        ],
        201
    );

} catch (PDOException $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log(
        "SI ABSEN TAMBAH AKUN DATABASE ERROR: " . $e->getMessage()
    );

    if ($e->getCode() === "23000") {
        response(
            false,
            "NIK atau data unik lainnya sudah digunakan.",
            null,
            409
        );
    }

    response(
        false,
        "Terjadi kesalahan database saat menambahkan akun.",
        null,
        500
    );

} catch (Throwable $e) {

    if ($pdo instanceof PDO && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log(
        "SI ABSEN TAMBAH AKUN SERVER ERROR: " . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan server saat menambahkan akun.",
        null,
        500
    );

} finally {

    $pdo = null;
}
