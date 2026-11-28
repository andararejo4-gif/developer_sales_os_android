package com.andararejo.salesos.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.andararejo.salesos.data.ApiClient
import com.andararejo.salesos.data.ApiClient.Companion.optArray
import com.andararejo.salesos.service.GpsTrackingService
import com.andararejo.salesos.ui.theme.Espresso
import com.andararejo.salesos.ui.theme.Olive
import com.andararejo.salesos.ui.theme.Terracotta
import com.andararejo.salesos.ui.theme.WarmBorder
import com.andararejo.salesos.ui.theme.WarmMuted
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

@Composable
fun FieldOpsTab(apiClient: ApiClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var logs by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var bgTracking by remember { mutableStateOf(GpsTrackingService.isRunning) }
    var capturedPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }

    fun refreshLogs() {
        scope.launch {
            val res = apiClient.getFieldLogs()
            if (res.ok) logs = res.json.optArray("logs")
        }
    }

    LaunchedEffect(Unit) { refreshLogs() }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingPhotoFile != null && pendingPhotoFile!!.exists()) {
            capturedPhotoBase64 = compressFileToDataUrl(pendingPhotoFile!!)
            statusMsg = "Foto bukti lapangan siap dikirim bersama koordinat GPS."
        }
    }

    fun sendWithCurrentLocation(logType: String, title: String) {
        val fineOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fineOk) {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.CAMERA
                )
            )
            statusMsg = "Izinkan akses lokasi & kamera terlebih dahulu."
            return
        }
        busy = true
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                scope.launch {
                    val lat = loc?.latitude
                    val lng = loc?.longitude
                    val label = if (lat != null && lng != null) {
                        "Koordinat ${String.format("%.5f, %.5f", lat, lng)}"
                    } else {
                        "Lokasi perangkat"
                    }
                    val res = apiClient.postFieldLog(logType, title, label, lat, lng, capturedPhotoBase64)
                    statusMsg = if (res.ok) {
                        capturedPhotoBase64 = null
                        refreshLogs()
                        "$logType berhasil dicatat ke database."
                    } else {
                        "Gagal: ${res.error}"
                    }
                    busy = false
                }
            }
            .addOnFailureListener {
                busy = false
                statusMsg = "Gagal membaca GPS: ${it.message}"
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Absensi, Kamera Bukti & GPS Lapangan", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Espresso)
                    statusMsg?.let { Text(it, fontSize = 12.sp, color = Olive, fontWeight = FontWeight.SemiBold) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { sendWithCurrentLocation("CHECK_IN", "Absen Masuk Lapangan (Android)") },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Espresso),
                            modifier = Modifier.weight(1f)
                        ) { Text("Check-In", fontSize = 12.sp) }

                        Button(
                            onClick = { sendWithCurrentLocation("CHECK_OUT", "Absen Pulang (Android)") },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = WarmMuted),
                            modifier = Modifier.weight(1f)
                        ) { Text("Check-Out", fontSize = 12.sp) }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (!camOk) {
                                    permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION))
                                    return@OutlinedButton
                                }
                                val file = File(context.cacheDir, "field_${System.currentTimeMillis()}.jpg")
                                pendingPhotoFile = file
                                val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (capturedPhotoBase64 != null) "Foto Siap" else "Ambil Foto", fontSize = 12.sp)
                        }

                        Button(
                            onClick = { sendWithCurrentLocation("GPS", "Rekam Titik GPS & Canvassing (Android)") },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kirim GPS", fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val fineOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (!fineOk) {
                                val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
                                permLauncher.launch(perms.toTypedArray())
                                return@OutlinedButton
                            }
                            if (!bgTracking) {
                                val i = Intent(context, GpsTrackingService::class.java)
                                ContextCompat.startForegroundService(context, i)
                                GpsTrackingService.isRunning = true
                                bgTracking = true
                                statusMsg = "Background GPS Tracking aktif (kirim tiap 60 detik)."
                            } else {
                                val i = Intent(context, GpsTrackingService::class.java).apply { action = GpsTrackingService.ACTION_STOP }
                                context.startService(i)
                                GpsTrackingService.isRunning = false
                                bgTracking = false
                                statusMsg = "Background GPS Tracking dihentikan."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (bgTracking) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bgTracking) "Hentikan Background GPS Service" else "Mulai Background GPS Tracking", fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Text("Riwayat Log Lapangan (${logs.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Espresso)
        }

        items(logs.take(30)) { item ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(12.dp))
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val photoUrl = item.optString("photo_data_url")
                    val bmp = remember(photoUrl) { decodeDataUrlBitmap(photoUrl) }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Bukti Foto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("[${item.optString("log_type")}] ${item.optString("title")}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Espresso)
                        Text(item.optString("location_label"), fontSize = 11.sp, color = WarmMuted)
                        if (item.has("lat") && !item.isNull("lat")) {
                            Text("Koordinat: ${item.optDouble("lat")}, ${item.optDouble("lng")}", fontSize = 10.sp, color = Olive)
                        }
                        Text(item.optString("created_at").take(19).replace("T", " "), fontSize = 10.sp, color = WarmMuted)
                    }
                }
            }
        }
    }
}

private fun compressFileToDataUrl(file: File): String? {
    return try {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val maxW = 900
        val scaled = if (raw.width > maxW) {
            val h = (raw.height * maxW) / raw.width
            Bitmap.createScaledBitmap(raw, maxW, h, true)
        } else raw
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$b64"
    } catch (_: Exception) {
        null
    }
}

fun decodeDataUrlBitmap(dataUrl: String?): Bitmap? {
    if (dataUrl.isNullOrBlank() || !dataUrl.contains("base64,")) return null
    return try {
        val b64 = dataUrl.substringAfter("base64,")
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
