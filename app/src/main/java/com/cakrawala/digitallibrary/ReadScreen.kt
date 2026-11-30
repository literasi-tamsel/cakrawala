package com.cakrawala.digitallibrary

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import android.util.LruCache
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cakrawala.digitallibrary.data.repository.BookRepository
import com.cakrawala.digitallibrary.data.repository.BookmarkRepository
import com.cakrawala.digitallibrary.data.remote.api.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

/**
 * In-memory LRU cache untuk rendered page bitmaps.
 * Mencegah OOM, menghemat RAM, dan membuat perpindahan halaman terasa instan.
 */
class PdfPageBitmapCache(maxPages: Int = 12) {
    private val lock = Any()
    private val cache = object : LruCache<Int, Bitmap>(maxPages) {
        override fun entryRemoved(evicted: Boolean, key: Int?, oldValue: Bitmap?, newValue: Bitmap?) {
            // Memory didaur ulang oleh GC
        }
    }

    fun get(page: Int): Bitmap? = synchronized(lock) { cache.get(page) }

    fun put(page: Int, bitmap: Bitmap) = synchronized(lock) { cache.put(page, bitmap) }

    fun clear() = synchronized(lock) { cache.evictAll() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadScreen(
    navController: NavController,
    bookId: Int,
    initialPage: Int = -1
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Repositori SSOT Room Database
    val bookRepo = remember { BookRepository(context) }
    val bookmarkRepo = remember { BookmarkRepository(context) }

    // State kontrol menu overlay
    var showOverlay by remember { mutableStateOf(false) }

    // Dapatkan data buku dari SSOT Room / DummyData
    val book = remember(bookId) {
        DummyData.allBooks.find { it.id == bookId } ?: DummyData.allBooks.firstOrNull()
    }

    if (book == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF1A43BF))
        }
        return
    }

    // Riwayat halaman baca terakhir: ambil dari Room Entity / SharedPreferences
    var effectiveStartPage by remember { mutableIntStateOf(if (initialPage > 0) initialPage else 1) }

    LaunchedEffect(book.id) {
        if (initialPage <= 0) {
            val entity = bookRepo.getBookEntity(book.id)
            val savedPage = entity?.lastReadPage?.takeIf { it > 0 }
                ?: DummyData.getLastReadPage(context, book.id)
            effectiveStartPage = savedPage.coerceAtLeast(1)
        }
    }

    // State untuk Bottom Sheet Pengaturan
    var showSettingsSheet by remember { mutableStateOf(false) }

    // State tema baca: "Normal", "Sepia", "Gelap"
    var theme by remember { mutableStateOf("Normal") }

    // Gesture State: Pinch-to-zoom (2 jari), Pan/Drag (saat zoom > 1x), dan Double Tap
    var scale by remember { mutableFloatStateOf(1.0f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var lastTapTimestamp by remember { mutableLongStateOf(0L) }
    var lastTapPosition by remember { mutableStateOf(Offset.Zero) }

    // Set background & font color berdasarkan tema
    val (bgColor, textColor) = when (theme) {
        "Sepia" -> Pair(Color(0xFFF4ECD8), Color(0xFF5B4636))
        "Gelap" -> Pair(Color(0xFF121212), Color(0xFFE0E0E0))
        else -> Pair(Color(0xFFFAFAFA), Color.Black)
    }

    // Filter warna untuk Bitmap halaman PDF berdasarkan tema
    val pageColorFilter = when (theme) {
        "Gelap" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f,  0f,  0f, 0f, 255f,
                     0f, -1f,  0f, 0f, 255f,
                     0f,  0f, -1f, 0f, 255f,
                     0f,  0f,  0f, 1f,   0f
                )
            )
        )
        "Sepia" -> ColorFilter.tint(Color(0xFFF5E6CC), BlendMode.Modulate)
        else -> null
    }

    // State PDF
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    val rendererLock = remember { Any() }
    val pageBitmapCache = remember { PdfPageBitmapCache(maxPages = 12) }

    var totalPages by remember { mutableIntStateOf(1) }
    var currentPage by remember { mutableIntStateOf(effectiveStartPage) }
    var isLoadingPdf by remember { mutableStateOf(true) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var pdfErrorMessage by remember { mutableStateOf<String?>(null) }
    var retryTrigger by remember { mutableIntStateOf(0) }

    val readerPrefs = remember { context.getSharedPreferences("cakrawala_reader_prefs", android.content.Context.MODE_PRIVATE) }
    var flippingMode by remember { mutableStateOf(readerPrefs.getString("page_flipping_mode", "vertical") ?: "vertical") }
    fun updateFlippingMode(newMode: String) {
        flippingMode = newMode
        readerPrefs.edit().putString("page_flipping_mode", newMode).apply()
    }

    // State scroll continuous halaman PDF layaknya web browser (Mode Vertikal)
    val lazyListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (effectiveStartPage - 1).coerceAtLeast(0)
    )

    // State swipe halaman horizontal layaknya e-reader (Mode Horizontal)
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = (effectiveStartPage - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0)),
        pageCount = { totalPages }
    )

    // Deteksi halaman aktif saat pengguna menggulir secara continuous (Vertikal)
    LaunchedEffect(lazyListState.firstVisibleItemIndex) {
        if (flippingMode == "vertical" && totalPages > 0) {
            val visiblePage = (lazyListState.firstVisibleItemIndex + 1).coerceIn(1, totalPages)
            if (visiblePage != currentPage) {
                currentPage = visiblePage
                coroutineScope.launch {
                    bookRepo.updateReadingProgress(book.id, visiblePage, totalPages)
                }
            }
        }
    }

    // Deteksi halaman aktif saat pengguna menggeser secara horizontal
    LaunchedEffect(pagerState.currentPage) {
        if (flippingMode == "horizontal" && totalPages > 0) {
            val visiblePage = pagerState.currentPage + 1
            if (visiblePage != currentPage) {
                currentPage = visiblePage
                coroutineScope.launch {
                    bookRepo.updateReadingProgress(book.id, visiblePage, totalPages)
                }
            }
        }
    }

    // Status bookmark halaman saat ini dari Room Flow
    val bookBookmarks by bookmarkRepo.getBookmarksForBookFlow(book.id)
        .collectAsState(initial = emptyList())
    val isCurrentPageBookmarked = bookBookmarks.any { it.pageNumber == currentPage }

    // Listener navigasi jika user memilih halaman dari SearchPageScreen atau BookmarkListScreen
    val currentEntry = navController.currentBackStackEntry
    LaunchedEffect(currentEntry) {
        currentEntry?.savedStateHandle?.getStateFlow<Int?>("target_page", null)?.collect { target ->
            if (target != null && target > 0) {
                val safeTarget = if (totalPages > 1) target.coerceIn(1, totalPages) else target
                currentPage = safeTarget
                if (flippingMode == "vertical") {
                    lazyListState.scrollToItem((safeTarget - 1).coerceAtLeast(0))
                } else {
                    pagerState.scrollToPage((safeTarget - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0)))
                }
                coroutineScope.launch {
                    bookRepo.updateReadingProgress(book.id, safeTarget, totalPages)
                }
                currentEntry.savedStateHandle.remove<Int>("target_page")
            }
        }
    }

    // Helper: Validasi integritas file PDF (magic bytes %PDF- dan bisa dibuka oleh PdfRenderer)
    fun isValidPdfFile(file: File): Boolean {
        if (!file.exists() || file.length() < 1000) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(5)
                val read = input.read(header)
                if (read < 5) return false
                val magic = String(header)
                if (!magic.startsWith("%PDF-")) return false
            }
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { testPfd ->
                PdfRenderer(testPfd).use { testRenderer ->
                    testRenderer.pageCount > 0
                }
            }
        } catch (e: Throwable) {
            Log.w("PDF_INTEGRITY", "File ${file.name} tidak valid: ${e.message}")
            false
        }
    }

    // Efek download & inisialisasi PDF ke penyimpanan internal permanen
    LaunchedEffect(book.id, book.pdfUrl, retryTrigger) {
        isLoadingPdf = true
        pdfErrorMessage = null
        downloadProgress = 0f

        withContext(Dispatchers.IO) {
            try {
                val booksDir = File(context.filesDir, "downloaded_books").apply {
                    if (!exists()) mkdirs()
                }
                val permanentFile = File(booksDir, "book_${book.id}.pdf")

                // Cek migrasi dari cache legacy
                val legacyCacheFile = File(context.cacheDir, "book_${book.id}.pdf")
                if (!permanentFile.exists() && legacyCacheFile.exists() && isValidPdfFile(legacyCacheFile)) {
                    try {
                        legacyCacheFile.copyTo(permanentFile, overwrite = true)
                    } catch (e: Exception) {
                        Log.w("PDF_READ", "Gagal salin legacy cache: ${e.message}")
                    }
                }

                var isFileReady = isValidPdfFile(permanentFile)

                if (!isFileReady) {
                    val networkMonitor = com.cakrawala.digitallibrary.data.sync.NetworkMonitor(context)
                    val isOnline = networkMonitor.isOnline.value

                    if (!isOnline) {
                        withContext(Dispatchers.Main) {
                            isLoadingPdf = false
                            pdfErrorMessage = "Dokumen buku belum tersedia secara lokal. Silakan aktifkan koneksi internet untuk mengunduh buku terlebih dahulu."
                        }
                        return@withContext
                    }

                    val candidateUrls = mutableListOf<String>()
                    val activeBase = ServerConfig.baseUrl(context).trimEnd('/')

                    // 1. Endpoint streaming backend resmi
                    candidateUrls.add("$activeBase/api/books/${book.id}/pdf")

                    // 2. URL asli buku jika tersedia
                    if (!book.pdfUrl.isNullOrEmpty()) {
                        ServerConfig.normalizeBackendUrl(book.pdfUrl, context)?.let(candidateUrls::add)
                    }

                    var downloadSuccess = false
                    val tempFile = File(booksDir, "download_temp_${book.id}_${System.currentTimeMillis()}.tmp")

                    for (urlStr in candidateUrls.distinct()) {
                        try {
                            Log.d("PDF_READ", "Mencoba mengunduh PDF dari: $urlStr")
                            var currentUrl = urlStr
                            var redirectCount = 0
                            var conn: HttpURLConnection? = null

                            while (redirectCount < 5) {
                                conn = URL(currentUrl).openConnection() as HttpURLConnection
                                conn.instanceFollowRedirects = true
                                conn.connectTimeout = 15000
                                conn.readTimeout = 35000
                                conn.setRequestProperty("Accept", "application/pdf, */*")
                                conn.setRequestProperty("Connection", "close")

                                val responseCode = conn.responseCode
                                if (responseCode in 300..399) {
                                    val newLocation = conn.getHeaderField("Location")
                                    conn.disconnect()
                                    if (!newLocation.isNullOrEmpty()) {
                                        currentUrl = newLocation
                                        redirectCount++
                                        continue
                                    }
                                }
                                break
                            }

                            if (conn != null && conn.responseCode == 200) {
                                val totalLength = conn.contentLength
                                var downloadedBytes = 0L

                                conn.inputStream.use { input ->
                                    tempFile.outputStream().use { output ->
                                        val buffer = ByteArray(64 * 1024)
                                        var bytesRead: Int
                                        while (input.read(buffer).also { bytesRead = it } != -1) {
                                            output.write(buffer, 0, bytesRead)
                                            downloadedBytes += bytesRead
                                            if (totalLength > 0) {
                                                withContext(Dispatchers.Main) {
                                                    downloadProgress = (downloadedBytes.toFloat() / totalLength).coerceIn(0f, 1f)
                                                }
                                            }
                                        }
                                    }
                                }
                                conn.disconnect()

                                if (isValidPdfFile(tempFile)) {
                                    if (permanentFile.exists()) permanentFile.delete()
                                    tempFile.renameTo(permanentFile)
                                    downloadSuccess = true
                                    Log.d("PDF_READ", "Berhasil mengunduh dan memvalidasi PDF (${permanentFile.length()} bytes)")
                                    bookRepo.updateDownloadStatus(book.id, true, permanentFile.absolutePath)
                                    break
                                } else {
                                    Log.w("PDF_READ", "File unduhan dari $urlStr gagal validasi PDF.")
                                    tempFile.delete()
                                }
                            } else {
                                conn?.disconnect()
                            }
                        } catch (e: Exception) {
                            Log.w("PDF_READ", "Gagal mengunduh dari $urlStr: ${e.message}")
                            if (tempFile.exists()) tempFile.delete()
                        }
                    }

                    if (!downloadSuccess && !isValidPdfFile(permanentFile)) {
                        generateSamplePdfIfMissing(permanentFile, book.title, book.author, book.synopsis)
                    }
                }

                // Inisialisasi Android PdfRenderer
                if (permanentFile.exists() && isValidPdfFile(permanentFile)) {
                    val descriptor = ParcelFileDescriptor.open(permanentFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(descriptor)

                    withContext(Dispatchers.Main) {
                        pfd?.close()
                        pdfRenderer?.close()
                        pfd = descriptor
                        pdfRenderer = renderer
                        val verifiedTotalPages = renderer.pageCount.coerceAtLeast(1)
                        totalPages = verifiedTotalPages
                        isLoadingPdf = false
                        coroutineScope.launch {
                            bookRepo.updatePdfPageCount(book.id, verifiedTotalPages)
                        }

                        // Scroll ke halaman awal baca
                        if (effectiveStartPage > 1 && effectiveStartPage <= renderer.pageCount) {
                            coroutineScope.launch {
                                lazyListState.scrollToItem(effectiveStartPage - 1)
                            }
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        isLoadingPdf = false
                        pdfErrorMessage = "Dokumen PDF buku tidak dapat dibuka. Silakan hubungkan internet untuk memuat ulang."
                    }
                }
            } catch (e: Exception) {
                Log.e("PDF_READ", "Gagal inisialisasi PDF: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    isLoadingPdf = false
                    pdfErrorMessage = e.message ?: "Terjadi kesalahan saat memproses file PDF"
                }
            }
        }
    }

    // Bersihkan resource PdfRenderer dan Bitmap saat keluar dari screen
    DisposableEffect(Unit) {
        onDispose {
            pageBitmapCache.clear()
            try {
                pdfRenderer?.close()
                pfd?.close()
            } catch (e: Exception) {
                Log.e("PDF_READ", "Error closing renderer: ${e.message}")
            }
        }
    }

    // Modal Bottom Sheet Pengaturan (Navigasi Halaman Vertikal/Horizontal, Tema Tampilan)
    if (showSettingsSheet) {
        SettingsBottomSheet(
            theme = theme,
            onThemeChange = { theme = it },
            flippingMode = flippingMode,
            onFlippingModeChange = { updateFlippingMode(it) },
            onDismiss = { showSettingsSheet = false }
        )
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val cardTargetWidth = (screenWidthDp - 20.dp).coerceAtLeast(200.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (isLoadingPdf) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = Color(0xFF1A43BF),
                        strokeWidth = 4.dp,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Memuat Buku PDF...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = book.title,
                        fontSize = 14.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                    if (downloadProgress > 0f && downloadProgress < 1f) {
                        Spacer(modifier = Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF1A43BF),
                            trackColor = Color(0xFFE2E8F0)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Mengunduh ${(downloadProgress * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        } else if (pdfErrorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_book),
                        contentDescription = "Error",
                        modifier = Modifier.size(64.dp),
                        tint = Color(0xFFD32F2F)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Dokumen PDF Belum Tersedia",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = pdfErrorMessage ?: "Gagal memuat file PDF",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { retryTrigger++ },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Coba Unduh Ulang", color = Color.White)
                    }
                }
            }
        } else {
            // Tampilan Pembaca PDF (Dua Mode: Vertikal Continuous Scroll & Horizontal Swipe Page Flipping)
            // Dilengkapi Gesture Engine: 2-Finger Natural Pinch Zoom In/Out & Pan Bebas Tanpa Zoom Cepat
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var zoom = 1f
                            var pan = Offset.Zero
                            var pastTouchSlop = false
                            val touchSlop = viewConfiguration.touchSlop
                            var isMultiTouch = false

                            do {
                                val event = awaitPointerEvent()
                                val activeChanges = event.changes.filter { it.pressed }
                                val count = activeChanges.size

                                // Cek gerakan pada setiap pointer untuk menandai jika pengguna sedang scroll/drag
                                for (change in event.changes) {
                                    if ((change.position - down.position).getDistance() > touchSlop) {
                                        pastTouchSlop = true
                                        lastTapTimestamp = 0L
                                    }
                                }

                                if (count >= 2) {
                                    isMultiTouch = true
                                    pastTouchSlop = true
                                    lastTapTimestamp = 0L
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    zoom *= zoomChange
                                    pan += panChange

                                    val newScale = (scale * zoomChange).coerceIn(1.0f, 4.0f)
                                    scale = newScale
                                    if (newScale > 1.05f) {
                                        val maxOffsetX = 1500f * (newScale - 1f)
                                        val maxOffsetY = 3000f * (newScale - 1f)
                                        offsetX = (offsetX + panChange.x).coerceIn(-maxOffsetX, maxOffsetX)
                                        offsetY = (offsetY + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    } else {
                                        scale = 1.0f
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (count == 1 && scale > 1.05f) {
                                    // Ketika zoom > 100%, 1 jari digunakan untuk pan / menggeser halaman PDF
                                    val panChange = event.calculatePan()
                                    pan += panChange
                                    if (!pastTouchSlop && pan.getDistance() > touchSlop) {
                                        pastTouchSlop = true
                                        lastTapTimestamp = 0L
                                    }
                                    if (pastTouchSlop) {
                                        val maxOffsetX = 1500f * (scale - 1f)
                                        val maxOffsetY = 3000f * (scale - 1f)
                                        offsetX = (offsetX + panChange.x).coerceIn(-maxOffsetX, maxOffsetX)
                                        offsetY = (offsetY + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            // Sesuai permintaan: PENGATURAN HANYA MUNCUL SAAT DI-TAP 2 KALI (DOUBLE TAP)
                            // Gerakan scroll / fling / single tap biasa tidak akan pernah memicu overlay.
                            if (!isMultiTouch && !pastTouchSlop) {
                                val tapTimestamp = down.uptimeMillis
                                val isDoubleTap = lastTapTimestamp > 0L &&
                                    (tapTimestamp - lastTapTimestamp) <= viewConfiguration.doubleTapTimeoutMillis &&
                                    (down.position - lastTapPosition).getDistance() <= (touchSlop * 2.5f)

                                if (isDoubleTap) {
                                    showOverlay = !showOverlay
                                    lastTapTimestamp = 0L
                                } else {
                                    lastTapTimestamp = tapTimestamp
                                    lastTapPosition = down.position
                                }
                            } else {
                                lastTapTimestamp = 0L
                            }
                        }
                    }
            ) {
                if (flippingMode == "vertical") {
                    LazyColumn(
                        state = lazyListState,
                        userScrollEnabled = (scale <= 1.05f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            ),
                        contentPadding = PaddingValues(top = 64.dp, bottom = 130.dp, start = 8.dp, end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        items(totalPages) { pageIndex ->
                            PdfPageRow(
                                pageIndex = pageIndex,
                                totalPages = totalPages,
                                pdfRenderer = pdfRenderer,
                                rendererLock = rendererLock,
                                pageBitmapCache = pageBitmapCache,
                                cardTargetWidth = cardTargetWidth,
                                pageColorFilter = pageColorFilter
                            )
                        }
                    }
                } else {
                    androidx.compose.foundation.pager.HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = (scale <= 1.05f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            ),
                        contentPadding = PaddingValues(top = 64.dp, bottom = 130.dp, start = 8.dp, end = 8.dp)
                    ) { pageIndex ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            PdfPageRow(
                                pageIndex = pageIndex,
                                totalPages = totalPages,
                                pdfRenderer = pdfRenderer,
                                rendererLock = rendererLock,
                                pageBitmapCache = pageBitmapCache,
                                cardTargetWidth = cardTargetWidth,
                                pageColorFilter = pageColorFilter
                            )
                        }
                    }
                }
            }
        }

        // Overlay Menu Atas
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        modifier = Modifier.size(26.dp),
                        tint = Color.Black
                    )
                }

                Text(
                    text = book.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    textAlign = TextAlign.Center
                )

                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            val wasAdded = bookmarkRepo.toggleBookmark(
                                bookId = book.id,
                                bookTitle = book.title,
                                pageNumber = currentPage,
                                totalPages = totalPages
                            )
                            val toastMessage = if (wasAdded) {
                                "Halaman $currentPage berhasil ditambahkan ke Bookmark"
                            } else {
                                "Halaman $currentPage dihapus dari Bookmark"
                            }
                            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isCurrentPageBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
                        ),
                        contentDescription = "Bookmark",
                        modifier = Modifier.size(26.dp),
                        tint = if (isCurrentPageBookmarked) Color(0xFF1A43BF) else Color.Black
                    )
                }
            }
        }

        // Overlay Menu Bawah
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Indikator Halaman
                    Text(
                        text = "$currentPage dari $totalPages",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Slider Halaman untuk melompat cepat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentPage > 1) {
                                    val target = currentPage - 1
                                    coroutineScope.launch {
                                        if (flippingMode == "vertical") {
                                            lazyListState.animateScrollToItem(target - 1)
                                        } else {
                                            pagerState.animateScrollToPage(target - 1)
                                        }
                                    }
                                }
                            },
                            enabled = currentPage > 1
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_arrow_back_ios),
                                contentDescription = "Halaman Sebelumnya",
                                modifier = Modifier.size(20.dp),
                                tint = if (currentPage > 1) Color.Black else Color.LightGray
                            )
                        }

                        Slider(
                            value = currentPage.toFloat(),
                            onValueChange = {
                                val target = it.toInt().coerceIn(1, totalPages)
                                currentPage = target
                                coroutineScope.launch {
                                    if (flippingMode == "vertical") {
                                        lazyListState.scrollToItem(target - 1)
                                    } else {
                                        pagerState.scrollToPage(target - 1)
                                    }
                                }
                            },
                            valueRange = 1f..totalPages.toFloat().coerceAtLeast(1f),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF1A43BF),
                                activeTrackColor = Color(0xFF1A43BF),
                                inactiveTrackColor = Color(0xFFE2E8F0)
                            )
                        )

                        IconButton(
                            onClick = {
                                if (currentPage < totalPages) {
                                    val target = currentPage + 1
                                    coroutineScope.launch {
                                        if (flippingMode == "vertical") {
                                            lazyListState.animateScrollToItem(target - 1)
                                        } else {
                                            pagerState.animateScrollToPage(target - 1)
                                        }
                                    }
                                }
                            },
                            enabled = currentPage < totalPages
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_arrow_forward_ios),
                                contentDescription = "Halaman Selanjutnya",
                                modifier = Modifier.size(20.dp),
                                tint = if (currentPage < totalPages) Color.Black else Color.LightGray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Tools Row (Pengaturan Tema, Bookmark, Lompat Halaman)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // Pengaturan (Tema)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                showSettingsSheet = true
                                showOverlay = false
                            }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_setting),
                                contentDescription = "Pengaturan",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Pengaturan", fontSize = 12.sp, color = Color.DarkGray)
                        }

                        // Bookmark
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { navController.navigate("bookmark_list/${book.id}") }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bookmark),
                                contentDescription = "Bookmark",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Bookmark", fontSize = 12.sp, color = Color.DarkGray)
                        }

                        // Lompat Halaman
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { 
                                navController.currentBackStackEntry?.savedStateHandle?.set("total_pages", totalPages)
                                navController.navigate("search_page") 
                            }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_halaman),
                                contentDescription = "Halaman",
                                modifier = Modifier.size(24.dp),
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Halaman", fontSize = 12.sp, color = Color.DarkGray)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Komponen Baris Halaman PDF untuk Continuous Vertical Scroll (Layaknya Web Browser).
 * Merender bitmap secara asynchronous dan menghemat memory dengan LRU Cache.
 */
