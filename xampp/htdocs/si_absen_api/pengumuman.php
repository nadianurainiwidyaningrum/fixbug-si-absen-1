
<?php

// =====================================================
// SI ABSEN - MANAJEMEN PENGUMUMAN ADMIN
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
// DAFTAR PENGATURAN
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
// VALIDASI TANGGAL
// =====================================================

function validasiTanggal(
    $tanggal,
    string $namaField
): ?string {

    if ($tanggal === null || $tanggal === "") {
        return null;
    }

    if (!is_string($tanggal)) {
        response(
            false,
            "Format " . $namaField . " tidak valid.",
            null,
            400
        );
    }

    $tanggal = trim($tanggal);

    $format = DateTime::createFromFormat(
        "!Y-m-d H:i:s",
        $tanggal
    );

    $errors = DateTime::getLastErrors();

    if (
        !$format ||
        (
            $errors !== false &&
            (
                $errors["warning_count"] > 0 ||
                $errors["error_count"] > 0
            )
        ) ||
        $format->format("Y-m-d H:i:s") !== $tanggal
    ) {
        response(
            false,
            "Format " . $namaField . " harus YYYY-MM-DD HH:MM:SS.",
            null,
            400
        );
    }

    return $tanggal;
}

// =====================================================
// VALIDASI ID
// =====================================================

function validasiId($id): int
{
    $hasil = filter_var(
        $id,
        FILTER_VALIDATE_INT
    );

    if (
        $hasil === false ||
        $hasil === null ||
        $hasil <= 0
    ) {
        response(
            false,
            "ID pengumuman tidak valid.",
            null,
            400
        );
    }

    return (int)$hasil;
}

// =====================================================
// AMBIL DATA PENGUMUMAN
// =====================================================

