package com.adhamkamal.wateralert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

private val Navy = Color(0xFF071522)
private val Panel = Color(0xFF102638)
private val Cyan = Color(0xFF36D9F5)
private val Muted = Color(0xFF9BB2C2)
private val White = Color(0xFFF2FAFF)

private val governorates = listOf(
    "Cairo", "Giza", "Alexandria", "Qalyubia", "Sharqia", "Dakahlia",
    "Gharbia", "Monufia", "Beheira", "Kafr El Sheikh", "Damietta",
    "Port Said", "Ismailia", "Suez", "North Sinai", "South Sinai",
    "Fayoum", "Beni Suef", "Minya", "Assiut", "Sohag", "Qena",
    "Luxor", "Aswan", "Red Sea", "New Valley", "Matrouh"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        setContent { WaterAlertApp() }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "water_alerts", "Water outage alerts", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Updates about verified local water service notices." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

@Composable
private fun WaterAlertApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("water_alert_settings", Context.MODE_PRIVATE) }
    var locationText by remember { mutableStateOf(prefs.getString("location_text", "Location not selected") ?: "Location not selected") }
    var selectedGovernorate by remember { mutableStateOf(prefs.getString("governorate", "") ?: "") }
    var permissionMessage by remember { mutableStateOf("Choose your governorate or allow location access.") }
    var notificationsEnabled by remember { mutableStateOf(prefs.getBoolean("notifications_enabled", true)) }
    var governorateMenuExpanded by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allowed = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (allowed) {
            val fix = getApproxLocation(context)
            if (fix != null) {
                locationText = fix
                prefs.edit().putString("location_text", fix).apply()
                permissionMessage = "Location access is enabled. Coordinates are approximate."
            } else {
                permissionMessage = "Permission granted, but no recent location fix is available. Select your governorate manually."
            }
        } else {
            permissionMessage = "Location permission was not granted. Manual area selection is still available."
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan, background = Navy, surface = Panel,
            onPrimary = Navy, onBackground = White, onSurface = White
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WaterDrop, null, tint = Cyan, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("WATER ALERT", color = White, fontWeight = FontWeight.Black, fontSize = 21.sp)
                        Text("EGYPT  •  LOCAL SERVICE UPDATES", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("YOUR AREA", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(if (selectedGovernorate.isNotBlank()) selectedGovernorate else locationText, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(permissionMessage, color = Muted, fontSize = 13.sp)
                    Box {
                        OutlinedButton(
                            onClick = { governorateMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                        ) { Text(if (selectedGovernorate.isBlank()) "SELECT GOVERNORATE" else "CHANGE GOVERNORATE") }
                        DropdownMenu(
                            expanded = governorateMenuExpanded,
                            onDismissRequest = { governorateMenuExpanded = false },
                            modifier = Modifier.heightIn(max = 360.dp).background(Panel)
                        ) {
                            governorates.forEach { governorate ->
                                DropdownMenuItem(
                                    text = { Text(governorate, color = White) },
                                    onClick = {
                                        selectedGovernorate = governorate
                                        locationText = governorate
                                        prefs.edit().putString("governorate", governorate).putString("location_text", governorate).apply()
                                        permissionMessage = "Area selected manually. Choose a more specific district when available."
                                        governorateMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val permissions = mutableListOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                            if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                            permissionLauncher.launch(permissions.toTypedArray())
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)
                    ) {
                        Icon(Icons.Default.LocationOn, null)
                        Spacer(Modifier.width(8.dp))
                        Text("USE MY LOCATION", fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("LOCAL WATER STATUS", color = White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("NO LIVE DATA", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("No verified outage updates are connected yet.", color = White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Your selected area helps organize future alerts. GPS cannot detect water flow or confirm an outage.",
                        color = Muted, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, null, tint = Cyan)
                        Spacer(Modifier.width(8.dp))
                        Text("ALERT PREFERENCES", color = White, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Water service notifications", color = White)
                            Text("For verified notices when a source is connected", color = Muted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = {
                                notificationsEnabled = it
                                prefs.edit().putBoolean("notifications_enabled", it).apply()
                            }
                        )
                    }
                }

                Text("SOURCE TRANSPARENCY", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Only notices with a traceable source and publication time should appear here. No official live incident feed is connected in this version.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Text("WATER ALERT EGYPT  •  VERSION 0.2.0", color = Muted.copy(alpha = 0.65f), fontSize = 10.sp)
            }
        }
    }
}

@Suppress("MissingPermission")
private fun getApproxLocation(context: Context): String? {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = manager.getProviders(true)
    val location = providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time } ?: return null
    return String.format(Locale.US, "Approx. %.4f, %.4f", location.latitude, location.longitude)
}