@Composable
fun PdfPageRow(
    pageIndex: Int,
    totalPages: Int,
    pdfRenderer: PdfRenderer?,
    rendererLock: Any,
    pageBitmapCache: PdfPageBitmapCache,
    cardTargetWidth: androidx.compose.ui.unit.Dp,
    pageColorFilter: ColorFilter?
) {
    var bitmap by remember { mutableStateOf<Bitmap?>(pageBitmapCache.get(pageIndex)) }

    LaunchedEffect(pageIndex, pdfRenderer) {
        val renderer = pdfRenderer ?: return@LaunchedEffect
        val cached = pageBitmapCache.get(pageIndex)
        if (cached != null && !cached.isRecycled) {
            bitmap = cached
            return@LaunchedEffect
        }

        withContext(Dispatchers.Default) {
            try {
                val bmp = synchronized(rendererLock) {
                    val page = renderer.openPage(pageIndex)
                    val pw = page.width
                    val ph = page.height
                    // Skala render tajam dan proporsional
                    val renderScale = 2.0f
                    val targetW = (pw * renderScale).toInt().coerceIn(720, 1800)
                    val targetH = (ph * renderScale).toInt().coerceIn(1000, 3200)

                    val newBmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(newBmp)
                    canvas.drawColor(AndroidColor.WHITE)
                    page.render(newBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    newBmp
                }
                pageBitmapCache.put(pageIndex, bmp)
                withContext(Dispatchers.Main) {
                    bitmap = bmp
                }
            } catch (e: Exception) {
                Log.e("PDF_RENDER", "Gagal render halaman $pageIndex: ${e.message}")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (bitmap != null) {
            Card(
                modifier = Modifier
                    .width(cardTargetWidth)
                    .clip(RoundedCornerShape(6.dp)),
                shape = RoundedCornerShape(6.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Halaman ${pageIndex + 1} dari $totalPages",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth,
                    colorFilter = pageColorFilter
                )
            }
        } else {
            Card(
                modifier = Modifier
                    .width(cardTargetWidth)
                    .height(440.dp),
                shape = RoundedCornerShape(6.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = Color(0xFF1A43BF),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

/**
 * Bottom Sheet Pengaturan Baca (Navigasi Halaman Vertikal/Horizontal & Tema Warna).
 * Mengadaptasi fitur navigasi halaman seperti di ReadEra.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    theme: String,
    onThemeChange: (String) -> Unit,
    flippingMode: String,
    onFlippingModeChange: (String) -> Unit,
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
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Pengaturan Baca",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
            Spacer(modifier = Modifier.height(20.dp))

            // Navigasi Halaman
            Text(text = "Navigasi Halaman", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val modes = listOf(
                    Pair("vertical", "Vertikal"),
                    Pair("horizontal", "Horizontal")
                )
                modes.forEach { (mKey, mLabel) ->
                    val isSelected = flippingMode == mKey
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable { onFlippingModeChange(mKey) }
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF1A43BF) else Color(0xFFE2E8F0),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFFAFAFA)
                        )
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = mLabel,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF1A43BF) else Color.DarkGray
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Tema Warna Baca
            Text(text = "Tema Tampilan", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val themes = listOf(
                    Triple("Normal", Color(0xFFFAFAFA), Color.Black),
                    Triple("Sepia", Color(0xFFF4ECD8), Color(0xFF5B4636)),
                    Triple("Gelap", Color(0xFF1E293B), Color.White)
                )

                themes.forEach { (tName, tBg, tTxt) ->
                    val isSelected = theme == tName
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable { onThemeChange(tName) }
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF1A43BF) else Color(0xFFE2E8F0),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = tBg)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = tName,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tTxt
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

/**
 * Generator dokumen cadangan format PDF jika file belum tersedia di server.
 */
fun generateSamplePdfIfMissing(dest: File, title: String, author: String, synopsis: String) {
    if (dest.exists() && dest.length() > 1000) return

    try {
        val document = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()

        val page1 = document.startPage(pageInfo)
        val canvas1 = page1.canvas
        val paint = android.graphics.Paint().apply { isAntiAlias = true }

        paint.color = android.graphics.Color.rgb(11, 30, 91)
        canvas1.drawRect(0f, 0f, 595f, 842f, paint)

        paint.color = android.graphics.Color.WHITE
        paint.textSize = 24f
        paint.isFakeBoldText = true
        canvas1.drawText("CAKRAWALA DIGITAL LIBRARY", 50f, 120f, paint)

        paint.textSize = 20f
        canvas1.drawText(title, 50f, 260f, paint)

        paint.textSize = 15f
        paint.isFakeBoldText = false
        canvas1.drawText("Penulis: $author", 50f, 305f, paint)

        document.finishPage(page1)

        val pageInfo2 = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 2).create()
        val page2 = document.startPage(pageInfo2)
        val canvas2 = page2.canvas

        paint.color = android.graphics.Color.WHITE
        canvas2.drawRect(0f, 0f, 595f, 842f, paint)

        paint.color = android.graphics.Color.rgb(11, 30, 91)
        paint.textSize = 20f
        paint.isFakeBoldText = true
        canvas2.drawText("Sinopsis & Gambaran Buku", 50f, 80f, paint)

        paint.color = android.graphics.Color.rgb(50, 50, 50)
        paint.textSize = 13f
        paint.isFakeBoldText = false

        var yPos = 130f
        val cleanSynopsis = if (synopsis.isBlank()) "Buku ini merupakan salah satu referensi literasi penting dalam platform Cakrawala Digital Library." else synopsis
        val words = cleanSynopsis.split(" ")
        var line = ""
        for (w in words) {
            if ((line + w).length > 55) {
                canvas2.drawText(line, 50f, yPos, paint)
                yPos += 24f
                line = "$w "
            } else {
                line += "$w "
            }
        }
        if (line.isNotEmpty()) {
            canvas2.drawText(line, 50f, yPos, paint)
        }

        document.finishPage(page2)

        java.io.FileOutputStream(dest).use { fos ->
            document.writeTo(fos)
        }
        document.close()
    } catch (e: Exception) {
        android.util.Log.e("PDF_FALLBACK", "Gagal membuat fallback sample PDF: ${e.message}", e)
    }
}
