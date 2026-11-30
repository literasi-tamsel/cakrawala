package com.cakrawala.digitallibrary

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cakrawala.digitallibrary.data.remote.api.ServerConfig
import com.cakrawala.digitallibrary.data.local.entity.toArticle
import com.cakrawala.digitallibrary.data.local.entity.toBanner
import com.cakrawala.digitallibrary.data.local.entity.toBook
import com.cakrawala.digitallibrary.data.local.entity.BookEntity
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import org.json.JSONObject

// Data models
data class Book(
    val id: Int,
    val title: String,
    val author: String,
    val rating: Double,
    val imageRes: Int = R.drawable.buku1,
    val coverUrl: String? = null,
    val pdfUrl: String? = null,
    val pages: String = "124 Halaman",
    val size: String = "25.6 MB",
    val category: String = "Fiksi",
    val synopsis: String = "Sinopsis buku ini belum tersedia. Jelajahi keindahan cerita melalui lembaran visual yang mendalam.",
    val progress: Int = 0, // Persentase sudah dibaca (0-100)
    var isWishlist: Boolean = false, // Status apakah masuk wishlist atau tidak
    val isRecommended: Boolean = false,
    val isPopular: Boolean = false
)

data class Banner(
    val id: Int,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val imageRes: Int = R.drawable.banner1
)

data class Article(
    val id: Int,
    val title: String,
    val date: String,
    val imageRes: Int = R.drawable.artikel1,
    val imageUrl: String? = null,
    val summary: String = "Ringkasan artikel tidak tersedia.",
    val content: String = "Konten artikel belum tersedia."
)

data class PageBookmark(
    val id: String = java.util.UUID.randomUUID().toString(),
    val bookId: Int,
    val bookTitle: String,
    val pageNumber: Int,
    val totalPages: Int,
    val percentage: Int = ((pageNumber.toFloat() / totalPages.coerceAtLeast(1).toFloat()) * 100).toInt().coerceIn(1, 100),
    val timestamp: Long = System.currentTimeMillis()
)

data class UserSession(
    val id: Int,
    val name: String,
    val email: String,
    val token: String,
    val role: String = "member",
    val avatar: String? = null
)

data class AuthResult(
    val success: Boolean,
    val message: String
)

object DummyData {
    var appContext: android.content.Context? = null

    private val defaultBooks = listOf(
        Book(15, "National Geofraphic", "Eka Kurniawan", 4.3, R.drawable.buku8, pages = "64 Halaman", size = "25.6 MB", category = "Alam", synopsis = "Eksplorasi keindahan alam dan keajaiban bumi dalam sajian visual serta ulasan mendalam.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/15/cover", pdfUrl = "https://cakrawala-cms.onrender.com/api/books/15/pdf"),
        Book(9, "Briana dan Bottomwise", "Andrea Hirata", 4.3, R.drawable.buku7, pages = "280 Halaman", size = "25.6 MB", category = "Novel Fiksi", synopsis = "Petualangan penuh kejutan, kehangatan, dan humor khas Andrea Hirata yang mengisahkan dinamika kehidupan seorang guru dan muridnya di pelosok negeri.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/9/cover", pdfUrl = "https://cakrawala-cms.onrender.com/storage/books/sample_pulang_pergi.pdf", isRecommended = true),
        Book(8, "Laskar Pelangi", "Andrea Hirata", 4.3, R.drawable.buku2, pages = "534 Halaman", size = "0.7 MB", category = "Novel Fiksi", synopsis = "Perjuangan sepuluh anak Belitung di SD Muhammadiyah Gantong untuk terus belajar, bermimpi besar, dan bertahan di tengah segala keterbatasan ekonomi.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/8/cover", pdfUrl = "https://pub-f315a58c33e2495eb68d0cb0b6bb3b91.r2.dev/books/3a3f906e-a374-406a-8a73-4a30e6a3784b.pdf", isRecommended = true),
        Book(7, "Cantik Itu Luka", "Eka Kurniawan", 4.3, R.drawable.buku6, pages = "504 Halaman", size = "12.1 MB", category = "Novel Fiksi", synopsis = "Kisah epik keluarga Dewi Ayu yang membentang lintas generasi dengan sejarah kolonialisme, romansa, dendam, dan luka yang saling bertaut dalam keajaiban realisme magis.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/7/cover", pdfUrl = "https://pub-f315a58c33e2495eb68d0cb0b6bb3b91.r2.dev/books/a09be24f-2c90-43fc-868e-018a53efaa4f.pdf", isPopular = true),
        Book(5, "Madilog", "Tan Malaka", 4.3, R.drawable.buku4, pages = "568 Halaman", size = "2.1 MB", category = "Ilmiah", synopsis = "Materialisme, dialektika, dan logika dalam mahakarya pemikiran Tan Malaka untuk membebaskan masyarakat dari pemikiran mistik menuju cara berpikir ilmiah dan rasional.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/5/cover", pdfUrl = "https://pub-f315a58c33e2495eb68d0cb0b6bb3b91.r2.dev/books/495dfdc3-3fac-4806-ae2e-02407af62199.pdf"),
        Book(4, "Filosofi Teras", "Henry Manampiring", 4.3, R.drawable.buku3, pages = "346 Halaman", size = "25 MB", category = "Psikologi", synopsis = "Pengantar filsafat Stoa kuno yang sangat relevan dan aplikatif untuk mengatasi kekhawatiran, emosi negatif, dan tantangan kehidupan sehari-hari generasi modern.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/4/cover", pdfUrl = "https://pub-f315a58c33e2495eb68d0cb0b6bb3b91.r2.dev/books/7c6e3cd1-db96-4423-ab60-a4242ccce286.pdf", isRecommended = true),
        Book(3, "Rantau 1 Muara", "A. Fuadi", 4.3, R.drawable.buku5, pages = "400 Halaman", size = "1.9 MB", category = "Novel Fiksi", synopsis = "Perjalanan Alif menjemput mimpi di tanah rantau Amerika Serikat, menghadapi tantangan perkuliahan dan dunia kerja baru, serta menemukan tempat muara sejati untuk pulang.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/3/cover", pdfUrl = "https://pub-f315a58c33e2495eb68d0cb0b6bb3b91.r2.dev/books/adbeb8d1-5efc-41ec-a25c-4eccb0a55c83.pdf"),
        Book(2, "Negeri 5 Menara", "A. Fuadi", 4.3, R.drawable.buku2, pages = "424 Halaman", size = "5.3 MB", category = "Novel Fiksi", synopsis = "Alif Fikri menemukan persahabatan, mimpi, dan kekuatan mantra \"Man Jadda Wajada\" selama menempuh pendidikan di Pondok Madani. Bersama lima sahabatnya, mereka berjanji di bawah menara untuk menggapai mimpi keliling dunia.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/2/cover", pdfUrl = "https://pub-f315a58c33e2495eb68d0cb0b6bb3b91.r2.dev/books/29debc87-0ce3-4291-8a29-f73d963c579b.pdf", isPopular = true),
        Book(1, "Pulang-Pergi", "Tere Liye", 4.3, R.drawable.buku1, pages = "416 Halaman", size = "25.6 MB", category = "Novel Fiksi", synopsis = "Kelanjutan hidup Bujang setelah melepaskan jabatannya sebagai Tauke Besar di Keluarga Tong. Plot utama novel digerakkan oleh ancaman perjodohan politik, pengkhianatan berdarah, dan pelarian lintas negara.", coverUrl = "https://cakrawala-cms.onrender.com/api/books/1/cover", pdfUrl = "https://cakrawala-cms.onrender.com/storage/books/sample_pulang_pergi.pdf", isPopular = true)
    )

