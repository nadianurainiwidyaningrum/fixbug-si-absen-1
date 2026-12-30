
<?php

// =====================================================
// SI ABSEN - PENGATURAN SISTEM ADMIN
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
// DAFTAR PENGATURAN YANG DIIZINKAN
// =====================================================

function daftarPengaturan(): array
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

function validasiNilaiPengaturan(
    string $kunci,
    $nilai,
    array $aturan
): array {

    if (
        $nilai === null ||
        is_array($nilai) ||
        is_object($nilai)
    ) {
        return [
            "valid" => false,
            "nilai" => null,
            "pesan" => "Nilai pengaturan tidak valid: " . $kunci
        ];
    }

    $nilai = trim((string)$nilai);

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

            $angka = (int)$nilai;

            if (
                $angka < $aturan["min"] ||
                $angka > $aturan["max"]
            ) {
                return [
                    "valid" => false,
                    "nilai" => null,
                    "pesan" => "Nilai berada di luar batas: " . $kunci
                ];
            }

            $nilai = (string)$angka;

            break;

        case "boolean":

            $nilaiLower = strtolower($nilai);

            if (
                in_array(
                    $nilaiLower,
                    ["true", "1", "aktif", "ya"],
                    true
                )
            ) {
                $nilai = "1";

            } elseif (
                in_array(
                    $nilaiLower,
                    ["false", "0", "nonaktif", "tidak"],
                    true
                )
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

            if (
                !preg_match(
                    '/^(?:[01]\d|2[0-3]):[0-5]\d$/',
                    $nilai
                )
            ) {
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

            } elseif (
                !preg_match(
                    '/^(?:[01]\d|2[0-3]):[0-5]\d$/',
                    $nilai
                )
            ) {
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
// AMBIL PENGATURAN DARI DATABASE
// =====================================================

function ambilPengaturan(PDO $pdo): array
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
// AMBIL MASA SESI DARI DATABASE
// =====================================================

function ambilMasaSesi(PDO $pdo): int
{
    $masaSesi = 7;

    $stmt = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmt->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $nilai = $stmt->fetchColumn();

    if (
        $nilai !== false &&
        is_numeric($nilai) &&
        (int)$nilai >= 1 &&
        (int)$nilai <= 365
    ) {
        $masaSesi = (int)$nilai;
    }

    return $masaSesi;
}

// =====================================================
// MEMBACA TOKEN BEARER
// =====================================================

function getAuthorizationHeader(): string
{
    if (function_exists("getallheaders")) {

        $headers = getallheaders();

        foreach ($headers as $key => $value) {

            if (
                strtolower((string)$key) === "authorization"
            ) {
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
// PROGRAM UTAMA
// =====================================================

$pdo = null;

try {

    // =================================================
    // 1. VALIDASI METHOD
    // =================================================

    $method = strtoupper(
        $_SERVER["REQUEST_METHOD"] ?? "GET"
    );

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
    // 2. KONEKSI DATABASE
    // =================================================

    $database = new Database();

    $pdo = $database->getConnection();

    $pdo->setAttribute(
        PDO::ATTR_EMULATE_PREPARES,
        false
    );

    // =================================================
    // 3. AMBIL MASA SESI
    // =================================================

    $masaSesi = ambilMasaSesi($pdo);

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
            us.user_id
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :batas_aktivitas
          AND u.status = 'aktif'
          AND u.role_id = 1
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
            "Sesi Admin tidak valid atau sudah berakhir.",
            null,
            401
        );
    }

    // =================================================
    // 6. PERBARUI AKTIVITAS SESI ADMIN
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
    // 7. REQUEST GET: AMBIL PENGATURAN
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
    // 8. REQUEST POST: BACA JSON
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

    // Mendukung:
    // { "pengaturan": { ... } }
    // atau:
    // { ... }

    if (array_key_exists("pengaturan", $input)) {

        if (!is_array($input["pengaturan"])) {
            response(
                false,
                "Format pengaturan tidak valid.",
                null,
                400
            );
        }

        $input = $input["pengaturan"];
    }

    if (count($input) === 0) {
        response(
            false,
            "Tidak ada pengaturan yang dikirim.",
            null,
            400
        );
    }

    // =================================================
    // 9. VALIDASI SELURUH PENGATURAN
    // =================================================

    $daftar = daftarPengaturan();

    $pengaturanValid = [];

    foreach ($input as $kunci => $nilai) {

        if (
            !is_string($kunci) ||
            !isset($daftar[$kunci])
        ) {
            response(
                false,
                "Pengaturan tidak dikenal.",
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
    // 10. SIMPAN PENGATURAN DALAM TRANSAKSI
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
    // 11. AMBIL ULANG PENGATURAN TERBARU
    // =================================================

    $hasil = ambilPengaturan($pdo);

    // =================================================
    // 12. RESPONSE BERHASIL
    // =================================================

    response(
        true,
        "Pengaturan sistem berhasil disimpan.",
        [
            "pengaturan" => $hasil["pengaturan"],
            "detail" => $hasil["detail"]
        ]
    );

} catch (PDOException $e) {

    if (
        $pdo instanceof PDO &&
        $pdo->inTransaction()
    ) {
        $pdo->rollBack();
    }

    error_log(
        "SI ABSEN PENGATURAN DATABASE ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database saat memproses pengaturan.",
        null,
        500
    );

} catch (Throwable $e) {

    if (
        $pdo instanceof PDO &&
        $pdo->inTransaction()
    ) {
        $pdo->rollBack();
    }

    error_log(
        "SI ABSEN PENGATURAN SERVER ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
