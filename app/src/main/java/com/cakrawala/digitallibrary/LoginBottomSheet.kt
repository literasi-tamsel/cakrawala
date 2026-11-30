package com.cakrawala.digitallibrary

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.NoCredentialException
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginBottomSheet(
    onDismiss: () -> Unit,
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val googleWebClientId = context.getString(R.string.default_web_client_id)

    // authMode: "CHOICE" -> Pilihan login, "EMAIL_FORM" -> Login atau daftar dengan email.
    // Menggunakan rememberSaveable agar state form tidak hilang/reset saat keyboard IME muncul atau rotasi layar.
    var authMode by rememberSaveable { mutableStateOf("CHOICE") }
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }

    var termsAccepted by rememberSaveable { mutableStateOf(true) }
    var isRememberMe by rememberSaveable { mutableStateOf(true) }

    // Form states sederhana: hanya Email & Password disimpan aman di state bundle
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showServerConfigDialog by remember { mutableStateOf(false) }
    var serverUrlInput by remember { mutableStateOf(DummyData.currentBaseUrl) }

    fun handleAuthResult(result: AuthResult) {
        isLoading = false
        if (result.success) {
            android.util.Log.d("AuthFlow", "Autentikasi berhasil: ${result.message}")
            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            onLoginSuccess()
        } else {
            android.util.Log.w("AuthFlow", "Autentikasi gagal: ${result.message}")
            errorMessage = result.message
        }
    }

    fun submitGoogleCredential(idToken: String) {
        isLoading = true
        errorMessage = null
        // Log panjang token saja tanpa mencetak token itu sendiri demi keamanan
        android.util.Log.d("AuthFlow", "Mengirimkan Google ID Token ke backend (panjang: ${idToken.length})")
        DummyData.loginWithGoogle(context, idToken, ::handleAuthResult)
    }

    val startGoogleSignIn: () -> Unit = {
        if (!termsAccepted) {
            Toast.makeText(context, "Harap setujui Syarat & Ketentuan terlebih dahulu", Toast.LENGTH_SHORT).show()
        } else if (googleWebClientId.isBlank()) {
            errorMessage = "Google Sign-In belum dikonfigurasi untuk project Firebase ini."
        } else {
            errorMessage = null
            coroutineScope.launch {
                isLoading = true
                android.util.Log.d(
                    "AuthFlow",
                    "Memulai Google Sign-In: package=${context.packageName}, clientIdSuffix=${googleWebClientId.takeLast(12)}"
                )
                try {
                    val activity = context.findActivity()
                        ?: throw IllegalStateException("Halaman login tidak tersedia untuk memulai Google Sign-In.")
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(googleWebClientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()
                    val credentialResponse = CredentialManager.create(context).getCredential(activity, request)
                    android.util.Log.d("AuthFlow", "Google Sign-In mengembalikan respons kredensial.")
                    val credential = credentialResponse.credential as? CustomCredential
                        ?: throw IllegalStateException("Google tidak mengembalikan kredensial yang didukung.")

                    if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        throw IllegalStateException("Jenis kredensial Google tidak dikenali.")
                    }

                    val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    android.util.Log.d("AuthFlow", "Berhasil mengekstrak ID Token Google.")
                    submitGoogleCredential(googleCredential.idToken)
                } catch (exception: GetCredentialCancellationException) {
                    android.util.Log.w("AuthFlow", "Google Sign-In dibatalkan pengguna.")
                    isLoading = false
                    errorMessage = null
                } catch (exception: GoogleIdTokenParsingException) {
                    android.util.Log.e("AuthFlow", "Gagal mem-parsing token Google", exception)
                    isLoading = false
                    errorMessage = "Respons akun Google tidak valid. Coba pilih akun lagi."
                } catch (exception: GetCredentialCustomException) {
                    android.util.Log.e("AuthFlow", "GetCredentialCustomException: type=${exception.type}, msg=${exception.message}")
                    isLoading = false
                    if (exception.type.contains("28444") || exception.message?.contains("28444") == true) {
                        errorMessage = "Konfigurasi OAuth belum cocok dengan sertifikat aplikasi (Error 28444). Pastikan menggunakan signature aplikasi yang terdaftar di Firebase Console."
                    } else {
                        errorMessage = "Layanan Google Sign-In mengembalikan error (${exception.type}). Silakan coba beberapa saat lagi."
                    }
                } catch (exception: NoCredentialException) {
                    android.util.Log.w("AuthFlow", "Tidak ada kredensial Google di perangkat ini.", exception)
                    isLoading = false
                    errorMessage = "Akun Google tidak ditemukan di perangkat ini."
                } catch (exception: Exception) {
                    android.util.Log.e("AuthFlow", "Google Sign-In gagal: ${exception.javaClass.simpleName}", exception)
                    isLoading = false
                    errorMessage = exception.localizedMessage ?: "Google Sign-In gagal. Coba lagi."
                }
            }
        }
    }

    val sheetBgColor = Color.White
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBgColor,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = Color(0xFFE2E8F0)
            )
        },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (authMode) {
                // ==========================================
                // 1. TAMPILAN PILIHAN AWAL (SESUAI DESAIN ACUAN)
                // ==========================================
                "CHOICE" -> {
                    Text(
                        text = "Masuk atau daftar untuk melanjutkan",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )

                    HorizontalDivider(
                        color = Color(0xFFE2E8F0),
                        thickness = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp)
                    )

                    // Checkbox Persetujuan Syarat & Ketentuan
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { termsAccepted = !termsAccepted }
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = termsAccepted,
                            onCheckedChange = { termsAccepted = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFF0B1E5B),
                                uncheckedColor = Color(0xFF94A3B8),
                                checkmarkColor = Color.White
                            ),
                            modifier = Modifier.size(24.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = buildAnnotatedString {
                                withStyle(style = SpanStyle(color = Color(0xFF334155), fontSize = 13.sp)) {
                                    append("Dengan mendaftar , saya bersedia menyetujui ")
                                }
                                withStyle(style = SpanStyle(color = Color(0xFF0B1E5B), fontSize = 13.sp, fontWeight = FontWeight.Bold)) {
                                    append("Syarat")
                                }
                                withStyle(style = SpanStyle(color = Color(0xFF334155), fontSize = 13.sp)) {
                                    append(" & ")
                                }
                                withStyle(style = SpanStyle(color = Color(0xFF0B1E5B), fontSize = 13.sp, fontWeight = FontWeight.Bold)) {
                                    append("Ketentuan")
                                }
                                withStyle(style = SpanStyle(color = Color(0xFF334155), fontSize = 13.sp)) {
                                    append(" serta ")
                                }
                                withStyle(style = SpanStyle(color = Color(0xFF0B1E5B), fontSize = 13.sp, fontWeight = FontWeight.Bold)) {
                                    append("Kebijakan Privasi")
                                }
                            },
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Credential Manager menampilkan pemilih akun Google bawaan Android.
                    Button(
                        onClick = startGoogleSignIn,
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B1E5B))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_google),
                                    contentDescription = "Google",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Lanjutkan dengan Google",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    errorMessage?.let { message ->
                        Text(
                            text = message,
                            color = Color(0xFFB91C1C),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Tombol 2: Lanjutkan dengan Email -> Masuk / Daftar Email Sederhana
                    OutlinedButton(
                        onClick = {
                            if (!termsAccepted) {
                                Toast.makeText(context, "Harap setujui Syarat & Ketentuan terlebih dahulu", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            errorMessage = null
                            isRegisterMode = false
                            authMode = "EMAIL_FORM"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF1E293B)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0F172A)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_mail),
                                contentDescription = "Email",
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Lanjutkan dengan Email",
                                color = Color(0xFF0F172A),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Batalkan
                    Text(
                        text = "Batalkan",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        modifier = Modifier
                            .clickable { onDismiss() }
                            .padding(8.dp)
                    )

                    // Jika ingin menyembunyikan teks server sepenuhnya, kita bisa menghapus blok berikut
                    // atau cukup pastikan ALLOW_CUSTOM_SERVER = false di build.gradle.kts (release mode).
                    // Saat ini kita akan sembunyikan secara permanen dari UI sesuai permintaan Anda.
                    /*
                    if (BuildConfig.ALLOW_CUSTOM_SERVER) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clickable {
                                    serverUrlInput = com.cakrawala.digitallibrary.data.remote.api.ServerConfig
                                        .baseUrl(context)
                                        .trimEnd('/')
                                    showServerConfigDialog = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Server: ${com.cakrawala.digitallibrary.data.remote.api.ServerConfig.baseUrl(context).trimEnd('/')}",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                    */
                }

                // ==========================================
                // 3. FORM EMAIL & PASSWORD SEDERHANA
                //    (Sesuai Design System: Navy Blue #0B1E5B)
                // ==========================================
                "EMAIL_FORM" -> {
                    Text(
                        text = if (isRegisterMode) "Daftar Akun Baru" else "Login",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0B1E5B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp)
                    )

                    Text(
                        text = if (isRegisterMode) "Buat akun baru cukup dengan email dan password" else "Masuk dengan email dan password Anda",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp)
                    )

                    if (errorMessage != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                color = Color(0xFFC62828),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Field 1: Email
                    Text(
                        text = "Email",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = {
                            // Sanitasi input: cegah karakter newline tanpa mengganggu pengetikan IME
                            emailInput = it.replace("\n", "").replace("\r", "")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFEBF2FA),
                            unfocusedContainerColor = Color(0xFFEBF2FA),
                            focusedBorderColor = Color(0xFF6B8CD5),
                            unfocusedBorderColor = Color(0xFFCBD5E1),
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A)
                        ),
                        placeholder = { Text("nama@email.com", color = Color(0xFF94A3B8)) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Field 2: Password
                    Text(
                        text = "Password",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    )

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFEBF2FA),
                            unfocusedContainerColor = Color(0xFFEBF2FA),
                            focusedBorderColor = Color(0xFF6B8CD5),
                            unfocusedBorderColor = Color(0xFFCBD5E1),
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A)
                        ),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    painter = painterResource(
                                        id = if (passwordVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off
                                    ),
                                    contentDescription = "Toggle password",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!isRegisterMode) {
                        // Checkbox Ingat Saya (Hanya di mode Login)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isRememberMe = !isRememberMe },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isRememberMe,
                                onCheckedChange = { isRememberMe = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Color(0xFF0B1E5B),
                                    uncheckedColor = Color(0xFF94A3B8),
                                    checkmarkColor = Color.White
                                ),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ingat saya",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF334155)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "Lupa password?",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0B1E5B),
                                modifier = Modifier.clickable {
                                    val resetEmail = emailInput.trim()
                                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(resetEmail).matches()) {
                                        errorMessage = "Masukkan email yang valid untuk reset password."
                                    } else {
                                        isLoading = true
                                        errorMessage = null
                                        DummyData.sendPasswordResetEmail(resetEmail) { success, message ->
                                            isLoading = false
                                            if (success) {
                                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                            } else {
                                                errorMessage = message
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                    } else {
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Tombol Utama Sesuai Design System: Deep Navy Blue #0B1E5B
                    Button(
                        onClick = {
                            if (emailInput.isBlank() || passwordInput.isBlank()) {
                                errorMessage = "Email dan password wajib diisi"
                                return@Button
                            }
                            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(emailInput.trim()).matches()) {
                                errorMessage = "Format email tidak valid"
                                return@Button
                            }
                            if (passwordInput.length < 6) {
                                errorMessage = "Password minimal 6 karakter"
                                return@Button
                            }

                            isLoading = true
                            errorMessage = null

                            if (isRegisterMode) {
                                // Buat nama otomatis dari awalan email (misal: budi.santoso@gmail.com -> Budi Santoso)
                                val generatedName = emailInput.substringBefore("@")
                                    .replace(".", " ")
                                    .replace("_", " ")
                                    .split(" ")
                                    .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                                    .ifBlank { "Pengguna Cakrawala" }

                                DummyData.registerWithEmail(
                                    context = context,
                                    name = generatedName,
                                    email = emailInput.trim(),
                                    pass = passwordInput
                                ) { result ->
                                    handleAuthResult(result)
                                }
                            } else {
                                DummyData.loginWithEmail(
                                    context = context,
                                    email = emailInput.trim(),
                                    pass = passwordInput
                                ) { result ->
                                    handleAuthResult(result)
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B1E5B))
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = if (isRegisterMode) "Daftar Akun Sekarang" else "Login",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Toggle beralih antara Login dan Daftar
                    Row(
                        modifier = Modifier
                            .clickable {
                                errorMessage = null
                                isRegisterMode = !isRegisterMode
                            }
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isRegisterMode) "Sudah punya akun? " else "Belum punya akun? ",
                            fontSize = 14.sp,
                            color = Color(0xFF64748B)
                        )
                        Text(
                            text = if (isRegisterMode) "Masuk di sini" else "Daftar sekarang",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0B1E5B)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Kembali ke pilihan login",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0B1E5B),
                        modifier = Modifier
                            .clickable {
                                errorMessage = null
                                authMode = "CHOICE"
                            }
                            .padding(6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (BuildConfig.ALLOW_CUSTOM_SERVER && showServerConfigDialog) {
        AlertDialog(
            onDismissRequest = { showServerConfigDialog = false },
            title = {
                Text(
                    text = "Pengaturan Alamat Server",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Masukkan URL publik Cloudflare Tunnel (https://...trycloudflare.com) atau IP server lokal (http://192.168.x.x:8000):",
                        fontSize = 13.sp,
                        color = Color(0xFF475569),
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = { serverUrlInput = it },
                        placeholder = { Text("https://...trycloudflare.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (serverUrlInput.isNotBlank()) {
                            DummyData.setCustomBaseUrl(context, serverUrlInput)
                            Toast.makeText(context, "Server diperbarui: ${DummyData.currentBaseUrl}", Toast.LENGTH_SHORT).show()
                        }
                        showServerConfigDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B1E5B)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Simpan", color = Color.White)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            DummyData.setCustomBaseUrl(context, null)
                            serverUrlInput = DummyData.currentBaseUrl
                            Toast.makeText(context, "Server dikembalikan ke default", Toast.LENGTH_SHORT).show()
                            showServerConfigDialog = false
                        }
                    ) {
                        Text("Reset Default", color = Color(0xFFDC2626))
                    }
                    TextButton(onClick = { showServerConfigDialog = false }) {
                        Text("Batal", color = Color.Gray)
                    }
                }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}



