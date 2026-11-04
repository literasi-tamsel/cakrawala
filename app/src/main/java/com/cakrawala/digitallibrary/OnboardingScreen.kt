package com.cakrawala.digitallibrary

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

// Data class untuk menampung info tiap halaman onboarding
data class OnboardingPage(
    val imageRes: Int,
    val title: String,
    val description: String
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    // Siapkan daftar halaman berdasarkan desain
    val pages = listOf(
        OnboardingPage(
            imageRes = R.drawable.onboarding_selamat_datang,
            title = "Selamat Datang di\nAplikasi Cakrawala",
            description = "Tempat di mana kamu bisa\nmengoptimalkan kenyamanan\nmembaca dalam satu aplikasi"
        ),
        OnboardingPage(
            imageRes = R.drawable.onboarding_baca_tanpa_hambatan,
            title = "Baca tanpa hambatan",
            description = "Baca di mana pun dan kapan\npun dalam genggamanmu"
        )
    )

    // State untuk mengontrol Pager (Slider)
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White) // Background putih bersih
            .padding(24.dp) // Jarak dari tepi layar
    ) {
        // --- BAGIAN 1: GAMBAR & TEKS (Horizontal Pager) ---
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f) // Mengisi sisa ruang kosong di atas tombol
        ) { position ->
            val page = pages[position]
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Ilustrasi
                Image(
                    painter = painterResource(id = page.imageRes),
                    contentDescription = "Onboarding Image",
                    modifier = Modifier.fillMaxWidth().height(350.dp), // Sesuaikan tinggi gambar
                    contentScale = ContentScale.Fit
                )
                
                Spacer(modifier = Modifier.height(48.dp))
                
                // Judul
                Text(
                    text = page.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Deskripsi
                Text(
                    text = page.description,
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            }
        }

        // --- BAGIAN 2: INDIKATOR TITIK (Dots Indicator) ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(pages.size) { iteration ->
                val isSelected = pagerState.currentPage == iteration
                val color = if (isSelected) Color(0xFF123498) else Color.Transparent
                val borderColor = if (isSelected) Color.Transparent else Color.Black
                
                Box(
                    modifier = Modifier
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(color)
                        .size(10.dp)
                        // Jika tidak dipilih, kasih garis pinggir (border/outline)
                        .then(
                            if (!isSelected) Modifier.background(Color.White)
                                .border(1.dp, borderColor, CircleShape)
                            else Modifier
                        )
                )
            }
        }

        // --- BAGIAN 3: TOMBOL BAWAH ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tombol Lewati (Sebelah Kiri)
            OutlinedButton(
                onClick = {
                    // Jika klik lewati, langsung anggap selesai
                    onFinished() 
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text(
                    text = "Lewati", 
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Tombol Selanjutnya / Mulai Jelajahi (Sebelah Kanan)
            Button(
                onClick = {
                    if (pagerState.currentPage == pages.size - 1) {
                        // Jika di halaman terakhir, panggil fungsi onFinished
                        onFinished()
                    } else {
                        // Jika bukan halaman terakhir, geser ke halaman berikutnya
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1A43BF) // Warna biru sesuai logo/desain
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text(
                    text = if (pagerState.currentPage == pages.size - 1) "Mulai Jelajahi" else "Selanjutnya",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        
        // Sedikit jarak di bawah tombol
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun OnboardingScreenPreview() {
    OnboardingScreen(onFinished = {})
}