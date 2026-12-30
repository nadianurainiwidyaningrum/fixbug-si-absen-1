
<?php

// =====================================================
// SI ABSEN - MONITORING ABSENSI BULANAN ADMIN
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
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);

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
// MENGHITUNG JARAK HAVERSINE
// =====================================================

function hitungJarak($lat1, $lon1, $lat2, $lon2): float
{
    $earthRadius = 6371000;

    $latFrom = deg2rad((float)$lat1);
    $lonFrom = deg2rad((float)$lon1);
    $latTo = deg2rad((float)$lat2);
    $lonTo = deg2rad((float)$lon2);

    $latDelta = $latTo - $latFrom;
    $lonDelta = $lonTo - $lonFrom;

    $a = sin($latDelta / 2) ** 2
        + cos($latFrom)
        * cos($latTo)
        * sin($lonDelta / 2) ** 2;

    // Menjaga nilai tetap dalam rentang 0 sampai 1.
    $a = max(0, min(1, $a));

    $c = 2 * atan2(sqrt($a), sqrt(1 - $a));

    return round($earthRadius * $c, 2);
}

// =====================================================
// MEMBENTUK URL FOTO
// Hanya menerima path relatif dari server.
// =====================================================

function buatFotoUrl($fotoPath): ?string
{
    if (
        $fotoPath === null ||
        trim((string)$fotoPath) === "" ||
        strtolower(trim((string)$fotoPath)) === "null"
    ) {
        return null;
    }

    $fotoPath = trim((string)$fotoPath);

    // Tolak URL eksternal.
    if (
        preg_match('/^[a-z][a-z0-9+.-]*:/i', $fotoPath) ||
        strpos($fotoPath, "//") === 0
    ) {
        return null;
    }

    $fotoPath = str_replace("\\", "/", $fotoPath);

    $path = ltrim($fotoPath, "/");

    $segments = explode("/", $path);

    foreach ($segments as $segment) {
        if (
            $segment === "" ||
            $segment === "." ||
            $segment === ".."
        ) {
            return null;
        }
    }

    $host = $_SERVER["HTTP_HOST"] ?? "";

    // Validasi host agar tidak memasukkan karakter URL sembarangan.
    if (
        $host === "" ||
        !preg_match('/^[a-zA-Z0-9.-]+(?::[0-9]{1,5})?$/', $host)
    ) {
        return null;
    }

    $https = (
        (!empty($_SERVER["HTTPS"]) && $_SERVER["HTTPS"] !== "off") ||
        (($_SERVER["SERVER_PORT"] ?? "") == 443)
    );

    $scheme = $https ? "https" : "http";

    $scriptDir = str_replace(
        "\\",
        "/",
        dirname($_SERVER["SCRIPT_NAME"] ?? "")
    );

    $baseUrl = $scheme . "://" . $host
        . rtrim($scriptDir, "/") . "/";

    $encodedSegments = array_map(
        "rawurlencode",
        $segments
    );

    return $baseUrl . implode("/", $encodedSegments);
}

// =====================================================
// DETAIL KEGIATAN
// =====================================================

