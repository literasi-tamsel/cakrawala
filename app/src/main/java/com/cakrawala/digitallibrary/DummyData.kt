package com.cakrawala.digitallibrary

// Data models
data class Book(
    val id: Int,
    val title: String,
    val author: String,
    val rating: Double,
    val imageRes: Int,
    val pages: String = "124 Halaman",
    val size: String = "25.6 MB",
    val category: String = "Fiksi",
    val synopsis: String = "Sinopsis buku ini belum tersedia. Jelajahi keindahan cerita melalui lembaran visual yang mendalam.",
    val progress: Int = 0, // Persentase sudah dibaca (0-100)
    var isWishlist: Boolean = false // Status apakah masuk wishlist atau tidak
)

data class Article(
    val id: Int,
    val title: String,
    val date: String,
    val imageRes: Int,
    val summary: String = "Ringkasan artikel tidak tersedia.",
    val content: String = "Konten artikel belum tersedia."
)

object DummyData {
    val recommendedBooks = listOf(
        Book(1, "Filosofi Teras", "Henry Manampiring", 4.3, R.drawable.buku3, category = "Fiksi"),
        Book(2, "Madilog", "Tan Malaka", 4.3, R.drawable.buku4, category = "Sastra"),
        Book(3, "Pukat", "Tere Liye", 4.3, R.drawable.buku5, category = "Fiksi")
    )

    val popularBooks = listOf(
        Book(4, "Negeri 5 Menara", "A. Fuadi", 4.5, R.drawable.buku1, category = "Sastra", progress = 15), // Diberi progres untuk simulasi tab "Baca"
        Book(5, "Rantau 1 Muara", "A. Fuadi", 4.8, R.drawable.buku2, category = "Fiksi", isWishlist = true), // Dimasukkan wishlist
        Book(6, "Filosofi Teras", "Henry Manampiring", 4.6, R.drawable.buku3, category = "Fiksi")
    )

    val allBooks = recommendedBooks + popularBooks

    val articles = listOf(
        Article(
            id = 1, 
            title = "Program Literasi Digital Cakrawala Resmi Dibuka", 
            date = "12 Mei 2025", 
            imageRes = R.drawable.artikel1, 
            summary = "Program baru untuk membantu anggota mengakses koleksi dan layanan digital.",
            content = "Perpustakaan Cakrawala resmi membuka Program Literasi Digital untuk seluruh anggota. Program ini menghadirkan kelas pencarian informasi, pengenalan koleksi elektronik, dan pendampingan penggunaan layanan perpustakaan digital. Kegiatan berlangsung setiap akhir pekan dan dapat diikuti tanpa biaya tambahan oleh anggota aktif."
        ),
        Article(
            id = 2, 
            title = "Jadwal Layanan dan Peminjaman Bulan Ini", 
            date = "8 Mei 2025", 
            imageRes = R.drawable.buku4, 
            summary = "Simak pembaruan jam layanan dan ketentuan peminjaman koleksi.",
            content = "Untuk bulan ini, layanan perpustakaan mengalami sedikit penyesuaian jam operasional terkait pemeliharaan sistem. Simak jadwal selengkapnya agar kunjungan dan peminjaman Anda tidak terhambat."
        ),
        Article(
            id = 3, 
            title = "Koleksi Baru Pilihan Pustakawan", 
            date = "3 Mei 2025", 
            imageRes = R.drawable.buku2, 
            summary = "Beragam judul pilihan kini tersedia dan dapat langsung ditambahkan ke rak.",
            content = "Tim pustakawan kami telah menyeleksi beberapa karya terbaik minggu ini. Mulai dari novel fiksi hingga jurnal sains terbaru, mari perbarui bacaan Anda dengan koleksi unggulan bulan ini."
        ),
        Article(
            id = 4, 
            title = "Bedah Buku Bersama Komunitas Cakrawala", 
            date = "28 April 2025", 
            imageRes = R.drawable.buku3, 
            summary = "Bergabung dalam diskusi buku dan berbagi pengalaman membaca bersama.",
            content = "Pecinta buku merapat! Kami mengadakan sesi bedah buku akhir bulan ini. Bawalah buku favorit Anda dan bergabunglah bersama komunitas Cakrawala dalam sesi berbagi yang inspiratif."
        )
    )
}