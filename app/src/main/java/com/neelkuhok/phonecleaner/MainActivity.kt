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
import android.widget.Toast
import android.app.RecoverableSecurityException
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
    // Widget tap lands here (after edge lighting): start the junk scan.
    // Value = bytes of own temp junk already cleared by the widget.
    private val junkScanFreed = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidgetIntent(intent)
        setContent {
            PhoneCleanerTheme {
                CleanerApp(
                    junkScanFreed = junkScanFreed.value,
                    onJunkScanStarted = { junkScanFreed.value = null },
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
        if (intent?.getBooleanExtra(EXTRA_START_JUNK_SCAN, false) == true) {
            junkScanFreed.value = intent.getLongExtra(EXTRA_FREED_BYTES, 0L)
        }
    }

    companion object {
        const val EXTRA_START_JUNK_SCAN = "start_junk_scan"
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
    junkScanFreed: Long? = null,
    onJunkScanStarted: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.HOME) }
    var scanning by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf(false) }
    var showResult by remember { mutableStateOf(false) }
    var fileMode by remember { mutableStateOf(FileMode.LARGE) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var files by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var oldDownloads by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var junk by remember { mutableStateOf(JunkResult()) }
    val storage = remember { Scanner.storageInfo() }
    var usageAccess by remember { mutableStateOf(Scanner.hasUsageAccess(context)) }

    val mediaPerms = if (Build.VERSION.SDK_INT >= 33) arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
    ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    var pendingResult by remember { mutableStateOf(false) }

    fun runScan() {
        scanning = true
        scope.launch {
            val (a, f, j) = withContext(Dispatchers.IO) {
                Triple(Scanner.scanApps(context),
                    Scanner.scanLargeFiles(context),
                    Scanner.scanJunk(context))
            }
            apps = a; files = f; junk = j; oldDownloads = j.oldDownloads
            usageAccess = Scanner.hasUsageAccess(context)
            scanning = false; scanned = true
            if (pendingResult) { showResult = true; pendingResult = false }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()) { runScan() }

    fun startScan(withResult: Boolean = false) {
        pendingResult = withResult
        val granted = mediaPerms.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) runScan() else permLauncher.launch(mediaPerms)
    }

    // Widget tap: edge lighting already played; run the junk scan now.
    LaunchedEffect(junkScanFreed) {
        if (junkScanFreed != null) {
            if (junkScanFreed > 0) {
                Toast.makeText(context,
                    "নিজের জাঙ্ক পরিষ্কার হইছে ✨ ${formatBytes(junkScanFreed)} মুক্ত, " +
                        "এবার বাকি জাঙ্ক খুঁজতেছি…",
                    Toast.LENGTH_LONG).show()
            }
            onJunkScanStarted()
            startScan(withResult = true)
        }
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
                when {
                    scanning -> ScanningScreen()
                    showResult -> ResultScreen(apps, files, junk,
                        onCleanJunk = { showResult = false; fileMode = FileMode.JUNK; tab = Tab.FILES },
                        onReviewFiles = { showResult = false; fileMode = FileMode.LARGE; tab = Tab.FILES },
                        onReviewApps = { showResult = false; tab = Tab.APPS },
                        onDone = { showResult = false; tab = Tab.HOME })
                    tab == Tab.HOME -> HomeScreen(storage, scanning, scanned, apps, files,
                        oldDownloads, junk, usageAccess,
                        onScan = { startScan(withResult = true) },
                        onOpenApps = { tab = Tab.APPS },
                        onOpenJunk = { fileMode = FileMode.JUNK; tab = Tab.FILES },
                        onOpenFiles = { fileMode = FileMode.LARGE; tab = Tab.FILES },
                        onOpenDuplicates = { fileMode = FileMode.DUPLICATE; tab = Tab.FILES },
                        onOpenOld = { fileMode = FileMode.OLD; tab = Tab.FILES })
                    tab == Tab.APPS -> AppsScreen(apps, scanned, onScan = { startScan() })
                    else -> FilesScreen(files, oldDownloads, junk, scanned, fileMode,
                        onModeChange = { fileMode = it },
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
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(152.dp)) {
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
                fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = TextMain)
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
    junk: JunkResult,
    usageAccess: Boolean, onScan: () -> Unit,
    onOpenApps: () -> Unit, onOpenJunk: () -> Unit, onOpenFiles: () -> Unit,
    onOpenDuplicates: () -> Unit, onOpenOld: () -> Unit,
) {
    val context = LocalContext.current
    val hidden = apps.count { it.isSystem || !it.isEnabled }
    val bloat = apps.count { it.looksLikeBloat }
    val reclaimable = files.sumOf { it.sizeBytes }
    val dupGroups = Scanner.findDuplicates(files)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Brand header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(HeroGradient, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Eco, null, tint = Color.White,
                        modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("CleanTom", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                        color = TextMain)
                    Text("Clean • খুঁজো • মুছো", color = TextDim, fontSize = 12.sp)
                }
                if (scanned) Badge("${apps.size} অ্যাপ", LeafDeep)
            }
        }
        // Mascot greeting + storage ring
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFEAF7E4))
                            .padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text("হেই! আমি Tom 👋\nআজ জাঙ্ক পরিষ্কার করি?",
                                fontWeight = FontWeight.Bold, color = TextMain, fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        StatLine("মোট • Total", formatBytes(storage.totalBytes), Violet)
                        StatLine("খালি • Free", formatBytes(storage.freeBytes), LeafDeep)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RobotMascot(Modifier.size(118.dp), MascotMood.HELLO)
                        StorageRing(storage)
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Smart Clean
                Button(
                    onClick = onScan, enabled = !scanning,
                    modifier = Modifier.fillMaxWidth().height(60.dp)
                        .shadow(14.dp, RoundedCornerShape(20.dp),
                            ambientColor = Leaf.copy(alpha = 0.5f),
                            spotColor = Leaf.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Box(Modifier.fillMaxSize().background(HeroGradient, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Bolt, null, tint = Color.White,
                                modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (scanned) "আবার স্মার্ট ক্লিন" else "স্মার্ট ক্লিন • Smart Clean",
                                color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
                        }
                    }
                }
            }
        }
        // 2x2 tools
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToolCard(Modifier.weight(1f), Icons.Filled.DeleteSweep, "জাঙ্ক ক্লিনার",
                        "Junk Cleaner",
                        if (scanned) "${formatBytes(junk.totalBytes)} জাঙ্ক" else "স্ক্যান করো",
                        LeafDeep, Color(0xFFE3F7E4), onOpenJunk)
                    ToolCard(Modifier.weight(1f), Icons.Filled.Apps, "অ্যাপ ম্যানেজার",
                        "App Manager", if (scanned) "${apps.size} টা অ্যাপ" else "স্ক্যান করো",
                        Violet, Color(0xFFEAF2FF), onOpenApps)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToolCard(Modifier.weight(1f), Icons.Filled.PieChart, "স্টোরেজ",
                        "Storage", "${(storage.usedFraction * 100).toInt()}% ব্যবহৃত",
                        Amber, Color(0xFFFFF1DE), onOpenFiles)
                    ToolCard(Modifier.weight(1f), Icons.Filled.ContentCopy, "ডুপ্লিকেট",
                        "Duplicate Finder",
                        if (scanned) "${dupGroups.size} গ্রুপ" else "স্ক্যান করো",
                        Rose, Color(0xFFFFE9E2), onOpenDuplicates)
                }
            }
        }
        if (scanned) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    PastelStat(Modifier.weight(1f), "🙈", "$hidden",
                        "লুকানো অ্যাপ", Color(0xFFEAF2FF))
                    PastelStat(Modifier.weight(1f), "🗑️", "$bloat",
                        "Bloatware?", Color(0xFFFFE9E2))
                    PastelStat(Modifier.weight(1f), "⬇️", "${oldDownloads.size}",
                        "পুরানো ডাউনলোড", Color(0xFFE3F7E4))
                }
            }
            item {
                AnimatedVisibility(true, enter = fadeIn() + slideInVertically { it / 3 }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryCard(Icons.Filled.VisibilityOff, "লুকানো অ্যাপ",
                            "Hidden / system apps", "$hidden টা", Violet, onOpenApps)
                        CategoryCard(Icons.Filled.Download, "পুরানো ডাউনলোড",
                            "Old downloads (90+ days)", "${oldDownloads.size} টা", Sky, onOpenOld)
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
            Text("জাঙ্ক মানে temp/খালি ফাইল, পুরানো ডাউনলোড ও APK, ডুপ্লিকেট — যেগুলো সত্যি পাওয়া যায়। অন্য অ্যাপের private cache Android root ছাড়া delete করতে দেয় না, তাই ওটা পরিষ্কারের ভুয়া দাবি নাই। কোনো কিছু নিজে নিজে delete হবে না, প্রতিটা delete-এর আগে তোমার confirmation লাগবে। No ads, no tracking, no fake RAM booster / CPU cooler.",
                color = TextDim, fontSize = 13.sp)
        }
    }
}

