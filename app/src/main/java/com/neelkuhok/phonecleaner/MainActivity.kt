package com.neelkuhok.phonecleaner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.neelkuhok.phonecleaner.data.*
import com.neelkuhok.phonecleaner.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    // Widget tap lands here: show the honest cache-guide dialog.
    private val cacheGuideFreed = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidgetIntent(intent)
        setContent {
            PhoneCleanerTheme {
                CleanerApp(
                    cacheGuideFreed = cacheGuideFreed.value,
                    onDismissCacheGuide = { cacheGuideFreed.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_CACHE_GUIDE, false) == true) {
            cacheGuideFreed.value = intent.getLongExtra(EXTRA_FREED_BYTES, 0L)
        }
    }

    companion object {
        const val EXTRA_OPEN_CACHE_GUIDE = "open_cache_guide"
        const val EXTRA_FREED_BYTES = "freed_bytes"
    }
}

enum class Tab(val bn: String, val en: String, val icon: ImageVector) {
    HOME("হোম", "Home", Icons.Filled.Home),
    APPS("সব অ্যাপ", "All Apps", Icons.Filled.Apps),
    FILES("বড় ফাইল", "Large Files", Icons.Filled.Folder),
}

@Composable
fun CleanerApp(
    cacheGuideFreed: Long? = null,
    onDismissCacheGuide: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.HOME) }
    var scanning by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var files by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var oldDownloads by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    val storage = remember { Scanner.storageInfo() }
    var usageAccess by remember { mutableStateOf(Scanner.hasUsageAccess(context)) }

    val mediaPerms = if (Build.VERSION.SDK_INT >= 33) arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
    ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    fun runScan() {
        scanning = true
        scope.launch {
            val (a, f, o) = withContext(Dispatchers.IO) {
                Triple(Scanner.scanApps(context),
                    Scanner.scanLargeFiles(context),
                    Scanner.scanOldDownloads(context))
            }
            apps = a; files = f; oldDownloads = o
            usageAccess = Scanner.hasUsageAccess(context)
            scanning = false; scanned = true
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()) { runScan() }

    fun startScan() {
        val granted = mediaPerms.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) runScan() else permLauncher.launch(mediaPerms)
    }

    if (cacheGuideFreed != null) {
        AlertDialog(
            onDismissRequest = onDismissCacheGuide,
            title = { Text("ক্যাশ পরিষ্কার হইছে ✨") },
            text = {
                Text(
                    "এই অ্যাপের নিজের ক্যাশ পরিষ্কার করে " +
                    "${formatBytes(cacheGuideFreed)} মুক্ত হইছে।\n\n" +
                    "সত্যি কথা: Android-এর নিয়মে একটা অ্যাপ অন্য অ্যাপের ক্যাশ " +
                    "নিজে delete করতে পারে না (root ছাড়া)। যেসব cleaner app " +
                    "\"সব ক্যাশ পরিষ্কার\" বলে, বেশিরভাগই ভুয়া দেখায়।\n\n" +
                    "অন্য অ্যাপের ক্যাশ পরিষ্কার করতে: Settings → Apps → অ্যাপটা " +
                    "বেছে নাও → Storage → Clear cache। বড় অ্যাপগুলো এই অ্যাপের " +
                    "\"সব অ্যাপ\" tab-এ size অনুযায়ী সাজানো আছে, ওখান থেকে " +
                    "Settings বাটনে সরাসরি যেতে পারবা।"
                )
            },
            confirmButton = {
                Button(onClick = { tab = Tab.APPS; onDismissCacheGuide() },
                    colors = ButtonDefaults.buttonColors(containerColor = TealDeep)) {
                    Text("বড় অ্যাপগুলো দেখাও")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCacheGuide) { Text("ঠিক আছে") }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(28.dp),
        )
    }

    Box(Modifier.fillMaxSize().background(PageGradient)) {
        // soft colour blobs for the premium glass feel
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Teal.copy(alpha = 0.16f), radius = size.width * 0.55f,
                center = Offset(size.width * 0.95f, size.height * 0.02f))
            drawCircle(Violet.copy(alpha = 0.14f), radius = size.width * 0.5f,
                center = Offset(size.width * 0.0f, size.height * 0.35f))
            drawCircle(Amber.copy(alpha = 0.12f), radius = size.width * 0.45f,
                center = Offset(size.width * 0.9f, size.height * 0.85f))
        }
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(containerColor = GlassWhite, tonalElevation = 0.dp) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = t.en) },
                            label = { Text(t.bn, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TealDeep,
                                selectedTextColor = TealDeep,
                                indicatorColor = Teal.copy(alpha = 0.18f),
                                unselectedIconColor = TextDim,
                                unselectedTextColor = TextDim,
                            ))
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (tab) {
                    Tab.HOME -> HomeScreen(storage, scanning, scanned, apps, files,
                        oldDownloads, usageAccess,
                        onScan = { startScan() },
                        onOpenApps = { tab = Tab.APPS },
                        onOpenFiles = { tab = Tab.FILES })
                    Tab.APPS -> AppsScreen(apps, scanned, onScan = { startScan() })
                    Tab.FILES -> FilesScreen(files, oldDownloads, scanned,
                        onScan = { startScan() }, onRescan = { runScan() })
                }
            }
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .shadow(12.dp, RoundedCornerShape(28.dp), ambientColor = Violet.copy(alpha = 0.15f),
                spotColor = Teal.copy(alpha = 0.15f))
            .clip(RoundedCornerShape(28.dp))
            .background(GlassWhite)
            .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
            .padding(20.dp),
        content = content,
    )
}

