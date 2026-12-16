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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF071522)
private val Panel = Color(0xFF102638)
private val Cyan = Color(0xFF36D9F5)
private val Muted = Color(0xFF9BB2C2)
private val White = Color(0xFFF2FAFF)
private const val OFFICIAL_OUTAGES_URL = "https://www.hcww.com.eg/category/قطع-المياه/"

private val governorates = listOf(
    "القاهرة", "الجيزة", "الإسكندرية", "القليوبية", "الشرقية", "الدقهلية",
    "الغربية", "المنوفية", "البحيرة", "كفر الشيخ", "دمياط", "بورسعيد",
    "الإسماعيلية", "السويس", "شمال سيناء", "جنوب سيناء", "الفيوم",
    "بني سويف", "المنيا", "أسيوط", "سوهاج", "قنا", "الأقصر", "أسوان",
    "البحر الأحمر", "الوادي الجديد", "مطروح"
)

private data class WaterNotice(val title: String, val url: String, val date: String, val excerpt: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        setContent { WaterAlertApp() }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("water_alerts", "تنبيهات انقطاع المياه", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "تنبيهات عن إعلانات انقطاع المياه الرسمية." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

@Composable
private fun WaterAlertApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("water_alert_settings", Context.MODE_PRIVATE) }
    var locationText by remember { mutableStateOf(prefs.getString("location_text", "لم يتم تحديد الموقع") ?: "لم يتم تحديد الموقع") }
    var selectedGovernorate by remember { mutableStateOf(prefs.getString("governorate", "") ?: "") }
    var district by remember { mutableStateOf(prefs.getString("district", "") ?: "") }
    var permissionMessage by remember { mutableStateOf("اختر المحافظة واكتب المنطقة أو الحي لنتحقق من الإعلانات المطابقة.") }
    var notificationsEnabled by remember { mutableStateOf(prefs.getBoolean("notifications_enabled", true)) }
    var governorateMenuExpanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var statusTitle by remember { mutableStateOf("لم يتم التحقق بعد") }
    var statusDetail by remember { mutableStateOf("اضغط تحديث الحالة للبحث في إعلانات الشركة القابضة الرسمية.") }
    var matchedNotice by remember { mutableStateOf<WaterNotice?>(null) }
    var lastChecked by remember { mutableStateOf("") }
    var statusIsWarning by remember { mutableStateOf(true) }

    fun refreshStatus() {
        val area = district.trim()
        val governorate = selectedGovernorate.trim()
        if (governorate.isBlank()) {
            statusTitle = "حدد المحافظة أولاً"
            statusDetail = "اختر محافظتك حتى نبحث في الإعلانات الرسمية."
            return
        }
        if (area.isBlank()) {
            statusTitle = "اكتب اسم المنطقة أو الحي"
            statusDetail = "المحافظة وحدها لا تكفي لمطابقة إعلان انقطاع على مستوى الشوارع والأحياء."
            return
        }
        scope.launch {
            isLoading = true
            statusTitle = "جاري التحقق من الإعلانات الرسمية…"
            statusDetail = "نبحث في أحدث إعلانات قطع المياه المنشورة على موقع الشركة القابضة."
            matchedNotice = null
            val result = withContext(Dispatchers.IO) { findOfficialNotice(governorate, area) }
            lastChecked = SimpleDateFormat("dd/MM/yyyy - hh:mm a", Locale("ar", "EG")).format(Date())
            if (result == null) {
                statusTitle = "لا يوجد إعلان مطابق في النتائج الحديثة"
                statusDetail = "هذا لا يؤكد أن المياه شغالة؛ الموقع ينشر بلاغات الانقطاع فقط، وقد توجد أعطال محلية لم تُنشر بعد."
                statusIsWarning = true
            } else {
                matchedNotice = result
                statusTitle = "تم العثور على إعلان رسمي يطابق منطقتك"
                statusDetail = "راجع تفاصيل الإعلان وموعد الانقطاع. وجود الإعلان لا يعني بالضرورة أن الانقطاع قائم في هذه اللحظة."
                statusIsWarning = true
            }
            isLoading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val allowed = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true || grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (allowed) {
            val fix = getApproxLocation(context)
            if (fix != null) {
                locationText = fix
                prefs.edit().putString("location_text", fix).apply()
                permissionMessage = "تم تفعيل الموقع. استخدم اختيار المحافظة واسم الحي لمطابقة الإعلانات."
            } else permissionMessage = "تم السماح بالموقع، لكن لا يوجد تحديد حديث. اختر المحافظة يدويًا."
        } else permissionMessage = "لم يتم السماح بالموقع. يمكنك اختيار المحافظة يدويًا."
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Panel, onPrimary = Navy, onBackground = White, onSurface = White)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WaterDrop, null, tint = Cyan, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("تنبيه المياه", color = White, fontWeight = FontWeight.Black, fontSize = 21.sp)
                            Text("مصر • متابعة إعلانات انقطاع المياه", color = Muted, fontSize = 10.sp)
                        }
                    }

                    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("منطقتك", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(if (selectedGovernorate.isNotBlank()) selectedGovernorate else locationText, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(permissionMessage, color = Muted, fontSize = 13.sp)
                        Box {
                            OutlinedButton(onClick = { governorateMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)) {
                                Text(if (selectedGovernorate.isBlank()) "اختر المحافظة" else "تغيير المحافظة")
                            }
                            DropdownMenu(expanded = governorateMenuExpanded, onDismissRequest = { governorateMenuExpanded = false }, modifier = Modifier.heightIn(max = 360.dp).background(Panel)) {
                                governorates.forEach { gov ->
                                    DropdownMenuItem(text = { Text(gov, color = White) }, onClick = {
                                        selectedGovernorate = gov
                                        locationText = gov
                                        prefs.edit().putString("governorate", gov).putString("location_text", gov).apply()
                                        governorateMenuExpanded = false
                                        statusTitle = "اضغط تحديث الحالة"
                                        statusDetail = "تم تغيير المحافظة. راجع اسم المنطقة أو الحي ثم حدّث."
                                        matchedNotice = null
                                    })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = district, onValueChange = { district = it; prefs.edit().putString("district", it).apply() },
                            modifier = Modifier.fillMaxWidth(), label = { Text("المنطقة أو الحي أو الشارع") },
                            placeholder = { Text("مثال: مدينة نصر - الحي العاشر") }, singleLine = true
                        )
                        Button(onClick = {
                            val permissions = mutableListOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                            if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                            permissionLauncher.launch(permissions.toTypedArray())
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)) {
                            Icon(Icons.Default.LocationOn, null); Spacer(Modifier.width(8.dp)); Text("تحديد موقعي", fontWeight = FontWeight.Bold)
                        }
                    }

                    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("المياه شغالة ولا لأ؟", color = Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(statusTitle, color = if (statusIsWarning) Color(0xFFFFD166) else Color(0xFF64E6A5), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(statusDetail, color = White, fontSize = 13.sp, lineHeight = 20.sp)
                        matchedNotice?.let { notice ->
                            Divider(color = Muted.copy(alpha = 0.3f))
                            Text(notice.title, color = White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("تاريخ النشر: ${notice.date}", color = Muted, fontSize = 12.sp)
                            Text(notice.excerpt, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            TextButton(onClick = { runCatching { val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(notice.url)); context.startActivity(intent) } }) {
                                Text("فتح الإعلان الرسمي", color = Cyan)
                            }
                        }
                        Button(onClick = { refreshStatus() }, enabled = !isLoading, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Navy)) {
                            Text(if (isLoading) "جاري التحديث…" else "تحديث الحالة الآن", fontWeight = FontWeight.Bold)
                        }
                        if (lastChecked.isNotBlank()) Text("آخر تحقق: $lastChecked", color = Muted, fontSize = 10.sp)
                        Text("المصدر: الشركة القابضة لمياه الشرب والصرف الصحي. عدم ظهور إعلان لا يثبت أن المياه متاحة فعليًا.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }

                    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, null, tint = Cyan)
                            Spacer(Modifier.width(8.dp))
                            Text("إعدادات التنبيهات", color = White, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("تنبيهات خدمات المياه", color = White)
                                Text("التنبيهات التلقائية تحتاج خدمة إشعارات خلفية", color = Muted, fontSize = 11.sp)
                            }
                            Switch(checked = notificationsEnabled, onCheckedChange = {
                                notificationsEnabled = it
                                prefs.edit().putBoolean("notifications_enabled", it).apply()
                            })
                        }
                    }
                    Text("المصدر الرسمي", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("يعرض التطبيق الإعلانات المنشورة فقط، ولا يتصل بحساسات شبكة المياه أو بيانات تشغيل المحطات.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    Text("تنبيه المياه EGYPT • VERSION 0.4.0", color = Muted.copy(alpha = 0.65f), fontSize = 10.sp)
                }
            }
        }
    }
}

