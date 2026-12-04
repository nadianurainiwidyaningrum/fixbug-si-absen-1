
package com.example.si_absen

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.rememberNavController
import com.example.si_absen.data.SessionManager
import com.example.si_absen.ui.data.AttendanceSyncWorker
import com.example.si_absen.ui.navigation.AppNavGraph
import com.example.si_absen.ui.theme.SiabsenTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        // JADWALKAN SINKRONISASI SAAT APLIKASI DIBUKA KEMBALI
        val userId = SessionManager.getUserId(applicationContext)
        val token = SessionManager.getToken(applicationContext)
        val role = SessionManager.getRole(applicationContext)
            .trim()
            .lowercase()

        if (
            userId.isNotBlank() &&
            token.isNotBlank() &&
            (role == "pegawai" || role == "dukuh")
        ) {
            AttendanceSyncWorker.jadwalkan(applicationContext)
        }

        setContent {
            SiabsenTheme {
                SiAbsenApp()
            }
        }
    }
}

@Composable
fun SiAbsenApp() {

    val navController = rememberNavController()

    AppNavGraph(
        navController = navController
    )
}

@Preview(
    name = "SI Absen - Full Application",
    showBackground = true,
    showSystemUi = true
)
@Composable
fun PreviewSIAbsenApp() {

    SiabsenTheme {
        SiAbsenApp()
    }
}
