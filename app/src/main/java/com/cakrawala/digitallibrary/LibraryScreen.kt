package com.cakrawala.digitallibrary

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import android.widget.Toast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(navController: NavController) {
    var selectedTab by remember { mutableStateOf(0) }
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val readingBooks by bookRepo.getReadingHistoryBooksFlow().collectAsState(initial = emptyList<Book>())
    val wishlistBooks by bookRepo.getWishlistBooksFlow().collectAsState(initial = emptyList<Book>())

    var isRefreshing by remember { mutableStateOf(false) }

    fun doRefresh() {
        coroutineScope.launch {
            isRefreshing = true
            bookRepo.syncBooks()
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        doRefresh()
    }

    // Filter buku berdasarkan tab yang dipilih dari Room DB (Cache-First) dengan deduplikasi
    val libraryBooks = (if (selectedTab == 0) {
        readingBooks
    } else {
        if (wishlistBooks.isNotEmpty()) wishlistBooks else DummyData.allBooks.filter { it.isWishlist }
    }).distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }

    Scaffold(
        bottomBar = { BottomNavigationBar(navController, "library") }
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
                        text = "Rak Saya",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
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

            // Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 0) Color(0xFF1A43BF) else Color.White,
                        contentColor = if (selectedTab == 0) Color.White else Color.Black
                    ),
                    elevation = if (selectedTab == 0) ButtonDefaults.buttonElevation() else ButtonDefaults.buttonElevation(0.dp),
                    border = if (selectedTab == 0) null else ButtonDefaults.outlinedButtonBorder
                ) {
                    Text("Baca", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 1) Color(0xFF1A43BF) else Color.White,
                        contentColor = if (selectedTab == 1) Color.White else Color.Black
                    ),
                    elevation = if (selectedTab == 1) ButtonDefaults.buttonElevation() else ButtonDefaults.buttonElevation(0.dp),
                    border = if (selectedTab == 1) null else ButtonDefaults.outlinedButtonBorder
                ) {
                    Text("Wishlist", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (libraryBooks.isEmpty()) {
                // Empty State
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Placeholder illustration
                    Image(
                        painter = painterResource(id = R.drawable.rak_kosong),
                        contentDescription = null,
                        modifier = Modifier.size(200.dp),
                        contentScale = ContentScale.Fit
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Text(
                        text = if (selectedTab == 0) {
                            "Belum ada buku di daftar bacaan"
                        } else {
                            "Wishlist kamu masih kosong"
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = if (selectedTab == 0) {
                            "Mulai membaca buku dan progresnya akan tersimpan di sini."
                        } else {
                            "Simpan buku yang menarik agar mudah ditemukan nanti."
                        },
                        fontSize = 14.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Button(
                        onClick = { 
                            navController.navigate("search") {
                                popUpTo("home")
                            } 
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
                    ) {
                        Text("Cari Buku", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            } else {
                // List Buku di Rak
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(libraryBooks) { book ->
                        LibraryBookItem(
                            book = book,
                            tabIndex = selectedTab,
                            onClick = { navController.navigate("book_detail/${book.id}") },
                            onReadClick = { navController.navigate("read_screen/${book.id}") }
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
fun LibraryBookItem(book: Book, tabIndex: Int, onClick: () -> Unit, onReadClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val coroutineScope = rememberCoroutineScope()
    var isRemovingReadingBook by remember(book.id) { mutableStateOf(false) }
    val isFavorite = book.isWishlist || DummyData.isBookInWishlist(book.id)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
        ) {
            // Cover Image
            if (!book.coverUrl.isNullOrEmpty()) {
                coil.compose.AsyncImage(
                    model = book.coverUrl,
                    contentDescription = book.title,
                    modifier = Modifier
                        .width(100.dp)
                        .height(150.dp)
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
                        .width(100.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Book Details
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = book.author,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = book.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = book.category, fontSize = 12.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(Color.LightGray))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = book.pages, fontSize = 12.sp, color = Color.Gray)
                }

                if (tabIndex == 0) { // Tab "Baca"
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Telah dibaca",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${book.progress}%",
                            fontSize = 12.sp,
                            color = Color.Black,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // Progress Bar Sederhana
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFEEEEEE))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(book.progress / 100f)
                                    .fillMaxHeight()
                                    .background(Color(0xFF1A43BF))
                            )
                        }
                    }
                }
            }

            if (tabIndex == 1) { // Tab "Wishlist"
                Box(
                    modifier = Modifier
                        .align(Alignment.Bottom)
                        .padding(bottom = 8.dp)
                ) {
                    Icon(
                        painter = painterResource(id = if (isFavorite) R.drawable.ic_like_filled else R.drawable.ic_like),
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFD32F2F) else Color.DarkGray,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable {
                                coroutineScope.launch {
                                    bookRepo.toggleWishlist(book.id)
                                }
                            }
                    )
                }
            }
        }
        
        if (tabIndex == 0) { // Action Buttons untuk Tab "Baca"
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            if (!isRemovingReadingBook) {
                                isRemovingReadingBook = true
                                try {
                                    val remoteRemovalSucceeded = bookRepo.hideReadingBookFromShelf(book.id)
                                    val message = if (remoteRemovalSucceeded) {
                                        "Buku dihapus dari Rak Saya. Progres baca tetap tersimpan."
                                    } else {
                                        "Dihapus dari Rak Saya di perangkat, tetapi server tidak dapat diperbarui."
                                    }
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                } catch (exception: Exception) {
                                    Toast.makeText(context, "Buku gagal dihapus. Coba lagi.", Toast.LENGTH_SHORT).show()
                                } finally {
                                    isRemovingReadingBook = false
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black)
                ) {
                    Text(
                        text = if (isRemovingReadingBook) "Menghapus..." else "Hapus dari rak",
                        fontWeight = FontWeight.Bold
                    )
                }
                
                OutlinedButton(
                    onClick = onReadClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black)
                ) {
                    Text("Baca", fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color(0xFFEEEEEE))
        }
    }
}
