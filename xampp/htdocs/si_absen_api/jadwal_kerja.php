
<?php

// =====================================================
// SI ABSEN - JADWAL KERJA
// =====================================================

ob_start();

date_default_timezone_set("Asia/Jakarta");

ini_set("display_errors", "0");
ini_set("log_errors", "1");
error_reporting(E_ALL);

header("Content-Type: application/json; charset=utf-8");

// =====================================================
// RESPONSE JSON
// =====================================================

function responseJson(
    bool $success,
    string $message,
    $data = null,
    int $httpCode = 200
): void {
    while (ob_get_level() > 0) {
        ob_end_clean();
    }

    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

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
// 1. VALIDASI METHOD
// =====================================================

if ($_SERVER["REQUEST_METHOD"] !== "GET") {
    header("Allow: GET");

    responseJson(
        false,
        "Method harus GET.",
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
        "API jadwal kerja - Koneksi database: "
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

    $stmtPengaturanSesi = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = :kunci
        LIMIT 1
    ");

    $stmtPengaturanSesi->execute([
        ":kunci" => "masa_sesi_tidak_aktif"
    ]);

    $nilaiMasaSesi = $stmtPengaturanSesi->fetchColumn();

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
    // 4. AMBIL DAN VALIDASI TOKEN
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
    // 5. VALIDASI SESSION DAN PENGGUNA
    // =================================================

    $stmtUser = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            u.nik,
            u.nama_lengkap,
            u.role_id,
            r.nama_role AS role
        FROM user_sessions us
        INNER JOIN users u
            ON us.user_id = u.id
        INNER JOIN roles r
            ON u.role_id = r.id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > :now
          AND us.last_activity_at > :batas_aktivitas
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmtUser->execute([
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    $user = $stmtUser->fetch(PDO::FETCH_ASSOC);

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    $roleId = (int)$user["role_id"];

    $role = strtolower(trim((string)$user["role"]));

    if (!in_array($roleId, [2, 3], true)) {
        responseJson(
            false,
            "Akun tidak memiliki akses ke jadwal kerja.",
            null,
            403
        );
    }

    // =================================================
    // 6. AMBIL PENGATURAN JADWAL
    // =================================================

    $sqlPengaturan = "
        SELECT kunci, nilai
        FROM pengaturan_sistem
        WHERE kunci IN (
            'jam_masuk',
            'jam_masuk_pegawai',
            'jam_pulang',
            'jam_pulang_jumat',
            'jam_masuk_dukuh'
        )
    ";

    $resultPengaturan = $pdo->query($sqlPengaturan);

    $pengaturan = [];

    while ($row = $resultPengaturan->fetch(PDO::FETCH_ASSOC)) {
        $pengaturan[$row["kunci"]] = $row["nilai"];
    }

    // =================================================
    // 7. SUSUN PENGATURAN JADWAL
    // =================================================

    $jamMasukPegawai =
        $pengaturan["jam_masuk_pegawai"]
        ?? $pengaturan["jam_masuk"]
        ?? "08:00";

    $jamPulang =
        $pengaturan["jam_pulang"]
        ?? "16:00";

    $jamPulangJumat =
        $pengaturan["jam_pulang_jumat"]
        ?? "15:00";

    $jamMasukDukuh =
        $pengaturan["jam_masuk_dukuh"]
        ?? "Fleksibel";

    // =================================================
    // 8. SUSUN JADWAL BERDASARKAN ROLE
    // =================================================

    if ($roleId === 2) {

        // Jadwal Pegawai

        $jadwal = [
            [
                "hari" => "Senin",
                "jam_masuk" => $jamMasukPegawai,
                "jam_pulang" => $jamPulang,
                "keterangan" => "Jam kerja normal"
            ],
            [
                "hari" => "Selasa",
                "jam_masuk" => $jamMasukPegawai,
                "jam_pulang" => $jamPulang,
                "keterangan" => "Jam kerja normal"
            ],
            [
                "hari" => "Rabu",
                "jam_masuk" => $jamMasukPegawai,
                "jam_pulang" => $jamPulang,
                "keterangan" => "Jam kerja normal"
            ],
            [
                "hari" => "Kamis",
                "jam_masuk" => $jamMasukPegawai,
                "jam_pulang" => $jamPulang,
                "keterangan" => "Jam kerja normal"
            ],
            [
                "hari" => "Jumat",
                "jam_masuk" => $jamMasukPegawai,
                "jam_pulang" => $jamPulangJumat,
                "keterangan" => "Jam kerja hari Jumat"
            ]
        ];

        $pengaturanResponse = [
            "jam_masuk_pegawai" => $jamMasukPegawai,
            "jam_pulang" => $jamPulang,
            "jam_pulang_jumat" => $jamPulangJumat,
            "jam_masuk_dukuh" => $jamMasukDukuh
        ];

    } else {

        // Jadwal Dukuh bersifat fleksibel.

        $jadwal = [
            [
                "hari" => "Senin",
                "jam_masuk" => $jamMasukDukuh,
                "jam_pulang" => "Fleksibel",
                "keterangan" => "Jam kerja fleksibel"
            ],
            [
                "hari" => "Selasa",
                "jam_masuk" => $jamMasukDukuh,
                "jam_pulang" => "Fleksibel",
                "keterangan" => "Jam kerja fleksibel"
            ],
            [
                "hari" => "Rabu",
                "jam_masuk" => $jamMasukDukuh,
                "jam_pulang" => "Fleksibel",
                "keterangan" => "Jam kerja fleksibel"
            ],
            [
                "hari" => "Kamis",
                "jam_masuk" => $jamMasukDukuh,
                "jam_pulang" => "Fleksibel",
                "keterangan" => "Jam kerja fleksibel"
            ],
            [
                "hari" => "Jumat",
                "jam_masuk" => $jamMasukDukuh,
                "jam_pulang" => "Fleksibel",
                "keterangan" => "Jam kerja fleksibel"
            ]
        ];

        $pengaturanResponse = [
            "jam_masuk_pegawai" => $jamMasukPegawai,
            "jam_pulang" => $jamPulang,
            "jam_pulang_jumat" => $jamPulangJumat,
            "jam_masuk_dukuh" => $jamMasukDukuh
        ];
    }

    // =================================================
    // 9. PERBARUI AKTIVITAS SESSION
    // =================================================

    $stmtUpdate = $pdo->prepare("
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

    $stmtUpdate->execute([
        ":last_activity_at" => $now,
        ":expires_at" => $masaBerlakuBaru,
        ":session_id" => (int)$user["session_id"],
        ":token_hash" => $tokenHash,
        ":now" => $now,
        ":batas_aktivitas" => $batasAktivitas
    ]);

    // =================================================
    // 10. RESPONSE
    // =================================================

    responseJson(
        true,
        "Jadwal kerja berhasil diambil.",
        [
            "pengguna" => [
                "user_id" => (int)$user["user_id"],
                "nik" => $user["nik"],
                "nama_lengkap" => $user["nama_lengkap"],
                "role" => $user["role"]
            ],

            "pengaturan" => $pengaturanResponse,

            "jadwal" => $jadwal
        ]
    );

} catch (PDOException $e) {

    error_log(
        "API jadwal kerja - Database error: "
        . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan database saat mengambil jadwal kerja.",
        null,
        500
    );

} catch (Throwable $e) {

    error_log(
        "API jadwal kerja - Server error: "
        . $e->getMessage()
    );

    responseJson(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