@Composable
fun StorageRing(storage: StorageInfo) {
    val animated by animateFloatAsState(storage.usedFraction,
        tween(1200), label = "ring")
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 26f
            drawArc(Color(0xFFE6ECF9), -90f, 360f, false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(HeroGradient, -90f, 360f * animated, false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(storage.usedFraction * 100).toInt()}%",
                fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = TextMain)
            Text("ব্যবহৃত • Used", color = TextDim, fontSize = 13.sp)
            Text("${formatBytes(storage.freeBytes)} খালি",
                color = TealDeep, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
fun HomeScreen(
    storage: StorageInfo, scanning: Boolean, scanned: Boolean,
    apps: List<AppEntry>, files: List<FileEntry>, oldDownloads: List<FileEntry>,
    usageAccess: Boolean, onScan: () -> Unit,
    onOpenApps: () -> Unit, onOpenFiles: () -> Unit,
) {
    val context = LocalContext.current
    val hidden = apps.count { it.isSystem || !it.isEnabled }
    val bloat = apps.count { it.looksLikeBloat }
    val reclaimable = files.sumOf { it.sizeBytes }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ফোন পরিষ্কার করো 🧹",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TealDeep)
                    Spacer(Modifier.height(4.dp))
                    Text("চলো, অপ্রয়োজনীয় জিনিসগুলো খুঁজে ফেলি!",
                        color = TextDim, fontSize = 15.sp)
                }
                // playful illustrated badge (own style, mint/sky/coral)
                Box(Modifier.size(92.dp)
                    .background(Brush.radialGradient(
                        listOf(Color(0xFFD9F6EC), Color(0xFFBDEBFF))),
                        CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("✨", fontSize = 26.sp,
                        modifier = Modifier.align(Alignment.TopEnd)
                            .padding(end = 10.dp, top = 8.dp))
                    Text("📱", fontSize = 40.sp)
                    Text("🧽", fontSize = 22.sp,
                        modifier = Modifier.align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 8.dp))
                }
            }
        }
        if (scanned) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    PastelStat(Modifier.weight(1f), "📱", "${apps.size}",
                        "মোট অ্যাপ", Color(0xFFE3F7F0))
                    PastelStat(Modifier.weight(1f), "🙈", "$hidden",
                        "লুকানো অ্যাপ", Color(0xFFEAF2FF))
                    PastelStat(Modifier.weight(1f), "🗑️",
                        formatBytes(reclaimable), "মুক্ত হতে পারে",
                        Color(0xFFFFE9E2))
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StorageRing(storage)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        StatLine("মোট • Total", formatBytes(storage.totalBytes), Violet)
                        StatLine("ব্যবহৃত • Used", formatBytes(storage.usedBytes), Rose)
                        StatLine("খালি • Free", formatBytes(storage.freeBytes), TealDeep)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onScan, enabled = !scanning,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Box(Modifier.fillMaxSize().background(HeroGradient, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center) {
                        if (scanning) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = Color.White,
                                    modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("স্ক্যান হচ্ছে… Scanning", color = Color.White,
                                    fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        } else {
                            Text(if (scanned) "আবার স্ক্যান করো • Scan Again"
                                 else "স্ক্যান শুরু করো • Start Scan",
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
        if (scanned) {
            item {
                AnimatedVisibility(true, enter = fadeIn() + slideInVertically { it / 3 }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryCard(Icons.Filled.VisibilityOff, "লুকানো অ্যাপ",
                            "Hidden / system apps", "$hidden টা পাওয়া গেছে", Violet, onOpenApps)
                        CategoryCard(Icons.Filled.DeleteSweep, "Bloatware সন্দেহ",
                            "Preinstalled, never used", "$bloat টা", Rose, onOpenApps)
                        CategoryCard(Icons.Filled.Folder, "বড় ফাইল",
                            "Large files (10 MB+)",
                            "${files.size} টা • ${formatBytes(reclaimable)}", Amber, onOpenFiles)
                        CategoryCard(Icons.Filled.Download, "পুরানো ডাউনলোড",
                            "Old downloads (90+ days)", "${oldDownloads.size} টা", Sky, onOpenFiles)
                    }
                }
            }
        }
        if (!usageAccess) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BarChart, null, tint = Amber,
                            modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("কোন অ্যাপ কবে ব্যবহার হইছে জানতে",
                                fontWeight = FontWeight.Bold, color = TextMain)
                            Text("Usage Access permission দিলে last-used দেখা যাবে",
                                color = TextDim, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Permission দাও") }
                }
            }
        }
        item {
            Text("কোনো কিছু নিজে নিজে delete হবে না। প্রতিটা delete-এর আগে তোমার confirmation লাগবে। No ads, no tracking, no fake RAM booster.",
                color = TextDim, fontSize = 13.sp)
        }
    }
}

