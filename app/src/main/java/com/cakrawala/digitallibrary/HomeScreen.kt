package com.cakrawala.digitallibrary

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.cakrawala.digitallibrary.ui.theme.Typography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Data models (moved to DummyData.kt)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(navController: NavController, requireLogin: (() -> Unit) -> Unit = { it() }) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val articleRepo = remember { com.cakrawala.digitallibrary.data.repository.ArticleRepository(context) }
    val bannerRepo = remember { com.cakrawala.digitallibrary.data.repository.BannerRepository(context) }

    val roomRecommended by bookRepo.getRecommendedBooksFlow().collectAsState(initial = emptyList())
    val roomPopular by bookRepo.getPopularBooksFlow().collectAsState(initial = emptyList())
    val roomArticles by articleRepo.getAllArticlesFlow().collectAsState(initial = emptyList())
    val roomBanners by bannerRepo.getAllBannersFlow().collectAsState(initial = emptyList())

    var isRefreshing by remember { mutableStateOf(false) }

    fun doRefresh() {
        coroutineScope.launch {
            isRefreshing = true
            bookRepo.syncBooks()
            articleRepo.syncArticles()
            bannerRepo.syncBanners()
            delay(400)
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        doRefresh()
    }

    // Ambil data dinamis: Room SSOT terlebih dahulu, fallback ke DummyData hanya jika Room belum terisi
    // Deduplikasi ketat berdasarkan ID dan Judul agar buku tidak pernah terduplikasi di layar
    val recommendedBooks = (if (roomRecommended.isNotEmpty()) roomRecommended else DummyData.recommendedBooks)
        .distinctBy { it.id }
        .distinctBy { it.title.trim().lowercase() }
        .take(5)

    val articles = (if (roomArticles.isNotEmpty()) roomArticles else DummyData.articles)
        .distinctBy { it.id }
        .take(5)

    val popularBooks = (if (roomPopular.isNotEmpty()) roomPopular else DummyData.popularBooks)
        .distinctBy { it.id }
        .distinctBy { it.title.trim().lowercase() }
        .take(5)

    val banners = if (roomBanners.isNotEmpty()) roomBanners else DummyData.banners

    // Carousel state untuk Banner
    val bannerCount = banners.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { bannerCount })

    // Auto-slide banner berganti otomatis setiap 3.5 detik
    LaunchedEffect(banners.size) {
        if (banners.size > 1) {
            while (true) {
                delay(3500)
                val nextPage = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    Scaffold(
        bottomBar = {
            BottomNavigationBar(navController, "home")
        }
    ) { paddingValues ->
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { doRefresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                
                // Header Ringkas & Bersih dengan Tombol Muat Ulang Cepat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val greetingName = DummyData.currentUser?.name ?: "User"
                    Text(
                        text = "Selamat Membaca, $greetingName",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )

                    Icon(
                        painter = painterResource(id = R.drawable.ic_profil),
                        contentDescription = "Profile",
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { navController.navigate("profile") },
                        tint = Color(0xFF1A43BF)
                    )
                }

            Spacer(modifier = Modifier.height(24.dp))

            // Banner Carousel Slide Otomatis
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    // Match the banner preview in the admin panel (192 x 112).
                    .aspectRatio(12f / 7f)
                    .clip(RoundedCornerShape(12.dp))
            ) { page ->
                val banner = banners.getOrNull(page)
                if (!banner?.imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = banner.imageUrl,
                        contentDescription = banner.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = banner.imageRes),
                        placeholder = painterResource(id = banner.imageRes)
                    )
                } else {
                    Image(
                        painter = painterResource(id = banner?.imageRes ?: R.drawable.banner1),
                        contentDescription = banner?.title ?: "Banner",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            
            // Indikator Banner Dinamis
            if (banners.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(banners.size) { index ->
                        val isSelected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(width = if (isSelected) 16.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color(0xFF1A43BF) else Color.LightGray)
                        )
                        if (index < banners.size - 1) {
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Rekomendasi Section
            SectionHeader(
                title = "Rekomendasi", 
                onSeeAllClick = { navController.navigate("catalog") }
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(recommendedBooks) { book ->
                    BookItem(book, modifier = Modifier.clickable { 
                        requireLogin {
                            navController.navigate("book_detail/${book.id}") 
                        }
                    })
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Artikel Section
            SectionHeader(
                title = "Artikel", 
                onSeeAllClick = { navController.navigate("article_catalog") }
            )

            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(articles) { article ->
                    ArticleItem(
                        article = article,
                        modifier = Modifier.clickable {
                            requireLogin {
                                navController.navigate("article_detail/${article.id}")
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Populer Section
            SectionHeader(
                title = "Populer", 
                onSeeAllClick = { navController.navigate("catalog") }
            )

            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(popularBooks) { book ->
                    BookItem(book, modifier = Modifier.clickable { 
                        requireLogin {
                            navController.navigate("book_detail/${book.id}") 
                        }
                    })
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, onSeeAllClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Text(
            text = "Lihat semua",
            fontSize = 14.sp,
            color = Color.DarkGray,
            modifier = Modifier.clickable { onSeeAllClick() }
        )
    }
}

@Composable
fun BookItem(book: Book, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(120.dp)
            .height(255.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            if (!book.coverUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = book.coverUrl,
                    contentDescription = book.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = book.imageRes),
                    placeholder = painterResource(id = book.imageRes)
                )
            } else {
                Image(
                    painter = painterResource(id = book.imageRes),
                    contentDescription = book.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = book.author,
                fontSize = 11.sp,
                color = Color.Gray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = book.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_star),
                contentDescription = "Rating",
                tint = Color(0xFFFFC107), // Warna kuning emas
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = book.rating.toString(),
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable
fun ArticleItem(article: Article, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .width(260.dp)
            .height(210.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            if (!article.imageUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(115.dp),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = article.imageRes),
                    placeholder = painterResource(id = article.imageRes)
                )
            } else {
                Image(
                    painter = painterResource(id = article.imageRes),
                    contentDescription = article.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(115.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = article.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                Text(
                    text = com.cakrawala.digitallibrary.data.local.entity.formatDateString(article.date),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF757575)
                )
            }
        }
    }
}

@Composable
fun BottomNavigationBar(navController: NavController, currentRoute: String) {
    NavigationBar(
        containerColor = Color.White,
        contentColor = Color.Gray
    ) {
        NavigationBarItem(
            selected = currentRoute == "home",
            onClick = { 
                if (currentRoute != "home") {
                    navController.navigate("home") {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                }
            },
            icon = { 
                Icon(
                    painter = painterResource(id = R.drawable.ic_beranda),
                    contentDescription = "Beranda"
                )
            },
            label = { Text("Beranda", fontWeight = if (currentRoute == "home") FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF1A43BF),
                selectedTextColor = Color(0xFF1A43BF),
                indicatorColor = Color.Transparent,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray
            )
        )
        NavigationBarItem(
            selected = currentRoute == "search",
            onClick = { 
                if (currentRoute != "search") {
                    navController.navigate("search") {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                }
            },
            icon = { 
                Icon(
                    painter = painterResource(id = R.drawable.ic_pencarian),
                    contentDescription = "Pencarian"
                )
            },
            label = { Text("Pencarian", fontWeight = if (currentRoute == "search") FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF1A43BF),
                selectedTextColor = Color(0xFF1A43BF),
                indicatorColor = Color.Transparent,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray
            )
        )
        NavigationBarItem(
            selected = currentRoute == "library",
            onClick = { 
                if (currentRoute != "library") {
                    navController.navigate("library") {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                }
            },
            icon = { 
                Icon(
                    painter = painterResource(id = R.drawable.ic_rak),
                    contentDescription = "Rak Saya"
                )
            },
            label = { Text("Rak Saya", fontWeight = if (currentRoute == "library") FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF1A43BF),
                selectedTextColor = Color(0xFF1A43BF),
                indicatorColor = Color.Transparent,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    // Pass a dummy NavController for preview
    HomeScreen(navController = androidx.navigation.compose.rememberNavController())
}