    private val defaultArticles = listOf(
        Article(
            id = 1,
            title = "Program Literasi Digital Cakrawala Resmi Dibuka",
            date = "12 Mei 2025",
            imageRes = R.drawable.artikel1,
            summary = "Program baru untuk membantu anggota mengakses koleksi dan layanan digital perpustakaan secara gratis.",
            content = "Perpustakaan Cakrawala resmi membuka Program Literasi Digital untuk seluruh anggota."
        ),
        Article(
            id = 2,
            title = "Jadwal Layanan dan Peminjaman Bulan Ini",
            date = "8 Mei 2025",
            imageRes = R.drawable.artikel2,
            summary = "Simak pembaruan jam layanan dan ketentuan peminjaman koleksi fisik maupun digital.",
            content = "Mulai bulan ini, layanan Perpustakaan Cakrawala dibuka lebih panjang pada hari kerja."
        )
    )

    private val defaultBanners = listOf(
        Banner(1, "Agenda Literasi Cakrawala", "Bedah buku dan kelas membaca bersama", imageRes = R.drawable.banner1)
    )

    val allBooksState = mutableStateListOf<Book>().apply { addAll(defaultBooks) }
    val articlesState = mutableStateListOf<Article>().apply { addAll(defaultArticles) }
    val bannersState = mutableStateListOf<Banner>().apply { addAll(defaultBanners) }

    fun initFromRoom(context: android.content.Context) {
        appContext = context.applicationContext
        fetchFromApi(context.applicationContext)
        thread {
            try {
                val db = com.cakrawala.digitallibrary.data.local.CakrawalaDatabase.getDatabase(context)
                runBlocking {
                    val localBooks = db.bookDao().getAllBooks()
                    if (localBooks.isNotEmpty()) {
                        val books = localBooks.map { it.toBook() }
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            allBooksState.clear()
                            allBooksState.addAll(books)
                            Log.d("ROOM_SYNC", "DummyData loaded ${books.size} books from Room SSOT")
                        }
                    }
                    val localArticles = db.articleDao().getAllArticles()
                    if (localArticles.isNotEmpty()) {
                        val articles = localArticles.map { it.toArticle() }
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            articlesState.clear()
                            articlesState.addAll(articles)
                        }
                    }
                    val localBanners = db.bannerDao().getAllBanners()
                    if (localBanners.isNotEmpty()) {
                        val banners = localBanners.map { it.toBanner() }
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            bannersState.clear()
                            bannersState.addAll(banners)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("ROOM_SYNC", "initFromRoom: ${e.message}")
            }
        }
    }

    val recommendedBooks: List<Book> get() {
        val unique = allBooksState.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
        val rec = unique.filter { it.isRecommended }.toMutableList()
        if (rec.size < 5) {
            val others = unique.filter { !it.isRecommended }
            for (b in others) {
                if (rec.size >= 5) break
                if (rec.none { it.id == b.id || it.title.trim().equals(b.title.trim(), ignoreCase = true) }) {
                    rec.add(b)
                }
            }
        }
        return rec.take(5)
    }
    val popularBooks: List<Book> get() {
        val unique = allBooksState.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
        val pop = unique.filter { it.isPopular }.toMutableList()
        if (pop.size < 5) {
            val others = unique.filter { !it.isPopular }
            for (b in others) {
                if (pop.size >= 5) break
                if (pop.none { it.id == b.id || it.title.trim().equals(b.title.trim(), ignoreCase = true) }) {
                    pop.add(b)
                }
            }
        }
        return pop.take(5)
    }
    val allBooks: List<Book> get() = allBooksState.distinctBy { it.id }.distinctBy { it.title.trim().lowercase() }
    val articles: List<Article> get() = articlesState.take(5)
    val banners: List<Banner> get() = bannersState

    fun toggleWishlist(bookId: Int): Boolean {
        val index = allBooksState.indexOfFirst { it.id == bookId }
        if (index != -1) {
            val book = allBooksState[index]
            val newStatus = !book.isWishlist
            allBooksState[index] = book.copy(isWishlist = newStatus)
            Log.d("API_SYNC", "toggleWishlist: Book '${book.title}' id=$bookId -> isWishlist=$newStatus")
            return newStatus
        }
        return false
    }

