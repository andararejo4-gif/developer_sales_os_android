package com.andararejo.salesos.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

@Composable
fun DashboardTab(apiClient: ApiClient, session: UserSession) {
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf<JSONObject?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(session.projectId) {
        scope.launch {
            val res = apiClient.getDashboardSummary(session.projectId)
            if (res.ok) summary = res.json else errorMsg = res.error
        }
    }

    val kpis = summary?.optJSONObject("kpis")
    val sePerf = summary?.optArray("seTeamPerformance").orEmpty()
    val slaLeads = summary?.optArray("liveSlaLeads").orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Espresso),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Role: ${session.role}", fontSize = 11.sp, color = Color(0xFFFCD34D), fontWeight = FontWeight.Bold)
                    Text("Halo, ${session.name}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("Tenant: ${session.tenantId} • Proyek: ${session.projectId}", fontSize = 11.sp, color = Color(0xFFD6CFC7))
                }
            }
        }

        errorMsg?.let { item { Text(it, color = Color(0xFFBE123C), fontSize = 12.sp) } }

        if (kpis != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiBox("Total Lead", "${kpis.optInt("totalLeads")}", Modifier.weight(1f))
                    KpiBox("Unit Tersedia", "${kpis.optInt("availableUnits")}", Modifier.weight(1f))
                    KpiBox("Booking/Akad", "${kpis.optInt("bookedUnits")}", Modifier.weight(1f))
                }
            }
        }

        if (sePerf.isNotEmpty() && session.role != "SE") {
            item { Text("Kinerja Tim SE", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Espresso) }
            items(sePerf) { se ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(se.optString("nama"), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Espresso)
                        Text("Lead: ${se.optInt("leadBulanIni")} • Kunjungan: ${se.optInt("kunjunganBulanIni")} • Skor: ${se.optInt("scorecardPoin")}", fontSize = 11.sp, color = WarmMuted)
                    }
                }
            }
        }

        if (slaLeads.isNotEmpty()) {
            item { Text("Lead Terbaru & Status SLA", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Espresso) }
            items(slaLeads.take(8)) { l ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${l.optString("namaLead")} (${l.optString("tahap")})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Espresso)
                        Text("SE: ${l.optString("seNama")} • SLA: ${l.optString("statusSla")}", fontSize = 11.sp, color = WarmMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun PipelineTab(apiClient: ApiClient) {
    val scope = rememberCoroutineScope()
    var leads by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var fullName by remember { mutableStateOf("") }
    var phoneWa by remember { mutableStateOf("") }
    var unitInterest by remember { mutableStateOf("Nagoya A.01") }
    var msg by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            val res = apiClient.getPipelineLeads()
            if (res.ok) leads = res.json.optArray("leads")
        }
    }

    LaunchedEffect(Unit) { load() }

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
                    Text("Tambah Lead Baru", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Espresso)
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Nama Calon Pembeli") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phoneWa, onValueChange = { phoneWa = it }, label = { Text("No WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = unitInterest, onValueChange = { unitInterest = it }, label = { Text("Unit Minat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    msg?.let { Text(it, fontSize = 11.sp, color = Olive) }
                    Button(
                        onClick = {
                            scope.launch {
                                val res = apiClient.createPipelineLead(fullName, phoneWa, unitInterest, "Android App")
                                if (res.ok) {
                                    fullName = ""
                                    phoneWa = ""
                                    msg = "Lead berhasil disimpan ke DB."
                                    load()
                                } else {
                                    msg = res.error
                                }
                            }
                        },
                        enabled = fullName.isNotBlank() && phoneWa.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Simpan Lead") }
                }
            }
        }

        items(leads) { ld ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${ld.optString("full_name")} • ${ld.optString("stage")}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Espresso)
                    Text("${ld.optString("unit_interest")} • ${ld.optString("phone_wa")} • BANT ${ld.optInt("bant_total")}", fontSize = 11.sp, color = WarmMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CONTACTED", "APPOINTMENT", "VISITED", "BOOKING").forEach { st ->
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        apiClient.updateLeadStage(ld.optString("id"), st)
                                        load()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) { Text(st, fontSize = 9.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManagementOpsTab(apiClient: ApiClient, session: UserSession) {
    val scope = rememberCoroutineScope()
    var activeSection by remember { mutableStateOf("units") }
    var units by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var users by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var banks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var kprApps by remember { mutableStateOf<List<JSONObject>>(emptyList()) }

    LaunchedEffect(activeSection) {
        scope.launch {
            when (activeSection) {
                "units" -> apiClient.getUnits().let { if (it.ok) units = it.json.optArray("units") }
                "users" -> apiClient.getOrgUsers().let { if (it.ok) users = it.json.optArray("users") }
                "banks" -> apiClient.getCompanyBankAccounts().let { if (it.ok) banks = it.json.optArray("accounts") }
                "kpr" -> apiClient.getKprApplications().let { if (it.ok) kprApps = it.json.optArray("applications") }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("units" to "Unit", "kpr" to "KPR", "banks" to "Rekening", "users" to "User").forEach { (key, label) ->
                val selected = activeSection == key
                Button(
                    onClick = { activeSection = key },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) Espresso else Color.White,
                        contentColor = if (selected) Color.White else Espresso
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) { Text(label, fontSize = 11.sp) }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (activeSection) {
                "units" -> items(units) { u ->
                    SimpleOpsCard("${u.optString("unit_code")} (${u.optString("cluster")})", "Status: ${u.optString("status")} • Cash: Rp ${u.optLong("price_cash")}")
                }
                "users" -> items(users) { u ->
                    SimpleOpsCard("${u.optString("name")} (${u.optString("role")})", "${u.optString("email")} • Aktif: ${u.optBoolean("isActive")}")
                }
                "banks" -> items(banks) { b ->
                    SimpleOpsCard("${b.optString("bank_name")} - ${b.optString("account_number")}", "a.n. ${b.optString("account_holder")}")
                }
                "kpr" -> items(kprApps) { k ->
                    SimpleOpsCard("${k.optString("applicant_name")} (${k.optString("unit_code")})", "${k.optString("target_bank")} • Status: ${k.optString("status")}")
                }
            }
        }
    }
}

@Composable
private fun SimpleOpsCard(title: String, subtitle: String) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth().border(1.dp, WarmBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Espresso)
            Text(subtitle, fontSize = 11.sp, color = WarmMuted)
        }
    }
}

@Composable
private fun KpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = modifier.border(1.dp, WarmBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, fontSize = 10.sp, color = WarmMuted)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Espresso)
        }
    }
}