@Composable
fun PastelStat(modifier: Modifier, emoji: String, value: String,
               label: String, bg: Color) {
    Column(modifier
        .shadow(8.dp, RoundedCornerShape(24.dp),
            ambientColor = bg, spotColor = bg)
        .clip(RoundedCornerShape(24.dp))
        .background(bg)
        .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 26.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, fontWeight = FontWeight.ExtraBold,
            color = TextMain, fontSize = 18.sp, maxLines = 1)
        Text(label, color = TextDim, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun StatLine(label: String, value: String, color: Color) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, color = TextDim, fontSize = 12.sp)
            Text(value, fontWeight = FontWeight.ExtraBold, color = TextMain, fontSize = 17.sp)
        }
    }
}

@Composable
fun CategoryCard(icon: ImageVector, bn: String, en: String, value: String,
                 color: Color, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp)
                .background(Brush.linearGradient(
                    listOf(color.copy(alpha = 0.85f), color)), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(bn, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextMain)
                Text(en, color = TextDim, fontSize = 13.sp)
            }
            Text(value, fontWeight = FontWeight.ExtraBold, color = color, fontSize = 15.sp)
            Icon(Icons.Filled.ChevronRight, null, tint = TextDim)
        }
    }
}

enum class AppFilter(val bn: String) {
    ALL("সব"), USER("আমার অ্যাপ"), SYSTEM("System"), BLOAT("Bloatware"), DISABLED("Disabled")
}

