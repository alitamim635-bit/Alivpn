package com.personal.vpn

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val PREFS_NAME = "alivpn_prefs"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF041421)) {
                WaterVpnScreen()
            }
        }
    }
}

@Composable
fun WaterVpnScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var savedConfig by remember {
        mutableStateOf(prefs.getString(AliVpnService.EXTRA_MANUAL_CONFIG, "").orEmpty())
    }
    var draftConfig by remember { mutableStateOf(savedConfig) }
    var showConfigDialog by remember { mutableStateOf(false) }

    var savedProxy by remember {
        mutableStateOf(prefs.getString(AliVpnService.EXTRA_PROXY_ENDPOINT, "").orEmpty())
    }
    var draftProxy by remember { mutableStateOf(savedProxy) }
    var showProxyDialog by remember { mutableStateOf(false) }

    var pendingMode by remember { mutableStateOf(AliVpnService.MODE_DIRECT) }
    var activeMode by remember { mutableStateOf(AliVpnService.MODE_DIRECT) }
    var isConnected by remember { mutableStateOf(false) }
    var statusText by remember {
        mutableStateOf(
            if (savedConfig.isBlank()) "آماده اتصال (میان آب)"
            else "کانفیگ دستی آماده است"
        )
    }

    fun startVpnService(mode: String) {
        val intent = Intent(context, AliVpnService::class.java).apply {
            action = AliVpnService.ACTION_CONNECT
            putExtra(AliVpnService.EXTRA_MANUAL_CONFIG, savedConfig)
            putExtra(AliVpnService.EXTRA_PROXY_ENDPOINT, savedProxy)
            putExtra(AliVpnService.EXTRA_CONNECTION_MODE, mode)
        }
        context.startService(intent)
        activeMode = mode
        isConnected = true
        statusText = when {
            mode == AliVpnService.MODE_PROXY -> "متصل از طریق پروکسی ($savedProxy)"
            savedConfig.isNotBlank() -> "متصل با کانفیگ دستی"
            else -> "متصل — جریان امن فعال است"
        }
    }

    fun stopVpnService() {
        val intent = Intent(context, AliVpnService::class.java).apply {
            action = AliVpnService.ACTION_DISCONNECT
        }
        context.startService(intent)
        isConnected = false
        statusText = "قطع شد — آماده اتصال"
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpnService(pendingMode)
        } else {
            isConnected = false
            statusText = "مجوز VPN لغو شد"
        }
    }

    fun requestConnect(mode: String) {
        if (isConnected && activeMode == mode) {
            stopVpnService()
            return
        }
        if (mode == AliVpnService.MODE_PROXY && savedProxy.isBlank()) {
            draftProxy = savedProxy
            pendingMode = AliVpnService.MODE_PROXY
            showProxyDialog = true
            return
        }
        pendingMode = mode
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            startVpnService(mode)
        }
    }

    val waterGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF031926),
            Color(0xFF084C61),
            Color(0xFF177E89),
            Color(0xFF062A38)
        )
    )

    if (showConfigDialog) {
        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            containerColor = Color(0xFF062230),
            title = {
                Text(
                    text = "افزودن کانفیگ دستی",
                    color = Color(0xFFE0FBFC),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftConfig,
                    onValueChange = { draftConfig = it },
                    placeholder = {
                        Text(
                            text = "لینک یا JSON کانفیگ را وارد کنید...",
                            color = Color(0xFF8ECAE6)
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = draftConfig.trim()
                        savedConfig = cleaned
                        prefs.edit().putString(AliVpnService.EXTRA_MANUAL_CONFIG, cleaned).apply()
                        showConfigDialog = false
                        statusText = if (cleaned.isBlank()) {
                            "کانفیگ دستی پاک شد"
                        } else {
                            "کانفیگ دستی ذخیره شد"
                        }
                    }
                ) {
                    Text("ذخیره", color = Color(0xFF64DFDF))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) {
                    Text("لغو", color = Color(0xFFB8E1E8))
                }
            }
        )
    }

    if (showProxyDialog) {
        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            containerColor = Color(0xFF062230),
            title = {
                Text(
                    text = "تنظیم پروکسی دستی",
                    color = Color(0xFFE0FBFC),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftProxy,
                    onValueChange = { draftProxy = it },
                    placeholder = {
                        Text(
                            text = "127.0.0.1:10808 یا socks5://user:pass@ip:port",
                            color = Color(0xFF8ECAE6)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = draftProxy.trim()
                        savedProxy = cleaned
                        prefs.edit().putString(AliVpnService.EXTRA_PROXY_ENDPOINT, cleaned).apply()
                        showProxyDialog = false
                        if (cleaned.isNotBlank()) {
                            statusText = "پروکسی ذخیره شد"
                            pendingMode = AliVpnService.MODE_PROXY
                            val prepareIntent = VpnService.prepare(context)
                            if (prepareIntent != null) {
                                vpnPermissionLauncher.launch(prepareIntent)
                            } else {
                                startVpnService(AliVpnService.MODE_PROXY)
                            }
                        } else {
                            statusText = "آدرس پروکسی خالی است"
                        }
                    }
                ) {
                    Text("ذخیره و اتصال", color = Color(0xFF64DFDF))
                }
            },
            dismissButton = {
                TextButton(onClick = { showProxyDialog = false }) {
                    Text("لغو", color = Color(0xFFB8E1E8))
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(waterGradient)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF062230).copy(alpha = 0.85f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Alivpn",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE0FBFC)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isConnected) Color(0xFF64DFDF) else Color(0xFFB8E1E8)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (savedConfig.isBlank()) {
                        "کانفیگ فعلی: پیش‌فرض"
                    } else {
                        "کانفیگ: $savedConfig"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF90E0EF),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (savedProxy.isBlank()) {
                        "پروکسی: تنظیم نشده"
                    } else {
                        "پروکسی: $savedProxy"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF90E0EF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { requestConnect(AliVpnService.MODE_DIRECT) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConnected && activeMode == AliVpnService.MODE_DIRECT) {
                            Color(0xFFD64550)
                        } else {
                            Color(0xFF00B4D8)
                        },
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = if (isConnected && activeMode == AliVpnService.MODE_DIRECT) {
                            "قطع اتصال"
                        } else {
                            "اتصال VPN"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { requestConnect(AliVpnService.MODE_PROXY) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConnected && activeMode == AliVpnService.MODE_PROXY) {
                            Color(0xFFD64550)
                        } else {
                            Color(0xFF177E89)
                        },
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = if (isConnected && activeMode == AliVpnService.MODE_PROXY) {
                            "قطع اتصال پروکسی"
                        } else {
                            "اتصال از طریق پروکسی"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        draftProxy = savedProxy
                        showProxyDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "ویرایش پروکسی دستی",
                        color = Color(0xFF90E0EF),
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        draftConfig = savedConfig
                        showConfigDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "افزودن کانفیگ دستی",
                        color = Color(0xFFE0FBFC),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
