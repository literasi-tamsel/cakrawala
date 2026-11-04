package com.cakrawala.digitallibrary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cakrawala.digitallibrary.ui.theme.CakrawalaTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CakrawalaTheme {
                val navController = rememberNavController()

                // Siapkan NavHost untuk mengontrol alur navigasi
                NavHost(
                    navController = navController,
                    startDestination = "splash"
                ) {
                    // Layar Splash Screen
                    composable("splash") {
                        SplashScreen(
                            onTimeout = {
                                // Pindah ke onboarding dan hapus splash dari backstack
                                navController.navigate("onboarding") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        )
                    }

                    // Layar Onboarding
                    composable("onboarding") {
                        OnboardingScreen(
                            onFinished = {
                                // Pindah ke home dan hapus onboarding dari backstack
                                navController.navigate("home") {
                                    popUpTo("onboarding") { inclusive = true }
                                }
                            }
                        )
                    }

                    // Layar Beranda (Home)
                    composable("home") {
                        HomeScreen()
                    }

                    // Nanti bisa ditambahkan layar Login di sini
                    // composable("login") { ... }
                }
            }
        }
    }
}

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    // Animatable untuk mengontrol skala (ukuran) dari 0f (tidak terlihat) ke 1f (ukuran asli)
    val scale = remember { Animatable(0f) }

    LaunchedEffect(key1 = true) {
        // Jalankan animasi zoom-in selama 1 detik
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 1000,
                easing = FastOutSlowInEasing
            )
        )
        // Beri jeda 1.5 detik setelah logo tampil utuh agar user bisa melihatnya
        delay(1500L)
        // Panggil fungsi onTimeout untuk pindah halaman
        onTimeout()
    }

    // Box untuk memposisikan konten persis di tengah layar
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Gambar Logo Utama
            Image(
                painter = painterResource(id = R.drawable.logo1),
                contentDescription = "Logo Cakrawala",
                modifier = Modifier.scale(scale.value) // Terapkan animasi skala di sini
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Gambar Teks Logo
            Image(
                painter = painterResource(id = R.drawable.logo_teks),
                contentDescription = "Teks Cakrawala",
                modifier = Modifier.scale(scale.value) // Terapkan animasi skala di sini
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SplashScreenPreview() {
    CakrawalaTheme {
        // Tampilkan full state animasi (scale = 1f) untuk Preview
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painter = painterResource(id = R.drawable.logo1), contentDescription = null)
                Spacer(modifier = Modifier.height(16.dp))
                Image(painter = painterResource(id = R.drawable.logo_teks), contentDescription = null)
            }
        }
    }
}