    fun isBookInWishlist(bookId: Int): Boolean {
        return allBooksState.find { it.id == bookId }?.isWishlist == true
    }

    fun updateReadingProgress(bookId: Int, progress: Int) {
        val index = allBooksState.indexOfFirst { it.id == bookId }
        if (index != -1) {
            val book = allBooksState[index]
            val safePct = progress.coerceIn(0, 100)
            allBooksState[index] = book.copy(progress = safePct)
            readingPrefs?.edit()?.putInt("progress_$bookId", safePct)?.apply()
            Log.d("API_SYNC", "updateReadingProgress: Book '${book.title}' id=$bookId -> progress=$safePct%")
        }
    }

    fun removeReadingProgress(bookId: Int) {
        val index = allBooksState.indexOfFirst { it.id == bookId }
        if (index != -1) {
            val book = allBooksState[index]
            allBooksState[index] = book.copy(progress = 0)
            Log.d("API_SYNC", "removeReadingProgress: Book '${book.title}' id=$bookId reset to 0%")
        }

        readingPrefs?.edit()
            ?.remove("progress_$bookId")
            ?.remove("last_page_$bookId")
            ?.remove("total_pages_$bookId")
            ?.remove("timestamp_$bookId")
            ?.apply()
    }

    private var readingPrefs: android.content.SharedPreferences? = null

    fun initReadingHistory(context: android.content.Context) {
        if (readingPrefs == null) {
            readingPrefs = context.getSharedPreferences("cakrawala_reading_history_prefs", android.content.Context.MODE_PRIVATE)
        }
        readingPrefs?.let { p ->
            allBooksState.forEachIndexed { idx, b ->
                val savedProgress = p.getInt("progress_${b.id}", 0)
                if (savedProgress > 0) {
                    allBooksState[idx] = b.copy(progress = savedProgress)
                }
            }
        }
    }

    fun getLastReadPage(context: android.content.Context, bookId: Int): Int {
        val p = readingPrefs ?: context.getSharedPreferences("cakrawala_reading_history_prefs", android.content.Context.MODE_PRIVATE)
        return p.getInt("last_page_$bookId", 1).coerceAtLeast(1)
    }

    fun saveLastReadPage(context: android.content.Context, bookId: Int, page: Int, totalPages: Int) {
        val p = readingPrefs ?: context.getSharedPreferences("cakrawala_reading_history_prefs", android.content.Context.MODE_PRIVATE)
        val validTotal = totalPages.coerceAtLeast(1)
        val safePage = page.coerceIn(1, validTotal)
        val progressPercent = ((safePage.toFloat() / validTotal.toFloat()) * 100).toInt().coerceIn(1, 100)

        p.edit()
            .putInt("last_page_$bookId", safePage)
            .putInt("total_pages_$bookId", validTotal)
            .putInt("progress_$bookId", progressPercent)
            .putLong("timestamp_$bookId", System.currentTimeMillis())
            .apply()

        updateReadingProgress(bookId, progressPercent)

        // Kirim kemajuan bacaan ke backend jika user sedang login
        val token = currentUser?.token
        if (!token.isNullOrEmpty()) {
            kotlin.concurrent.thread {
                try {
                    val url = java.net.URL("${ServerConfig.baseUrl(context).trimEnd('/')}/api/shelf/progress")
                    val conn = url.openConnection() as java.net.HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 3000
                    conn.readTimeout = 3000
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("Authorization", "Bearer $token")
                    conn.setRequestProperty("Accept", "application/json")

                    val body = org.json.JSONObject().apply {
                        put("book_id", bookId)
                        put("last_page_read", safePage)
                        put("progress_percentage", progressPercent)
                    }
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    conn.responseCode
                    conn.disconnect()
                } catch (e: Exception) {
                    Log.w("API_SYNC", "Sync progress notice: ${e.message}")
                }
            }
        }
    }

    val bookmarksState = mutableStateListOf<PageBookmark>()
    private var prefs: android.content.SharedPreferences? = null

    fun initBookmarks(context: android.content.Context) {
        if (prefs == null) {
            prefs = context.getSharedPreferences("cakrawala_bookmarks_prefs", android.content.Context.MODE_PRIVATE)
            loadBookmarks()
        }
    }