function ambilDetailKegiatan($keterangan): array
{
    $keterangan = (string)($keterangan ?? "");

    $namaKegiatan = "";
    $deskripsiKegiatan = $keterangan;

    if (
        preg_match(
            '/Nama kegiatan:\s*(.*?)\s*\|\s*Keterangan:\s*(.*)/is',
            $keterangan,
            $matches
        )
    ) {
        $namaKegiatan = trim($matches[1]);
        $deskripsiKegiatan = trim($matches[2]);
    }

    return [
        "nama_kegiatan" => $namaKegiatan,
        "deskripsi_kegiatan" => $deskripsiKegiatan
    ];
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

    if ($jenis === "latitude" && ($angka < -90 || $angka > 90)) {
        return null;
    }

    if ($jenis === "longitude" && ($angka < -180 || $angka > 180)) {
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
// VALIDASI METHOD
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
    // 2. PENGATURAN MASA SESI
    // =================================================

    $masaSesi = 7;

    $stmtSetting = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmtSetting->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $setting = $stmtSetting->fetchColumn();

    if (
        $setting !== false &&
        is_numeric($setting) &&
        (int)$setting >= 1 &&
        (int)$setting <= 365
    ) {
        $masaSesi = (int)$setting;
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
        response(
            false,
            "Token tidak ditemukan. Silakan login kembali.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    $tokenHash = hash("sha256", $token);

    // =================================================
    // 4. VALIDASI SESI ADMIN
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
        response(
            false,
            "Sesi tidak valid atau sudah berakhir. Silakan login kembali.",
            null,
            401
        );
    }

    if ((int)$session["role_id"] !== 1) {
        response(
            false,
            "Akses hanya untuk Admin.",
            null,
            403
        );
    }

    // =================================================
    // 5. PERBARUI AKTIVITAS SESI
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
    // 6. VALIDASI FILTER BULAN
    // =================================================

    $bulan = trim(
        (string)($_GET["bulan"] ?? date("Y-m"))
    );

    $bulanObj = DateTime::createFromFormat("!Y-m", $bulan);

    $dateErrors = DateTime::getLastErrors();

    if (
        !$bulanObj ||
        ($dateErrors !== false &&
            ($dateErrors["warning_count"] > 0 ||
             $dateErrors["error_count"] > 0)) ||
        $bulanObj->format("Y-m") !== $bulan
    ) {
        response(
            false,
            "Format bulan tidak valid. Gunakan YYYY-MM.",
            null,
            400
        );
    }

    $awalBulan = $bulanObj->format("Y-m-01");

    $bulanBerikutnya = (clone $bulanObj)
        ->modify("+1 month")
        ->format("Y-m-01");

    $labelBulan = $bulanObj->format("F Y");

    // =================================================
    // 7. FILTER PENCARIAN
    // =================================================

    $search = trim(
        (string)($_GET["search"] ?? "")
    );

    // =================================================
    // 8. DATA MONITORING PER PENGGUNA
    // =================================================

    $sql = "
        SELECT
            u.id AS user_id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.status AS status_pengguna,

            CASE
                WHEN u.role_id = 2 THEN 'Pegawai'
                WHEN u.role_id = 3 THEN 'Dukuh'
                ELSE 'Lainnya'
            END AS role,

            COALESCE(a.jam_masuk, '') AS jam_masuk,
            COALESCE(a.jam_pulang, '') AS jam_pulang,
            COALESCE(a.jam_kegiatan_terakhir, '') AS jam_kegiatan_terakhir,

            COALESCE(a.jumlah_hari_hadir, 0) AS jumlah_hari_hadir,
            COALESCE(a.jumlah_pulang, 0) AS jumlah_pulang,
            COALESCE(a.jumlah_kegiatan, 0) AS jumlah_kegiatan,

            COALESCE(a.status_verifikasi_masuk, '') AS status_verifikasi_masuk,

            CASE
                WHEN COALESCE(a.jumlah_hari_hadir, 0) > 0
                THEN 'Hadir'
                ELSE 'Belum Hadir'
            END AS status_absensi

        FROM users u

        LEFT JOIN (

            SELECT
                user_id,

                SUBSTRING_INDEX(
                    GROUP_CONCAT(
                        CASE
                            WHEN jenis_absensi = 'masuk'
                            THEN waktu_absensi
                        END
                        ORDER BY tanggal DESC, waktu_absensi DESC, id DESC
                        SEPARATOR ','
                    ),
                    ',',
                    1
                ) AS jam_masuk,

                SUBSTRING_INDEX(
                    GROUP_CONCAT(
                        CASE
                            WHEN jenis_absensi = 'pulang'
                            THEN waktu_absensi
                        END
                        ORDER BY tanggal DESC, waktu_absensi DESC, id DESC
                        SEPARATOR ','
                    ),
                    ',',
                    1
                ) AS jam_pulang,

                SUBSTRING_INDEX(
                    GROUP_CONCAT(
                        CASE
                            WHEN jenis_absensi = 'kegiatan'
                            THEN waktu_absensi
                        END
                        ORDER BY tanggal DESC, waktu_absensi DESC, id DESC
                        SEPARATOR ','
                    ),
                    ',',
                    1
                ) AS jam_kegiatan_terakhir,

                COUNT(
                    DISTINCT CASE
                        WHEN jenis_absensi = 'masuk'
                        THEN tanggal
                    END
                ) AS jumlah_hari_hadir,

                SUM(
                    CASE
                        WHEN jenis_absensi = 'pulang' THEN 1
                        ELSE 0
                    END
                ) AS jumlah_pulang,

                SUM(
                    CASE
                        WHEN jenis_absensi = 'kegiatan' THEN 1
                        ELSE 0
                    END
                ) AS jumlah_kegiatan,

                SUBSTRING_INDEX(
                    GROUP_CONCAT(
                        CASE
                            WHEN jenis_absensi = 'masuk'
                            THEN COALESCE(status_verifikasi, '')
                        END
                        ORDER BY tanggal DESC, waktu_absensi DESC, id DESC
                        SEPARATOR ','
                    ),
                    ',',
                    1
                ) AS status_verifikasi_masuk

            FROM absensi

            WHERE tanggal >= :awal_bulan
              AND tanggal < :bulan_berikutnya

            GROUP BY user_id

        ) a ON a.user_id = u.id

        WHERE u.role_id IN (2, 3)
          AND LOWER(TRIM(u.status)) = 'aktif'
    ";

    $params = [
        ":awal_bulan" => $awalBulan,
        ":bulan_berikutnya" => $bulanBerikutnya
    ];

    // =================================================
    // 9. FILTER PENCARIAN PENGGUNA
    // Kolom wilayah tidak digunakan karena tidak tersedia
    // pada struktur tabel users yang sudah diperiksa.
    // =================================================

    if ($search !== "") {

        $sql .= "
            AND (
                u.nama_lengkap LIKE :nama
                OR u.nik LIKE :nik
                OR u.jabatan LIKE :jabatan
            )
        ";

        $keyword = "%" . $search . "%";

        $params[":nama"] = $keyword;
        $params[":nik"] = $keyword;
        $params[":jabatan"] = $keyword;
    }

    $sql .= " ORDER BY u.nama_lengkap ASC";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $monitoring = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // 10. SIAPKAN ID PENGGUNA
    // =================================================

    $userIds = [];

    foreach ($monitoring as $item) {
        $userIds[] = (int)$item["user_id"];
    }

    $riwayatPerPengguna = [];

    foreach ($userIds as $userId) {
        $riwayatPerPengguna[$userId] = [];
    }

    // =================================================
    // 11. AMBIL RIWAYAT ABSENSI
    // =================================================

    if (!empty($userIds)) {

        $placeholders = [];

        $historyParams = [
            ":awal_bulan" => $awalBulan,
            ":bulan_berikutnya" => $bulanBerikutnya
        ];

        foreach ($userIds as $index => $userId) {

            $placeholder = ":user_" . $index;

            $placeholders[] = $placeholder;

            $historyParams[$placeholder] = $userId;
        }

        $inClause = implode(", ", $placeholders);

        $historySql = "
            SELECT
                id,
                user_id,
                jenis_absensi,
                tanggal,
                waktu_absensi,
                keterangan,
                foto_path,
                latitude,
                longitude,
                akurasi_lokasi,
                jarak_meter,
                status_verifikasi,
                catatan_admin

            FROM absensi

            WHERE tanggal >= :awal_bulan
              AND tanggal < :bulan_berikutnya
              AND user_id IN ($inClause)

            ORDER BY tanggal DESC, waktu_absensi DESC, id DESC
        ";

        $historyStmt = $pdo->prepare($historySql);
        $historyStmt->execute($historyParams);

        $riwayat = $historyStmt->fetchAll(PDO::FETCH_ASSOC);

        foreach ($riwayat as $record) {

            $userId = (int)$record["user_id"];

            // -----------------------------------------
            // KOORDINAT
            // -----------------------------------------

            $latitude = nilaiKoordinat(
                $record["latitude"],
                "latitude"
            );

            $longitude = nilaiKoordinat(
                $record["longitude"],
                "longitude"
            );

            // -----------------------------------------
            // AKURASI GPS
            // -----------------------------------------

            $akurasi = nilaiNumerik(
                $record["akurasi_lokasi"]
            );

            // -----------------------------------------
            // JARAK DARI KANTOR
            // -----------------------------------------

            if (
                $record["jarak_meter"] !== null &&
                $record["jarak_meter"] !== ""
            ) {

                $jarakMeter = nilaiNumerik(
                    $record["jarak_meter"]
                );

            } elseif (
                $latitude !== null &&
                $longitude !== null
            ) {

                $jarakMeter = hitungJarak(
                    KANTOR_LATITUDE,
                    KANTOR_LONGITUDE,
                    $latitude,
                    $longitude
                );

            } else {

                $jarakMeter = null;
            }

            // -----------------------------------------
            // FOTO ABSENSI
            // -----------------------------------------

            $fotoPath = $record["foto_path"] ?? null;

            $fotoUrl = buatFotoUrl($fotoPath);

            // -----------------------------------------
            // DETAIL KEGIATAN
            // -----------------------------------------

            $detailKegiatan = [
                "nama_kegiatan" => "",
                "deskripsi_kegiatan" => ""
            ];

            if ($record["jenis_absensi"] === "kegiatan") {
                $detailKegiatan = ambilDetailKegiatan(
                    $record["keterangan"] ?? ""
                );
            }

            // -----------------------------------------
            // GOOGLE MAPS
            // -----------------------------------------

            $mapsUrl = null;

            if (
                $latitude !== null &&
                $longitude !== null
            ) {
                $mapsUrl = "https://www.google.com/maps/search/?api=1&query="
                    . $latitude . "," . $longitude;
            }

            // -----------------------------------------
            // DATA RIWAYAT
            // -----------------------------------------

            $riwayatPerPengguna[$userId][] = [

                "id" => (int)$record["id"],

                "jenis_absensi" => $record["jenis_absensi"],

                "tanggal" => $record["tanggal"],

                "waktu_absensi" => $record["waktu_absensi"],

                "keterangan" => $record["keterangan"],

                "nama_kegiatan" => $detailKegiatan["nama_kegiatan"],

                "deskripsi_kegiatan" => $detailKegiatan["deskripsi_kegiatan"],

                "foto_path" => $fotoPath,

                "foto_url" => $fotoUrl,

                "latitude" => $latitude,

                "longitude" => $longitude,

                "akurasi_lokasi" => $akurasi,

                "jarak_meter" => $jarakMeter,

                "status_verifikasi" => $record["status_verifikasi"],

                "catatan_admin" => $record["catatan_admin"],

                "maps_url" => $mapsUrl
            ];
        }
    }

    // =================================================
    // 12. GABUNGKAN RIWAYAT KE DATA MONITORING
    // =================================================

    foreach ($monitoring as &$item) {

        $userId = (int)$item["user_id"];

        $item["user_id"] = (string)$userId;

        $item["jumlah_hari_hadir"] =
            (int)$item["jumlah_hari_hadir"];

        $item["jumlah_pulang"] =
            (int)$item["jumlah_pulang"];

        $item["jumlah_kegiatan"] =
            (int)$item["jumlah_kegiatan"];

        $item["riwayat_absensi"] =
            $riwayatPerPengguna[$userId] ?? [];
    }

    unset($item);

    // =================================================
    // 13. RINGKASAN MONITORING BULANAN
    // =================================================

    $summaryStmt = $pdo->prepare("
        SELECT
            COUNT(*) AS total_pengguna,

            SUM(
                CASE
                    WHEN u.role_id = 2 THEN 1
                    ELSE 0
                END
            ) AS total_pegawai,

            SUM(
                CASE
                    WHEN u.role_id = 3 THEN 1
                    ELSE 0
                END
            ) AS total_dukuh,

            SUM(
                CASE
                    WHEN a.user_id IS NOT NULL THEN 1
                    ELSE 0
                END
            ) AS hadir,

            SUM(
                CASE
                    WHEN a.user_id IS NULL THEN 1
                    ELSE 0
                END
            ) AS belum_hadir

        FROM users u

        LEFT JOIN (

            SELECT DISTINCT user_id

            FROM absensi

            WHERE tanggal >= :awal_bulan
              AND tanggal < :bulan_berikutnya
              AND jenis_absensi = 'masuk'

        ) a ON a.user_id = u.id

        WHERE u.role_id IN (2, 3)
          AND LOWER(TRIM(u.status)) = 'aktif'
    ");

    $summaryStmt->execute([
        ":awal_bulan" => $awalBulan,
        ":bulan_berikutnya" => $bulanBerikutnya
    ]);

    $summary = $summaryStmt->fetch(PDO::FETCH_ASSOC);

    // =================================================
    // 14. FORMAT RINGKASAN
    // =================================================

    $ringkasan = [
        "total_pengguna" => (int)($summary["total_pengguna"] ?? 0),

        "total_pegawai" => (int)($summary["total_pegawai"] ?? 0),

        "total_dukuh" => (int)($summary["total_dukuh"] ?? 0),

        "hadir" => (int)($summary["hadir"] ?? 0),

        "belum_hadir" => (int)($summary["belum_hadir"] ?? 0)
    ];

    // =================================================
    // 15. RESPONSE
    // =================================================

    response(
        true,
        "Data monitoring absensi bulanan berhasil diambil.",
        [
            "bulan" => $bulan,
            "label_bulan" => $labelBulan,
            "tanggal" => $awalBulan,
            "ringkasan" => $ringkasan,
            "jumlah_ditemukan" => count($monitoring),
            "monitoring" => $monitoring
        ]
    );

} catch (PDOException $e) {

    error_log(
        "SI ABSEN MONITORING DATABASE ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database saat mengambil data monitoring.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "SI ABSEN MONITORING SERVER ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
