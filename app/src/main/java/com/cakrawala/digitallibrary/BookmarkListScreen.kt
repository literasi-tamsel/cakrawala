package com.cakrawala.digitallibrary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@Composable
fun BookmarkListScreen(navController: NavController, bookId: Int = -1) {
    val context = LocalContext.current
    val bookmarkRepo = remember { com.cakrawala.digitallibrary.data.repository.BookmarkRepository(context) }
    val coroutineScope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(1) } // 0: Halaman, 1: Bookmark

    val currentBook = remember(bookId) {
        if (bookId > 0) DummyData.allBooks.find { it.id == bookId } else null
    }

    val roomBookmarks by if (bookId > 0) {
        bookmarkRepo.getBookmarksForBookFlow(bookId).collectAsState(initial = emptyList<PageBookmark>())
    } else {
        bookmarkRepo.getAllBookmarksFlow().collectAsState(initial = emptyList<PageBookmark>())
    }

    // Ambil list bookmark dari Room SSOT, fallback ke DummyData
    val bookmarks = if (roomBookmarks.isNotEmpty()) roomBookmarks else DummyData.getBookmarksForBook(bookId)

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { navController.popBackStack() },
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = if (currentBook != null) "Bookmark: ${currentBook.title}" else "Daftar Bookmark",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        maxLines = 1
                    )
                }

                Icon(
                    painter = painterResource(id = R.drawable.ic_bookmark_filled),
                    contentDescription = "Bookmark",
                    modifier = Modifier.size(26.dp),
                    tint = Color(0xFF1A43BF)
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(paddingValues)
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Tabs Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF1F5F9), RoundedCornerShape(24.dp))
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .background(
                            if (selectedTab == 0) Color(0xFF1A43BF) else Color.Transparent,
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { selectedTab = 0 },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Halaman",
                        color = if (selectedTab == 0) Color.White else Color(0xFF64748B),
                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .background(
                            if (selectedTab == 1) Color(0xFF1A43BF) else Color.Transparent,
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { selectedTab = 1 },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Bookmark (${bookmarks.size})",
                        color = if (selectedTab == 1) Color.White else Color(0xFF64748B),
                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (selectedTab == 1) {
                // Tab Bookmark
                if (bookmarks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bookmark),
                                contentDescription = "Kosong",
                                modifier = Modifier.size(64.dp),
                                tint = Color(0xFFCBD5E1)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Belum Ada Halaman Tersimpan",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Saat membaca buku, ketuk ikon bookmark di pojok kanan atas untuk menandai halaman ini.",
                                fontSize = 14.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            Button(
                                onClick = {
                                    navController.navigate("search") {
                                        launchSingleTop = true
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
                            ) {
                                Text("Cari Buku", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(bookmarks, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        // Set target page dan kembali ke pembaca PDF
                                        navController.previousBackStackEntry?.savedStateHandle?.set("target_page", item.pageNumber)
                                        navController.popBackStack()
                                    }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Halaman ${item.pageNumber}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${item.bookTitle} • ${item.percentage}%",
                                        fontSize = 13.sp,
                                        color = Color.Gray
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            bookmarkRepo.toggleBookmark(
                                                bookId = item.bookId,
                                                bookTitle = item.bookTitle,
                                                pageNumber = item.pageNumber,
                                                totalPages = item.totalPages
                                            )
                                        }
                                        Toast.makeText(context, "Halaman ${item.pageNumber} dihapus dari bookmark", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_bookmark_filled),
                                        contentDescription = "Hapus Bookmark",
                                        modifier = Modifier.size(24.dp),
                                        tint = Color(0xFF1A43BF)
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
                        }
                    }
                }
            } else {
                // Tab Halaman: Menampilkan opsi navigasi halaman cepat
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                navController.navigate("search_page")
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_pencarian),
                                contentDescription = "Cari",
                                modifier = Modifier.size(24.dp),
                                tint = Color(0xFF1A43BF)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "Lompat ke Nomor Halaman",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                                Text(
                                    text = "Ketik nomor halaman tertentu untuk membuka langsung",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Pilih 'Bookmark' untuk melihat halaman penting yang sudah Anda simpan sebelumnya.",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