    private fun loadBookmarks() {
        val jsonStr = prefs?.getString("saved_bookmarks_json", null) ?: return
        try {
            val array = org.json.JSONArray(jsonStr)
            val list = mutableListOf<PageBookmark>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    PageBookmark(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        bookId = obj.optInt("bookId"),
                        bookTitle = obj.optString("bookTitle", "Buku"),
                        pageNumber = obj.optInt("pageNumber", 1),
                        totalPages = obj.optInt("totalPages", 100),
                        percentage = obj.optInt("percentage", 1),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            bookmarksState.clear()
            bookmarksState.addAll(list)
            Log.d("BOOKMARK", "Loaded ${list.size} bookmarks from SharedPreferences")
        } catch (e: Exception) {
            Log.e("BOOKMARK", "Error loading bookmarks: ${e.message}", e)
        }
    }

    private fun persistBookmarks() {
        try {
            val array = org.json.JSONArray()
            for (item in bookmarksState) {
                val obj = org.json.JSONObject().apply {
                    put("id", item.id)
                    put("bookId", item.bookId)
                    put("bookTitle", item.bookTitle)
                    put("pageNumber", item.pageNumber)
                    put("totalPages", item.totalPages)
                    put("percentage", item.percentage)
                    put("timestamp", item.timestamp)
                }
                array.put(obj)
            }
            prefs?.edit()?.putString("saved_bookmarks_json", array.toString())?.apply()
            Log.d("BOOKMARK", "Persisted ${bookmarksState.size} bookmarks to SharedPreferences")
        } catch (e: Exception) {
            Log.e("BOOKMARK", "Error saving bookmarks: ${e.message}", e)
        }
    }

    fun toggleBookmark(bookId: Int, bookTitle: String, pageNumber: Int, totalPages: Int): Boolean {
        val existingIndex = bookmarksState.indexOfFirst { it.bookId == bookId && it.pageNumber == pageNumber }
        return if (existingIndex != -1) {
            bookmarksState.removeAt(existingIndex)
            persistBookmarks()
            Log.d("BOOKMARK", "toggleBookmark: Halaman $pageNumber buku '$bookTitle' dihapus dari bookmark")
            false // Dihapus
        } else {
            val pct = ((pageNumber.toFloat() / totalPages.coerceAtLeast(1).toFloat()) * 100).toInt().coerceIn(1, 100)
            bookmarksState.add(
                0,
                PageBookmark(
                    bookId = bookId,
                    bookTitle = bookTitle,
                    pageNumber = pageNumber,
                    totalPages = totalPages,
                    percentage = pct
                )
            )
            persistBookmarks()
            Log.d("BOOKMARK", "toggleBookmark: Halaman $pageNumber buku '$bookTitle' ditambahkan ke bookmark")
            true // Ditambahkan
        }
    }

    fun isPageBookmarked(bookId: Int, pageNumber: Int): Boolean {
        return bookmarksState.any { it.bookId == bookId && it.pageNumber == pageNumber }
    }

    fun getBookmarksForBook(bookId: Int): List<PageBookmark> {
        return if (bookId <= 0) {
            bookmarksState
        } else {
            bookmarksState.filter { it.bookId == bookId }
        }
    }

    fun removeBookmark(bookmarkId: String) {
        bookmarksState.removeAll { it.id == bookmarkId }
        persistBookmarks()
    }

    var currentUser by androidx.compose.runtime.mutableStateOf<UserSession?>(null)
    val DEFAULT_PRODUCTION_URL: String = BuildConfig.BASE_URL.trimEnd('/')
    var currentBaseUrl by androidx.compose.runtime.mutableStateOf(DEFAULT_PRODUCTION_URL)

    fun getCustomBaseUrl(context: android.content.Context): String? {
        return ServerConfig.customBaseUrl(context)
    }

    fun setCustomBaseUrl(context: android.content.Context, url: String?) {
        currentBaseUrl = ServerConfig.setCustomBaseUrl(context, url).trimEnd('/')
        fetchFromApi(context)
    }

    fun initAuth(context: android.content.Context) {
        currentBaseUrl = ServerConfig.baseUrl(context).trimEnd('/')

        val authPrefs = context.getSharedPreferences("cakrawala_auth_prefs", android.content.Context.MODE_PRIVATE)
        val token = authPrefs.getString("auth_token", null)
        val email = authPrefs.getString("auth_email", null)
        val name = authPrefs.getString("auth_name", null)
        val id = authPrefs.getInt("auth_id", -1)
        val role = authPrefs.getString("auth_role", "member") ?: "member"
        val avatar = authPrefs.getString("auth_avatar", null)

        if (token?.startsWith("demo_") == true) {
            authPrefs.edit()
                .remove("auth_token")
                .remove("auth_email")
                .remove("auth_name")
                .remove("auth_id")
                .remove("auth_role")
                .remove("auth_avatar")
                .apply()
            currentUser = null
            return
        }

        if (!token.isNullOrEmpty() && !email.isNullOrEmpty() && id != -1) {
            currentUser = UserSession(
                id = id,
                name = name ?: "User",
                email = email,
                token = token,
                role = role,
                avatar = avatar
            )
            Log.d("AUTH", "Restored user session: $name ($email)")
        }
    }

    private fun saveAuthSession(context: android.content.Context, session: UserSession) {
        if (session.token.startsWith("demo_")) {
            return
        }

        val authPrefs = context.getSharedPreferences("cakrawala_auth_prefs", android.content.Context.MODE_PRIVATE)
        authPrefs.edit()
            .putString("auth_token", session.token)
            .putString("auth_email", session.email)
            .putString("auth_name", session.name)
            .putInt("auth_id", session.id)
            .putString("auth_role", session.role)
            .putString("auth_avatar", session.avatar)
            .apply()
        currentUser = session
    }

    private fun parseFirebaseAuthException(exception: Exception?, isLogin: Boolean = true): String {
        if (exception == null) return "Terjadi kendala autentikasi. Silakan coba lagi."
        Log.w("AuthFlow", "Firebase Auth error [${exception.javaClass.simpleName}]: ${exception.message}")
        return when (exception) {
            is FirebaseAuthInvalidUserException -> {
                "Akun dengan email ini belum terdaftar atau telah dinonaktifkan."
            }
            is FirebaseAuthInvalidCredentialsException -> {
                if (isLogin) {
                    "Email atau password salah. Periksa kembali atau daftar jika belum memiliki akun."
                } else {
                    "Format email tidak valid atau kredensial autentikasi salah."
                }
            }
            is FirebaseAuthUserCollisionException -> {
                "Email ini sudah terdaftar. Silakan login langsung menggunakan email atau Google."
            }
            is FirebaseAuthWeakPasswordException -> {
                "Password terlalu lemah. Gunakan minimal 6 karakter."
            }
            is FirebaseNetworkException -> {
                "Gagal terhubung ke server autentikasi. Periksa koneksi internet Anda."
            }
            is FirebaseAuthRecentLoginRequiredException -> {
                "Sesi Anda telah kedaluwarsa. Silakan masuk kembali."
            }
            else -> {
                val msg = exception.localizedMessage.orEmpty()
                when {
                    msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                    msg.contains("INVALID_PASSWORD", ignoreCase = true) ||
                    msg.contains("The supplied auth credential is incorrect", ignoreCase = true) -> {
                        "Email atau password salah. Periksa kembali atau daftar jika belum memiliki akun."
                    }
                    msg.contains("EMAIL_NOT_FOUND", ignoreCase = true) ||
                    msg.contains("USER_NOT_FOUND", ignoreCase = true) -> {
                        "Akun belum terdaftar. Silakan daftar akun baru terlebih dahulu."
                    }
                    msg.contains("network error", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) -> {
                        "Gagal menghubungi server Firebase. Periksa koneksi internet Anda."
                    }
                    else -> {
                        "Autentikasi gagal. Silakan periksa kembali data Anda."
                    }
                }
            }
        }
    }

    fun loginWithEmail(
        context: android.content.Context,
        email: String,
        pass: String,
        onResult: (AuthResult) -> Unit
    ) {
        val cleanEmail = email.trim()
        val cleanPass = pass
        try {
            FirebaseAuth.getInstance().signInWithEmailAndPassword(cleanEmail, cleanPass)
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        val message = parseFirebaseAuthException(task.exception, isLogin = true)
                        onResult(AuthResult(false, message))
                        return@addOnCompleteListener
                    }

                    val firebaseUser = task.result?.user ?: FirebaseAuth.getInstance().currentUser
                    if (firebaseUser == null) {
                        onResult(AuthResult(false, "Sesi pengguna Firebase tidak ditemukan."))
                        return@addOnCompleteListener
                    }

                    firebaseUser.getIdToken(true).addOnCompleteListener { tokenTask ->
                        if (!tokenTask.isSuccessful) {
                            val message = parseFirebaseAuthException(tokenTask.exception, isLogin = true)
                            onResult(AuthResult(false, message))
                            return@addOnCompleteListener
                        }

                        val idToken = tokenTask.result?.token
                        if (idToken.isNullOrBlank()) {
                            onResult(AuthResult(false, "Token Firebase tidak dapat diperoleh."))
                        } else {
                            syncFirebaseToken(context, idToken, cleanPass) { result ->
                                onResult(result)
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            onResult(AuthResult(false, parseFirebaseAuthException(e, isLogin = true)))
        }
    }

    fun registerWithEmail(
        context: android.content.Context,
        name: String,
        email: String,
        pass: String,
        phone: String? = null,
        onResult: (AuthResult) -> Unit
    ) {
        val cleanName = name.trim().ifBlank { "Pengguna Cakrawala" }
        val cleanEmail = email.trim()
        val cleanPass = pass
        try {
            FirebaseAuth.getInstance().createUserWithEmailAndPassword(cleanEmail, cleanPass)
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        val message = parseFirebaseAuthException(task.exception, isLogin = false)
                        onResult(AuthResult(false, message))
                        return@addOnCompleteListener
                    }

                    val firebaseUser = task.result?.user ?: FirebaseAuth.getInstance().currentUser
                    if (firebaseUser == null) {
                        onResult(AuthResult(false, "Akun berhasil dibuat tetapi sesi tidak ditemukan. Silakan login."))
                        return@addOnCompleteListener
                    }

                    val profile = UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                    firebaseUser.updateProfile(profile).addOnCompleteListener { profileTask ->
                        if (!profileTask.isSuccessful) {
                            Log.w("AuthFlow", "Update display name profil gagal: ${profileTask.exception?.message}")
                        }

                        firebaseUser.getIdToken(true).addOnCompleteListener { tokenTask ->
                            if (!tokenTask.isSuccessful) {
                                val message = parseFirebaseAuthException(tokenTask.exception, isLogin = false)
                                onResult(AuthResult(false, message))
                                return@addOnCompleteListener
                            }

                            val idToken = tokenTask.result?.token
                            if (idToken.isNullOrBlank()) {
                                onResult(AuthResult(false, "Token Firebase tidak dapat diperoleh."))
                            } else {
                                syncFirebaseToken(context, idToken, cleanPass) { result ->
                                    onResult(result)
                                }
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            onResult(AuthResult(false, parseFirebaseAuthException(e, isLogin = false)))
        }
    }

    fun sendPasswordResetEmail(email: String, onResult: (Boolean, String) -> Unit) {
        val cleanEmail = email.trim()
        FirebaseAuth.getInstance().sendPasswordResetEmail(cleanEmail)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "Tautan reset password berhasil dikirim ke $cleanEmail.")
                } else {
                    val message = parseFirebaseAuthException(task.exception, isLogin = true)
                    onResult(false, message)
                }
            }
    }

    fun loginWithGoogle(
        context: android.content.Context,
        googleIdToken: String,
        onResult: (AuthResult) -> Unit
    ) {
        try {
            val credential = GoogleAuthProvider.getCredential(googleIdToken, null)
            FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        val message = parseFirebaseAuthException(task.exception, isLogin = true)
                        onResult(AuthResult(false, message))
                        return@addOnCompleteListener
                    }

                    val firebaseUser = task.result?.user ?: FirebaseAuth.getInstance().currentUser
                    if (firebaseUser == null) {
                        onResult(AuthResult(false, "Sesi Google Firebase tidak ditemukan."))
                        return@addOnCompleteListener
                    }

                    firebaseUser.getIdToken(true).addOnCompleteListener { tokenTask ->
                        if (!tokenTask.isSuccessful) {
                            val message = parseFirebaseAuthException(tokenTask.exception, isLogin = true)
                            onResult(AuthResult(false, message))
                            return@addOnCompleteListener
                        }

                        val firebaseIdToken = tokenTask.result?.token
                        if (firebaseIdToken.isNullOrBlank()) {
                            onResult(AuthResult(false, "Token Firebase tidak dapat diperoleh."))
                        } else {
                            syncFirebaseToken(context, firebaseIdToken, onResult = onResult)
                        }
                    }
                }
        } catch (e: Exception) {
            onResult(AuthResult(false, parseFirebaseAuthException(e, isLogin = true)))
        }
    }

