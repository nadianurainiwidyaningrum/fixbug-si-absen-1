
<?php
// =====================================================
// SI ABSEN - UPDATE VERIFIKASI KEGIATAN
// =====================================================

ob_start();

header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('Asia/Jakarta');

ini_set('display_errors', '0');
ini_set('log_errors', '1');
error_reporting(E_ALL);

require_once __DIR__ . '/config/database.php';

// =====================================================
// RESPONSE JSON
// =====================================================

function responseJson($success, $message, $data = null, $httpCode = 200)
{
    if (ob_get_length()) {
        ob_clean();
    }

    http_response_code($httpCode);

    echo json_encode([
        'success' => $success,
        'message' => $message,
        'data' => $data
    ], JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);

    exit;
}

// =====================================================
// AMBIL BEARER TOKEN
// =====================================================

function getBearerToken()
{
    $headers = function_exists('getallheaders')
        ? getallheaders()
        : [];

    $authorization = '';

    foreach ($headers as $key => $value) {
        if (strtolower($key) === 'authorization') {
            $authorization = $value;
            break;
        }
    }

    if (
        $authorization === '' &&
        isset($_SERVER['HTTP_AUTHORIZATION'])
    ) {
        $authorization = $_SERVER['HTTP_AUTHORIZATION'];
    }

    if (
        $authorization === '' &&
        isset($_SERVER['REDIRECT_HTTP_AUTHORIZATION'])
    ) {
        $authorization = $_SERVER['REDIRECT_HTTP_AUTHORIZATION'];
    }

    if (!preg_match('/^Bearer\s+(.+)$/i', trim($authorization), $matches)) {
        return null;
    }

    $token = trim($matches[1]);

    return $token !== '' ? $token : null;
}

// =====================================================
// PROSES UTAMA
// =====================================================

