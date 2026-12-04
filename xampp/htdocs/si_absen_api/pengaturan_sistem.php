
<?php

header("Content-Type: application/json; charset=UTF-8");
date_default_timezone_set("Asia/Jakarta");

require_once __DIR__ . "/config/database.php";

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
// DAFTAR PENGATURAN YANG DIIZINKAN
// =====================================================

function daftarPengaturan()
{
    return [

        "radius_absensi_meter" => [
            "tipe" => "integer",
            "min" => 1,
            "max" => 5000,
            "keterangan" => "Radius maksimal absensi dalam meter."
        ],

        "jam_masuk_pegawai" => [
            "tipe" => "time",
            "keterangan" => "Jam mulai absensi masuk Pegawai."
        ],

        "jam_masuk_dukuh" => [
            "tipe" => "flexible_time",
            "keterangan" => "Jam mulai absensi masuk Dukuh."
        ],

        "jam_pulang" => [
            "tipe" => "time",
            "keterangan" => "Jam pulang Pegawai."
        ],

        "jam_pulang_jumat" => [
            "tipe" => "time",
            "keterangan" => "Jam pulang khusus hari Jumat."
        ],

        "toleransi_menit" => [
            "tipe" => "integer",
            "min" => 0,
            "max" => 180,
            "keterangan" => "Toleransi waktu dalam menit."
        ],

        "validasi_gps" => [
            "tipe" => "boolean",
            "keterangan" => "Mengaktifkan validasi lokasi GPS."
        ],

        "wajib_foto" => [
            "tipe" => "boolean",
            "keterangan" => "Mewajibkan foto saat melakukan absensi."
        ],

        "notifikasi_aktif" => [
            "tipe" => "boolean",
            "keterangan" => "Mengaktifkan notifikasi aplikasi."
        ],

        "offline_sync_aktif" => [
            "tipe" => "boolean",
            "keterangan" => "Mengaktifkan sinkronisasi absensi offline."
        ],

        "batas_perangkat" => [
            "tipe" => "integer",
            "min" => 1,
            "max" => 10,
            "keterangan" => "Batas jumlah perangkat untuk satu akun."
        ],

        "masa_sesi_tidak_aktif" => [
            "tipe" => "integer",
            "min" => 1,
            "max" => 365,
            "keterangan" => "Masa sesi tidak aktif dalam hari."
        ]
    ];
}

// =====================================================
// VALIDASI NILAI PENGATURAN
// =====================================================

function validasiNilaiPengaturan($kunci, $nilai, $aturan)
{
    if ($nilai === null || is_array($nilai) || is_object($nilai)) {
        return [
            "valid" => false,
            "nilai" => null,
            "pesan" => "Nilai pengaturan tidak valid: " . $kunci
        ];
    }

    $nilai = trim((string) $nilai);

    if ($nilai === "") {
        return [
            "valid" => false,
            "nilai" => null,
            "pesan" => "Nilai pengaturan tidak boleh kosong: " . $kunci
        ];
    }

    switch ($aturan["tipe"]) {

        case "integer":

            if (!preg_match('/^\d+$/', $nilai)) {
                return [
                    "valid" => false,
                    "nilai" => null,
                    "pesan" => "Nilai harus berupa angka: " . $kunci
                ];
            }

            $angka = (int) $nilai;

            if (
                $angka < $aturan["min"]
                || $angka > $aturan["max"]
            ) {
                return [
                    "valid" => false,
                    "nilai" => null,
                    "pesan" => "Nilai berada di luar batas: " . $kunci
                ];
            }

            $nilai = (string) $angka;

            break;

        case "boolean":

            $nilaiLower = strtolower($nilai);

            if (in_array($nilaiLower, ["true", "1", "aktif", "ya"], true)) {
                $nilai = "1";

            } elseif (
                in_array($nilaiLower, ["false", "0", "nonaktif", "tidak"], true)
            ) {
                $nilai = "0";

            } else {
                return [
                    "valid" => false,
                    "nilai" => null,
                    "pesan" => "Nilai harus berupa 0 atau 1: " . $kunci
                ];
            }

            break;

        case "time":

            if (!preg_match('/^(?:[01]\d|2[0-3]):[0-5]\d$/', $nilai)) {
                return [
                    "valid" => false,
                    "nilai" => null,
                    "pesan" => "Format jam harus HH:MM: " . $kunci
                ];
            }

            break;

        case "flexible_time":

            if (strtolower($nilai) === "fleksibel") {
                $nilai = "fleksibel";

            } elseif (!preg_match('/^(?:[01]\d|2[0-3]):[0-5]\d$/', $nilai)) {
                return [
                    "valid" => false,
                    "nilai" => null,
                    "pesan" => "Jam Dukuh harus berupa HH:MM atau fleksibel."
                ];
            }

            break;

        default:

            return [
                "valid" => false,
                "nilai" => null,
                "pesan" => "Tipe pengaturan tidak dikenal."
            ];
    }

    return [
        "valid" => true,
        "nilai" => $nilai,
        "pesan" => null
    ];
}

