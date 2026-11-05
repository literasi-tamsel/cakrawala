package com.cakrawala.digitallibrary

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(navController: NavController, categoryTitle: String = "Buku") {
    
    // State untuk filter
    var activeFilterCount by remember { mutableStateOf(1) }
    var isTersediaSelected by remember { mutableStateOf(true) }
    
    // State untuk memunculkan BottomSheet Filter
    var showFilterSheet by remember { mutableStateOf(false) }

    if (showFilterSheet) {
        FilterBottomSheet(
            onDismiss = { showFilterSheet = false },
            onApply = { 
                // Simulasi menerapkan filter
                activeFilterCount = (1..3).random() 
                showFilterSheet = false 
            },
            onReset = {
                activeFilterCount = 0
                showFilterSheet = false
            }
        )
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    text = categoryTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(paddingValues)
        ) {
            // Filter Buttons Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tombol Filter dengan Badge Angka
                Box {
                    OutlinedButton(
                        onClick = { showFilterSheet = true },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black),
                        modifier = Modifier.height(40.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_filter_list), 
                            contentDescription = "Filter",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Filter")
                    }

                    // Badge Angka di sudut kanan atas
                    if (activeFilterCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (4).dp, y = (-4).dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD32F2F)), // Merah
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeFilterCount.toString(),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Tombol Tersedia
                Button(
                    onClick = { isTersediaSelected = !isTersediaSelected },
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTersediaSelected) Color(0xFF81A4FF) else Color.White,
                        contentColor = if (isTersediaSelected) Color.White else Color.Gray
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp),
                    border = if (!isTersediaSelected) ButtonDefaults.outlinedButtonBorder else null
                ) {
                    Text(text = "Tersedia")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // List Buku
            LazyColumn(
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                items(DummyData.allBooks) { book ->
                    CatalogBookItem(
                        book = book,
                        onClick = { navController.navigate("book_detail/${book.id}") }
                    )
                }
            }
        }
    }
}

@Composable
fun CatalogBookItem(book: Book, onClick: () -> Unit) {
    // State untuk ikon love (wishlist/favorite)
    var isFavorite by remember { mutableStateOf(book.id == 1 || book.id == 4) } // Dummy: jadikan beberapa buku true

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        // Cover Image
        Image(
            painter = painterResource(id = book.imageRes),
            contentDescription = book.title,
            modifier = Modifier
                .width(100.dp)
                .height(150.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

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
            
            // Kategori dan Halaman
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Novel Fiksi", fontSize = 12.sp, color = Color.Gray) // Dummy kategori dari desain
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(Color.LightGray))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = book.pages, fontSize = 12.sp, color = Color.Gray)
            }
        }

        // Favorite (Love) Icon
        Box(
            modifier = Modifier
                .align(Alignment.Bottom) // Posisi di bawah kanan
                .padding(bottom = 8.dp)
        ) {
            Icon(
                painter = painterResource(id = if (isFavorite) R.drawable.ic_like_filled else R.drawable.ic_like), 
                contentDescription = "Favorite",
                tint = if (isFavorite) Color(0xFFD32F2F) else Color.DarkGray, // Merah jika true, abu-abu jika false
                modifier = Modifier
                    .size(24.dp)
                    .clickable { isFavorite = !isFavorite }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    onDismiss: () -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            // Header: "Filter" dan tombol Close "X"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(24.dp)) // Untuk seimbang
                Text(
                    text = "Filter",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_close),
                    contentDescription = "Close",
                    modifier = Modifier
                        .size(24.dp)
                        .clickable { onDismiss() },
                    tint = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Section Kategori & Label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kategori & Label",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                    text = "Lihat semua",
                    fontSize = 14.sp,
                    color = Color.DarkGray,
                    modifier = Modifier.clickable { /* TODO */ }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Pilihan Filter Menggunakan FlowRow
            val filterOptions = listOf("Anak", "Fiksi", "Ilmiah", "Sains", "Teknologi", "Sejarah")
            var selectedOptions by remember { mutableStateOf(setOf<String>()) }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                filterOptions.forEach { option ->
                    val isSelected = selectedOptions.contains(option)
                    OutlinedButton(
                        onClick = {
                            selectedOptions = if (isSelected) {
                                selectedOptions - option
                            } else {
                                selectedOptions + option
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSelected) Color(0xFFE3EAFD) else Color.White,
                            contentColor = if (isSelected) Color(0xFF1A43BF) else Color.DarkGray
                        ),
                        border = if (isSelected) null else ButtonDefaults.outlinedButtonBorder
                    ) {
                        Text(text = option)
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        selectedOptions = emptySet()
                        onReset()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Black)
                ) {
                    Text("Atur Ulang", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Button(
                    onClick = onApply,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
                ) {
                    Text("Terapkan", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
