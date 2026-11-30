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
import kotlinx.coroutines.launch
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
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(navController: NavController, categoryTitle: String = "Buku") {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val roomBooks by bookRepo.getAllBooksFlow().collectAsState(initial = emptyList<Book>())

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

    val decodedCategory = remember(categoryTitle) {
        try {
            java.net.URLDecoder.decode(categoryTitle, "UTF-8")
        } catch (e: Exception) {
            categoryTitle
        }
    }

    // Deduplikasi ketat koleksi buku & filter jika kategori spesifik dipilih
    val allUniqueBooks = (if (roomBooks.isNotEmpty()) roomBooks else DummyData.allBooks)
        .let { list ->
            if (decodedCategory.isNotEmpty() && decodedCategory != "Buku" && decodedCategory != "Semua") {
                list.filter { it.category.trim().equals(decodedCategory.trim(), ignoreCase = true) }
            } else {
                list
            }
        }
        .distinctBy { it.id }
        .distinctBy { it.title.trim().lowercase() }

    var selectedCategories by remember(decodedCategory) { mutableStateOf(emptySet<String>()) }
    var isTersediaSelected by remember { mutableStateOf(false) }
    val filteredBooks = allUniqueBooks.filter { book ->
        (selectedCategories.isEmpty() || book.category in selectedCategories) &&
            (!isTersediaSelected || !book.pdfUrl.isNullOrBlank())
    }

    // Pagination: Memuat buku per batch (10 buku per halaman) agar tidak membebani memori
    var pageSize by remember { mutableIntStateOf(10) }
    val lazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val paginatedBooks = filteredBooks.take(pageSize)

    LaunchedEffect(selectedCategories, isTersediaSelected) {
        pageSize = 10
        lazyListState.scrollToItem(0)
    }

    LaunchedEffect(lazyListState.firstVisibleItemIndex) {
        val lastVisible = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (lastVisible >= paginatedBooks.size - 2 && pageSize < filteredBooks.size) {
            pageSize += 10
        }
    }
    
    // State untuk memunculkan BottomSheet Filter
    var showFilterSheet by remember { mutableStateOf(false) }

    if (showFilterSheet) {
        FilterBottomSheet(
            availableCategories = allUniqueBooks.map { it.category }.distinct().sorted(),
            selectedCategories = selectedCategories,
            onDismiss = { showFilterSheet = false },
            onApply = { categories ->
                selectedCategories = categories
                showFilterSheet = false 
            },
            onReset = {
                selectedCategories = emptySet()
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
                    text = decodedCategory,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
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
                    val activeFilterCount = selectedCategories.size + if (isTersediaSelected) 1 else 0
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
            if (filteredBooks.isEmpty() && !isRefreshing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (allUniqueBooks.isEmpty()) {
                            "Belum ada buku dalam kategori $decodedCategory."
                        } else {
                            "Tidak ada buku yang cocok dengan filter ini."
                        },
                        fontSize = 15.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                LazyColumn(
                    state = lazyListState,
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    items(paginatedBooks) { book ->
                        CatalogBookItem(
                            book = book,
                            onClick = { navController.navigate("book_detail/${book.id}") }
                        )
                    }

                    if (pageSize < filteredBooks.size) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Color(0xFF1A43BF),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
fun CatalogBookItem(book: Book, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val coroutineScope = rememberCoroutineScope()
    // Status wishlist dari Room / DummyData
    val isWishlist = book.isWishlist || DummyData.isBookInWishlist(book.id)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        // Cover Image
        if (!book.coverUrl.isNullOrEmpty()) {
            AsyncImage(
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
                painter = painterResource(id = if (isWishlist) R.drawable.ic_like_filled else R.drawable.ic_like), 
                contentDescription = "Favorite",
                tint = if (isWishlist) Color(0xFFD32F2F) else Color.DarkGray, // Merah jika true, abu-abu jika false
                modifier = Modifier
                    .size(24.dp)
                    .clickable {
                        coroutineScope.launch {
                            bookRepo.toggleWishlist(book.id)
                        }
                    }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    availableCategories: List<String>,
    selectedCategories: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
    onReset: () -> Unit
) {
    var draftSelectedCategories by remember(selectedCategories) { mutableStateOf(selectedCategories) }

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
                    text = "Pilih semua",
                    fontSize = 14.sp,
                    color = Color.DarkGray,
                    modifier = Modifier.clickable { draftSelectedCategories = availableCategories.toSet() }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Pilihan Filter Menggunakan FlowRow
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                availableCategories.forEach { option ->
                    val isSelected = draftSelectedCategories.contains(option)
                    OutlinedButton(
                        onClick = {
                            draftSelectedCategories = if (isSelected) {
                                draftSelectedCategories - option
                            } else {
                                draftSelectedCategories + option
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
                        draftSelectedCategories = emptySet()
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
                    onClick = { onApply(draftSelectedCategories) },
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
