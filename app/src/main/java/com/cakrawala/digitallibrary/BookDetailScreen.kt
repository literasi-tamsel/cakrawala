package com.cakrawala.digitallibrary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage

@Composable
fun BookDetailScreen(navController: NavController, bookId: Int) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val coroutineScope = rememberCoroutineScope()

    val roomBook by bookRepo.getBookByIdFlow(bookId).collectAsState(initial = null)
    val roomRecommended by bookRepo.getRecommendedBooksFlow().collectAsState(initial = emptyList<Book>())

    // Ambil data buku dari Room Database SSOT, fallback ke DummyData
    val book = roomBook ?: DummyData.allBooks.find { it.id == bookId } ?: DummyData.allBooks.firstOrNull()
    
    // Data Rekomendasi di bagian bawah
    val recommendedBooks = if (roomRecommended.isNotEmpty()) roomRecommended else DummyData.recommendedBooks

    if (book == null) {
        // Tampilkan loading atau kosong jika data belum siap
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF1A43BF))
        }
        return
    }

    val isWishlist = book.isWishlist || DummyData.isBookInWishlist(book.id)
    val lastReadPage = remember(book.id) { DummyData.getLastReadPage(context, book.id) }
    val readButtonText = if (lastReadPage > 1) "Lanjutkan Membaca (Halaman $lastReadPage)" else "Baca Sekarang"

    var isDownloaded by remember { mutableStateOf(false) }
    LaunchedEffect(book.id) {
        isDownloaded = bookRepo.isBookDownloaded(book.id)
    }

    Scaffold(
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(24.dp)
            ) {
                Button(
                    onClick = { 
                        navController.navigate("read_screen/${book.id}") 
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
                ) {
                    Text(readButtonText, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            bookRepo.toggleWishlist(book.id)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isWishlist) Color(0xFFEFF6FF) else Color.White,
                        contentColor = if (isWishlist) Color(0xFF1A43BF) else Color.Black
                    ),
                    border = BorderStroke(1.dp, if (isWishlist) Color(0xFF1A43BF) else Color(0xFFCBD5E1))
                ) {
                    Text(
                        text = if (isWishlist) "Tersimpan di Wishlist" else "Simpan ke Rak Saya",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                if (isDownloaded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                bookRepo.deleteDownloadedPdf(book.id)
                                isDownloaded = false
                                android.widget.Toast.makeText(context, "File unduhan PDF berhasil dihapus dari perangkat", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Text(
                            text = "Hapus File Unduhan (${book.size})",
                            color = Color(0xFFD32F2F),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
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
            
            // Top Bar (Back Button & Like/Wishlist Icon)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_back),
                    contentDescription = "Back",
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { navController.popBackStack() }
                )

                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            bookRepo.toggleWishlist(book.id)
                        }
                    }
                ) {
                    Icon(
                        painter = painterResource(id = if (isWishlist) R.drawable.ic_like_filled else R.drawable.ic_like),
                        contentDescription = "Like / Wishlist",
                        tint = if (isWishlist) Color(0xFFD32F2F) else Color.DarkGray,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Book Info Header
            Row(modifier = Modifier.fillMaxWidth()) {
                // Cover Buku
                if (!book.coverUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = book.coverUrl,
                        contentDescription = "Cover Buku",
                        modifier = Modifier
                            .width(120.dp)
                            .height(180.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = book.imageRes),
                        placeholder = painterResource(id = book.imageRes)
                    )
                } else {
                    Image(
                        painter = painterResource(id = book.imageRes),
                        contentDescription = "Cover Buku",
                        modifier = Modifier
                            .width(120.dp)
                            .height(180.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                // Detail Buku
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = book.author, fontSize = 14.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = book.title, 
                        fontSize = 22.sp, 
                        fontWeight = FontWeight.Bold, 
                        color = Color.Black,
                        lineHeight = 26.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = book.pages, fontSize = 12.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(Color.LightGray))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = book.size, fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Category Tag
            Box(
                modifier = Modifier
                    .border(1.dp, Color.LightGray, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(text = book.category, fontSize = 14.sp, color = Color.DarkGray)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Sinopsis
            Text(text = "Sinopsis", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = book.synopsis,
                fontSize = 14.sp,
                color = Color.DarkGray,
                lineHeight = 22.sp
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Recommendations
            SectionHeader(title = "Berdasarkan Kategori", onSeeAllClick = {})
            Spacer(modifier = Modifier.height(16.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(recommendedBooks) { recommendedBook ->
                    // Menggunakan ulang komponen BookItem dari HomeScreen.kt
                    BookItem(recommendedBook, modifier = Modifier.clickable { 
                        navController.navigate("book_detail/${recommendedBook.id}") 
                    })
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
