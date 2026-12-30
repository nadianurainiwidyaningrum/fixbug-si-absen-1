
<?php

// =====================================================
// SI ABSEN - TAMBAH KEGIATAN DUSUN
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

    if (ob_get_length()) {
        ob_clean();
    }

    http_response_code($httpCode);

    echo json_encode(
        [
            "success" => $success,
            "message" => $message,
            "data" => $data
        ],
        JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
    );

    exit;
}

// =====================================================
// AMBIL HEADER AUTHORIZATION
// =====================================================

function getAuthorizationHeader(): string
{
    $headers = function_exists("getallheaders")
        ? getallheaders()
        : [];

    foreach ($headers as $key => $value) {
        if (strtolower((string) $key) === "authorization") {
            return trim((string) $value);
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
// VALIDASI TANGGAL
// =====================================================

function validTanggal(string $tanggal): bool
{
    $date = DateTime::createFromFormat("!Y-m-d", $tanggal);

    return $date !== false
        && $date->format("Y-m-d") === $tanggal;
}

// =====================================================
// PANJANG KARAKTER
// =====================================================

function panjangTeks(string $teks): int
{
    return function_exists("mb_strlen")
        ? mb_strlen($teks, "UTF-8")
        : strlen($teks);
}

// =====================================================
// VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "POST") {
    header("Allow: POST");

    jsonResponse(
        false,
        "Method tidak diizinkan. Gunakan POST.",
        null,
        405
    );
}

// =====================================================
// KONFIGURASI UPLOAD
// =====================================================

$pdo = null;
$pathFoto = null;
$pathRelatifFoto = null;

$folderFoto = __DIR__
    . DIRECTORY_SEPARATOR . "uploads"
    . DIRECTORY_SEPARATOR . "kegiatan_dusun"
    . DIRECTORY_SEPARATOR;

$batasFoto = 5 * 1024 * 1024;

// =====================================================
// PROSES UTAMA
// =====================================================

try {

    // =================================================
    // 1. KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    // =================================================
    // 2. AMBIL PENGATURAN MASA SESI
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
    // 3. VALIDASI TOKEN
    // =================================================

    $authorization = getAuthorizationHeader();

    if (
        !preg_match(
            '/^Bearer\s+(.+)$/i',
            $authorization,
            $matches
        )
    ) {
        jsonResponse(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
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
    // 4. VALIDASI SESI DAN DATA PENGGUNA
    // =================================================

    $stmtSesi = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            us.last_activity_at,
            us.expires_at,

            u.nik,
            u.nama_lengkap,
            u.role_id,
            u.status AS status_pengguna,

            r.nama_role AS role

        FROM user_sessions us

        INNER JOIN users u
            ON u.id = us.user_id

        INNER JOIN roles r
            ON r.id = u.role_id

        WHERE
            us.token_hash = :token_hash
            AND us.revoked_at IS NULL

        LIMIT 1
    ");

    $stmtSesi->execute([
        ":token_hash" => $tokenHash
    ]);

    $user = $stmtSesi->fetch(PDO::FETCH_ASSOC);

    if (!$user) {
        jsonResponse(
            false,
            "Sesi tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    // =================================================
    // 5. VALIDASI MASA BERLAKU SESI
    // =================================================

    $waktuSekarang = time();

    $waktuTerakhirAktif = strtotime(
        $user["last_activity_at"]
    );

    $waktuKedaluwarsa = strtotime(
        $user["expires_at"]
    );

    if (
        $waktuTerakhirAktif === false ||
        $waktuKedaluwarsa === false
    ) {
        jsonResponse(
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

        $stmtCabut = $pdo->prepare("
            UPDATE user_sessions
            SET revoked_at = NOW()
            WHERE id = :session_id
              AND token_hash = :token_hash
              AND revoked_at IS NULL
        ");

        $stmtCabut->execute([
            ":session_id" => $user["session_id"],
            ":token_hash" => $tokenHash
        ]);

        jsonResponse(
            false,
            "Sesi telah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    // =================================================
    // 6. VALIDASI STATUS PENGGUNA
    // =================================================

    if (
        strtolower(trim($user["status_pengguna"])) !== "aktif"
    ) {
        jsonResponse(
            false,
            "Akun tidak aktif. Silakan hubungi Admin.",
            null,
            403
        );
    }

    // =================================================
    // 7. VALIDASI ROLE DUKUH
    // =================================================

    $role = strtolower(trim($user["role"]));

    if (
        (int) $user["role_id"] !== 3 ||
        $role !== "dukuh"
    ) {
        jsonResponse(
            false,
            "Hanya akun Dukuh yang dapat mengajukan Kegiatan Dusun.",
            null,
            403
        );
    }

    $userId = (int) $user["user_id"];
    $sessionId = (int) $user["session_id"];

    // =================================================
    // 8. AMBIL DATA FORM
    // =================================================

    $namaKegiatan = trim(
        (string) ($_POST["nama_kegiatan"] ?? "")
    );

    $tanggalKegiatan = trim(
        (string) ($_POST["tanggal_kegiatan"] ?? "")
    );

    $lokasi = trim(
        (string) ($_POST["lokasi"] ?? "")
    );

    $deskripsi = trim(
        (string) ($_POST["deskripsi"] ?? "")
    );

    $latitudeInput = $_POST["latitude"] ?? null;
    $longitudeInput = $_POST["longitude"] ?? null;

    // =================================================
    // 9. VALIDASI NAMA KEGIATAN
    // =================================================

    if ($namaKegiatan === "") {
        jsonResponse(
            false,
            "Nama kegiatan wajib diisi.",
            null,
            422
        );
    }

    if (panjangTeks($namaKegiatan) > 150) {
        jsonResponse(
            false,
            "Nama kegiatan maksimal 150 karakter.",
            null,
            422
        );
    }

    // =================================================
    // 10. VALIDASI TANGGAL
    // =================================================

    if (
        $tanggalKegiatan === "" ||
        !validTanggal($tanggalKegiatan)
    ) {
        jsonResponse(
            false,
            "Tanggal kegiatan tidak valid. Gunakan format YYYY-MM-DD.",
            null,
            422
        );
    }

    // =================================================
    // 11. VALIDASI DESKRIPSI
    // =================================================

    if ($deskripsi === "") {
        jsonResponse(
            false,
            "Deskripsi kegiatan wajib diisi.",
            null,
            422
        );
    }

    // =================================================
    // 12. VALIDASI LOKASI
    // =================================================

    if (panjangTeks($lokasi) > 255) {
        jsonResponse(
            false,
            "Lokasi maksimal 255 karakter.",
            null,
            422
        );
    }

    // =================================================
    // 13. VALIDASI KOORDINAT
    // =================================================

    $latitude = null;
    $longitude = null;

    $adaLatitude = (
        $latitudeInput !== null &&
        $latitudeInput !== ""
    );

    $adaLongitude = (
        $longitudeInput !== null &&
        $longitudeInput !== ""
    );

    if ($adaLatitude !== $adaLongitude) {
        jsonResponse(
            false,
            "Latitude dan longitude harus diisi bersamaan.",
            null,
            422
        );
    }

    if ($adaLatitude && $adaLongitude) {

        if (
            !is_scalar($latitudeInput) ||
            !is_scalar($longitudeInput) ||
            !is_numeric($latitudeInput) ||
            !is_numeric($longitudeInput)
        ) {
            jsonResponse(
                false,
                "Format koordinat tidak valid.",
                null,
                422
            );
        }

        $latitude = (float) $latitudeInput;
        $longitude = (float) $longitudeInput;

        if (
            !is_finite($latitude) ||
            !is_finite($longitude) ||
            $latitude < -90 ||
            $latitude > 90 ||
            $longitude < -180 ||
            $longitude > 180
        ) {
            jsonResponse(
                false,
                "Koordinat lokasi tidak valid.",
                null,
                422
            );
        }
    }

    // =================================================
    // 14. VALIDASI FOTO OPSIONAL
    // =================================================

    if (isset($_FILES["foto"])) {

        if (!is_array($_FILES["foto"])) {
            jsonResponse(
                false,
                "Data foto tidak valid.",
                null,
                422
            );
        }

        $foto = $_FILES["foto"];

        $kodeUpload = (int) (
            $foto["error"] ?? UPLOAD_ERR_NO_FILE
        );

        if ($kodeUpload !== UPLOAD_ERR_NO_FILE) {

            if ($kodeUpload !== UPLOAD_ERR_OK) {
                jsonResponse(
                    false,
                    "Upload foto gagal. Silakan coba kembali.",
                    null,
                    422
                );
            }

            if (
                empty($foto["tmp_name"]) ||
                !is_uploaded_file($foto["tmp_name"])
            ) {
                jsonResponse(
                    false,
                    "File foto tidak valid.",
                    null,
                    422
                );
            }

            $ukuranFoto = (int) ($foto["size"] ?? 0);

            if (
                $ukuranFoto <= 0 ||
                $ukuranFoto > $batasFoto
            ) {
                jsonResponse(
                    false,
                    "Ukuran foto harus lebih dari 0 dan maksimal 5 MB.",
                    null,
                    422
                );
            }

            // Periksa MIME berdasarkan isi file.
            $finfo = new finfo(FILEINFO_MIME_TYPE);
            $mime = $finfo->file($foto["tmp_name"]);

            $ekstensiMap = [
                "image/jpeg" => "jpg",
                "image/png" => "png",
                "image/webp" => "webp"
            ];

            if (!isset($ekstensiMap[$mime])) {
                jsonResponse(
                    false,
                    "Format foto harus JPG, PNG, atau WEBP.",
                    null,
                    422
                );
            }

            // Pastikan file benar-benar dapat dibaca sebagai gambar.
            $infoGambar = @getimagesize($foto["tmp_name"]);

            if (
                $infoGambar === false ||
                !isset($infoGambar["mime"]) ||
                $infoGambar["mime"] !== $mime
            ) {
                jsonResponse(
                    false,
                    "Isi file bukan gambar yang valid.",
                    null,
                    422
                );
            }

            // Buat folder upload jika belum tersedia.
            if (
                !is_dir($folderFoto) &&
                !mkdir($folderFoto, 0755, true) &&
                !is_dir($folderFoto)
            ) {
                throw new RuntimeException(
                    "Folder upload foto tidak dapat dibuat."
                );
            }

            $ekstensi = $ekstensiMap[$mime];

            $namaFoto = "dusun_"
                . $userId . "_"
                . date("Ymd_His") . "_"
                . bin2hex(random_bytes(8))
                . "." . $ekstensi;

            $pathFoto = $folderFoto . $namaFoto;

            $pathRelatifFoto = "uploads/kegiatan_dusun/"
                . $namaFoto;
        }
    }

    // =================================================
    // 15. MULAI TRANSAKSI
    // =================================================

    $pdo->beginTransaction();

    // =================================================
    // 16. SIMPAN FOTO JIKA ADA
    // =================================================

    if ($pathFoto !== null) {

        if (
            !move_uploaded_file(
                $foto["tmp_name"],
                $pathFoto
            )
        ) {
            throw new RuntimeException(
                "Foto kegiatan gagal disimpan."
            );
        }
    }

    // =================================================
    // 17. SIMPAN DATA KEGIATAN DUSUN
    // =================================================

    $stmtInsert = $pdo->prepare("
        INSERT INTO kegiatan_dusun (
            user_id,
            nama_kegiatan,
            tanggal_kegiatan,
            lokasi,
            latitude,
            longitude,
            deskripsi,
            foto_path,
            status
        ) VALUES (
            :user_id,
            :nama_kegiatan,
            :tanggal_kegiatan,
            :lokasi,
            :latitude,
            :longitude,
            :deskripsi,
            :foto_path,
            'menunggu'
        )
    ");

    $stmtInsert->execute([
        ":user_id" => $userId,
        ":nama_kegiatan" => $namaKegiatan,
        ":tanggal_kegiatan" => $tanggalKegiatan,
        ":lokasi" => $lokasi !== "" ? $lokasi : null,
        ":latitude" => $latitude,
        ":longitude" => $longitude,
        ":deskripsi" => $deskripsi,
        ":foto_path" => $pathRelatifFoto
    ]);

    $kegiatanId = (int) $pdo->lastInsertId();

    // =================================================
    // 18. PERBARUI AKTIVITAS SESI
    // =================================================

    $waktuAktivitasBaru = date("Y-m-d H:i:s");

    $waktuKedaluwarsaBaru = date(
        "Y-m-d H:i:s",
        time() + ($masaSesi * 86400)
    );

    $stmtUpdateSesi = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = :last_activity,
            expires_at = :expires_at
        WHERE
            id = :session_id
            AND token_hash = :token_hash
            AND revoked_at IS NULL
    ");

    $stmtUpdateSesi->execute([
        ":last_activity" => $waktuAktivitasBaru,
        ":expires_at" => $waktuKedaluwarsaBaru,
        ":session_id" => $sessionId,
        ":token_hash" => $tokenHash
    ]);

    // =================================================
    // 19. COMMIT TRANSAKSI
    // =================================================

    $pdo->commit();

    // Foto sudah tersimpan dan transaksi berhasil.
    $pathFoto = null;

    // =================================================
    // 20. RESPONSE BERHASIL
    // =================================================

    jsonResponse(
        true,
        "Pengajuan Kegiatan Dusun berhasil disimpan dan menunggu pemeriksaan Admin.",
        [
            "id" => $kegiatanId,
            "user_id" => $userId,
            "nama_lengkap" => $user["nama_lengkap"],
            "role" => $user["role"],
            "nama_kegiatan" => $namaKegiatan,
            "tanggal_kegiatan" => $tanggalKegiatan,
            "lokasi" => $lokasi,
            "latitude" => $latitude,
            "longitude" => $longitude,
            "deskripsi" => $deskripsi,
            "foto_path" => $pathRelatifFoto,
            "status" => "menunggu"
        ],
        201
    );

} catch (Throwable $e) {

    // =================================================
    // 21. ROLLBACK JIKA TERJADI KEGAGALAN
    // =================================================

    if (
        $pdo instanceof PDO &&
        $pdo->inTransaction()
    ) {
        $pdo->rollBack();
    }

    // Hapus file jika sudah dipindahkan tetapi transaksi gagal.
    if (
        $pathFoto !== null &&
        is_file($pathFoto)
    ) {
        @unlink($pathFoto);
    }

    error_log(
        "SI ABSEN - TAMBAH KEGIATAN DUSUN: "
        . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan saat menyimpan Kegiatan Dusun.",
        null,
        500
    );
}
