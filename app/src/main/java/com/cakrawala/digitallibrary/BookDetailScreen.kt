package com.cakrawala.digitallibrary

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@Composable
fun BookDetailScreen(navController: NavController, bookId: Int) {
    val scrollState = rememberScrollState()
    
    // Temukan buku berdasarkan ID, jika tidak ketemu gunakan buku pertama sebagai default
    val book = DummyData.allBooks.find { it.id == bookId } ?: DummyData.allBooks.first()
    
    // Data Rekomendasi di bagian bawah (tetap gunakan DummyData.recommendedBooks)
    val recommendedBooks = DummyData.recommendedBooks

    Scaffold(
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(24.dp)
            ) {
                Button(
                    onClick = { navController.navigate("read_screen/${book.id}") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
                ) {
                    Text("Baca Sekarang", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { /* TODO: Aksi Simpan */ },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black)
                ) {
                    Text("Simpan ke Rak Saya", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
            
            // Top Bar (Back Button)
            Icon(
                painter = painterResource(id = R.drawable.ic_arrow_back),
                contentDescription = "Back",
                modifier = Modifier
                    .size(28.dp)
                    .clickable { navController.popBackStack() }
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Book Info Header
            Row(modifier = Modifier.fillMaxWidth()) {
                // Cover Buku
                Image(
                    painter = painterResource(id = book.imageRes),
                    contentDescription = "Cover Buku",
                    modifier = Modifier
                        .width(120.dp)
                        .height(180.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                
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
