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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.cakrawala.digitallibrary.ui.theme.CakrawalaTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.cakrawala.digitallibrary.data.remote.api.ApiClient.init(applicationContext)
        DummyData.initFromRoom(applicationContext)
        DummyData.initBookmarks(applicationContext)
        DummyData.initAuth(applicationContext)
        DummyData.initReadingHistory(applicationContext)

        val syncManager = com.cakrawala.digitallibrary.data.sync.SyncManager(applicationContext)
        syncManager.syncAll()

        val appPrefs = applicationContext.getSharedPreferences("cakrawala_app_prefs", android.content.Context.MODE_PRIVATE)

        setContent {
            CakrawalaTheme {
                val navController = rememberNavController()

                // Status autentikasi user reaktif terhadap DummyData.currentUser
                val isLoggedIn = DummyData.currentUser != null

                // Status onboarding: hanya ditampilkan jika user baru pertama kali membuka dan belum login
                val hasSeenOnboarding = appPrefs.getBoolean("has_seen_onboarding", false)

                // State global untuk menampilkan Pop Up Login (menggunakan rememberSaveable agar tidak hilang saat rotasi/IME muncul)
                var showLoginPopup by rememberSaveable { mutableStateOf(false) }

                // Fungsi helper untuk melindungi route yang butuh login
                fun requireLogin(action: () -> Unit) {
                    if (isLoggedIn) {
                        action() // Jika sudah login, eksekusi action
                    } else {
                        showLoginPopup = true // Jika belum, tampilkan pop up
                    }
                }

                @Composable
                fun ProtectedRoute(content: @Composable () -> Unit) {
                    if (isLoggedIn) {
                        content()
                    } else {
                        HomeScreen(navController, ::requireLogin)
                        LaunchedEffect(Unit) {
                            showLoginPopup = true
                        }
                    }
                }

                // Tampilkan Popup jika showLoginPopup = true
                if (showLoginPopup) {
                    LoginBottomSheet(
                        onDismiss = { showLoginPopup = false }, // Batalkan
                        onLoginSuccess = { 
                            showLoginPopup = false // Tutup popup
                        }
                    )
                }

                // NavHost untuk mengontrol alur navigasi
                NavHost(
                    navController = navController,
                    startDestination = "splash"
                ) {
                    // Layar Splash Screen
                    composable("splash") {
                        SplashScreen(
                            onTimeout = {
                                // Onboarding hanya berlaku saat pertama kali dan belum login.
                                // Jika sudah login atau sudah pernah melihat onboarding, langsung ke home.
                                val destination = if (!isLoggedIn && !hasSeenOnboarding) "onboarding" else "home"
                                navController.navigate(destination) {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        )
                    }

                    // Layar Onboarding
                    composable("onboarding") {
                        OnboardingScreen(
                            onFinished = {
                                // Tandai onboarding telah selesai dilihat
                                appPrefs.edit().putBoolean("has_seen_onboarding", true).apply()
                                navController.navigate("home") {
                                    popUpTo("onboarding") { inclusive = true }
                                }
                            }
                        )
                    }

                    // Layar Beranda (Home)
                    composable("home") {
                        HomeScreen(navController, ::requireLogin)
                    }

                    // Layar Pencarian
                    composable("search") {
                        ProtectedRoute {
                            SearchScreen(navController)
                        }
                    }

                    // Layar Rak Saya (Library)
                    composable("library") {
                        ProtectedRoute {
                            LibraryScreen(navController)
                        }
                    }

                    // Layar Profil (Profile)
                    composable("profile") {
                        ProtectedRoute {
                            ProfileScreen(navController)
                        }
                    }

                    // Layar Katalog Buku
                    composable("catalog") {
                        ProtectedRoute {
                            CatalogScreen(navController)
                        }
                    }

                    composable(
                        "catalog/{categoryTitle}",
                        arguments = listOf(navArgument("categoryTitle") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val categoryTitle = backStackEntry.arguments?.getString("categoryTitle") ?: "Buku"
                        ProtectedRoute {
                            CatalogScreen(navController, categoryTitle)
                        }
                    }

                    // Layar Katalog Artikel
                    composable("article_catalog") {
                        ProtectedRoute {
                            ArticleCatalogScreen(navController)
                        }
                    }

                    // Layar Detail Artikel
                    composable(
                        "article_detail/{articleId}",
                        arguments = listOf(navArgument("articleId") { type = NavType.IntType })
                    ) { backStackEntry ->
                        val articleId = backStackEntry.arguments?.getInt("articleId") ?: 1
                        ProtectedRoute {
                            ArticleDetailScreen(navController, articleId)
                        }
                    }

                    // Layar Detail Buku (Book Detail)
                    composable(
                        "book_detail/{bookId}",
                        arguments = listOf(navArgument("bookId") { type = NavType.IntType })
                    ) { backStackEntry ->
                        val bookId = backStackEntry.arguments?.getInt("bookId") ?: 1
                        ProtectedRoute {
                            BookDetailScreen(navController, bookId)
                        }
                    }

                    // Layar Pembaca (Read Screen)
                    composable(
                        "read_screen/{bookId}",
                        arguments = listOf(navArgument("bookId") { type = NavType.IntType })
                    ) { backStackEntry ->
                        val bookId = backStackEntry.arguments?.getInt("bookId") ?: 1
                        ProtectedRoute {
                            ReadScreen(navController, bookId)
                        }
                    }

                    // Layar Pencarian Halaman PDF
                    composable("search_page") {
                        ProtectedRoute {
                            SearchPageScreen(navController)
                        }
                    }

                    // Layar Daftar Bookmark PDF
                    composable(
                        "bookmark_list/{bookId}",
                        arguments = listOf(navArgument("bookId") {
                            type = NavType.IntType
                            defaultValue = -1
                        })
                    ) { backStackEntry ->
                        val bookId = backStackEntry.arguments?.getInt("bookId") ?: -1
                        ProtectedRoute {
                            BookmarkListScreen(navController, bookId)
                        }
                    }

                    composable("bookmark_list") {
                        ProtectedRoute {
                            BookmarkListScreen(navController, -1)
                        }
                    }

                    // Layar Tentang Aplikasi (About App)
                    composable("about_app") {
                        ProtectedRoute {
                            AboutAppScreen(navController)
                        }
                    }

                    // Layar Ulasan (Review)
                    composable("review_app") {
                        ProtectedRoute {
                            ReviewAppScreen(navController)
                        }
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
