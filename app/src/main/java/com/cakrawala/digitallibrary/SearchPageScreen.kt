package com.cakrawala.digitallibrary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchPageScreen(navController: NavController) {
    val context = LocalContext.current
    var pageQuery by remember { mutableStateOf("") }
    val totalPages = navController.previousBackStackEntry?.savedStateHandle?.get<Int>("total_pages") ?: 1

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .statusBarsPadding()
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
                    text = "Lompat ke Halaman",
                    fontSize = 18.sp,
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
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "Cari Halaman PDF",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = if (totalPages > 1) "Masukkan nomor halaman antara 1 hingga $totalPages." else "Masukkan nomor halaman yang ingin Anda buka.",
                fontSize = 14.sp,
                color = Color.Gray
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Input nomor halaman
            OutlinedTextField(
                value = pageQuery,
                onValueChange = { 
                    if (it.all { char -> char.isDigit() }) {
                        pageQuery = it
                    }
                },
                placeholder = { Text(if (totalPages > 1) "Contoh: 1 - $totalPages" else "Contoh: 18", color = Color.Gray, fontSize = 14.sp) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_pencarian),
                        contentDescription = "Search",
                        modifier = Modifier.size(20.dp),
                        tint = Color(0xFF1A43BF)
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF1A43BF),
                    unfocusedBorderColor = Color(0xFFE0E0E0),
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                singleLine = true
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { 
                    val targetPage = pageQuery.trim().toIntOrNull()
                    if (targetPage != null && targetPage > 0) {
                        if (totalPages > 1 && targetPage > totalPages) {
                            Toast.makeText(context, "Nomor halaman maksimal adalah $totalPages", Toast.LENGTH_SHORT).show()
                        } else {
                            navController.previousBackStackEntry?.savedStateHandle?.set("target_page", targetPage)
                            navController.popBackStack()
                        }
                    } else {
                        Toast.makeText(context, "Masukkan nomor halaman yang valid", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A43BF))
            ) {
                Text("Buka Halaman", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }
        }
    }
}