function ambilPengumuman(PDO $pdo): array
{
    $stmt = $pdo->query("
        SELECT
            id,
            admin_id,
            judul,
            isi,
            prioritas,
            tanggal_mulai,
            tanggal_selesai,
            status,
            created_at
        FROM pengumuman
        ORDER BY created_at DESC, id DESC
    ");

    return $stmt->fetchAll(PDO::FETCH_ASSOC);
}

// =====================================================
// AMBIL SATU PENGUMUMAN
// =====================================================

function ambilPengumumanById(
    PDO $pdo,
    int $id
): ?array {

    $stmt = $pdo->prepare("
        SELECT
            id,
            admin_id,
            judul,
            isi,
            prioritas,
            tanggal_mulai,
            tanggal_selesai,
            status,
            created_at
        FROM pengumuman
        WHERE id = :id
        LIMIT 1
    ");

    $stmt->execute([
        ":id" => $id
    ]);

    $data = $stmt->fetch(PDO::FETCH_ASSOC);

    return $data ?: null;
}

// =====================================================
// BUAT NOTIFIKASI GLOBAL
// =====================================================

function buatNotifikasiPengumuman(
    PDO $pdo,
    string $judul,
    string $isi
): void {

    // Batas judul notifikasi 150 karakter.
    $judulNotifikasi = function_exists("mb_substr")
        ? mb_substr($judul, 0, 150, "UTF-8")
        : substr($judul, 0, 150);

    $stmt = $pdo->prepare("
        INSERT INTO notifikasi (
            user_id,
            judul,
            pesan,
            tipe,
            sudah_dibaca,
            created_at
        ) VALUES (
            NULL,
            :judul,
            :pesan,
            'Pengumuman',
            0,
            NOW()
        )
    ");

    $stmt->execute([
        ":judul" => $judulNotifikasi,
        ":pesan" => $isi
    ]);
}

// =====================================================
// VALIDASI PRIORITAS
// =====================================================

function validasiPrioritas(string $prioritas): bool
{
    return in_array(
        $prioritas,
        [
            "normal",
            "penting",
            "sangat_penting"
        ],
        true
    );
}

// =====================================================
// VALIDASI STATUS
// =====================================================

function validasiStatus(string $status): bool
{
    return in_array(
        $status,
        ["aktif", "nonaktif"],
        true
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
    // 3. AMBIL PENGATURAN MASA SESI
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

    $adminId = (int)$session["user_id"];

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
    // 7. REQUEST GET
    // =================================================

    if ($method === "GET") {

        $data = ambilPengumuman($pdo);

        response(
            true,
            "Daftar pengumuman berhasil diambil.",
            [
                "pengumuman" => $data,
                "jumlah" => count($data)
            ]
        );
    }

    // =================================================
    // 8. BACA INPUT JSON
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

    $aksi = strtolower(
        trim((string)($input["aksi"] ?? ""))
    );

    if ($aksi === "") {
        response(
            false,
            "Aksi pengumuman belum ditentukan.",
            null,
            400
        );
    }

    // =================================================
    // 9. TAMBAH PENGUMUMAN
    // =================================================

    if ($aksi === "tambah") {

        $judul = trim(
            (string)($input["judul"] ?? "")
        );

        $isi = trim(
            (string)($input["isi"] ?? "")
        );

        $prioritas = strtolower(
            trim((string)($input["prioritas"] ?? "normal"))
        );

        $status = strtolower(
            trim((string)($input["status"] ?? "aktif"))
        );

        if ($judul === "") {
            response(
                false,
                "Judul pengumuman wajib diisi.",
                null,
                400
            );
        }

        $panjangJudul = function_exists("mb_strlen")
            ? mb_strlen($judul, "UTF-8")
            : strlen($judul);

        if ($panjangJudul > 180) {
            response(
                false,
                "Judul maksimal 180 karakter.",
                null,
                400
            );
        }

        if ($isi === "") {
            response(
                false,
                "Isi pengumuman wajib diisi.",
                null,
                400
            );
        }

        if (!validasiPrioritas($prioritas)) {
            response(
                false,
                "Prioritas pengumuman tidak valid.",
                null,
                400
            );
        }

        if (!validasiStatus($status)) {
            response(
                false,
                "Status pengumuman tidak valid.",
                null,
                400
            );
        }

        $tanggalMulai = validasiTanggal(
            $input["tanggal_mulai"] ?? null,
            "tanggal_mulai"
        );

        $tanggalSelesai = validasiTanggal(
            $input["tanggal_selesai"] ?? null,
            "tanggal_selesai"
        );

        if (
            $tanggalMulai !== null &&
            $tanggalSelesai !== null &&
            strtotime($tanggalSelesai) < strtotime($tanggalMulai)
        ) {
            response(
                false,
                "Tanggal selesai tidak boleh lebih awal dari tanggal mulai.",
                null,
                400
            );
        }

        // ---------------------------------------------
        // TRANSAKSI TAMBAH PENGUMUMAN
        // ---------------------------------------------

        $pdo->beginTransaction();

        $stmt = $pdo->prepare("
            INSERT INTO pengumuman (
                admin_id,
                judul,
                isi,
                prioritas,
                tanggal_mulai,
                tanggal_selesai,
                status
            ) VALUES (
                :admin_id,
                :judul,
                :isi,
                :prioritas,
                :tanggal_mulai,
                :tanggal_selesai,
                :status
            )
        ");

        $stmt->execute([
            ":admin_id" => $adminId,
            ":judul" => $judul,
            ":isi" => $isi,
            ":prioritas" => $prioritas,
            ":tanggal_mulai" => $tanggalMulai,
            ":tanggal_selesai" => $tanggalSelesai,
            ":status" => $status
        ]);

        $idBaru = (int)$pdo->lastInsertId();

        // Notifikasi hanya dibuat untuk pengumuman aktif.
        if ($status === "aktif") {
            buatNotifikasiPengumuman(
                $pdo,
                $judul,
                $isi
            );
        }

        $pdo->commit();

        $dataPengumuman = ambilPengumumanById(
            $pdo,
            $idBaru
        );

        response(
            true,
            $status === "aktif"
                ? "Pengumuman berhasil ditambahkan dan notifikasi dibuat."
                : "Pengumuman berhasil ditambahkan.",
            [
                "pengumuman" => $dataPengumuman,
                "notifikasi_dibuat" => ($status === "aktif")
            ],
            201
        );
    }

    // =================================================
    // 10. EDIT PENGUMUMAN
    // =================================================

    if ($aksi === "edit") {

        $id = validasiId(
            $input["id"] ?? null
        );

        $judul = trim(
            (string)($input["judul"] ?? "")
        );

        $isi = trim(
            (string)($input["isi"] ?? "")
        );

        $prioritas = strtolower(
            trim((string)($input["prioritas"] ?? "normal"))
        );

        $status = strtolower(
            trim((string)($input["status"] ?? "aktif"))
        );

        if ($judul === "") {
            response(
                false,
                "Judul pengumuman wajib diisi.",
                null,
                400
            );
        }

        $panjangJudul = function_exists("mb_strlen")
            ? mb_strlen($judul, "UTF-8")
            : strlen($judul);

        if ($panjangJudul > 180) {
            response(
                false,
                "Judul maksimal 180 karakter.",
                null,
                400
            );
        }

        if ($isi === "") {
            response(
                false,
                "Isi pengumuman wajib diisi.",
                null,
                400
            );
        }

        if (!validasiPrioritas($prioritas)) {
            response(
                false,
                "Prioritas pengumuman tidak valid.",
                null,
                400
            );
        }

        if (!validasiStatus($status)) {
            response(
                false,
                "Status pengumuman tidak valid.",
                null,
                400
            );
        }

        $tanggalMulai = validasiTanggal(
            $input["tanggal_mulai"] ?? null,
            "tanggal_mulai"
        );

        $tanggalSelesai = validasiTanggal(
            $input["tanggal_selesai"] ?? null,
            "tanggal_selesai"
        );

        if (
            $tanggalMulai !== null &&
            $tanggalSelesai !== null &&
            strtotime($tanggalSelesai) < strtotime($tanggalMulai)
        ) {
            response(
                false,
                "Tanggal selesai tidak boleh lebih awal dari tanggal mulai.",
                null,
                400
            );
        }

        $pdo->beginTransaction();

        // Kunci pengumuman selama proses edit.
        $stmt = $pdo->prepare("
            SELECT id
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
            FOR UPDATE
        ");

        $stmt->execute([
            ":id" => $id
        ]);

        if (!$stmt->fetch(PDO::FETCH_ASSOC)) {

            $pdo->rollBack();

            response(
                false,
                "Pengumuman tidak ditemukan.",
                null,
                404
            );
        }

        $stmt = $pdo->prepare("
            UPDATE pengumuman
            SET
                judul = :judul,
                isi = :isi,
                prioritas = :prioritas,
                tanggal_mulai = :tanggal_mulai,
                tanggal_selesai = :tanggal_selesai,
                status = :status
            WHERE id = :id
        ");

        $stmt->execute([
            ":judul" => $judul,
            ":isi" => $isi,
            ":prioritas" => $prioritas,
            ":tanggal_mulai" => $tanggalMulai,
            ":tanggal_selesai" => $tanggalSelesai,
            ":status" => $status,
            ":id" => $id
        ]);

        $pdo->commit();

        $dataPengumuman = ambilPengumumanById(
            $pdo,
            $id
        );

        response(
            true,
            "Pengumuman berhasil diperbarui.",
            [
                "pengumuman" => $dataPengumuman
            ]
        );
    }

    // =================================================
    // 11. HAPUS PENGUMUMAN
    // =================================================

    if ($aksi === "hapus") {

        $id = validasiId(
            $input["id"] ?? null
        );

        $pdo->beginTransaction();

        $stmt = $pdo->prepare("
            SELECT id
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
            FOR UPDATE
        ");

        $stmt->execute([
            ":id" => $id
        ]);

        if (!$stmt->fetch(PDO::FETCH_ASSOC)) {

            $pdo->rollBack();

            response(
                false,
                "Pengumuman tidak ditemukan.",
                null,
                404
            );
        }

        $stmt = $pdo->prepare("
            DELETE FROM pengumuman
            WHERE id = :id
        ");

        $stmt->execute([
            ":id" => $id
        ]);

        $pdo->commit();

        response(
            true,
            "Pengumuman berhasil dihapus.",
            [
                "id" => $id
            ]
        );
    }

    // =================================================
    // 12. UBAH STATUS PENGUMUMAN
    // =================================================

    if ($aksi === "ubah_status") {

        $id = validasiId(
            $input["id"] ?? null
        );

        $status = strtolower(
            trim((string)($input["status"] ?? ""))
        );

        if (!validasiStatus($status)) {
            response(
                false,
                "Status harus aktif atau nonaktif.",
                null,
                400
            );
        }

        $pdo->beginTransaction();

        $stmt = $pdo->prepare("
            SELECT id
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
            FOR UPDATE
        ");

        $stmt->execute([
            ":id" => $id
        ]);

        if (!$stmt->fetch(PDO::FETCH_ASSOC)) {

            $pdo->rollBack();

            response(
                false,
                "Pengumuman tidak ditemukan.",
                null,
                404
            );
        }

        $stmt = $pdo->prepare("
            UPDATE pengumuman
            SET status = :status
            WHERE id = :id
        ");

        $stmt->execute([
            ":status" => $status,
            ":id" => $id
        ]);

        $pdo->commit();

        response(
            true,
            "Status pengumuman berhasil diperbarui.",
            [
                "id" => $id,
                "status" => $status
            ]
        );
    }

    // =================================================
    // 13. AKSI TIDAK DIKENAL
    // =================================================

    response(
        false,
        "Aksi tidak dikenal. Gunakan tambah, edit, hapus, atau ubah_status.",
        null,
        400
    );

} catch (PDOException $e) {

    if (
        $pdo instanceof PDO &&
        $pdo->inTransaction()
    ) {
        $pdo->rollBack();
    }

    error_log(
        "SI ABSEN PENGUMUMAN DATABASE ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan database saat memproses pengumuman.",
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
        "SI ABSEN PENGUMUMAN SERVER ERROR: "
        . $e->getMessage()
    );

    response(
        false,
        "Terjadi kesalahan pada server.",
        null,
        500
    );
}