    fun syncFirebaseToken(
        context: android.content.Context,
        firebaseIdToken: String,
        existingAccountPassword: String? = null,
        onResult: (AuthResult) -> Unit
    ) {
        thread {
            var result = AuthResult(false, "Gagal menghubungi server.")
            var sessionToSave: UserSession? = null
            try {
                val url = URL("${ServerConfig.baseUrl(context).trimEnd('/')}/api/auth/firebase-login")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 10000
                connection.readTimeout = 15000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")

                val body = JSONObject().apply {
                    put("id_token", firebaseIdToken)
                    if (!existingAccountPassword.isNullOrBlank()) {
                        put("existing_account_password", existingAccountPassword)
                    }
                }
                connection.outputStream.use { output -> output.write(body.toString().toByteArray(Charsets.UTF_8)) }

                val statusCode = connection.responseCode
                val responseBody = (if (statusCode in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = try { JSONObject(responseBody) } catch (_: Exception) { JSONObject() }
                connection.disconnect()

                if (statusCode in 200..299) {
                    val token = json.optString("token")
                    val user = json.optJSONObject("user")
                    if (token.isNotBlank() && user != null) {
                        val session = UserSession(
                            id = user.optInt("id", -1),
                            name = user.optString("name", "Pengguna Cakrawala"),
                            email = user.optString("email", ""),
                            token = token,
                            role = user.optString("role", "member"),
                            avatar = user.optString("avatar").takeIf(String::isNotBlank)
                        )
                        if (session.id > 0 && session.email.isNotBlank()) {
                            sessionToSave = session
                            result = AuthResult(true, "Login berhasil. Halo, ${session.name}.")
                        } else {
                            result = AuthResult(false, "Server mengembalikan profil pengguna yang tidak lengkap.")
                        }
                    } else {
                        result = AuthResult(false, "Server tidak mengembalikan token sesi yang valid.")
                    }
                } else if (statusCode == 403 && json.optString("code") == "email_verification_required") {
                    val firebaseUser = FirebaseAuth.getInstance().currentUser
                    if (firebaseUser != null && !firebaseUser.isEmailVerified) {
                        firebaseUser.sendEmailVerification().addOnCompleteListener { verificationTask ->
                            val message = if (verificationTask.isSuccessful) {
                                "Kami mengirim tautan verifikasi ke email Anda. Verifikasi email, lalu masuk kembali."
                            } else {
                                "Verifikasi email Anda melalui Firebase, lalu coba masuk kembali."
                            }
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onResult(AuthResult(false, message))
                            }
                        }
                        return@thread
                    }
                    result = AuthResult(false, json.optString("message", "Verifikasi email Anda, lalu coba masuk kembali."))
                } else if (statusCode == 409 && json.optString("code") == "account_link_conflict") {
                    result = AuthResult(false, json.optString("message", "Email ini sudah tertaut ke akun lain. Hubungi administrator."))
                } else if (statusCode == 409 && json.optString("code") == "account_link_required") {
                    result = AuthResult(false, "Server login belum diperbarui. Perbarui backend CMS agar email terverifikasi dapat masuk tanpa password akun lama.")
                } else {
                    result = AuthResult(false, json.optString("message", "Autentikasi server gagal."))
                }
            } catch (exception: Exception) {
                Log.w("AuthFlow", "Gagal mengirim Firebase ID Token ke server: ${exception.javaClass.simpleName}")
                result = AuthResult(false, "Tidak dapat terhubung ke server. Periksa koneksi internet lalu coba lagi.")
            }

            android.os.Handler(android.os.Looper.getMainLooper()).post {
                sessionToSave?.let { session ->
                    saveAuthSession(context, session)
                    currentBaseUrl = ServerConfig.baseUrl(context).trimEnd('/')
                }
                onResult(result)
            }
        }
    }

    fun logout(context: android.content.Context) {
        val token = currentUser?.token
        FirebaseAuth.getInstance().signOut()
        thread {
            try {
                runBlocking {
                    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (exception: Exception) {
                Log.w("AUTH", "Could not clear Google credential state: ${exception.message}")
            }
            if (token != null && token.isNotEmpty()) {
                try {
                    val url = URL("${ServerConfig.baseUrl(context).trimEnd('/')}/api/auth/logout")
                    val conn = url.openConnection() as HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 3000
                    conn.readTimeout = 3000
                    conn.setRequestProperty("Authorization", "Bearer $token")
                    conn.setRequestProperty("Accept", "application/json")
                    conn.responseCode
                    conn.disconnect()
                } catch (e: Exception) {
                    Log.w("AUTH", "Notice on logout API: ${e.message}")
                }
            }
        }
        val authPrefs = context.getSharedPreferences("cakrawala_auth_prefs", android.content.Context.MODE_PRIVATE)
        authPrefs.edit().clear().apply()
        currentUser = null
    }

    fun sendReview(
        context: Context,
        rating: Int,
        reviewText: String,
        onResult: (Boolean, String) -> Unit
    ) {
        thread {
            try {
                val url = URL("${ServerConfig.baseUrl(context).trimEnd('/')}/api/reviews")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 6000
                conn.readTimeout = 8000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Accept", "application/json")
                val token = currentUser?.token
                if (token != null && token.isNotEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer $token")
                }

                val body = JSONObject().apply {
                    put("rating", rating)
                    put("review_text", reviewText)
                    put("user_name", currentUser?.name ?: "Pengguna Cakrawala")
                    put("user_email", currentUser?.email ?: "user@cakrawala.id")
                }

                conn.outputStream.use { os ->
                    os.write(body.toString().toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode
                if (code in 200..299) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        onResult(true, "Terima kasih! Ulasan Anda telah terkirim.")
                    }
                } else {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        onResult(false, "Gagal mengirim ulasan.")
                    }
                }
            } catch (e: Exception) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onResult(false, e.message ?: "Koneksi bermasalah")
                }
            }
        }
    }

