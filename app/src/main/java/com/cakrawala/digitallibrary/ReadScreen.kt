package com.cakrawala.digitallibrary

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadScreen(navController: NavController, bookId: Int) {
    val scrollState = rememberScrollState()
    
    // State untuk kontrol menu overlay
    var showOverlay by remember { mutableStateOf(false) }
    
    // Dummy Data untuk membaca (berdasarkan ID buku)
    val book = DummyData.allBooks.find { it.id == bookId } ?: DummyData.allBooks.first()

    // State untuk slider halaman
    var currentPage by remember { mutableFloatStateOf(1f) }
    val maxPage = 3f

    // State untuk Bottom Sheet Pengaturan
    var showSettingsSheet by remember { mutableStateOf(false) }

    // State untuk pengaturan
    var zoomLevel by remember { mutableIntStateOf(100) }
    var readingMode by remember { mutableStateOf("Gulir") } // "Gulir" atau "Geser"
    var theme by remember { mutableStateOf("Normal") } // "Normal", "Sepia", "Gelap"

    // Set background & font color berdasarkan tema
    val (bgColor, textColor) = when (theme) {
        "Sepia" -> Pair(Color(0xFFF4ECD8), Color(0xFF5B4636))
        "Gelap" -> Pair(Color(0xFF121212), Color(0xFFE0E0E0))
        else -> Pair(Color.White, Color.Black)
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            zoomLevel = zoomLevel,
            onZoomChange = { zoomLevel = it },
            readingMode = readingMode,
            onReadingModeChange = { readingMode = it },
            theme = theme,
            onThemeChange = { theme = it },
            onDismiss = { showSettingsSheet = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            // Deteksi double tap untuk menampilkan/menyembunyikan menu
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { showOverlay = !showOverlay }
                )
            }
    ) {
        // Konten Bacaan (PDF View Simulator)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(24.dp)
        ) {
            Spacer(modifier = Modifier.height(48.dp)) // Ruang untuk top bar
            
            Text(
                text = "Contoh bacaan demonstrasi • PDF",
                fontSize = 12.sp,
                color = Color.Gray
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Dummy content berdasarkan halaman 1
            if (currentPage <= 1.5f) {
                Text(
                    text = "Pulang-Pergi mengisahkan kelanjutan hidup Bujang (Agam) setelah ia melepaskan jabatannya sebagai Tauke Besar di Keluarga Tong. Plot utama novel sepanjang 417 halaman ini digerakkan oleh ancaman perjodohan politik, pengkhianatan berdarah, dan pelarian lintas negara yang melibatkan dua tokoh utama dari semesta shadow economy Tere Liye.\n\n1. Ancaman di Pusara dan Jebakan di Rusia\n\nCerita dimulai saat Bujang sedang berziarah ke makam mamaknya di Talang, Sumatra. Ketenangannya terusik ketika sebuah helikopter militer mendarat dan membawa pesan dari Krestni Otets, penguasa tertinggi mafia Rusia (Bratva) sekaligus salah satu pilar shadow economy.\nOtets memerintahkan Bujang untuk datang ke Rusia dalam waktu dua hari demi bertunangan dengan putri tunggalnya, Maria. Jika Bujang menolak atau mangkir, Otets mengancam akan meratakan makam kedua orang tua Bujang dengan tanah. Demi melindungi kehormatan makam orang tuanya, Bujang terbang ke Rusia didampingi oleh gurunya, Salonga, serta sang murid, Junior, dengan rencana untuk menegosiasikan pembatalan tersebut. Namun sesampainya di kastel terpencil milik Otets, Bujang dijebak; acara yang awalnya dikira hanya makan malam pertunangan ternyata langsung disulap menjadi sebuah upacara pernikahan resmi.",
                    fontSize = (16 * (zoomLevel / 100f)).sp,
                    lineHeight = (24 * (zoomLevel / 100f)).sp,
                    color = textColor
                )
            } else {
                // Dummy Cover untuk halaman 2+ (seperti gambar contoh kedua)
                Image(
                    painter = painterResource(id = book.imageRes),
                    contentDescription = "Cover",
                    modifier = Modifier.fillMaxWidth().height(500.dp),
                    contentScale = ContentScale.FillWidth
                )
            }
            
            Spacer(modifier = Modifier.height(100.dp)) // Ruang ekstra di bawah untuk Bottom Menu
        }

        // Overlay Menu (Muncul jika showOverlay true)
        if (showOverlay) {
            // Top Bar Overlay
            var isTopBookmarked by remember { mutableStateOf(false) }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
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
                
                Icon(
                    painter = painterResource(id = if (isTopBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark),
                    contentDescription = "Bookmark",
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { isTopBookmarked = !isTopBookmarked },
                    tint = Color.Black
                )
            }

            // Bottom Menu Overlay
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Page Indicator
                    Text(
                        text = "${currentPage.toInt()} dari ${maxPage.toInt()}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back_ios),
                            contentDescription = "Previous Page",
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { 
                                    if (currentPage > 1f) currentPage -= 1f 
                                },
                            tint = Color.Black
                        )
                        
                        Slider(
                            value = currentPage,
                            onValueChange = { currentPage = it },
                            valueRange = 1f..maxPage,
                            steps = 1,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF1A43BF),
                                activeTrackColor = Color(0xFF1A43BF),
                                inactiveTrackColor = Color(0xFFE3EAFD)
                            )
                        )
                        
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_forward_ios),
                            contentDescription = "Next Page",
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { 
                                    if (currentPage < maxPage) currentPage += 1f 
                                },
                            tint = Color.Black
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                    
                    // Tools Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // Pengaturan
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { 
                                showSettingsSheet = true
                                showOverlay = false // Sembunyikan overlay belakangnya
                            }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_setting),
                                contentDescription = "Pengaturan",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Pengaturan", fontSize = 12.sp, color = Color.DarkGray)
                        }
                        
                        // Bookmark
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { navController.navigate("bookmark_list") }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bookmark),
                                contentDescription = "Bookmark",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Bookmark", fontSize = 12.sp, color = Color.DarkGray)
                        }
                        
                        // Halaman
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { navController.navigate("search_page") }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_halaman),
                                contentDescription = "Halaman",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Halaman", fontSize = 12.sp, color = Color.DarkGray)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    zoomLevel: Int,
    onZoomChange: (Int) -> Unit,
    readingMode: String,
    onReadingModeChange: (String) -> Unit,
    theme: String,
    onThemeChange: (String) -> Unit,
    onDismiss: () -> Unit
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
            // Header Pengaturan
            Text(
                text = "Pengaturan",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
            Spacer(modifier = Modifier.height(24.dp))

            // Perbesaran (Zoom)
            Text(text = "Perbesaran", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { if (zoomLevel > 50) onZoomChange(zoomLevel - 10) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF4F6FB), contentColor = Color.Black)
                ) {
                    Text("-", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }

                Box(
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                        .background(Color(0xFFF4F6FB), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$zoomLevel%", fontWeight = FontWeight.Medium, color = Color.Black)
                }

                Button(
                    onClick = { if (zoomLevel < 200) onZoomChange(zoomLevel + 10) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF4F6FB), contentColor = Color.Black)
                ) {
                    Text("+", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Cara Membaca
            Text(text = "Cara membaca", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val modes = listOf("Gulir", "Geser")
                modes.forEach { mode ->
                    Button(
                        onClick = { onReadingModeChange(mode) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (readingMode == mode) Color(0xFFF4F6FB) else Color(0xFFF4F6FB).copy(alpha = 0.5f),
                            contentColor = Color.Black
                        ),
                        border = if (readingMode == mode) ButtonDefaults.outlinedButtonBorder else null
                    ) {
                        Text(mode, fontWeight = if (readingMode == mode) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Tema Tampilan
            Text(text = "Tema tampilan", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val themes = listOf(
                    Triple("Normal", Color.White, Color.Black),
                    Triple("Sepia", Color(0xFFF4ECD8), Color.Black),
                    Triple("Gelap", Color(0xFF2C313C), Color.White)
                )
                themes.forEach { (themeName, bgColor, fgColor) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(80.dp)
                            .background(Color(0xFFF4F6FB), RoundedCornerShape(12.dp))
                            .clickable { onThemeChange(themeName) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(bgColor, RoundedCornerShape(4.dp))
                                    .border(1.dp, if (themeName == "Normal") Color.LightGray else Color.Transparent, RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(themeName, fontSize = 12.sp, color = Color.Black, fontWeight = if (theme == themeName) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Tombol Selesai
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
            ) {
                Text("Selesai", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
