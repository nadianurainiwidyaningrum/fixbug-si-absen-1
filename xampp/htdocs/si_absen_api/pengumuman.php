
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
// VALIDASI TANGGAL
// =====================================================

function validasiTanggal($tanggal, $namaField)
{
    if ($tanggal === null || $tanggal === "") {
        return null;
    }

    if (!is_string($tanggal)) {
        response(false, "Format " . $namaField . " tidak valid.", null, 400);
    }

    $tanggal = trim($tanggal);

    $format = DateTime::createFromFormat("Y-m-d H:i:s", $tanggal);

    if (!$format || $format->format("Y-m-d H:i:s") !== $tanggal) {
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
// AMBIL DATA PENGUMUMAN
// =====================================================

function ambilPengumuman($pdo)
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
// BUAT NOTIFIKASI GLOBAL
// =====================================================

function buatNotifikasiPengumuman($pdo, $judul, $isi)
{
    // Kolom notifikasi.judul maksimal 150 karakter.
    $judulNotifikasi = mb_substr($judul, 0, 150, "UTF-8");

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
// VALIDASI ID
// =====================================================

function validasiId($id)
{
    if (
        $id === null
        || !filter_var($id, FILTER_VALIDATE_INT)
        || (int) $id <= 0
    ) {
        response(false, "ID pengumuman tidak valid.", null, 400);
    }

    return (int) $id;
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
        response(false, "Metode request tidak diizinkan.", null, 405);
    }

    // =================================================
    // VALIDASI TOKEN BEARER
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

    $adminId = (int) $session["user_id"];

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
    // REQUEST GET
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
    // BACA INPUT JSON
    // =================================================

    $rawInput = file_get_contents("php://input");
    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        response(false, "Format JSON tidak valid.", null, 400);
    }

    $aksi = strtolower(trim((string) ($input["aksi"] ?? "")));

    if ($aksi === "") {
        response(false, "Aksi pengumuman belum ditentukan.", null, 400);
    }

    // =================================================
    // TAMBAH PENGUMUMAN
    // =================================================

    if ($aksi === "tambah") {

        $judul = trim((string) ($input["judul"] ?? ""));
        $isi = trim((string) ($input["isi"] ?? ""));

        $prioritas = strtolower(
            trim((string) ($input["prioritas"] ?? "normal"))
        );

        $status = strtolower(
            trim((string) ($input["status"] ?? "aktif"))
        );

        if ($judul === "") {
            response(false, "Judul pengumuman wajib diisi.", null, 400);
        }

        if (mb_strlen($judul, "UTF-8") > 180) {
            response(false, "Judul maksimal 180 karakter.", null, 400);
        }

        if ($isi === "") {
            response(false, "Isi pengumuman wajib diisi.", null, 400);
        }

        if (!in_array(
            $prioritas,
            ["normal", "penting", "sangat_penting"],
            true
        )) {
            response(false, "Prioritas pengumuman tidak valid.", null, 400);
        }

        if (!in_array($status, ["aktif", "nonaktif"], true)) {
            response(false, "Status pengumuman tidak valid.", null, 400);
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
            $tanggalMulai !== null
            && $tanggalSelesai !== null
            && strtotime($tanggalSelesai) < strtotime($tanggalMulai)
        ) {
            response(
                false,
                "Tanggal selesai tidak boleh lebih awal dari tanggal mulai.",
                null,
                400
            );
        }

        // Simpan pengumuman dan notifikasi dalam satu transaksi.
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

        $idBaru = (int) $pdo->lastInsertId();

        // Notifikasi dibuat hanya jika pengumuman aktif.
        if ($status === "aktif") {
            buatNotifikasiPengumuman($pdo, $judul, $isi);
        }

        $pdo->commit();

        $stmt = $pdo->prepare("
            SELECT *
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
        ");

        $stmt->execute([
            ":id" => $idBaru
        ]);

        response(
            true,
            $status === "aktif"
                ? "Pengumuman berhasil ditambahkan dan notifikasi berhasil dibuat."
                : "Pengumuman berhasil ditambahkan.",
            [
                "pengumuman" => $stmt->fetch(PDO::FETCH_ASSOC),
                "notifikasi_dibuat" => ($status === "aktif")
            ],
            201
        );
    }

    // =================================================
    // EDIT PENGUMUMAN
    // =================================================

    if ($aksi === "edit") {

        $id = validasiId($input["id"] ?? null);

        $judul = trim((string) ($input["judul"] ?? ""));
        $isi = trim((string) ($input["isi"] ?? ""));

        $prioritas = strtolower(
            trim((string) ($input["prioritas"] ?? "normal"))
        );

        $status = strtolower(
            trim((string) ($input["status"] ?? "aktif"))
        );

        if ($judul === "") {
            response(false, "Judul pengumuman wajib diisi.", null, 400);
        }

        if (mb_strlen($judul, "UTF-8") > 180) {
            response(false, "Judul maksimal 180 karakter.", null, 400);
        }

        if ($isi === "") {
            response(false, "Isi pengumuman wajib diisi.", null, 400);
        }

        if (!in_array(
            $prioritas,
            ["normal", "penting", "sangat_penting"],
            true
        )) {
            response(false, "Prioritas pengumuman tidak valid.", null, 400);
        }

        if (!in_array($status, ["aktif", "nonaktif"], true)) {
            response(false, "Status pengumuman tidak valid.", null, 400);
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
            $tanggalMulai !== null
            && $tanggalSelesai !== null
            && strtotime($tanggalSelesai) < strtotime($tanggalMulai)
        ) {
            response(
                false,
                "Tanggal selesai tidak boleh lebih awal dari tanggal mulai.",
                null,
                400
            );
        }

        $stmt = $pdo->prepare("
            SELECT id
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
        ");

        $stmt->execute([":id" => $id]);

        if (!$stmt->fetch(PDO::FETCH_ASSOC)) {
            response(false, "Pengumuman tidak ditemukan.", null, 404);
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

        $stmt = $pdo->prepare("
            SELECT *
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
        ");

        $stmt->execute([":id" => $id]);

        response(
            true,
            "Pengumuman berhasil diperbarui.",
            [
                "pengumuman" => $stmt->fetch(PDO::FETCH_ASSOC)
            ]
        );
    }

    // =================================================
    // HAPUS PENGUMUMAN
    // =================================================

    if ($aksi === "hapus") {

        $id = validasiId($input["id"] ?? null);

        $stmt = $pdo->prepare("
            SELECT id
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
        ");

        $stmt->execute([":id" => $id]);

        if (!$stmt->fetch(PDO::FETCH_ASSOC)) {
            response(false, "Pengumuman tidak ditemukan.", null, 404);
        }

        $stmt = $pdo->prepare("
            DELETE FROM pengumuman
            WHERE id = :id
        ");

        $stmt->execute([":id" => $id]);

        response(
            true,
            "Pengumuman berhasil dihapus.",
            [
                "id" => $id
            ]
        );
    }

    // =================================================
    // UBAH STATUS AKTIF / NONAKTIF
    // =================================================

    if ($aksi === "ubah_status") {

        $id = validasiId($input["id"] ?? null);

        $status = strtolower(
            trim((string) ($input["status"] ?? ""))
        );

        if (!in_array($status, ["aktif", "nonaktif"], true)) {
            response(
                false,
                "Status harus aktif atau nonaktif.",
                null,
                400
            );
        }

        $stmt = $pdo->prepare("
            SELECT id
            FROM pengumuman
            WHERE id = :id
            LIMIT 1
        ");

        $stmt->execute([":id" => $id]);

        if (!$stmt->fetch(PDO::FETCH_ASSOC)) {
            response(false, "Pengumuman tidak ditemukan.", null, 404);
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
    // AKSI TIDAK DIKENAL
    // =================================================

    response(
        false,
        "Aksi tidak dikenal. Gunakan tambah, edit, hapus, atau ubah_status.",
        null,
        400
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