private fun findOfficialNotice(governorate: String, district: String): WaterNotice? {
    return try {
        val archive = Jsoup.connect(OFFICIAL_OUTAGES_URL).userAgent("Mozilla/5.0 (Android) WaterAlertEgypt/0.4").timeout(15000).get()
        val links = archive.select("article a[href], .entry-title a[href], h2 a[href], h3 a[href]")
            .mapNotNull { a ->
                val title = a.text().trim()
                val url = a.absUrl("href")
                if (title.isNotBlank() && url.startsWith("https://www.hcww.com.eg/") && (title.contains("قطع") || title.contains("انقطاع") || title.contains("ضعف"))) title to url else null
            }.distinctBy { it.second }.take(18)

        links.firstNotNullOfOrNull { (title, url) ->
            val doc = Jsoup.connect(url).userAgent("Mozilla/5.0 (Android) WaterAlertEgypt/0.4").timeout(12000).get()
            val body = doc.selectFirst("article, .entry-content, main")?.text().orEmpty().ifBlank { doc.body().text() }
            val normalized = normalizeArabic("$title $body")
            val govMatch = normalizeArabic(governorate).let { it.isNotBlank() && normalized.contains(it) }
            val areaMatch = normalizeArabic(district).let { it.length >= 3 && normalized.contains(it) }
            val outageWords = listOf("قطع المياه", "انقطاع المياه", "ضعف المياه", "انقطاع مياه").any { normalized.contains(normalizeArabic(it)) }
            if (govMatch && areaMatch && outageWords) {
                val date = doc.selectFirst("time")?.text()?.trim().orEmpty().ifBlank { "غير محدد بالموقع" }
                WaterNotice(title, url, date, body.take(420))
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

private fun normalizeArabic(value: String): String = value
    .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
    .replace('ى', 'ي').replace('ة', 'ه')
    .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
    .replace(Regex("\\s+"), " ").trim()

@Suppress("MissingPermission")
private fun getApproxLocation(context: Context): String? {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val location = manager.getProviders(true).mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }.maxByOrNull { it.time } ?: return null
    return String.format(Locale.US, "تقريبًا %.4f، %.4f", location.latitude, location.longitude)
}