@Composable
fun ToolCard(modifier: Modifier, icon: ImageVector, bn: String, en: String,
             value: String, color: Color, bg: Color, onClick: () -> Unit) {
    Column(modifier
        .shadow(10.dp, RoundedCornerShape(26.dp), ambientColor = bg, spotColor = bg)
        .clip(RoundedCornerShape(26.dp))
        .background(GlassWhite)
        .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
        .clickable { onClick() }
        .padding(18.dp)) {
        Box(Modifier.size(52.dp).background(bg, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(bn, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = TextMain)
        Text(en, color = TextDim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, fontWeight = FontWeight.Bold, color = color, fontSize = 14.sp)
    }
}

@Composable
fun ScanningScreen() {
    val steps = listOf(
        "অ্যাপ খুঁজতেছি (লুকানো সহ)" to Icons.Filled.Apps,
        "Temp / খালি ফাইল খুঁজতেছি" to Icons.Filled.DeleteSweep,
        "পুরানো ডাউনলোড ও APK দেখতেছি" to Icons.Filled.Download,
        "ডুপ্লিকেট ও বড় ফাইল মিলাচ্ছি" to Icons.Filled.ContentCopy,
    )
    Column(Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Leaf, strokeWidth = 6.dp,
                modifier = Modifier.size(240.dp))
            RobotMascot(Modifier.size(190.dp), MascotMood.SCAN)
        }
        Spacer(Modifier.height(20.dp))
        Text("স্ক্যান হচ্ছে…", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = TextMain)
        Text("জাঙ্ক ফাইল খুঁজতেছি, একটু অপেক্ষা করো", color = TextDim)
        Spacer(Modifier.height(24.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            steps.forEach { (label, icon) ->
                Row(Modifier.padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = LeafDeep, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(label, color = TextMain, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    CircularProgressIndicator(color = Leaf, strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun ResultScreen(apps: List<AppEntry>, files: List<FileEntry>,
                 junk: JunkResult,
                 onCleanJunk: () -> Unit,
                 onReviewFiles: () -> Unit, onReviewApps: () -> Unit,
                 onDone: () -> Unit) {
    val hidden = apps.count { it.isSystem || !it.isEnabled }
    val bloat = apps.count { it.looksLikeBloat }
    val reclaimable = files.sumOf { it.sizeBytes }
    LazyColumn(Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        item { RobotMascot(Modifier.size(190.dp), MascotMood.DONE) }
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(52.dp).background(HeroGradient, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, null, tint = Color.White,
                        modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("জাঙ্ক পাওয়া গেছে! 🧹", fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold, color = TextMain)
                Text(formatBytes(junk.totalBytes), fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold, color = LeafDeep)
                Text("জাঙ্ক পরিষ্কার করলে মুক্ত হতে পারে — delete-এর আগে নিজে দেখে নাও",
                    color = TextDim, fontSize = 13.sp)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                ResultLine("Temp / খালি ফাইল",
                    "${junk.tempFiles.size} টা • ${formatBytes(junk.tempFiles.sumOf { it.sizeBytes })}")
                ResultLine("পুরানো APK (Downloads)",
                    "${junk.oldInstallers.size} টা • ${formatBytes(junk.oldInstallers.sumOf { it.sizeBytes })}")
                ResultLine("পুরানো ডাউনলোড (90+ দিন)",
                    "${junk.oldDownloads.size} টা • ${formatBytes(junk.oldDownloads.sumOf { it.sizeBytes })}")
                ResultLine("ডুপ্লিকেট বাড়তি কপি",
                    "${junk.duplicateExtras.size} টা • ${formatBytes(junk.duplicateExtras.sumOf { it.sizeBytes })}")
                ResultLine("বড় ফাইল (10 MB+, আলাদা দেখো)",
                    "${files.size} টা • ${formatBytes(reclaimable)}")
                ResultLine("লুকানো / system অ্যাপ", "$hidden টা • Bloatware? $bloat টা")
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onCleanJunk,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp)) {
                    Box(Modifier.fillMaxSize().background(HeroGradient, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center) {
                        Text("🧹 জাঙ্ক পরিষ্কার করো", color = Color.White,
                            fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                }
                OutlinedButton(onClick = onReviewFiles,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp)) {
                    Text("বড় ফাইলগুলো দেখি", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onReviewApps,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp)) {
                    Text("অ্যাপগুলো দেখি", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                    Text("পরে করবো", color = TextDim)
                }
            }
        }
    }
}

@Composable
fun ResultLine(label: String, value: String) {
    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.CheckCircle, null, tint = Leaf, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = TextMain, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.ExtraBold, color = TextMain)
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
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DELETE,
                                    Uri.parse("package:${app.packageName}")))
                            }.onFailure {
                                Toast.makeText(context,
                                    "Uninstall খোলা গেল না, Settings থেকে চেষ্টা করো",
                                    Toast.LENGTH_LONG).show()
                            }
                        },
                        onSettings = {
                            runCatching {
                                context.startActivity(Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${app.packageName}")))
                            }.onFailure {
                                Toast.makeText(context,
                                    "Settings খোলা গেল না",
                                    Toast.LENGTH_LONG).show()
                            }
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

enum class FileMode(val bn: String) {
    JUNK("জাঙ্ক"), LARGE("বড় ফাইল (10 MB+)"), OLD("পুরানো ডাউনলোড"), DUPLICATE("ডুপ্লিকেট")
}

@Composable
fun FilesScreen(files: List<FileEntry>, oldDownloads: List<FileEntry>,
                junk: JunkResult,
                scanned: Boolean, mode: FileMode, onModeChange: (FileMode) -> Unit,
                onScan: () -> Unit, onRescan: () -> Unit) {
    val context = LocalContext.current
    val selected = remember { mutableStateListOf<Uri>() }
    val duplicates = remember(files) {
        Scanner.findDuplicates(files).flatMap { group ->
            // keep the first copy, offer the rest for deletion
            group.drop(1)
        }
    }
    val shown = when (mode) {
        FileMode.JUNK -> junk.all
        FileMode.LARGE -> files
        FileMode.OLD -> oldDownloads
        FileMode.DUPLICATE -> duplicates
    }

    // Junk mode: safe junk (temp/empty + old APK) pre-selected;
    // old downloads & duplicates stay for the user to tick.
    LaunchedEffect(mode, junk) {
        if (mode == FileMode.JUNK) {
            selected.clear()
            selected.addAll(junk.safe.distinctBy { it.uri }.map { it.uri })
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selected.clear(); onRescan()
            Toast.makeText(context, "জাঙ্ক পরিষ্কার হইছে ✅",
                Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteSelected() {
        if (selected.isEmpty()) return
        // Never crash on delete: any failure becomes a Bengali toast.
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // System consent dialog; user confirms there.
                val pending = MediaStore.createDeleteRequest(
                    context.contentResolver, selected.toList())
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(pending.intentSender).build())
            } else {
                var deleted = 0
                selected.toList().forEach { uri ->
                    try {
                        deleted += context.contentResolver.delete(uri, null, null)
                    } catch (e: RecoverableSecurityException) {
                        // Android 10: ask user consent for this file.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            runCatching {
                                deleteLauncher.launch(IntentSenderRequest.Builder(
                                    e.userAction.actionIntent.intentSender).build())
                            }
                        }
                    } catch (e: SecurityException) {
                        // No permission for this file; skip it.
                    }
                }
                selected.clear(); onRescan()
                Toast.makeText(context,
                    if (deleted > 0) "$deleted টা ফাইল delete হইছে"
                    else "Delete করা গেল না, permission লাগতে পারে",
                    Toast.LENGTH_LONG).show()
            }
        }.onFailure {
            Toast.makeText(context,
                "Delete করা গেল না 😔 আবার স্ক্যান করে চেষ্টা করো",
                Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text(if (mode == FileMode.JUNK) "জাঙ্ক পরিষ্কার 🧹" else "বড় ফাইল 🗂️",
            style = MaterialTheme.typography.headlineLarge)
        Text(if (mode == FileMode.JUNK)
                "নিরাপদ জাঙ্ক select করা আছে, বাকিটা নিজে tick দাও — confirmation আসবে"
            else "Select করে delete করো, confirmation আসবে", color = TextDim)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileMode.entries.forEach { m ->
                val sel = mode == m
                Box(Modifier.clip(RoundedCornerShape(50))
                    .background(if (sel) LeafDeep else Color.White)
                    .border(1.dp, StrokeSoft, RoundedCornerShape(50))
                    .clickable { onModeChange(m); selected.clear() }
                    .padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Text(m.bn, color = if (sel) Color.White else TextDim,
                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
        if (mode == FileMode.DUPLICATE) {
            Spacer(Modifier.height(10.dp))
            Text("একই size + extension-এর ফাইল। প্রতি গ্রুপে প্রথম কপিটা রাখা হইছে, বাকিগুলো এখানে। Delete করার আগে নিজে মিলিয়ে নাও।",
                color = TextDim, fontSize = 12.sp)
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
                                if (file.category != null) {
                                    Badge(file.category, Rose)
                                    Spacer(Modifier.height(2.dp))
                                }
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
            RobotMascot(Modifier.size(110.dp), MascotMood.SCAN)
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
