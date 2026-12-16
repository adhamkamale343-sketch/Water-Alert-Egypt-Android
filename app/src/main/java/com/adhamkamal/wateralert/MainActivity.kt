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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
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
    "القاهرة", "الجيزة", "الإسكندرية", "القليوبية", "الشرقية", "الدقهلية",
    "الغربية", "المنوفية", "البحيرة", "كفر الشيخ", "دمياط",
    "بورسعيد", "الإسماعيلية", "السويس", "شمال سيناء", "جنوب سيناء",
    "الفيوم", "بني سويف", "المنيا", "أسيوط", "سوهاج", "قنا",
    "الأقصر", "أسوان", "البحر الأحمر", "الوادي الجديد", "مطروح"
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
                "water_alerts", "تنبيهات انقطاع المياه", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "تنبيهات موثوقة عن خدمات المياه في منطقتك." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

@Composable
private fun WaterAlertApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("water_alert_settings", Context.MODE_PRIVATE) }
    var locationText by remember { mutableStateOf(prefs.getString("location_text", "لم يتم تحديد الموقع") ?: "لم يتم تحديد الموقع") }
    var selectedGovernorate by remember { mutableStateOf(prefs.getString("governorate", "") ?: "") }
    var permissionMessage by remember { mutableStateOf("اختر محافظتك أو اسمح بالوصول إلى موقعك.") }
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
                permissionMessage = "تم تفعيل الموقع. الإحداثيات تقريبية."
            } else {
                permissionMessage = "تم السماح بالموقع، لكن لا يوجد تحديد حديث. اختر المحافظة يدويًا."
            }
        } else {
            permissionMessage = "لم يتم السماح بالموقع. يمكنك اختيار المحافظة يدويًا."
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan, background = Navy, surface = Panel,
            onPrimary = Navy, onBackground = White, onSurface = White
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WaterDrop, null, tint = Cyan, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("تنبيه المياه", color = White, fontWeight = FontWeight.Black, fontSize = 21.sp)
                        Text("مصر • تنبيهات خدمات المياه", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("منطقتك", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(if (selectedGovernorate.isNotBlank()) selectedGovernorate else locationText, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(permissionMessage, color = Muted, fontSize = 13.sp)
                    Box {
                        OutlinedButton(
                            onClick = { governorateMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                        ) { Text(if (selectedGovernorate.isBlank()) "اختر المحافظة" else "تغيير المحافظة") }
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
                                        permissionMessage = "تم اختيار المحافظة يدويًا."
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
                        Text("تحديد موقعي", fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("حالة المياه في منطقتك", color = White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("لا توجد بيانات مباشرة", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("المياه شغالة ولا لأ؟", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("غير معروف — لا توجد بيانات مؤكدة", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "لا توجد بيانات مؤكدة من مصدر رسمي حتى الآن. نظام تحديد الموقع لا يستطيع معرفة تدفق المياه أو تأكيد الانقطاع.",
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
                        Text("إعدادات التنبيهات", color = White, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("تنبيهات خدمات المياه", color = White)
                            Text("ستصلك التنبيهات عند ربط مصدر موثوق", color = Muted, fontSize = 11.sp)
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

                Text("مصادر المعلومات", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("نعرض فقط البلاغات التي لها مصدر واضح ووقت نشر. لا يوجد مصدر رسمي مباشر متصل بهذا الإصدار.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Text("تنبيه المياه EGYPT  •  VERSION 0.2.0", color = Muted.copy(alpha = 0.65f), fontSize = 10.sp)
            }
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
    return String.format(Locale.US, "تقريبًا %.4f، %.4f", location.latitude, location.longitude)
}
