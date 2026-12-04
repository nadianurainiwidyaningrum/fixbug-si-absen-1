
<?php

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    http_response_code($httpCode);

    echo json_encode([
        "success" => $success,
        "message" => $message,
        "data" => $data
    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

    exit;
}

try {

    // =====================================================
    // 1. KONEKSI DATABASE
    // =====================================================

    $conn = new mysqli(
        "localhost",
        "root",
        "",
        "si_absen"
    );

    $conn->set_charset("utf8mb4");

    // =====================================================
    // 2. VALIDASI METHOD
    // =====================================================

    if ($_SERVER["REQUEST_METHOD"] !== "GET") {
        responseJson(false, "Method harus GET.", null, 405);
    }

    // =====================================================
    // 3. AMBIL TOKEN BEARER
    // =====================================================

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

    if (!preg_match('/Bearer\s+(.+)/i', $authorization, $matches)) {
        responseJson(
            false,
            "Token autentikasi tidak ditemukan.",
            null,
            401
        );
    }

    $token = trim($matches[1]);

    if ($token === "") {
        responseJson(false, "Token tidak valid.", null, 401);
    }

    $tokenHash = hash("sha256", $token);

    // =====================================================
    // 4. VALIDASI SESI DAN PENGGUNA
    // =====================================================

    $sqlUser = "
        SELECT
            u.id AS user_id,
            u.nik,
            u.nama_lengkap,
            r.nama_role AS role
        FROM user_sessions s
        INNER JOIN users u
            ON s.user_id = u.id
        INNER JOIN roles r
            ON u.role_id = r.id
        WHERE
            s.token_hash = ?
            AND s.revoked_at IS NULL
            AND s.expires_at > NOW()
            AND s.last_activity_at >= DATE_SUB(NOW(), INTERVAL 7 DAY)
        LIMIT 1
    ";

    $stmtUser = $conn->prepare($sqlUser);
    $stmtUser->bind_param("s", $tokenHash);
    $stmtUser->execute();

    $user = $stmtUser->get_result()->fetch_assoc();

    $stmtUser->close();

    if (!$user) {
        responseJson(
            false,
            "Sesi tidak ditemukan atau sudah kedaluwarsa. Silakan login kembali.",
            null,
            401
        );
    }

    $role = strtolower(trim($user["role"]));

    if (!in_array($role, ["pegawai", "dukuh"])) {
        responseJson(
            false,
            "Akun tidak memiliki akses ke jadwal kerja.",
            null,
            403
        );
    }

    // =====================================================
    // 5. AMBIL PENGATURAN JADWAL DARI DATABASE
    // =====================================================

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

    $resultPengaturan = $conn->query($sqlPengaturan);

    $pengaturan = [];

    while ($row = $resultPengaturan->fetch_assoc()) {
        $pengaturan[$row["kunci"]] = $row["nilai"];
    }

    // Jam masuk Pegawai menggunakan pengaturan khusus.
    // Jika belum tersedia, gunakan jam_masuk.

    $jamMasukPegawai = $pengaturan["jam_masuk_pegawai"]
        ?? $pengaturan["jam_masuk"]
        ?? "08:00";

    $jamPulang = $pengaturan["jam_pulang"] ?? "16:00";

    // Default Jumat pukul 15:00 jika pengaturan belum dibuat.

    $jamPulangJumat = $pengaturan["jam_pulang_jumat"] ?? "15:00";

    $jamMasukDukuh = $pengaturan["jam_masuk_dukuh"] ?? "fleksibel";

    // =====================================================
    // 6. SUSUN JADWAL SENIN - JUMAT
    // =====================================================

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

    // =====================================================
    // 7. PERBARUI AKTIVITAS SESI
    // =====================================================

    $sqlUpdateSession = "
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(NOW(), INTERVAL 7 DAY)
        WHERE token_hash = ?
    ";

    $stmtUpdate = $conn->prepare($sqlUpdateSession);
    $stmtUpdate->bind_param("s", $tokenHash);
    $stmtUpdate->execute();
    $stmtUpdate->close();

    // =====================================================
    // 8. RESPONSE
    // =====================================================

    responseJson(
        true,
        "Jadwal kerja berhasil diambil.",
        [
            "pengguna" => [
                "user_id" => $user["user_id"],
                "nik" => $user["nik"],
                "nama_lengkap" => $user["nama_lengkap"],
                "role" => $user["role"]
            ],

            "pengaturan" => [
                "jam_masuk_pegawai" => $jamMasukPegawai,
                "jam_pulang" => $jamPulang,
                "jam_pulang_jumat" => $jamPulangJumat,
                "jam_masuk_dukuh" => $jamMasukDukuh
            ],

            "jadwal" => $jadwal
        ]
    );

} catch (mysqli_sql_exception $e) {

    responseJson(
        false,
        "Terjadi kesalahan database: " . $e->getMessage(),
        null,
        500
    );

} catch (Throwable $e) {

    responseJson(
        false,
        "Terjadi kesalahan server: " . $e->getMessage(),
        null,
        500
    );

}
