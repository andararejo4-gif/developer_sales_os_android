package com.andararejo.salesos.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andararejo.salesos.data.ApiClient
import com.andararejo.salesos.data.ApiClient.Companion.optArray
import com.andararejo.salesos.data.UserSession
import com.andararejo.salesos.ui.theme.Espresso
import com.andararejo.salesos.ui.theme.Olive
import com.andararejo.salesos.ui.theme.Terracotta
import com.andararejo.salesos.ui.theme.WarmBorder
import com.andararejo.salesos.ui.theme.WarmMuted
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DailyReportTab(apiClient: ApiClient, session: UserSession) {
    val scope = rememberCoroutineScope()
    val wibZone = ZoneId.of("Asia/Jakarta")
    val today = remember { LocalDate.now(wibZone).toString() }

    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var reportJson by remember { mutableStateOf<JSONObject?>(null) }

    // Manual office activity form state
    val categories = listOf(
        "Kantor / Administrasi",
        "Dokumentasi",
        "Pembuatan Laporan",
        "Koordinasi / Meeting",
        "Lainnya"
    )
    var selectedCategory by remember { mutableStateOf(categories[0]) }
    var customOtherText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var savingManual by remember { mutableStateOf(false) }

    val isManagement = session.role in setOf("SM", "TL", "ADMIN", "DIREKSI", "IT", "SUPERADMIN", "SUPERADMIN_IT")

    fun loadReport() {
        scope.launch {
            loading = true
            errorMsg = null
            val res = apiClient.getDailyReport(isManagement, startDate, endDate)
            if (res.ok) {
                reportJson = res.json
            } else {
                errorMsg = res.error ?: "Gagal memuat laporan harian"
            }
            loading = false
        }
    }

    LaunchedEffect(startDate, endDate) { loadReport() }

    val seReports = reportJson?.optArray("seReports").orEmpty()
    val teamTotals = reportJson?.optJSONObject("teamTotals")
    val smManuals = reportJson?.optJSONObject("smSummary")?.optArray("manualActivities").orEmpty()
    val seManuals = seReports.firstOrNull()?.optJSONObject("details")?.optArray("manualActivities").orEmpty()
    val myManuals = if (isManagement) smManuals else seManuals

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
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(
                                if (isManagement) "Laporan Harian SM & Tim SE" else "Laporan Harian Saya (SE)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Espresso
                            )
                            Text("Periode: $startDate s.d. $endDate", fontSize = 11.sp, color = WarmMuted)
                        }
                        IconButton(onClick = { loadReport() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Segarkan", tint = Espresso)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Hari Ini" to 0L, "7 Hari" to 6L, "30 Hari" to 29L).forEach { (label, daysBack) ->
                            OutlinedButton(
                                onClick = {
                                    val end = LocalDate.now(wibZone)
                                    val start = end.minusDays(daysBack)
                                    startDate = start.toString()
                                    endDate = end.toString()
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(label, fontSize = 11.sp)
                            }
                        }
                    }

                    errorMsg?.let { Text(it, fontSize = 12.sp, color = Color(0xFFBE123C)) }

                    if (teamTotals != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatPill("Absen", "${teamTotals.optInt("checkedInCount")}/${teamTotals.optInt("totalSe")}", Modifier.weight(1f))
                            StatPill("GPS", "${teamTotals.optInt("totalGpsLogs")}", Modifier.weight(1f))
                            StatPill("Call", "${teamTotals.optInt("totalCalls")}", Modifier.weight(1f))
                            StatPill("Lead", "${teamTotals.optInt("totalLeadsToday")}", Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Manual office activity form
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Catatan Aktivitas Harian (Kantor / Non-Lead)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Espresso)

                    var catExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { catExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Kategori: $selectedCategory", fontSize = 12.sp, color = Espresso)
                        }
                        DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat, fontSize = 12.sp) },
                                    onClick = {
                                        selectedCategory = cat
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (selectedCategory == "Lainnya") {
                        OutlinedTextField(
                            value = customOtherText,
                            onValueChange = { customOtherText = it },
                            label = { Text("Jelaskan kegiatan lainnya...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Uraian kegiatan di kantor / administrasi") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            scope.launch {
                                savingManual = true
                                val finalCat = if (selectedCategory == "Lainnya" && customOtherText.isNotBlank()) {
                                    "Lainnya: ${customOtherText.trim()}"
                                } else selectedCategory
                                val finalNote = noteText.trim().ifBlank { customOtherText.trim() }
                                if (finalNote.isNotBlank()) {
                                    val res = apiClient.saveManualActivity(today, finalCat, finalNote)
                                    if (res.ok) {
                                        noteText = ""
                                        customOtherText = ""
                                        loadReport()
                                    } else {
                                        errorMsg = res.error
                                    }
                                }
                                savingManual = false
                            }
                        },
                        enabled = !savingManual && (noteText.isNotBlank() || (selectedCategory == "Lainnya" && customOtherText.isNotBlank())),
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (savingManual) "Menyimpan..." else "Simpan Catatan Aktivitas")
                    }

                    myManuals.forEach { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, WarmBorder, RoundedCornerShape(10.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${m.optString("activityDate")} • [${m.optString("category")}]", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Terracotta)
                                Text(m.optString("note"), fontSize = 12.sp, color = Espresso)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    apiClient.deleteManualActivity(m.optString("id"))
                                    loadReport()
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = WarmMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // SE details (with photos + coordinates + leads + manual notes)
        items(seReports) { se ->
            val details = se.optJSONObject("details")
            val logs = details?.optArray("fieldLogs").orEmpty()
            val leads = details?.optArray("leads").orEmpty()
            val seOfficeNotes = details?.optArray("manualActivities").orEmpty()

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(se.optString("seName"), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Espresso)
                    Text(
                        "GPS: ${se.optInt("gpsCount")} • Call: ${se.optInt("callCount")} • Canv: ${se.optInt("canvassingContacts")} • Lead: ${se.optInt("leadsToday")} • Booking: ${se.optInt("bookingsCount")}",
                        fontSize = 11.sp,
                        color = WarmMuted
                    )

                    if (logs.isNotEmpty()) {
                        Text("Log Lapangan, Koordinat & Foto (${logs.size}):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Espresso)
                        logs.take(10).forEach { l ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                val bmp = remember(l.optString("photoDataUrl")) { decodeDataUrlBitmap(l.optString("photoDataUrl")) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Bukti",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                Column {
                                    Text("[${l.optString("logType")}] ${l.optString("title")}", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = Espresso)
                                    if (l.has("lat") && !l.isNull("lat")) {
                                        Text("Koordinat: ${l.optDouble("lat")}, ${l.optDouble("lng")}", fontSize = 10.sp, color = Olive)
                                    }
                                }
                            }
                        }
                    }

                    if (leads.isNotEmpty()) {
                        Text("Prospek / Lead (${leads.size}):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Espresso)
                        leads.take(8).forEach { ld ->
                            Text("• ${ld.optString("fullName")} (${ld.optString("stage")}) - ${ld.optString("unitInterest")}", fontSize = 11.sp, color = Espresso)
                        }
                    }

                    if (isManagement && seOfficeNotes.isNotEmpty()) {
                        Text("Aktivitas Kantor SE (${seOfficeNotes.size}):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Espresso)
                        seOfficeNotes.forEach { m ->
                            Text("• ${m.optString("activityDate")} [${m.optString("category")}]: ${m.optString("note")}", fontSize = 11.sp, color = WarmMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.border(1.dp, WarmBorder, RoundedCornerShape(10.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 10.sp, color = WarmMuted)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Espresso)
    }
}
