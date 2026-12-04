
package com.example.siabsen

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.rememberNavController
import com.example.siabsen.ui.navigation.AppNavGraph
import com.example.siabsen.ui.theme.SiabsenTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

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
