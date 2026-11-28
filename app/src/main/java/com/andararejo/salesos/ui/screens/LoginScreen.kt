package com.andararejo.salesos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andararejo.salesos.data.ApiClient
import com.andararejo.salesos.data.LoginResult
import com.andararejo.salesos.data.SessionManager
import com.andararejo.salesos.data.UserSession
import com.andararejo.salesos.ui.theme.Espresso
import com.andararejo.salesos.ui.theme.Sandstone
import com.andararejo.salesos.ui.theme.Terracotta
import com.andararejo.salesos.ui.theme.WarmBorder
import com.andararejo.salesos.ui.theme.WarmMuted
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    apiClient: ApiClient,
    sessionManager: SessionManager,
    onLoggedIn: (UserSession) -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf(sessionManager.getBaseUrl()) }
    var showServerBox by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var remainingAttempts by remember { mutableStateOf<Int?>(null) }
    var maxAttempts by remember { mutableStateOf(5) }
    var isLastAttempt by remember { mutableStateOf(false) }

    // MFA state
    var mfaChallengeId by remember { mutableStateOf<String?>(null) }
    var mfaEmail by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Sandstone)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.height(24.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Espresso,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("OS", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Developer Sales OS", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = Espresso)
        Text("Aplikasi Lapangan & Manajemen Properti", fontSize = 12.sp, color = WarmMuted)
        Spacer(Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, WarmBorder, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (errorMsg != null) {
                    val bgColor = if (isLastAttempt) Color(0xFFFFFBEB) else Color(0xFFFFF1F2)
                    val borderColor = if (isLastAttempt) Color(0xFFF59E0B) else Color(0xFFFDA4AF)
                    val textColor = if (isLastAttempt) Color(0xFF92400E) else Color(0xFFBE123C)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgColor, RoundedCornerShape(12.dp))
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
                        Column {
                            Text(errorMsg!!, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            remainingAttempts?.let { rem ->
                                val sub = when {
                                    isLastAttempt -> "Kesempatan terakhir! 1 percobaan tersisa sebelum dikunci 5 menit."
                                    rem == 0 -> "Akun dikunci sementara selama 5 menit."
                                    else -> "Sisa percobaan login: $rem dari $maxAttempts."
                                }
                                Text(sub, color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (mfaChallengeId == null) {
                    Text("Masuk Akun", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Espresso)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Perusahaan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Kata Sandi") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    TextButton(onClick = { showServerBox = !showServerBox }) {
                        Text(
                            if (showServerBox) "Tutup Pengaturan Server" else "Server: $serverUrl",
                            fontSize = 11.sp,
                            color = WarmMuted
                        )
                    }

                    if (showServerBox) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        serverUrl = "http://10.0.2.2:3040"
                                        sessionManager.setBaseUrl(serverUrl)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Lokal", fontSize = 11.sp) }
                                OutlinedButton(
                                    onClick = {
                                        serverUrl = "https://developerproperti.giivepro.com"
                                        sessionManager.setBaseUrl(serverUrl)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Produksi", fontSize = 11.sp) }
                            }
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = {
                                    serverUrl = it
                                    sessionManager.setBaseUrl(it)
                                },
                                label = { Text("Custom Server URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                loading = true
                                errorMsg = null
                                remainingAttempts = null
                                isLastAttempt = false
                                sessionManager.setBaseUrl(serverUrl)
                                when (val res = apiClient.login(email, password)) {
                                    is LoginResult.Success -> onLoggedIn(res.session)
                                    is LoginResult.MfaRequired -> {
                                        mfaChallengeId = res.challengeId
                                        mfaEmail = res.email
                                        otpCode = ""
                                    }
                                    is LoginResult.Failure -> {
                                        errorMsg = res.message
                                        remainingAttempts = res.remainingAttempts
                                        maxAttempts = res.maxAttempts
                                        isLastAttempt = res.isLastAttempt
                                    }
                                }
                                loading = false
                            }
                        },
                        enabled = !loading && email.isNotBlank() && password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (loading) "Memverifikasi..." else "Masuk Sekarang", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = Terracotta)
                        Text("Verifikasi 2FA TOTP", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Espresso)
                    }
                    Text("Masukkan kode 6 digit Authenticator untuk $mfaEmail", fontSize = 12.sp, color = WarmMuted)
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.take(12) },
                        label = { Text("Kode 6-Digit / Recovery Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                mfaChallengeId = null
                                errorMsg = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Kembali") }
                        Button(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    errorMsg = null
                                    when (val res = apiClient.verifyMfa(mfaChallengeId!!, otpCode)) {
                                        is LoginResult.Success -> onLoggedIn(res.session)
                                        is LoginResult.Failure -> errorMsg = res.message
                                        else -> Unit
                                    }
                                    loading = false
                                }
                            },
                            enabled = !loading && otpCode.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                            modifier = Modifier.weight(1f)
                        ) { Text(if (loading) "..." else "Verifikasi") }
                    }
                }
            }
        }
    }
}