@Composable
fun AppsScreen(apps: List<AppEntry>, scanned: Boolean, onScan: () -> Unit) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { app ->
        val byFilter = when (filter) {
            AppFilter.ALL -> true
            AppFilter.USER -> !app.isSystem
            AppFilter.SYSTEM -> app.isSystem
            AppFilter.BLOAT -> app.looksLikeBloat
            AppFilter.DISABLED -> !app.isEnabled
        }
        byFilter && (query.isBlank() ||
            app.name.contains(query, true) || app.packageName.contains(query, true))
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("সব অ্যাপ 📱", style = MaterialTheme.typography.headlineLarge)
        Text("${apps.size} টা অ্যাপ পাওয়া গেছে (লুকানো সহ)", color = TextDim)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("খুঁজো… Search apps") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextDim) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = GlassWhite,
                focusedContainerColor = Color.White,
                unfocusedBorderColor = StrokeSoft,
                focusedBorderColor = Teal),
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()) {
            AppFilter.entries.forEach { f ->
                val selected = filter == f
                val bg by animateColorAsState(
                    if (selected) TealDeep else Color.White, label = "chip")
                Box(Modifier.clip(RoundedCornerShape(50)).background(bg)
                    .border(1.dp, StrokeSoft, RoundedCornerShape(50))
                    .clickable { filter = f }
                    .padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(f.bn, color = if (selected) Color.White else TextDim,
                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (!scanned) {
            EmptyState("আগে হোম থেকে স্ক্যান করো", "Scan first from Home", onScan)
        } else if (shown.isEmpty()) {
            EmptyState("এই category-তে কিছু নাই", "Nothing here", null)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)) {
                items(shown, key = { it.packageName }) { app ->
                    AppRow(app,
                        onUninstall = {
                            context.startActivity(Intent(Intent.ACTION_DELETE,
                                Uri.parse("package:${app.packageName}")))
                        },
                        onSettings = {
                            context.startActivity(Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${app.packageName}")))
                        })
                }
            }
        }
    }
}

@Composable
fun AppRow(app: AppEntry, onUninstall: () -> Unit, onSettings: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val bmp = remember(app.packageName) {
                app.icon?.let { runCatching { it.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
            }
            if (bmp != null) {
                Image(bmp, null, Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)))
            } else {
                Box(Modifier.size(48.dp).background(Teal.copy(alpha = 0.15f),
                    RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Android, null, tint = TealDeep)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.name, fontWeight = FontWeight.Bold, color = TextMain,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.packageName, color = TextDim, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Badge(if (app.isSystem) "System" else "User",
                        if (app.isSystem) Violet else TealDeep)
                    if (!app.isEnabled) Badge("Disabled", Rose)
                    if (app.looksLikeBloat) Badge("Bloatware?", Amber)
                    Badge(formatBytes(app.apkSizeBytes), Sky)
                }
                val last = app.lastUsedMs
                Text(
                    when {
                        last == null -> "Last used: permission নাই"
                        last == 0L -> "Last used: কখনো না / Never"
                        else -> "Last used: " + SimpleDateFormat("d MMM yyyy",
                            Locale.ENGLISH).format(Date(last))
                    },
                    color = TextDim, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!app.isSystem) {
                Button(onClick = onUninstall, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Rose)) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text("Uninstall")
                }
            }
            OutlinedButton(onClick = onSettings, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.Settings, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (app.isSystem) "Settings / Disable" else "Settings")
            }
        }
        if (app.isSystem) {
            Text("System app uninstall করা যায় না। Settings থেকে Disable করলে জায়গা ও ব্যাটারি বাঁচবে।",
                color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
fun Badge(text: String, color: Color) {
    Box(Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
        .padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FilesScreen(files: List<FileEntry>, oldDownloads: List<FileEntry>,
                scanned: Boolean, onScan: () -> Unit, onRescan: () -> Unit) {
    val context = LocalContext.current
    var showOld by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Uri>() }
    val shown = if (showOld) oldDownloads else files

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selected.clear(); onRescan()
        }
    }

    fun deleteSelected() {
        if (selected.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // System consent dialog; user confirms there.
            val pending = MediaStore.createDeleteRequest(
                context.contentResolver, selected.toList())
            deleteLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
        } else {
            selected.forEach { runCatching { context.contentResolver.delete(it, null, null) } }
            selected.clear(); onRescan()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("বড় ফাইল 🗂️", style = MaterialTheme.typography.headlineLarge)
        Text("Select করে delete করো, confirmation আসবে", color = TextDim)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "বড় ফাইল (10 MB+)", true to "পুরানো ডাউনলোড").forEach { (old, label) ->
                val sel = showOld == old
                Box(Modifier.clip(RoundedCornerShape(50))
                    .background(if (sel) Violet else Color.White)
                    .border(1.dp, StrokeSoft, RoundedCornerShape(50))
                    .clickable { showOld = old; selected.clear() }
                    .padding(horizontal = 16.dp, vertical = 9.dp)) {
                    Text(label, color = if (sel) Color.White else TextDim,
                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (!scanned) {
            EmptyState("আগে হোম থেকে স্ক্যান করো", "Scan first from Home", onScan)
        } else if (shown.isEmpty()) {
            EmptyState("কিছু পাওয়া যায় নাই", "Nothing found", null)
        } else {
            LazyColumn(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)) {
                items(shown, key = { it.uri.toString() }) { file ->
                    val isSel = file.uri in selected
                    GlassCard(Modifier.fillMaxWidth().clickable {
                        if (isSel) selected.remove(file.uri) else selected.add(file.uri)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isSel, onCheckedChange = {
                                if (it) selected.add(file.uri) else selected.remove(file.uri)
                            }, colors = CheckboxDefaults.colors(checkedColor = TealDeep))
                            Box(Modifier.size(46.dp)
                                .background(Amber.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center) {
                                Icon(fileIcon(file.mimeType), null, tint = Amber)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(file.name, fontWeight = FontWeight.SemiBold,
                                    color = TextMain, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text("${file.relativePath ?: ""} • " +
                                    SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
                                        .format(Date(file.modifiedMs)),
                                    color = TextDim, fontSize = 12.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(formatBytes(file.sizeBytes),
                                fontWeight = FontWeight.ExtraBold, color = Rose)
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) {
                val total = shown.filter { it.uri in selected }.sumOf { it.sizeBytes }
                Button(onClick = { deleteSelected() },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Rose)) {
                    Icon(Icons.Filled.Delete, null)
                    Spacer(Modifier.width(8.dp))
                    Text("${selected.size} টা delete করো • ${formatBytes(total)}",
                        fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

fun fileIcon(mime: String?): ImageVector = when {
    mime?.startsWith("video") == true -> Icons.Filled.Movie
    mime?.startsWith("image") == true -> Icons.Filled.Image
    mime?.startsWith("audio") == true -> Icons.Filled.MusicNote
    mime?.contains("pdf") == true -> Icons.Filled.PictureAsPdf
    mime?.contains("zip") == true || mime?.contains("compressed") == true ->
        Icons.Filled.Archive
    else -> Icons.Filled.InsertDriveFile
}

@Composable
fun EmptyState(bn: String, en: String, onScan: (() -> Unit)?) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Search, null, tint = Teal, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(10.dp))
            Text(bn, fontWeight = FontWeight.Bold, color = TextMain, fontSize = 17.sp)
            Text(en, color = TextDim, fontSize = 13.sp)
            if (onScan != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onScan, shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealDeep)) {
                    Text("স্ক্যান করো • Scan")
                }
            }
        }
    }
}