try {

    // -------------------------------------------------
    // 1. VALIDASI METODE
    // -------------------------------------------------

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        responseJson(
            false,
            'Metode request tidak diizinkan.',
            null,
            405
        );
    }

    // -------------------------------------------------
    // 2. KONEKSI DATABASE
    // -------------------------------------------------

    $database = new Database();
    $pdo = $database->getConnection();

    // -------------------------------------------------
    // 3. VALIDASI TOKEN
    // -------------------------------------------------

    $token = getBearerToken();

    if (!$token) {
        responseJson(
            false,
            'Token tidak ditemukan atau tidak valid.',
            null,
            401
        );
    }

    $tokenHash = hash('sha256', $token);

    // -------------------------------------------------
    // 4. AMBIL PENGATURAN MASA SESI
    // -------------------------------------------------

    $stmt = $pdo->prepare("
        SELECT nilai
        FROM pengaturan_sistem
        WHERE kunci = 'masa_sesi_tidak_aktif'
        LIMIT 1
    ");

    $stmt->execute();

    $pengaturanSesi = $stmt->fetchColumn();

    $masaSesi = ($pengaturanSesi !== false)
        ? (int) $pengaturanSesi
        : 7;

    if ($masaSesi < 1) {
        $masaSesi = 7;
    }

    if ($masaSesi > 365) {
        $masaSesi = 365;
    }

    // -------------------------------------------------
    // 5. VALIDASI SESI ADMIN
    // -------------------------------------------------

    $stmt = $pdo->prepare("
        SELECT
            us.id AS session_id,
            us.user_id,
            us.last_activity_at,
            us.expires_at,
            u.id AS admin_id,
            u.nama_lengkap,
            u.status,
            r.nama_role
        FROM user_sessions us
        INNER JOIN users u
            ON u.id = us.user_id
        INNER JOIN roles r
            ON r.id = u.role_id
        WHERE us.token_hash = :token_hash
          AND us.revoked_at IS NULL
          AND us.expires_at > NOW()
          AND u.status = 'aktif'
        LIMIT 1
    ");

    $stmt->execute([
        'token_hash' => $tokenHash
    ]);

    $admin = $stmt->fetch();

    if (!$admin) {
        responseJson(
            false,
            'Sesi tidak valid atau sudah berakhir. Silakan login kembali.',
            null,
            401
        );
    }

    // -------------------------------------------------
    // 6. VALIDASI ROLE ADMIN
    // -------------------------------------------------

    if (strtolower(trim($admin['nama_role'])) !== 'admin') {
        responseJson(
            false,
            'Akses hanya untuk Admin.',
            null,
            403
        );
    }

    // -------------------------------------------------
    // 7. VALIDASI MASA TIDAK AKTIF
    // -------------------------------------------------

    if (
        empty($admin['last_activity_at']) ||
        strtotime($admin['last_activity_at']) <
        strtotime("-{$masaSesi} days")
    ) {
        responseJson(
            false,
            'Sesi sudah tidak aktif. Silakan login kembali.',
            null,
            401
        );
    }

    // -------------------------------------------------
    // 8. BACA DATA JSON
    // -------------------------------------------------

    $rawInput = file_get_contents('php://input');
    $input = json_decode($rawInput, true);

    if (!is_array($input)) {
        responseJson(
            false,
            'Format data tidak valid.',
            null,
            400
        );
    }

    // -------------------------------------------------
    // 9. VALIDASI ID ABSENSI
    // -------------------------------------------------

    $idAbsensi = filter_var(
        $input['id_absensi'] ?? null,
        FILTER_VALIDATE_INT
    );

    if ($idAbsensi === false || $idAbsensi === null || $idAbsensi <= 0) {
        responseJson(
            false,
            'ID absensi tidak valid.',
            null,
            400
        );
    }

    // -------------------------------------------------
    // 10. VALIDASI STATUS VERIFIKASI
    // -------------------------------------------------

    $status = strtolower(
        trim((string) ($input['status_verifikasi'] ?? ''))
    );

    $catatanAdmin = trim(
        (string) ($input['catatan_admin'] ?? '')
    );

    // Kompatibilitas status lama dari aplikasi Android
    if ($status === 'disetujui') {
        $status = 'valid';
    }

    $statusDiizinkan = [
        'menunggu',
        'valid',
        'ditolak'
    ];

    if (!in_array($status, $statusDiizinkan, true)) {
        responseJson(
            false,
            'Status verifikasi tidak valid. Gunakan menunggu, valid, atau ditolak.',
            null,
            400
        );
    }

    // Catatan wajib jika ditolak
    if ($status === 'ditolak' && $catatanAdmin === '') {
        responseJson(
            false,
            'Catatan Admin wajib diisi jika absensi ditolak.',
            null,
            400
        );
    }

    // -------------------------------------------------
    // 11. TRANSAKSI UPDATE VERIFIKASI
    // -------------------------------------------------

    $pdo->beginTransaction();

    // Pastikan data merupakan absensi kegiatan
    // FOR UPDATE mencegah perubahan bersamaan pada baris ini.
    $stmt = $pdo->prepare("
        SELECT id
        FROM absensi
        WHERE id = :id_absensi
          AND jenis_absensi = 'kegiatan'
        LIMIT 1
        FOR UPDATE
    ");

    $stmt->execute([
        'id_absensi' => $idAbsensi
    ]);

    $absensi = $stmt->fetch();

    if (!$absensi) {
        $pdo->rollBack();

        responseJson(
            false,
            'Data absensi kegiatan tidak ditemukan.',
            null,
            404
        );
    }

    // Update status verifikasi
    $stmt = $pdo->prepare("
        UPDATE absensi
        SET
            status_verifikasi = :status_verifikasi,
            catatan_admin = :catatan_admin
        WHERE id = :id_absensi
          AND jenis_absensi = 'kegiatan'
    ");

    $stmt->execute([
        'status_verifikasi' => $status,
        'catatan_admin' => $catatanAdmin !== ''
            ? $catatanAdmin
            : null,
        'id_absensi' => $idAbsensi
    ]);

    // -------------------------------------------------
    // 12. PERBARUI AKTIVITAS SESI ADMIN
    // -------------------------------------------------

    $stmt = $pdo->prepare("
        UPDATE user_sessions
        SET
            last_activity_at = NOW(),
            expires_at = DATE_ADD(
                NOW(),
                INTERVAL {$masaSesi} DAY
            )
        WHERE id = :session_id
          AND revoked_at IS NULL
    ");

    $stmt->execute([
        'session_id' => $admin['session_id']
    ]);

    // Pastikan sesi masih tersedia
    if ($stmt->rowCount() === 0) {

        $stmtCek = $pdo->prepare("
            SELECT id
            FROM user_sessions
            WHERE id = :session_id
              AND revoked_at IS NULL
            LIMIT 1
        ");

        $stmtCek->execute([
            'session_id' => $admin['session_id']
        ]);

        if (!$stmtCek->fetch()) {
            $pdo->rollBack();

            responseJson(
                false,
                'Sesi Admin sudah tidak valid. Silakan login kembali.',
                null,
                401
            );
        }
    }

    // -------------------------------------------------
    // 13. SIMPAN TRANSAKSI
    // -------------------------------------------------

    $pdo->commit();

    // -------------------------------------------------
    // 14. RESPONSE BERHASIL
    // -------------------------------------------------

    responseJson(
        true,
        'Status verifikasi berhasil diperbarui.',
        [
            'id_absensi' => (int) $idAbsensi,
            'status_verifikasi' => $status,
            'catatan_admin' => $catatanAdmin
        ]
    );

} catch (PDOException $e) {

    if (isset($pdo) && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log(
        '[UPDATE VERIFIKASI KEGIATAN][DATABASE] ' .
        $e->getMessage()
    );

    responseJson(
        false,
        'Terjadi kesalahan database saat memperbarui verifikasi.',
        null,
        500
    );

} catch (Throwable $e) {

    if (isset($pdo) && $pdo->inTransaction()) {
        $pdo->rollBack();
    }

    error_log(
        '[UPDATE VERIFIKASI KEGIATAN][SERVER] ' .
        $e->getMessage()
    );

    responseJson(
        false,
        'Terjadi kesalahan server saat memperbarui verifikasi.',
        null,
        500
    );
}