// =====================================================
// AMBIL SELURUH PENGATURAN DARI DATABASE
// =====================================================

function ambilPengaturan($pdo)
{
    $stmt = $pdo->query("
        SELECT
            kunci,
            nilai,
            keterangan,
            updated_at
        FROM pengaturan_sistem
        ORDER BY kunci ASC
    ");

    $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

    $pengaturan = [];

    foreach ($rows as $row) {
        $pengaturan[$row["kunci"]] = $row["nilai"];
    }

    return [
        "pengaturan" => $pengaturan,
        "detail" => $rows
    ];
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
    // VALIDASI METODE REQUEST
    // =================================================

    $method = strtoupper($_SERVER["REQUEST_METHOD"] ?? "GET");

    if (!in_array($method, ["GET", "POST"], true)) {
        header("Allow: GET, POST");

        response(
            false,
            "Metode request tidak diizinkan.",
            null,
            405
        );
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
    // REQUEST GET: AMBIL PENGATURAN
    // =================================================

    if ($method === "GET") {

        $hasil = ambilPengaturan($pdo);

        response(
            true,
            "Pengaturan sistem berhasil diambil.",
            [
                "pengaturan" => $hasil["pengaturan"],
                "detail" => $hasil["detail"]
            ]
        );
    }

    // =================================================
    // REQUEST POST: SIMPAN PENGATURAN
    // =================================================

    $rawInput = file_get_contents("php://input");

    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        response(
            false,
            "Format JSON tidak valid.",
            null,
            400
        );
    }

    // Mendukung format:
    // { "pengaturan": { ... } }
    // atau:
    // { ... }

    if (
        isset($input["pengaturan"])
        && is_array($input["pengaturan"])
    ) {
        $input = $input["pengaturan"];
    }

    if (empty($input)) {
        response(
            false,
            "Tidak ada pengaturan yang dikirim.",
            null,
            400
        );
    }

    $daftar = daftarPengaturan();

    $pengaturanValid = [];

    foreach ($input as $kunci => $nilai) {

        if (!isset($daftar[$kunci])) {
            response(
                false,
                "Pengaturan tidak dikenal: " . $kunci,
                null,
                400
            );
        }

        $hasilValidasi = validasiNilaiPengaturan(
            $kunci,
            $nilai,
            $daftar[$kunci]
        );

        if (!$hasilValidasi["valid"]) {
            response(
                false,
                $hasilValidasi["pesan"],
                null,
                400
            );
        }

        $pengaturanValid[$kunci] = $hasilValidasi["nilai"];
    }

    // =================================================
    // SIMPAN KE DATABASE
    // =================================================

    $pdo->beginTransaction();

    $upsert = $pdo->prepare("
        INSERT INTO pengaturan_sistem
            (kunci, nilai, keterangan)
        VALUES
            (:kunci, :nilai, :keterangan)
        ON DUPLICATE KEY UPDATE
            nilai = VALUES(nilai),
            keterangan = VALUES(keterangan)
    ");

    foreach ($pengaturanValid as $kunci => $nilai) {

        $upsert->execute([
            ":kunci" => $kunci,
            ":nilai" => $nilai,
            ":keterangan" => $daftar[$kunci]["keterangan"]
        ]);
    }

    $pdo->commit();

    // =================================================
    // AMBIL ULANG DATA SETELAH DISIMPAN
    // =================================================

    $hasil = ambilPengaturan($pdo);

    response(
        true,
        "Pengaturan sistem berhasil disimpan.",
        [
            "pengaturan" => $hasil["pengaturan"],
            "detail" => $hasil["detail"]
        ]
    );

} catch (PDOException $e) {

    if (isset($pdo) && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    response(
        false,
        "Terjadi kesalahan database: " . $e->getMessage(),
        null,
        500
    );

} catch (Throwable $e) {

    if (isset($pdo) && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    response(
        false,
        "Terjadi kesalahan server: " . $e->getMessage(),
        null,
        500
    );
}
