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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.hypot

/**
 * In-memory LRU cache untuk rendered page bitmaps.
 * Mencegah OOM, menghemat RAM, dan membuat perpindahan halaman terasa instan.
 */
private class PdfPageBitmapCache(maxPages: Int = 5) {
    private val lock = Any()
    private val cache = object : LruCache<Int, Bitmap>(maxPages) {
        override fun entryRemoved(evicted: Boolean, key: Int?, oldValue: Bitmap?, newValue: Bitmap?) {
            // Biarkan garbage collection mereclaim native memory secara aman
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

    val scrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()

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

    // State untuk pengaturan baca
    var zoomLevel by remember { mutableIntStateOf(100) } // Range: 60% - 250%
    var readingMode by remember { mutableStateOf("Gulir") } // "Gulir" atau "Geser"
    var theme by remember { mutableStateOf("Normal") } // "Normal", "Sepia", "Gelap"

    // Gesture State: Pinch-to-zoom, Pan/Drag, dan Double Tap
    var scale by remember { mutableFloatStateOf(1.0f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Sinkronisasi tombol zoom sheet dengan gesture scale
    LaunchedEffect(zoomLevel) {
        val targetScale = (zoomLevel / 100f).coerceIn(1.0f, 3.5f)
        if (abs(scale - targetScale) > 0.05f) {
            scale = targetScale
            if (targetScale <= 1.05f) {
                offsetX = 0f
                offsetY = 0f
            }
        }
    }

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
    val pageBitmapCache = remember { PdfPageBitmapCache(maxPages = 5) }

    var totalPages by remember { mutableIntStateOf(1) }
    var currentPage by remember { mutableIntStateOf(effectiveStartPage.coerceAtLeast(1)) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingPdf by remember { mutableStateOf(true) }
    var isRenderingPage by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var pdfErrorMessage by remember { mutableStateOf<String?>(null) }
    var retryTrigger by remember { mutableIntStateOf(0) }

    // Status bookmark reaktif dari Room SSOT
    val roomBookmarks by bookmarkRepo.getBookmarksForBookFlow(book.id).collectAsState(initial = emptyList())
    val isCurrentPageBookmarked = remember(roomBookmarks, currentPage) {
        roomBookmarks.any { it.pageNumber == currentPage } || DummyData.isPageBookmarked(book.id, currentPage)
    }

    // Tangkap target_page jika user memilih halaman dari BookmarkListScreen atau SearchPageScreen
    val currentEntry = navController.currentBackStackEntry
    val targetPageFlow = currentEntry?.savedStateHandle?.getStateFlow<Int?>("target_page", null)?.collectAsState()

    LaunchedEffect(targetPageFlow?.value) {
        val target = targetPageFlow?.value
        if (target != null && target in 1..totalPages) {
            currentPage = target
            currentEntry.savedStateHandle.remove<Int>("target_page")
        }
    }

    // Reset pan position saat berpindah halaman
    LaunchedEffect(currentPage) {
        offsetX = 0f
        offsetY = 0f
        scrollState.scrollTo(0)
        horizontalScrollState.scrollTo(0)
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
                // 1. Direktori internal permanen (bukan cacheDir yang mudah terhapus OS)
                val booksDir = File(context.filesDir, "downloaded_books").apply {
                    if (!exists()) mkdirs()
                }
                val permanentFile = File(booksDir, "book_${book.id}.pdf")

                // 2. Migrasi file lama dari cacheDir jika ada dan valid
                val legacyCacheFile = File(context.cacheDir, "book_${book.id}.pdf")
                if (!permanentFile.exists() && legacyCacheFile.exists() && isValidPdfFile(legacyCacheFile)) {
                    try {
                        legacyCacheFile.copyTo(permanentFile, overwrite = true)
                        Log.d("PDF_READ", "Berhasil migrasi file PDF dari cache ke penyimpanan permanen internal.")
                    } catch (e: Exception) {
                        Log.w("PDF_READ", "Gagal salin legacy cache: ${e.message}")
                    }
                }

                // 3. Cek apakah file sudah tersedia dan lolos validasi integritas
                var isFileReady = isValidPdfFile(permanentFile)

                if (!isFileReady) {
                    val networkMonitor = com.cakrawala.digitallibrary.data.sync.NetworkMonitor(context)
                    val isOnline = networkMonitor.isOnline.value

                    // Jika offline dan buku belum pernah diunduh, tampilkan pesan kebutuhan internet
                    if (!isOnline) {
                        withContext(Dispatchers.Main) {
                            isLoadingPdf = false
                            pdfErrorMessage = "Dokumen buku belum tersedia secara lokal. Silakan aktifkan koneksi internet untuk mengunduh buku terlebih dahulu."
                        }
                        return@withContext
                    }

                    val candidateUrls = mutableListOf<String>()

                    // URL asli buku
                    if (!book.pdfUrl.isNullOrEmpty()) {
                        candidateUrls.add(book.pdfUrl)
                        candidateUrls.add(book.pdfUrl.replace("127.0.0.1", "10.0.2.2").replace("localhost", "10.0.2.2"))
                        candidateUrls.add(book.pdfUrl.replace("127.0.0.1", "192.168.0.108").replace("localhost", "192.168.0.108"))
                    }

                    // Endpoint khusus PDF API (Mendukung Redirect Cloudflare R2 Temporary Signed URL)
                    val activeBase = DummyData.currentBaseUrl
                    candidateUrls.add("$activeBase/api/books/${book.id}/pdf")
                    candidateUrls.add("http://10.0.2.2:8000/api/books/${book.id}/pdf")
                    candidateUrls.add("http://192.168.0.108:8000/api/books/${book.id}/pdf")

                    // Fallback file khusus (Filosofi Teras vs sample buku)
                    if (book.id == 4 || book.title.contains("Filosofi", ignoreCase = true)) {
                        candidateUrls.add("$activeBase/storage/books/filosofi_teras.pdf")
                        candidateUrls.add("$activeBase/book/Filosofi%20Teras.pdf")
                        candidateUrls.add("http://10.0.2.2:8000/storage/books/filosofi_teras.pdf")
                        candidateUrls.add("http://10.0.2.2:8000/book/Filosofi%20Teras.pdf")
                    } else {
                        candidateUrls.add("$activeBase/storage/books/sample_pulang_pergi.pdf")
                        candidateUrls.add("http://10.0.2.2:8000/storage/books/sample_pulang_pergi.pdf")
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
                                        Log.d("PDF_READ", "Redirecting ke URL Cloudflare R2 / CDN: $newLocation")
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
                                                    downloadProgress = (downloadedBytes.toFloat() / totalLength.toFloat()).coerceIn(0f, 1f)
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isValidPdfFile(tempFile)) {
                                    if (permanentFile.exists()) permanentFile.delete()
                                    tempFile.renameTo(permanentFile)
                                    downloadSuccess = true
                                    Log.d("PDF_READ", "Berhasil unduh dan verifikasi integritas PDF: ${permanentFile.length()} bytes")
                                    bookRepo.updateDownloadStatus(book.id, true, permanentFile.absolutePath)
                                    conn.disconnect()
                                    break
                                } else {
                                    Log.w("PDF_READ", "File unduhan dari $urlStr tidak valid secara integritas PDF.")
                                    if (tempFile.exists()) tempFile.delete()
                                }
                            }
                            conn?.disconnect()
                        } catch (e: Exception) {
                            Log.w("PDF_READ", "Gagal unduh dari $urlStr: ${e.message}")
                            if (tempFile.exists()) tempFile.delete()
                        }
                    }

                    if (!downloadSuccess && !isValidPdfFile(permanentFile)) {
                        withContext(Dispatchers.Main) {
                            isLoadingPdf = false
                            pdfErrorMessage = "Dokumen buku belum tersedia secara lokal. Silakan periksa koneksi internet Anda untuk mengunduh buku terlebih dahulu."
                        }
                        return@withContext
                    }
                }

                // 4. Buka berkas PDF terverifikasi dengan ParcelFileDescriptor
                val descriptor = ParcelFileDescriptor.open(permanentFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(descriptor)
                val count = renderer.pageCount

                withContext(Dispatchers.Main) {
                    pfd = descriptor
                    pdfRenderer = renderer
                    totalPages = count.coerceAtLeast(1)
                    isLoadingPdf = false
                    Log.d("PDF_READ", "PdfRenderer berhasil diinisialisasi! Total halaman: $count")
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

    // Efek Render Halaman PDF dengan Caching Cerdas dan Pre-fetching Asynchronous
    LaunchedEffect(currentPage, pdfRenderer) {
        val renderer = pdfRenderer ?: return@LaunchedEffect
        if (currentPage < 1 || currentPage > totalPages) return@LaunchedEffect

        val pageIndex = (currentPage - 1).coerceIn(0, totalPages - 1)

        // 1. Cek dari memory cache
        val cached = pageBitmapCache.get(pageIndex)
        if (cached != null && !cached.isRecycled) {
            pageBitmap = cached
            isRenderingPage = false
            // Simpan riwayat baca ke Room SSOT
            coroutineScope.launch {
                bookRepo.updateReadingProgress(book.id, currentPage, totalPages)
                DummyData.saveLastReadPage(context, book.id, currentPage, totalPages)
            }
            return@LaunchedEffect
        }

        isRenderingPage = true
        withContext(Dispatchers.Default) {
            try {
                val displayMetrics = context.resources.displayMetrics
                val screenWidth = displayMetrics.widthPixels

                val bitmap = synchronized(rendererLock) {
                    val page = renderer.openPage(pageIndex)
                    val pw = page.width
                    val ph = page.height

                    // Render resolusi tajam (1.5x lebar layar) yang hemat RAM dan anti-OOM
                    val renderScale = ((screenWidth * 1.5f) / pw.toFloat()).coerceIn(1.0f, 2.8f)
                    val targetW = (pw * renderScale).toInt().coerceIn(720, 2048)
                    val targetH = (ph * renderScale).toInt().coerceIn(1000, 3600)

                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(AndroidColor.WHITE)

                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bmp
                }

                pageBitmapCache.put(pageIndex, bitmap)

                withContext(Dispatchers.Main) {
                    pageBitmap = bitmap
                    isRenderingPage = false

                    // Simpan kemajuan baca ke Room SSOT
                    coroutineScope.launch {
                        bookRepo.updateReadingProgress(book.id, currentPage, totalPages)
                        DummyData.saveLastReadPage(context, book.id, currentPage, totalPages)
                    }
                }

                // 2. Pre-fetch asynchronous halaman berikutnya & sebelumnya untuk pengalaman mulus tanpa jeda
                val nextIndex = pageIndex + 1
                if (nextIndex < totalPages && pageBitmapCache.get(nextIndex) == null) {
                    try {
                        synchronized(rendererLock) {
                            val nextPg = renderer.openPage(nextIndex)
                            val pw = nextPg.width
                            val ph = nextPg.height
                            val renderScale = ((screenWidth * 1.5f) / pw.toFloat()).coerceIn(1.0f, 2.8f)
                            val targetW = (pw * renderScale).toInt().coerceIn(720, 2048)
                            val targetH = (ph * renderScale).toInt().coerceIn(1000, 3600)
                            val nextBmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(nextBmp)
                            canvas.drawColor(AndroidColor.WHITE)
                            nextPg.render(nextBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            nextPg.close()
                            pageBitmapCache.put(nextIndex, nextBmp)
                        }
                    } catch (e: Exception) {
                        Log.d("PDF_PREFETCH", "Prefetch next page notice: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                Log.e("PDF_READ", "Error render halaman $currentPage: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    isRenderingPage = false
                }
            }
        }
    }

    // Bersihkan resource PdfRenderer dan Bitmap saat keluar dari screen
    DisposableEffect(Unit) {
        onDispose {
            try {
                synchronized(rendererLock) {
                    pdfRenderer?.close()
                    pfd?.close()
                }
                pageBitmapCache.clear()
                Log.d("PDF_READ", "PdfRenderer, PFD, dan bitmap cache berhasil dibersihkan.")
            } catch (e: Exception) {
                Log.w("PDF_READ", "Notice closing PDF resource: ${e.message}")
            }
        }
    }

    // Bottom Sheet Pengaturan
    if (showSettingsSheet) {
        SettingsBottomSheet(
            zoomLevel = zoomLevel,
            onZoomChange = { newZoom ->
                zoomLevel = newZoom
                scale = (newZoom / 100f).coerceIn(1.0f, 3.5f)
                if (scale <= 1.05f) {
                    offsetX = 0f
                    offsetY = 0f
                }
            },
            readingMode = readingMode,
            onReadingModeChange = { readingMode = it },
            theme = theme,
            onThemeChange = { theme = it },
            onDismiss = { showSettingsSheet = false }
        )
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val screenWidthPx = with(density) { screenWidthDp.toPx() }
    val cardTargetWidth = (screenWidthDp - 24.dp).coerceAtLeast(200.dp)
    val cardTargetWidthPx = with(density) { cardTargetWidth.toPx() }
    val cardEstimatedHeightPx = cardTargetWidthPx * 1.414f // Aspek rasio A4

    // State pelacak ketukan ganda (Double Tap)
    var lastTapTime by remember { mutableLongStateOf(0L) }
    var lastTapOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // Konten Bacaan PDF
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
            // Tampilan Halaman PDF dengan Gesture Engine Terisolasi
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (readingMode == "Gulir" && scale <= 1.05f) {
                            Modifier.verticalScroll(scrollState)
                        } else {
                            Modifier
                        }
                    )
                    .pointerInput(readingMode, currentPage, totalPages, scale) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            val startTime = System.currentTimeMillis()
                            var isMultiTouch = false
                            var isDragActive = false
                            var totalDragX = 0f
                            var totalDragY = 0f

                            do {
                                val event = awaitPointerEvent()
                                val count = event.changes.size

                                if (count >= 2) {
                                    // 1. PINCH-TO-ZOOM DUA JARI
                                    isMultiTouch = true
                                    val zoomFactor = event.calculateZoom()
                                    val panFactor = event.calculatePan()

                                    val newScale = (scale * zoomFactor).coerceIn(1.0f, 3.5f)
                                    scale = newScale
                                    zoomLevel = (newScale * 100).toInt()

                                    if (newScale > 1.05f) {
                                        val maxOffsetX = (cardTargetWidthPx * (newScale - 1f) / 2f).coerceAtLeast(0f)
                                        val maxOffsetY = (cardEstimatedHeightPx * (newScale - 1f) / 2f).coerceAtLeast(0f)
                                        offsetX = (offsetX + panFactor.x).coerceIn(-maxOffsetX, maxOffsetX)
                                        offsetY = (offsetY + panFactor.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (count == 1 && !isMultiTouch) {
                                    val change = event.changes[0]
                                    val drag = change.position - change.previousPosition
                                    totalDragX += drag.x
                                    totalDragY += drag.y

                                    if (!isDragActive && hypot(totalDragX, totalDragY) > touchSlop) {
                                        isDragActive = true
                                    }

                                    if (isDragActive) {
                                        if (scale > 1.05f) {
                                            // 2. PAN / DRAG KETIKA KONDISI ZOOM > 100%
                                            change.consume()
                                            val maxOffsetX = (cardTargetWidthPx * (scale - 1f) / 2f).coerceAtLeast(0f)
                                            val maxOffsetY = (cardEstimatedHeightPx * (scale - 1f) / 2f).coerceAtLeast(0f)
                                            offsetX = (offsetX + drag.x).coerceIn(-maxOffsetX, maxOffsetX)
                                            offsetY = (offsetY + drag.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        } else if (readingMode == "Geser" && abs(totalDragX) > abs(totalDragY)) {
                                            // Mode Geser: konsumsi gestur horizontal untuk perpindahan halaman
                                            change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            // Pointer dilepas / up
                            val duration = System.currentTimeMillis() - startTime
                            if (!isDragActive && !isMultiTouch && duration < 350) {
                                val tapPos = down.position
                                val now = System.currentTimeMillis()

                                // 3. DOUBLE TAP ZOOM TOGGLE (1.0x <-> 2.2x)
                                if (now - lastTapTime < 320 && (tapPos - lastTapOffset).getDistance() < 120f) {
                                    if (scale > 1.05f) {
                                        scale = 1.0f
                                        offsetX = 0f
                                        offsetY = 0f
                                        zoomLevel = 100
                                    } else {
                                        scale = 2.2f
                                        zoomLevel = 220
                                    }
                                    lastTapTime = 0L
                                } else {
                                    lastTapTime = now
                                    lastTapOffset = tapPos

                                    // 4. SINGLE TAP: Kiri 20% (Prev), Kanan 20% (Next), Tengah 60% (Menu)
                                    val screenW = size.width
                                    if (scale <= 1.05f && tapPos.x < screenW * 0.2f) {
                                        if (currentPage > 1) currentPage--
                                    } else if (scale <= 1.05f && tapPos.x > screenW * 0.8f) {
                                        if (currentPage < totalPages) currentPage++
                                    } else {
                                        showOverlay = !showOverlay
                                    }
                                }
                            } else if (isDragActive && scale <= 1.05f && readingMode == "Geser") {
                                // 5. HORIZONTAL SWIPE DI MODE GESER
                                if (totalDragX < -70f) {
                                    if (currentPage < totalPages) currentPage++
                                } else if (totalDragX > 70f) {
                                    if (currentPage > 1) currentPage--
                                }
                            }
                        }
                    }
                    .padding(horizontal = 12.dp)
            ) {
                Spacer(modifier = Modifier.height(56.dp)) // Ruang untuk top bar

                // Info Halaman
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${book.title} • Halaman $currentPage",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "$currentPage / $totalPages (${zoomLevel}% • $readingMode)",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Wadah PDF dengan Hardware Acceleration Matrix GraphicsLayer
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (readingMode == "Gulir" && scale <= 1.05f) {
                                Modifier.horizontalScroll(horizontalScrollState)
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (pageBitmap != null) {
                        Card(
                            modifier = Modifier
                                .width(cardTargetWidth)
                                .padding(bottom = 16.dp)
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                ),
                            shape = RoundedCornerShape(6.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Image(
                                bitmap = pageBitmap!!.asImageBitmap(),
                                contentDescription = "Halaman $currentPage dari $totalPages",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.FillWidth,
                                colorFilter = pageColorFilter
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(400.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color(0xFF1A43BF))
                        }
                    }
                }

                if (isRenderingPage) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color(0xFF1A43BF)
                    )
                }

                Spacer(modifier = Modifier.height(110.dp)) // Ruang ekstra untuk Bottom Overlay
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

                    // Slider Halaman
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (currentPage > 1) currentPage-- },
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
                            onValueChange = { currentPage = it.toInt().coerceIn(1, totalPages) },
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
                            onClick = { if (currentPage < totalPages) currentPage++ },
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

                    // Tools Row (Pengaturan, Bookmark, Halaman)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // Pengaturan (Zoom, Mode, Tema)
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
                            Spacer(modifier = Modifier.height(6.dp))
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
                .verticalScroll(rememberScrollState())
        ) {
            // Header Pengaturan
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

            // Perbesaran (Zoom In / Zoom Out)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Perbesaran (Zoom)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Text(text = "$zoomLevel%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A43BF))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { if (zoomLevel > 60) onZoomChange(zoomLevel - 20) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color.Black)
                ) {
                    Text("-", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }

                Button(
                    onClick = { onZoomChange(100) },
                    modifier = Modifier.weight(1.5f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (zoomLevel == 100) Color(0xFF1A43BF) else Color(0xFFF1F5F9),
                        contentColor = if (zoomLevel == 100) Color.White else Color.Black
                    )
                ) {
                    Text("100% Reset", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = { if (zoomLevel < 250) onZoomChange(zoomLevel + 20) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color.Black)
                ) {
                    Text("+", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Cara Membaca: Gulir vs Geser
            Text(text = "Cara membaca halaman", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val modes = listOf(
                    Pair("Gulir", "Gulir vertikal ke bawah"),
                    Pair("Geser", "Geser horizontal (swipe)")
                )
                modes.forEach { (mode, desc) ->
                    val isSelected = readingMode == mode
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp)
                            .clickable { onReadingModeChange(mode) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC)
                        ),
                        border = if (isSelected) BorderStroke(2.dp, Color(0xFF1A43BF)) else BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = mode,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 15.sp,
                                color = if (isSelected) Color(0xFF1A43BF) else Color.Black
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = desc,
                                fontSize = 10.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Tema Tampilan
            Text(text = "Tema tampilan pembaca", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val themes = listOf(
                    Triple("Normal", Color.White, Color.Black),
                    Triple("Sepia", Color(0xFFF4ECD8), Color(0xFF5B4636)),
                    Triple("Gelap", Color(0xFF1E222A), Color.White)
                )
                themes.forEach { (themeName, boxBg, fgColor) ->
                    val isSelected = theme == themeName
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(76.dp)
                            .background(
                                if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF1A43BF) else Color(0xFFE2E8F0),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onThemeChange(themeName) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(boxBg, RoundedCornerShape(4.dp))
                                    .border(1.dp, if (themeName == "Normal") Color.LightGray else Color.Transparent, RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = themeName,
                                fontSize = 12.sp,
                                color = if (isSelected) Color(0xFF1A43BF) else Color.Black,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Tombol Selesai
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
            ) {
                Text("Terapkan & Selesai", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * Membuat dokumen PDF sampel 5 halaman secara lokal saat aplikasi diuji secara offline / tanpa server backend.
 * Memastikan penguji atau dosen dapat menguji navigasi halaman, zoom in/out, bookmark, dan mode malam.
 */
private fun createOfflineSamplePdf(dest: File, title: String, author: String, synopsis: String) {
    try {
        val document = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()

        // Halaman 1: Sampul Depan
        val page1 = document.startPage(pageInfo)
        val canvas1 = page1.canvas
        val paint = android.graphics.Paint().apply { isAntiAlias = true }

        paint.color = android.graphics.Color.rgb(11, 30, 91) // Deep Navy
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

        paint.textSize = 13f
        paint.color = android.graphics.Color.rgb(200, 220, 255)
        canvas1.drawText("Edisi Pratinjau Perpustakaan Digital", 50f, 350f, paint)
        canvas1.drawText("Versi Lengkap tersimpan di Server Backend Cakrawala", 50f, 750f, paint)

        document.finishPage(page1)

        // Halaman 2: Sinopsis & Informasi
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

        paint.textSize = 10f
        paint.color = android.graphics.Color.GRAY
        canvas2.drawText("Halaman 2 dari 5 - Perpustakaan Digital Cakrawala", 50f, 800f, paint)

        document.finishPage(page2)

        // Halaman 3 sampai 5: Isi Bab Bacaan
        for (p in 3..5) {
            val pageInfoN = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, p).create()
            val pageN = document.startPage(pageInfoN)
            val canvasN = pageN.canvas

            paint.color = android.graphics.Color.WHITE
            canvasN.drawRect(0f, 0f, 595f, 842f, paint)

            paint.color = android.graphics.Color.rgb(11, 30, 91)
            paint.textSize = 18f
            paint.isFakeBoldText = true
            canvasN.drawText("Bab ${p - 2}: Pembahasan Inti Bagian ${p - 2}", 50f, 80f, paint)

            paint.color = android.graphics.Color.rgb(60, 60, 60)
            paint.textSize = 12f
            paint.isFakeBoldText = false

            var y = 130f
            val sampleText = "Membaca adalah gerbang utama memperluas wawasan dan kecakapan berpikir kritis. Di era digital saat ini, platform seperti Cakrawala Digital Library memungkinkan pembaca untuk menikmati bahan bacaan berkualitas tinggi di mana saja dan kapan saja. Anda dapat menyesuaikan tingkat pembesaran (zoom in dan zoom out), beralih antara tema Terang dan Gelap, serta menyematkan penanda buku (bookmark) di halaman penting ini."
            val wList = sampleText.split(" ")
            var curLine = ""
            for (w in wList) {
                if ((curLine + w).length > 60) {
                    canvasN.drawText(curLine, 50f, y, paint)
                    y += 22f
                    curLine = "$w "
                } else {
                    curLine += "$w "
                }
            }
            if (curLine.isNotEmpty()) {
                canvasN.drawText(curLine, 50f, y, paint)
            }

            paint.textSize = 10f
            paint.color = android.graphics.Color.GRAY
            canvasN.drawText("Halaman $p dari 5 - Perpustakaan Digital Cakrawala", 50f, 800f, paint)

            document.finishPage(pageN)
        }

        java.io.FileOutputStream(dest).use { fos ->
            document.writeTo(fos)
        }
        document.close()
    } catch (e: Exception) {
        android.util.Log.e("PDF_FALLBACK", "Gagal membuat fallback sample PDF: ${e.message}", e)
    }
}
