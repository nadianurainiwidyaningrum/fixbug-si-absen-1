
<?php

// =====================================================
// SI ABSEN - MONITORING LOKASI ADMIN
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=UTF-8");

require_once __DIR__ . "/config/database.php";

// =====================================================
// KONFIGURASI LOKASI KANTOR
// =====================================================

define("KANTOR_LATITUDE", -7.649075);
define("KANTOR_LONGITUDE", 110.3923238);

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
// MEMBACA TOKEN BEARER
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
// MENGHITUNG JARAK GPS
// =====================================================

function hitungJarakMeter(
    $lat1,
    $lon1,
    $lat2,
    $lon2
): float {

    $earthRadius = 6371000;

    $lat1 = deg2rad((float)$lat1);
    $lon1 = deg2rad((float)$lon1);

    $lat2 = deg2rad((float)$lat2);
    $lon2 = deg2rad((float)$lon2);

    $dLat = $lat2 - $lat1;
    $dLon = $lon2 - $lon1;

    $a = sin($dLat / 2) ** 2
        + cos($lat1)
        * cos($lat2)
        * sin($dLon / 2) ** 2;

    $a = max(0, min(1, $a));

    $c = 2 * atan2(
        sqrt($a),
        sqrt(1 - $a)
    );

    return round($earthRadius * $c, 2);
}

// =====================================================
// VALIDASI KOORDINAT
// =====================================================

function nilaiKoordinat($nilai, string $jenis): ?float
{
    if (
        $nilai === null ||
        $nilai === "" ||
        !is_numeric($nilai)
    ) {
        return null;
    }

    $angka = (float)$nilai;

    if (!is_finite($angka)) {
        return null;
    }

    if (
        $jenis === "latitude" &&
        ($angka < -90 || $angka > 90)
    ) {
        return null;
    }

    if (
        $jenis === "longitude" &&
        ($angka < -180 || $angka > 180)
    ) {
        return null;
    }

    return $angka;
}

// =====================================================
// VALIDASI NILAI NUMERIK
// =====================================================

function nilaiNumerik($nilai): ?float
{
    if (
        $nilai === null ||
        $nilai === "" ||
        !is_numeric($nilai)
    ) {
        return null;
    }

    $angka = (float)$nilai;

    return is_finite($angka) ? $angka : null;
}

// =====================================================
// MEMBACA PENGATURAN SISTEM
// =====================================================

function ambilPengaturan(PDO $pdo): array
{
    $stmt = $pdo->query("
        SELECT kunci, nilai
        FROM pengaturan_sistem
    ");

    $pengaturan = [];

    while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
        $pengaturan[$row["kunci"]] = $row["nilai"];
    }

    return $pengaturan;
}

function nilaiPengaturan(
    array $pengaturan,
    string $kunci,
    string $default
): string {

    if (
        !isset($pengaturan[$kunci]) ||
        trim((string)$pengaturan[$kunci]) === ""
    ) {
        return $default;
    }

    return trim((string)$pengaturan[$kunci]);
}

// =====================================================
// VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    header("Allow: GET");

    jsonResponse(
        false,
        "Metode request tidak diizinkan.",
        null,
        405
    );
}

