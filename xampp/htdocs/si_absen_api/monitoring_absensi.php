
<?php

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

require_once __DIR__ . "/config/database.php";

// =====================================================
// KONFIGURASI LOKASI KANTOR
// =====================================================

define("KANTOR_LATITUDE", -7.649075);
define("KANTOR_LONGITUDE", 110.3923238);

// =====================================================
// RESPONSE JSON
// =====================================================

function response($success, $message, $data = null, $code = 200)
{
    http_response_code($code);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

// =====================================================
// MENGHITUNG JARAK HAVERSINE
// =====================================================

function hitungJarak($lat1, $lon1, $lat2, $lon2)
{
    $earthRadius = 6371000;

    $latFrom = deg2rad((float) $lat1);
    $lonFrom = deg2rad((float) $lon1);
    $latTo = deg2rad((float) $lat2);
    $lonTo = deg2rad((float) $lon2);

    $latDelta = $latTo - $latFrom;
    $lonDelta = $lonTo - $lonFrom;

    $a = sin($latDelta / 2) ** 2
        + cos($latFrom)
        * cos($latTo)
        * sin($lonDelta / 2) ** 2;

    $c = 2 * atan2(sqrt($a), sqrt(1 - $a));

    return round($earthRadius * $c, 2);
}

// =====================================================
// MEMBENTUK URL FOTO
// =====================================================

function buatFotoUrl($fotoPath)
{
    if (
        $fotoPath === null
        || trim((string) $fotoPath) === ""
        || strtolower(trim((string) $fotoPath)) === "null"
    ) {
        return null;
    }

    $fotoPath = trim((string) $fotoPath);

    if (preg_match('/^https?:\/\//i', $fotoPath)) {
        return $fotoPath;
    }

    $host = $_SERVER["HTTP_HOST"] ?? "";

    if ($host === "") {
        return null;
    }

    $https = (
        (!empty($_SERVER["HTTPS"]) && $_SERVER["HTTPS"] !== "off")
        || (($_SERVER["SERVER_PORT"] ?? "") == 443)
    );

    $scheme = $https ? "https" : "http";

    $scriptDir = str_replace(
        "\\",
        "/",
        dirname($_SERVER["SCRIPT_NAME"] ?? "")
    );

    $baseUrl = $scheme . "://" . $host
        . rtrim($scriptDir, "/") . "/";

    $path = ltrim($fotoPath, "/");

    $segments = explode("/", $path);

    $encodedSegments = array_map(
        "rawurlencode",
        $segments
    );

    return $baseUrl . implode("/", $encodedSegments);
}

// =====================================================
// DETAIL KEGIATAN
// =====================================================

function ambilDetailKegiatan($keterangan)
{
    $namaKegiatan = "";
    $deskripsiKegiatan = $keterangan ?? "";

    if (
        preg_match(
            '/Nama kegiatan:\s*(.*?)\s*\|\s*Keterangan:\s*(.*)/is',
            $keterangan ?? "",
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
// VALIDASI NILAI KOORDINAT
// =====================================================

function nilaiKoordinat($nilai)
{
    if ($nilai === null || $nilai === "" || !is_numeric($nilai)) {
        return null;
    }

    $angka = (float) $nilai;

    return is_finite($angka) ? $angka : null;
}

// =====================================================
// VALIDASI NILAI NUMERIK
// =====================================================

function nilaiNumerik($nilai)
{
    if ($nilai === null || $nilai === "" || !is_numeric($nilai)) {
        return null;
    }

    $angka = (float) $nilai;

    return is_finite($angka) ? $angka : null;
}

// =====================================================
// PROGRAM UTAMA
// =====================================================

try {

    // =================================================
    // KONEKSI DATABASE
    // =================================================

    $database = new Database();
    $pdo = $database->getConnection();

    if (!$pdo) {
        response(false, "Koneksi database gagal.", null, 500);
    }

    // =================================================
    // VALIDASI TOKEN
    // =================================================

    $headers = function_exists("getallheaders")
        ? getallheaders()
        : [];

    $authorization = $headers["Authorization"]
        ?? $headers["authorization"]
        ?? $_SERVER["HTTP_AUTHORIZATION"]
        ?? "";

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        response(false, "Token tidak ditemukan.", null, 401);
    }

    $token = trim($matches[1]);
    $tokenHash = hash("sha256", $token);

    // =================================================
    // VALIDASI SESI ADMIN
    // =================================================

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.role_id
        FROM user_sessions us
        JOIN users u ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
        LIMIT 1
    ");

    $stmt->execute([
        ":token_hash" => $tokenHash
    ]);

    $session = $stmt->fetch(PDO::FETCH_ASSOC);

    if (!$session) {
        response(
            false,
            "Sesi tidak valid atau sudah berakhir.",
            null,
            401
        );
    }

    if ((int) $session["role_id"] !== 1) {
        response(false, "Akses hanya untuk Admin.", null, 403);
    }

    // =================================================
    // PERBARUI AKTIVITAS SESI
    // =================================================

    $updateSession = $pdo->prepare("
        UPDATE user_sessions
        SET last_activity_at = NOW()
        WHERE id = :id
    ");

    $updateSession->execute([
        ":id" => $session["session_id"]
    ]);

    // =================================================
    // FILTER BULAN
    // =================================================

    $bulan = trim($_GET["bulan"] ?? date("Y-m"));

    $bulanObj = DateTime::createFromFormat("!Y-m", $bulan);

    if (
        !$bulanObj
        || $bulanObj->format("Y-m") !== $bulan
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

    $search = trim($_GET["search"] ?? "");

    // =================================================
    // DATA MONITORING PER PENGGUNA
    // =================================================

    $sql = "
        SELECT
            u.id AS user_id,
            u.nik,
            u.nama_lengkap,
            u.jabatan,
            u.wilayah,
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
          AND LOWER(TRIM(u.status)) IN ('aktif', 'active')
    ";

    $params = [
        ":awal_bulan" => $awalBulan,
        ":bulan_berikutnya" => $bulanBerikutnya
    ];

    // =================================================
    // PENCARIAN PENGGUNA
    // =================================================

    if ($search !== "") {

        $sql .= "
            AND (
                u.nama_lengkap LIKE :nama
                OR u.nik LIKE :nik
                OR u.jabatan LIKE :jabatan
                OR u.wilayah LIKE :wilayah
            )
        ";

        $keyword = "%" . $search . "%";

        $params[":nama"] = $keyword;
        $params[":nik"] = $keyword;
        $params[":jabatan"] = $keyword;
        $params[":wilayah"] = $keyword;
    }

    $sql .= " ORDER BY u.nama_lengkap ASC";

    $stmt = $pdo->prepare($sql);
    $stmt->execute($params);

    $monitoring = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // =================================================
    // AMBIL ID PENGGUNA
    // =================================================

    $userIds = [];

    foreach ($monitoring as $item) {
        $userIds[] = (int) $item["user_id"];
    }

    $riwayatPerPengguna = [];

    foreach ($userIds as $userId) {
        $riwayatPerPengguna[$userId] = [];
    }

    // =================================================
    // AMBIL RIWAYAT TRANSAKSI ABSENSI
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

            $userId = (int) $record["user_id"];

            // -----------------------------------------
            // KOORDINAT
            // -----------------------------------------

            $latitude = nilaiKoordinat($record["latitude"]);
            $longitude = nilaiKoordinat($record["longitude"]);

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
                $record["jarak_meter"] !== null
                && $record["jarak_meter"] !== ""
            ) {

                $jarakMeter = nilaiNumerik(
                    $record["jarak_meter"]
                );

            } elseif (
                $latitude !== null
                && $longitude !== null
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
                $latitude !== null
                && $longitude !== null
            ) {

                $mapsUrl = "https://www.google.com/maps/search/?api=1&query="
                    . $latitude . "," . $longitude;
            }

            // -----------------------------------------
            // DATA RIWAYAT
            // -----------------------------------------

            $riwayatPerPengguna[$userId][] = [

                "id" => (int) $record["id"],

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
    // GABUNGKAN RIWAYAT KE DATA MONITORING
    // =================================================

    foreach ($monitoring as &$item) {

        $userId = (int) $item["user_id"];

        $item["user_id"] = (string) $userId;

        $item["jumlah_hari_hadir"] =
            (int) $item["jumlah_hari_hadir"];

        $item["jumlah_pulang"] =
            (int) $item["jumlah_pulang"];

        $item["jumlah_kegiatan"] =
            (int) $item["jumlah_kegiatan"];

        $item["riwayat_absensi"] =
            $riwayatPerPengguna[$userId] ?? [];
    }

    unset($item);

    // =================================================
    // RINGKASAN MONITORING BULANAN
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
          AND LOWER(TRIM(u.status)) IN ('aktif', 'active')
    ");

    $summaryStmt->execute([
        ":awal_bulan" => $awalBulan,
        ":bulan_berikutnya" => $bulanBerikutnya
    ]);

    $summary = $summaryStmt->fetch(PDO::FETCH_ASSOC);

    // =================================================
    // FORMAT RINGKASAN
    // =================================================

    $ringkasan = [
        "total_pengguna" => (int) ($summary["total_pengguna"] ?? 0),
        "total_pegawai" => (int) ($summary["total_pegawai"] ?? 0),
        "total_dukuh" => (int) ($summary["total_dukuh"] ?? 0),
        "hadir" => (int) ($summary["hadir"] ?? 0),
        "belum_hadir" => (int) ($summary["belum_hadir"] ?? 0)
    ];

    // =================================================
    // RESPONSE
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
