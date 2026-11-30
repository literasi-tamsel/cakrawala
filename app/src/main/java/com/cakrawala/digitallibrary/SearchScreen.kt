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
import kotlinx.coroutines.delay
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(navController: NavController) {
    val scrollState = rememberScrollState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val bookRepo = remember { com.cakrawala.digitallibrary.data.repository.BookRepository(context) }
    val articleRepo = remember { com.cakrawala.digitallibrary.data.repository.ArticleRepository(context) }

    val roomBooks by bookRepo.getAllBooksFlow().collectAsState(initial = emptyList())
    val roomArticles by articleRepo.getAllArticlesFlow().collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var selectedMedia by remember { mutableStateOf("Semua") } // "Semua", "Buku", "Artikel"
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var serverBooks by remember { mutableStateOf<List<Book>>(emptyList()) }
    var isSearchingServer by remember { mutableStateOf(false) }

    // Search Server Terintegrasi (Debounced 350ms): Melakukan pencarian real-time ke API jika online
    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank() && searchQuery.length >= 2) {
            isSearchingServer = true
            delay(350)
            try {
                val results = bookRepo.searchBooksLocalAndServer(searchQuery)
                serverBooks = results
            } catch (e: Exception) {
                serverBooks = emptyList()
            } finally {
                isSearchingServer = false
            }
        } else {
            serverBooks = emptyList()
            isSearchingServer = false
        }
    }

    val allBooks = (if (serverBooks.isNotEmpty()) serverBooks else if (roomBooks.isNotEmpty()) roomBooks else DummyData.allBooks)
        .distinctBy { it.id }
        .distinctBy { it.title.trim().lowercase() }

    val allArticles = if (roomArticles.isNotEmpty()) roomArticles else DummyData.articlesState

    // Filter Books
    val filteredBooks = remember(searchQuery, selectedMedia, selectedCategory, allBooks.size) {
        if (selectedMedia == "Artikel") {
            emptyList()
        } else {
            allBooks.filter { book ->
                val matchesQuery = searchQuery.isBlank() ||
                        book.title.contains(searchQuery, ignoreCase = true) ||
                        book.author.contains(searchQuery, ignoreCase = true) ||
                        book.category.contains(searchQuery, ignoreCase = true) ||
                        book.synopsis.contains(searchQuery, ignoreCase = true)

                val matchesCat = selectedCategory == null ||
                        book.category.contains(selectedCategory!!, ignoreCase = true)

                matchesQuery && matchesCat
            }
        }
    }

    // Filter Articles
    val filteredArticles = remember(searchQuery, selectedMedia, selectedCategory, allArticles.size) {
        if (selectedMedia == "Buku" || selectedCategory != null) {
            emptyList()
        } else {
            allArticles.filter { article ->
                searchQuery.isBlank() ||
                        article.title.contains(searchQuery, ignoreCase = true) ||
                        article.summary.contains(searchQuery, ignoreCase = true) ||
                        article.content.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val isFiltering = searchQuery.isNotBlank() || selectedCategory != null || selectedMedia != "Semua"

    Scaffold(
        bottomBar = { BottomNavigationBar(navController, "search") }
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
                    text = "Pencarian",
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

            Spacer(modifier = Modifier.height(20.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari judul, penulis, atau kata kunci", fontSize = 14.sp) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_pencarian),
                        contentDescription = "Search",
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_close),
                                contentDescription = "Clear",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF1A43BF),
                    unfocusedBorderColor = Color(0xFFE2E8F0),
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color(0xFFF8FAFC)
                )
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Media Filter
            Text(text = "Media", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Semua", "Buku", "Artikel").forEach { media ->
                    val isSelected = selectedMedia == media
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedMedia = media },
                        label = { Text(media, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1A43BF),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFFF1F5F9),
                            labelColor = Color(0xFF334155)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        border = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Kategori & Label Section
            Text(text = "Kategori & Label", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val categories = listOf("Semua", "Fiksi", "Novel Fiksi", "Anak", "Ilmiah", "Alam", "Psikologi", "Sains")
                categories.forEach { cat ->
                    val isSelected = (cat == "Semua" && selectedCategory == null) || (selectedCategory == cat)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategory = if (cat == "Semua" || selectedCategory == cat) null else cat
                        },
                        label = { Text(cat, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1A43BF),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFFF1F5F9),
                            labelColor = Color(0xFF475569)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        border = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Hasil Pencarian
            if (isFiltering) {
                val totalCount = filteredBooks.size + filteredArticles.size
                Text(
                    text = "Hasil Pencarian ($totalCount)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (totalCount == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_pencarian),
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Tidak ada konten yang cocok",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Coba gunakan kata kunci atau filter lain.",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    }
                } else {
                    // Tampilkan Buku
                    if (filteredBooks.isNotEmpty()) {
                        Text(
                            text = "Buku (${filteredBooks.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF64748B)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            filteredBooks.forEach { book ->
                                SearchBookItem(
                                    book = book,
                                    onClick = { navController.navigate("book_detail/${book.id}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // Tampilkan Artikel
                    if (filteredArticles.isNotEmpty()) {
                        Text(
                            text = "Artikel (${filteredArticles.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF64748B)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            filteredArticles.forEach { article ->
                                SearchArticleItem(
                                    article = article,
                                    onClick = { navController.navigate("article_detail/${article.id}") }
                                )
                            }
                        }
                    }
                }
            } else {
                // Koleksi Buku saat query belum diisi
                Text(
                    text = "Koleksi Rekomendasi",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(14.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(allBooks.take(6)) { book ->
                        BookItem(book = book, modifier = Modifier.clickable {
                            navController.navigate("book_detail/${book.id}")
                        })
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun SearchBookItem(book: Book, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!book.coverUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = book.coverUrl,
                    contentDescription = book.title,
                    modifier = Modifier
                        .width(60.dp)
                        .height(84.dp)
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
                        .width(60.dp)
                        .height(84.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.author,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = book.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E293B),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = book.category,
                        fontSize = 11.sp,
                        color = Color(0xFF1A43BF),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.size(3.dp).clip(CircleShape).background(Color.LightGray))
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_star),
                        contentDescription = null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = book.rating.toString(),
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}

@Composable
fun SearchArticleItem(article: Article, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!article.imageUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = article.imageRes),
                    placeholder = painterResource(id = article.imageRes)
                )
            } else {
                Image(
                    painter = painterResource(id = article.imageRes),
                    contentDescription = article.title,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = article.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E293B),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = article.date,
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
    }
}