    @Volatile
    private var isFetching = false

    private fun normalizeUrl(url: String, baseUrl: String): String {
        if (url.isEmpty()) return ""
        var result = url
        if (result.startsWith("/")) {
            result = "$baseUrl$result"
        } else {
            result = result
                .replace("http://localhost:8000", baseUrl)
                .replace("http://127.0.0.1:8000", baseUrl)
                .replace("http://10.0.2.2:8000", baseUrl)
                .replace("http://10.33.76.31:8000", baseUrl)
                .replace("http://10.72.2.88:8000", baseUrl)
                .replace("http://192.168.0.108:8000", baseUrl)
        }
        return result
    }

    fun fetchFromApi(context: android.content.Context? = null) {
        if (isFetching) {
            return
        }
        isFetching = true

        thread {
            try {
                val baseUrl = ServerConfig.baseUrl(context).trimEnd('/')
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    currentBaseUrl = baseUrl
                }

            Log.d("API_SYNC", "Starting fetchFromApi at $baseUrl")

            // 1. Fetch Books
            try {
                val booksUrl = URL("$baseUrl/api/books")
                val booksConn = booksUrl.openConnection() as HttpURLConnection
                booksConn.connectTimeout = 25000
                booksConn.readTimeout = 35000
                booksConn.setRequestProperty("Connection", "close")
                booksConn.setRequestProperty("Accept", "application/json")
                try {
                    if (booksConn.responseCode == 200) {
                        val response = booksConn.inputStream.bufferedReader().use { it.readText() }
                        Log.d("API_SYNC", "Books response: $response")

                        val json = JSONObject(response)
                        val jsonArray = json.optJSONArray("data")
                        if (jsonArray != null && jsonArray.length() > 0) {
                            val targetCtx = context ?: appContext
                            val localBookEntitiesById: Map<Int, BookEntity> = if (targetCtx != null) {
                                try {
                                    val database = com.cakrawala.digitallibrary.data.local.CakrawalaDatabase.getDatabase(targetCtx)
                                    runBlocking { database.bookDao().getAllBooks().associateBy { it.id } }
                                } catch (exception: Exception) {
                                    Log.w("ROOM_SYNC", "Tidak dapat membaca jumlah halaman PDF terverifikasi: ${exception.message}")
                                    emptyMap()
                                }
                            } else {
                                emptyMap()
                            }
                            val fetchedBooks = mutableListOf<Book>()
                            val drawables = listOf(R.drawable.buku1, R.drawable.buku2, R.drawable.buku3, R.drawable.buku4, R.drawable.buku5, R.drawable.buku6, R.drawable.buku7, R.drawable.buku8)
                            for (i in 0 until jsonArray.length()) {
                                val item = jsonArray.getJSONObject(i)
                                val id = item.optInt("id", i + 1)
                                val title = item.optString("title", "Buku")
                                val author = item.optString("author", "Penulis")
                                val rating = item.optDouble("rating", 4.3)
                                val serverPageLabel = item.optString("pages", "124 Halaman")
                                val size = item.optString("size", "25.6 MB")
                                val category = item.optString("category", "Fiksi")
                                val synopsis = item.optString("synopsis", "Sinopsis tidak tersedia.")
                                val isRecommended = item.optBoolean("is_recommended", false)
                                val isPopular = item.optBoolean("is_popular", false)

                                val rawCover = normalizeUrl(item.optString("cover_url", ""), baseUrl)
                                val candidatePdf = if (item.has("pdf_url") && item.optString("pdf_url").isNotEmpty()) {
                                    item.optString("pdf_url")
                                } else {
                                    item.optString("file_url", "")
                                }
                                var rawPdf = normalizeUrl(candidatePdf, baseUrl)
                                if (id == 4 && (rawPdf.isEmpty() || !rawPdf.contains(".pdf"))) {
                                    rawPdf = "$baseUrl/storage/books/filosofi_teras.pdf"
                                }

                                val existingEntity = localBookEntitiesById[id]
                                val pages = existingEntity
                                    ?.takeIf { it.isPdfPageCountVerified && it.pdfUrl == rawPdf }
                                    ?.pages
                                    ?: serverPageLabel

                                val existingBook = allBooksState.find { it.id == id }
                                val currentWishlist = existingBook?.isWishlist ?: false
                                val currentProgress = existingBook?.progress ?: 0

                                fetchedBooks.add(
                                    Book(
                                        id = id,
                                        title = title,
                                        author = author,
                                        rating = rating,
                                        imageRes = drawables[i % drawables.size],
                                        coverUrl = if (rawCover.isNotEmpty()) rawCover else null,
                                        pdfUrl = if (rawPdf.isNotEmpty()) rawPdf else null,
                                        pages = pages,
                                        size = size,
                                        category = category,
                                        synopsis = synopsis,
                                        progress = currentProgress,
                                        isWishlist = currentWishlist,
                                        isRecommended = isRecommended,
                                        isPopular = isPopular
                                    )
                                )
                            }
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                allBooksState.clear()
                                allBooksState.addAll(fetchedBooks)
                                Log.d("API_SYNC", "Updated allBooksState with ${fetchedBooks.size} books")
                            }

                            if (targetCtx != null) {
                                try {
                                    val db = com.cakrawala.digitallibrary.data.local.CakrawalaDatabase.getDatabase(targetCtx)
                                    val entities = fetchedBooks.map { b ->
                                        val existingEntity = localBookEntitiesById[b.id]
                                        val lastPage = getLastReadPage(targetCtx, b.id)
                                        com.cakrawala.digitallibrary.data.local.entity.BookEntity(
                                            id = b.id,
                                            title = b.title,
                                            author = b.author,
                                            rating = b.rating,
                                            imageRes = b.imageRes,
                                            coverUrl = b.coverUrl,
                                            pdfUrl = b.pdfUrl,
                                            pages = b.pages,
                                            size = b.size,
                                            category = b.category,
                                            synopsis = b.synopsis,
                                            progress = existingEntity?.progress ?: b.progress,
                                            isInReadingHistory = existingEntity?.isInReadingHistory ?: (b.progress > 0),
                                            isWishlist = existingEntity?.isWishlist ?: b.isWishlist,
                                            isRecommended = b.isRecommended,
                                            isPopular = b.isPopular,
                                            lastReadPage = lastPage,
                                            totalPages = existingEntity?.totalPages ?: 1,
                                            isPdfPageCountVerified = existingEntity?.let {
                                                it.isPdfPageCountVerified && it.pdfUrl == b.pdfUrl
                                            } ?: false,
                                            lastReadTimestamp = existingEntity?.lastReadTimestamp
                                                ?: if (b.progress > 0) System.currentTimeMillis() else 0L,
                                            isDownloaded = existingEntity?.isDownloaded ?: false,
                                            localPdfPath = existingEntity?.localPdfPath
                                        )
                                    }
                                    kotlinx.coroutines.runBlocking {
                                        db.bookDao().insertBooks(entities)
                                    }
                                    Log.d("ROOM_SYNC", "Saved ${entities.size} books to Room DB")
                                } catch (e: Exception) {
                                    Log.w("ROOM_SYNC", "Failed saving books to Room: ${e.message}")
                                }
                            }
                        }
                    } else {
                        Log.e("API_SYNC", "Failed to fetch books: responseCode=${booksConn.responseCode}")
                    }
                } finally {
                    booksConn.disconnect()
                }
            } catch (e: Exception) {
                Log.e("API_SYNC", "Error fetching books: ${e.message}", e)
            }

            // 2. Fetch Articles
            try {
                val articlesUrl = URL("$baseUrl/api/articles")
                val articlesConn = articlesUrl.openConnection() as HttpURLConnection
                articlesConn.connectTimeout = 25000
                articlesConn.readTimeout = 35000
                articlesConn.setRequestProperty("Connection", "close")
                articlesConn.setRequestProperty("Accept", "application/json")
                try {
                    if (articlesConn.responseCode == 200) {
                        val response = articlesConn.inputStream.bufferedReader().use { it.readText() }
                        Log.d("API_SYNC", "Articles response: $response")

                        val json = JSONObject(response)
                        val jsonArray = json.optJSONArray("data")
                        if (jsonArray != null && jsonArray.length() > 0) {
                            val fetchedArticles = mutableListOf<Article>()
                            val articleDrawables = listOf(R.drawable.artikel1, R.drawable.artikel2, R.drawable.artikel3)
                            for (i in 0 until jsonArray.length()) {
                                val item = jsonArray.getJSONObject(i)
                                val id = item.optInt("id", i + 1)
                                val title = item.optString("title", "Artikel")
                                val rawDate = item.optString("published_at", item.optString("date", "12 Mei 2025"))
                                val formattedDate = try {
                                    if (rawDate.contains("T")) {
                                        val datePart = rawDate.substringBefore("T")
                                        val parts = datePart.split("-")
                                        val months = listOf("", "Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Ags", "Sep", "Okt", "Nov", "Des")
                                        if (parts.size == 3) {
                                            val d = parts[2].toIntOrNull() ?: parts[2]
                                            val m = parts[1].toIntOrNull() ?: 0
                                            val monthName = if (m in 1..12) months[m] else parts[1]
                                            "$d $monthName ${parts[0]}"
                                        } else datePart
                                    } else rawDate
                                } catch (e: Exception) {
                                    rawDate
                                }
                                val summary = item.optString("summary", item.optString("excerpt", "Ringkasan artikel tidak tersedia."))
                                val content = item.optString("content", "Konten artikel belum tersedia.")
                                val rawImage = normalizeUrl(item.optString("image_url", item.optString("image", "")), baseUrl)

                                fetchedArticles.add(
                                    Article(
                                        id = id,
                                        title = title,
                                        date = formattedDate,
                                        imageRes = articleDrawables[i % articleDrawables.size],
                                        imageUrl = if (rawImage.isNotEmpty()) rawImage else null,
                                        summary = summary,
                                        content = content
                                    )
                                )
                            }
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                articlesState.clear()
                                articlesState.addAll(fetchedArticles)
                                Log.d("API_SYNC", "Updated articlesState with ${fetchedArticles.size} articles")
                            }
                        }
                    } else {
                        Log.e("API_SYNC", "Failed to fetch articles: responseCode=${articlesConn.responseCode}")
                    }
                } finally {
                    articlesConn.disconnect()
                }
            } catch (e: Exception) {
                Log.e("API_SYNC", "Error fetching articles: ${e.message}", e)
            }