// =====================================================
// PROGRAM UTAMA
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
    // 2. AMBIL PENGATURAN SISTEM
    // =================================================

    $pengaturan = ambilPengaturan($pdo);

    // Masa sesi tidak aktif.
    $masaSesi = 7;

    $settingMasaSesi = nilaiPengaturan(
        $pengaturan,
        "masa_sesi_tidak_aktif",
        "7"
    );

    if (
        is_numeric($settingMasaSesi) &&
        (int)$settingMasaSesi >= 1 &&
        (int)$settingMasaSesi <= 365
    ) {
        $masaSesi = (int)$settingMasaSesi;
    }

    // Radius Pegawai.
    $radiusPegawai = 25;

    $settingRadius = nilaiPengaturan(
        $pengaturan,
        "radius_absensi_meter",
        "25"
    );

    if (
        is_numeric($settingRadius) &&
        (float)$settingRadius >= 0
    ) {
        $radiusPegawai = (float)$settingRadius;
    }

    // Validasi GPS.
    $validasiGps = nilaiPengaturan(
        $pengaturan,
        "validasi_gps",
        "1"
    ) === "1";

    // =================================================
    // 3. HITUNG MASA SESI
    // =================================================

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
            '/^Bearer\s+(\S+)$/i',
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
    // 5. VALIDASI SESI ADMIN
    // =================================================

    $stmtSesi = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id,
            u.status AS status_pengguna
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

    $stmtSesi->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $sesi = $stmtSesi->fetch(PDO::FETCH_ASSOC);

    if (!$sesi) {
        jsonResponse(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa.",
            null,
            401
        );
    }

    if ((int)$sesi["role_id"] !== 1) {
        jsonResponse(
            false,
            "Hanya Admin yang dapat mengakses monitoring lokasi.",
            null,
            403
        );
    }

    // =================================================
    // 6. PERBARUI AKTIVITAS SESI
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
        ":session_id" => (int)$sesi["session_id"],
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 7. AMBIL LOKASI PRESENSI TERAKHIR
    // =================================================

    $query = "
        SELECT
            u.id AS user_id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS jabatan,

            a.id AS absensi_id,
            a.jenis_absensi,
            a.tanggal,
            a.waktu_absensi,
            a.latitude,
            a.longitude,
            a.akurasi_lokasi

        FROM users u

        INNER JOIN roles r
            ON r.id = u.role_id

        LEFT JOIN absensi a
            ON a.id = (
                SELECT a2.id
                FROM absensi a2
                WHERE a2.user_id = u.id
                  AND a2.latitude IS NOT NULL
                  AND a2.longitude IS NOT NULL
                ORDER BY
                    a2.tanggal DESC,
                    a2.waktu_absensi DESC,
                    a2.id DESC
                LIMIT 1
            )

        WHERE u.role_id IN (2, 3)
          AND u.status = 'aktif'

        ORDER BY u.nama_lengkap ASC
    ";

    $stmt = $pdo->prepare($query);
    $stmt->execute();

    $hasil = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // 8. SIAPKAN DATA LOKASI
    // =================================================

    $lokasi = [];

    $dalamRadius = 0;
    $luarRadius = 0;
    $belumAdaLokasi = 0;
    $lokasiTerdeteksi = 0;

    foreach ($hasil as $item) {

        $latitude = nilaiKoordinat(
            $item["latitude"],
            "latitude"
        );

        $longitude = nilaiKoordinat(
            $item["longitude"],
            "longitude"
        );

        $akurasi = nilaiNumerik(
            $item["akurasi_lokasi"]
        );

        $jarak = null;

        $status = "Belum Ada Lokasi";

        $role = strtolower(
            trim($item["jabatan"] ?? "")
        );

        // ---------------------------------------------
        // VALIDASI KOORDINAT
        // ---------------------------------------------

        if (
            $latitude !== null &&
            $longitude !== null
        ) {

            $jarak = hitungJarakMeter(
                KANTOR_LATITUDE,
                KANTOR_LONGITUDE,
                $latitude,
                $longitude
            );

            $lokasiTerdeteksi++;

            // -----------------------------------------
            // PEGAWAI
            // -----------------------------------------

            if ($role === "pegawai") {

                if (!$validasiGps) {

                    $status = "Lokasi Terdeteksi";

                } elseif ($jarak <= $radiusPegawai) {

                    $status = "Dalam Radius";
                    $dalamRadius++;

                } else {

                    $status = "Luar Radius";
                    $luarRadius++;
                }

            } else {

                // -------------------------------------
                // DUKUH
                // Tidak menggunakan radius Pegawai.
                // -------------------------------------

                $status = "Lokasi Terdeteksi";
            }

        } else {

            $belumAdaLokasi++;
        }

        // ---------------------------------------------
        // DATA LOKASI UNTUK ANDROID
        // ---------------------------------------------

        $lokasi[] = [

            "user_id" => (string)$item["user_id"],

            "nik" => $item["nik"],

            "nama_lengkap" => $item["nama_lengkap"],

            "jabatan" => $item["jabatan"],

            "absensi_id" => $item["absensi_id"],

            "jenis_absensi" => $item["jenis_absensi"],

            "tanggal" => $item["tanggal"],

            "waktu_absensi" => $item["waktu_absensi"],

            "latitude" => $latitude !== null
                ? (string)$latitude
                : "",

            "longitude" => $longitude !== null
                ? (string)$longitude
                : "",

            "akurasi_lokasi" => $akurasi,

            "jarak_meter" => $jarak,

            "status_lokasi" => $status
        ];
    }

    // =================================================
    // 9. RESPONSE BERHASIL
    // =================================================

    jsonResponse(
        true,
        "Data monitoring lokasi berhasil diambil.",
        [
            "ringkasan" => [
                "total_pengguna" => count($lokasi),
                "lokasi_terdeteksi" => $lokasiTerdeteksi,
                "dalam_radius" => $dalamRadius,
                "luar_radius" => $luarRadius,
                "belum_ada_lokasi" => $belumAdaLokasi
            ],

            "radius_pegawai_meter" => $radiusPegawai,

            "validasi_gps" => $validasiGps,

            "lokasi" => $lokasi
        ]
    );

} catch (PDOException $e) {

    error_log(
        "SI ABSEN MONITORING LOKASI DATABASE ERROR: "
        . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan database saat mengambil monitoring lokasi.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "SI ABSEN MONITORING LOKASI SERVER ERROR: "
        . $e->getMessage()
    );

    jsonResponse(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
