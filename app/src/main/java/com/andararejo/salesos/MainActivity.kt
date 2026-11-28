package com.andararejo.salesos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.andararejo.salesos.data.ApiClient
import com.andararejo.salesos.data.SessionManager
import com.andararejo.salesos.data.UserSession
import com.andararejo.salesos.ui.screens.*
import com.andararejo.salesos.ui.theme.DeveloperSalesOSTheme
import com.andararejo.salesos.ui.theme.Espresso
import com.andararejo.salesos.ui.theme.Sandstone
import com.andararejo.salesos.ui.theme.Terracotta
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sessionManager = SessionManager(applicationContext)
        val apiClient = ApiClient(sessionManager)

        setContent {
            DeveloperSalesOSTheme {
                var session by remember { mutableStateOf(sessionManager.getSession()) }
                if (session == null) {
                    LoginScreen(
                        apiClient = apiClient,
                        sessionManager = sessionManager,
                        onLoggedIn = { session = it }
                    )
                } else {
                    MainAppShell(
                        session = session!!,
                        apiClient = apiClient,
                        onLogout = { session = null }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppShell(
    session: UserSession,
    apiClient: ApiClient,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }

    val tabs = remember(session.role) {
        buildList {
            add("dashboard" to "Beranda")
            if (session.role in setOf("SE", "SM", "TL")) {
                add("field" to "GPS/Foto")
            }
            add("pipeline" to "Pipeline")
            if (session.role != "DIGITAL_MARKETING") {
                add("report" to "Laporan")
            }
            if (session.role in setOf("SM", "ADMIN", "DIREKSI", "IT", "SUPERADMIN", "SUPERADMIN_IT")) {
                add("ops" to "Kelola")
            }
        }
    }

    val safeIndex = selectedTab.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val currentKey = tabs[safeIndex].first

    Scaffold(
        containerColor = Sandstone,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Espresso, titleContentColor = Color.White),
                title = {
                    Column {
                        Text("Developer Sales OS", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text("${session.name} (${session.role})", fontSize = 11.sp, color = Color(0xFFD6CFC7))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            apiClient.logout()
                            onLogout()
                        }
                    }) {
                        Icon(Icons.Default.Logout, contentDescription = "Keluar", tint = Color.White)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                tabs.forEachIndexed { idx, (key, label) ->
                    val icon = when (key) {
                        "dashboard" -> Icons.Default.Dashboard
                        "field" -> Icons.Default.MyLocation
                        "pipeline" -> Icons.Default.People
                        "report" -> Icons.Default.Assessment
                        else -> Icons.Default.Settings
                    }
                    NavigationBarItem(
                        selected = safeIndex == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Terracotta, selectedTextColor = Terracotta)
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (currentKey) {
                "dashboard" -> DashboardTab(apiClient, session)
                "field" -> FieldOpsTab(apiClient)
                "pipeline" -> PipelineTab(apiClient)
                "report" -> DailyReportTab(apiClient, session)
                "ops" -> ManagementOpsTab(apiClient, session)
            }
        }
    }
}
