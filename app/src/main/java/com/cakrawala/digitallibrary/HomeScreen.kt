package com.cakrawala.digitallibrary

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.cakrawala.digitallibrary.ui.theme.Typography

// Data models
data class Book(
    val title: String,
    val author: String,
    val rating: Double,
    val imageRes: Int
)

data class Article(
    val title: String,
    val date: String,
    val imageRes: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val scrollState = rememberScrollState()

    // Dummy data untuk buku
    val recommendedBooks = listOf(
        Book("Pulang Pergi", "Tere Liye", 4.3, R.drawable.buku3),
        Book("Negeri 5 Menara", "A. Fuadi", 4.3, R.drawable.buku4),
        Book("Rantau 1 Muara", "A. Fuadi", 4.3, R.drawable.buku5)
    )

    // Dummy data untuk artikel
    val articles = listOf(
        Article("Program Literasi Digital Cakrawala Resmi Dibuka", "12 Mei 2025", R.drawable.artikel1),
        Article("Jadwal Layanan Peminjaman Bulan...", "8 Mei 2025", R.drawable.artikel2)
    )

    // Dummy data untuk buku populer
    val popularBooks = listOf(
        Book("Cantik Itu Luka", "Eka Kurniawan", 4.5, R.drawable.buku1), // Ganti dengan R.drawable.buku6 dll nanti
        Book("Laskar Pelangi", "Andrea Hirata", 4.8, R.drawable.buku2), // Ganti
        Book("Brianna dan Bottomwise", "Andrea Hirata", 4.6, R.drawable.buku3) // Ganti
    )

    Scaffold(
        bottomBar = {
            BottomNavigationBar()
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .verticalScroll(scrollState)
                .padding(paddingValues)
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Selamat Membaca, User",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_profil),
                    contentDescription = "Profile",
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Banner Image
            Image(
                painter = painterResource(id = R.drawable.banner1), // Menggunakan banner1 sebagai contoh
                contentDescription = "Banner",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Indikator Banner
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A43BF))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.LightGray)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.LightGray)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Rekomendasi Section
            SectionHeader(title = "Rekomendasi", onSeeAllClick = {})
            
            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(recommendedBooks) { book ->
                    BookItem(book)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Artikel Section
            SectionHeader(title = "Artikel", onSeeAllClick = {})

            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(articles) { article ->
                    ArticleItem(article)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Populer Section
            SectionHeader(title = "Populer", onSeeAllClick = {})

            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(popularBooks) { book ->
                    BookItem(book)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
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
fun BookItem(book: Book) {
    Column(
        modifier = Modifier.width(120.dp)
    ) {
        Image(
            painter = painterResource(id = book.imageRes),
            contentDescription = book.title,
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = book.author,
            fontSize = 12.sp,
            color = Color.Gray,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = book.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_star),
                contentDescription = "Rating",
                tint = Color(0xFFFFC107), // Warna kuning emas
                modifier = Modifier.size(16.dp)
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
fun ArticleItem(article: Article) {
    Card(
        modifier = Modifier
            .width(260.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column {
            Image(
                painter = painterResource(id = article.imageRes),
                contentDescription = article.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier.padding(12.dp)
            ) {
                Text(
                    text = article.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = article.date,
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun BottomNavigationBar() {
    NavigationBar(
        containerColor = Color.White,
        contentColor = Color.Gray
    ) {
        NavigationBarItem(
            selected = true,
            onClick = { /* TODO */ },
            icon = { 
                Icon(
                    painter = painterResource(id = R.drawable.ic_beranda),
                    contentDescription = "Beranda"
                )
            },
            label = { Text("Beranda", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF1A43BF),
                selectedTextColor = Color(0xFF1A43BF),
                indicatorColor = Color.Transparent,
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray
            )
        )
        NavigationBarItem(
            selected = false,
            onClick = { /* TODO */ },
            icon = { 
                Icon(
                    painter = painterResource(id = R.drawable.ic_pencarian),
                    contentDescription = "Pencarian"
                )
            },
            label = { Text("Pencarian") },
            colors = NavigationBarItemDefaults.colors(
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray
            )
        )
        NavigationBarItem(
            selected = false,
            onClick = { /* TODO */ },
            icon = { 
                Icon(
                    painter = painterResource(id = R.drawable.ic_rak),
                    contentDescription = "Rak Saya"
                )
            },
            label = { Text("Rak Saya") },
            colors = NavigationBarItemDefaults.colors(
                unselectedIconColor = Color.Gray,
                unselectedTextColor = Color.Gray
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    HomeScreen()
}