            // 3. Fetch Banners
            try {
                val bannersUrl = URL("$baseUrl/api/banners")
                val bannersConn = bannersUrl.openConnection() as HttpURLConnection
                bannersConn.connectTimeout = 25000
                bannersConn.readTimeout = 35000
                bannersConn.setRequestProperty("Connection", "close")
                bannersConn.setRequestProperty("Accept", "application/json")
                try {
                    if (bannersConn.responseCode == 200) {
                        val response = bannersConn.inputStream.bufferedReader().use { it.readText() }
                        Log.d("API_SYNC", "Banners response: $response")

                        val json = JSONObject(response)
                        val jsonArray = json.optJSONArray("data")
                        if (jsonArray != null && jsonArray.length() > 0) {
                            val fetchedBanners = mutableListOf<Banner>()
                            for (i in 0 until jsonArray.length()) {
                                val item = jsonArray.getJSONObject(i)
                                val id = item.optInt("id", i + 1)
                                val title = item.optString("title", "Banner")
                                val subtitle = item.optString("subtitle", "")
                                val rawImage = normalizeUrl(item.optString("image_url", item.optString("image", "")), baseUrl)

                                fetchedBanners.add(
                                    Banner(
                                        id = id,
                                        title = title,
                                        subtitle = subtitle.ifEmpty { null },
                                        imageUrl = if (rawImage.isNotEmpty()) rawImage else null,
                                        imageRes = R.drawable.banner1
                                    )
                                )
                            }
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                bannersState.clear()
                                bannersState.addAll(fetchedBanners)
                                Log.d("API_SYNC", "Updated bannersState with ${fetchedBanners.size} banners")
                            }
                        }
                    } else {
                        Log.e("API_SYNC", "Failed to fetch banners: responseCode=${bannersConn.responseCode}")
                    }
                } finally {
                    bannersConn.disconnect()
                }
            } catch (e: Exception) {
                Log.e("API_SYNC", "Error fetching banners: ${e.message}", e)
            }
        } finally {
            isFetching = false
        }
    }
}
}
