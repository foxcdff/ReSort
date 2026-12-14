package com.resort.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import java.util.concurrent.TimeUnit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ContentScale.Companion.Fit
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.resort.app.ui.theme.ReSortTheme
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val API_URL = BuildConfig.RESORT_API_URL
private val httpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .callTimeout(120, TimeUnit.SECONDS)
    .build()

private val Background = Color(0xFF0B110D)
private val SurfaceColor = Color(0xFF151F18)
private val CardColor = Color(0xFF1B2A20)
private val Green = Color(0xFFA3FF76)
private val MutedGreen = Color(0xFF6E9B62)
private val SecondaryText = Color(0xFFA0ADA2)
private val Danger = Color(0xFFFF8585)

private data class ScanRecord(
    val category: String,
    val confidence: Double,
    val timestamp: Long,
    val imagePath: String? = null
)

private data class WasteInfo(
    val title: String,
    val emoji: String,
    val advice: String,
    val fact: String,
    val color: Color
)

private val wasteCategories = listOf("plastic", "paper", "cardboard", "glass", "metal", "trash")

private fun getWasteInfo(category: String): WasteInfo = when (category.lowercase()) {
    "plastic" -> WasteInfo("Plastic", "🧴", "Rinse the container and remove leftover contents. Check whether your local recycling facility accepts this type of plastic.", "Sorting plastic correctly helps reduce the amount of waste sent to landfills.", Color(0xFF79C9FF))
    "paper" -> WasteInfo("Paper", "📄", "Keep paper clean and dry. Avoid recycling paper contaminated with food or oil.", "Recycled paper fibers can be used to create new paper products.", Color(0xFFFFD477))
    "cardboard" -> WasteInfo("Cardboard", "📦", "Flatten the box and remove tape or plastic packaging. Keep it dry before recycling.", "Cardboard fibers can be reused to make new packaging.", Color(0xFFD5A477))
    "glass" -> WasteInfo("Glass", "🍾", "Empty and rinse glass containers. Separate them by color if your local collection rules require it.", "Glass can be recycled repeatedly without losing its basic quality.", Color(0xFF8DE0C0))
    "metal" -> WasteInfo("Metal", "🥫", "Empty the can and rinse away food residue. Check local rules for metal packaging collection.", "Recycling metals can save energy compared with producing them from raw materials.", Color(0xFFC1C9D6))
    else -> WasteInfo("General waste", "🗑️", "This item may not be suitable for standard recycling. Check your local waste collection rules.", "Reducing unnecessary waste is an important step towards a cleaner environment.", Color(0xFFB3BDB5))
}

private fun loadHistory(context: Context): List<ScanRecord> = try {
    val json = JSONArray(context.getSharedPreferences("resort_data", 0).getString("history", "[]"))
    val records = mutableListOf<ScanRecord>()
    for (i in 0 until json.length()) {
        val item = json.getJSONObject(i)
        records.add(
            ScanRecord(
                category = item.getString("category"),
                confidence = item.getDouble("confidence"),
                timestamp = item.getLong("timestamp"),
                imagePath = if (item.has("imagePath") && !item.isNull("imagePath")) item.getString("imagePath") else null
            )
        )
    }
    records
} catch (_: Exception) {
    emptyList()
}

private fun saveHistory(context: Context, history: List<ScanRecord>) {
    val json = JSONArray()
    history.forEach { record ->
        val item = JSONObject()
        item.put("category", record.category)
        item.put("confidence", record.confidence)
        item.put("timestamp", record.timestamp)
        item.put("imagePath", record.imagePath)
        json.put(item)
    }
    context.getSharedPreferences("resort_data", 0).edit().putString("history", json.toString()).apply()
}

private fun formatDate(timestamp: Long): String = SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun copyToAppStorage(context: Context, source: File): File {
    val directory = File(context.filesDir, "scan_images")
    if (!directory.exists()) directory.mkdirs()
    val destination = File(directory, "scan_${System.currentTimeMillis()}.jpg")
    source.inputStream().use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
    return destination
}

private fun copyUriToCache(context: Context, uri: Uri): File {
    val file = File(context.cacheDir, "gallery_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        ?: throw Exception("Could not open selected image")
    return file
}

private fun analyzeImage(file: File, onResult: (String, Double) -> Unit, onError: (String) -> Unit) {
    Thread {
        try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("image", file.name, file.asRequestBody("image/jpeg".toMediaTypeOrNull()))
                .build()
            val request = Request.Builder().url(API_URL).post(body).build()
            val response = httpClient.newCall(request).execute()
            val responseText = response.use {
                if (!it.isSuccessful) throw Exception("Server error: ${it.code}")
                it.body?.string() ?: throw Exception("Empty server response")
            }
            val classification = JSONObject(responseText).getJSONObject("classification")
            onResult(classification.getString("category"), classification.getDouble("confidence"))
        } catch (e: Exception) {
            onError(e.message ?: "Could not analyze image")
        }
    }.start()
}

@Composable
private fun SvgIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color = Green
) {
    val context = LocalContext.current
    val imageLoader = remember(context.applicationContext) {
        ImageLoader.Builder(context.applicationContext)
            .components { add(SvgDecoder.Factory()) }
            .build()
    }
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data("file:///android_asset/icons/$name.svg")
            .build(),
        imageLoader = imageLoader,
        contentDescription = name,
        modifier = modifier,
        contentScale = Fit,
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint)
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ReSortTheme {
                ReSortApp()
            }
        }
    }
}

@Composable
private fun ReSortApp() {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var confidence by remember { mutableDoubleStateOf(0.0) }
    var error by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val history = remember { mutableStateListOf<ScanRecord>().apply { addAll(loadHistory(context)) } }

    fun startAnalysis(sourceFile: File) {
        loading = true
        error = ""
        result = null
        selectedBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath)
        val savedFile = try { copyToAppStorage(context, sourceFile) } catch (_: Exception) { sourceFile }
        analyzeImage(
            sourceFile,
            onResult = { category, score ->
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    result = category
                    confidence = score
                    loading = false
                    history.add(0, ScanRecord(category, score, System.currentTimeMillis(), savedFile.absolutePath))
                    while (history.size > 50) {
                        val removed = history.removeAt(history.lastIndex)
                        removed.imagePath?.let { File(it).delete() }
                    }
                    saveHistory(context, history)
                    selectedTab = 1
                }
            },
            onError = { message ->
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    error = message
                    loading = false
                }
            }
        )
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                startAnalysis(copyUriToCache(context, uri))
            } catch (e: Exception) {
                error = e.message ?: "Could not read image"
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = SurfaceColor, contentColor = Green) {
                    val labels = listOf("Home", "Scanner", "Eco Guide", "Profile")
                    val icons = listOf("home", "scan", "guide", "profile")
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { SvgIcon(icons[index], Modifier.size(22.dp), if (selectedTab == index) Green else SecondaryText) },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Green,
                                selectedTextColor = Green,
                                indicatorColor = CardColor,
                                unselectedIconColor = SecondaryText,
                                unselectedTextColor = SecondaryText
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when (selectedTab) {
                    0 -> HomeScreen(history.size, history, onScan = { selectedTab = 1 })
                    1 -> ScannerScreen(
                        loading = loading,
                        result = result,
                        confidence = confidence,
                        error = error,
                        bitmap = selectedBitmap,
                        onCapture = { file -> startAnalysis(file) },
                        onGallery = { galleryLauncher.launch("image/*") },
                        onRescan = { result = null; error = "" }
                    )
                    2 -> EcoGuideScreen()
                    else -> ProfileScreen(
                        history = history,
                        onClear = {
                            history.forEach { it.imagePath?.let { path -> File(path).delete() } }
                            history.clear()
                            saveHistory(context, history)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(totalScans: Int, history: List<ScanRecord>, onScan: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ReSort", color = Green, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("AI-powered waste companion", color = SecondaryText, fontSize = 13.sp)
            }
            Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(CardColor), contentAlignment = Alignment.Center) {
                SvgIcon("recycle", Modifier.size(27.dp), Green)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("Give waste\nanother life.", color = Color.White, fontSize = 38.sp, lineHeight = 43.sp, fontWeight = FontWeight.Bold)
        Text("Small actions. Cleaner future.\nScan an item and discover how to sort it.", color = SecondaryText, fontSize = 15.sp, lineHeight = 23.sp)
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = CardColor), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("READY TO RECYCLE?", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Identify your waste", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Let AI help you make the right choice.", color = SecondaryText, fontSize = 13.sp)
                    }
                    Text("🌱", fontSize = 48.sp)
                }
                Button(onClick = onScan, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Background)) {
                    Text("START SCANNING  →", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
        Text("YOUR IMPACT", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("$totalScans", "Items scanned", Modifier.weight(1f))
            StatCard("${history.map { it.category }.distinct().size}", "Categories found", Modifier.weight(1f))
        }
        Text("RECENT SCANS", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (history.isEmpty()) {
            EmptyCard("Your journey starts here", "Your recent scans will appear here.", "🌿")
        } else {
            history.take(3).forEach { HistoryRow(it) }
        }
        Text("MADE FOR A GREENER FUTURE", color = SecondaryText, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun ScannerScreen(
    loading: Boolean,
    result: String?,
    confidence: Double,
    error: String,
    bitmap: Bitmap?,
    onCapture: (File) -> Unit,
    onGallery: () -> Unit,
    onRescan: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var cameraEnabled by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        cameraEnabled = granted
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("AI SCANNER", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Identify an item", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            Text("● LIVE", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))

        if (result != null && bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = "Scanned waste", modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(24.dp)), contentScale = ContentScale.Crop)
            Spacer(Modifier.height(18.dp))
            ResultCard(result, confidence)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onRescan, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Background), shape = RoundedCornerShape(16.dp)) {
                Text("SCAN ANOTHER ITEM", fontWeight = FontWeight.Bold)
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth().height(390.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF050805)), contentAlignment = Alignment.Center) {
                if (hasPermission && cameraEnabled) {
                    CameraPreview(onCapture = onCapture)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("📷", fontSize = 54.sp)
                        Text("Camera is ready", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Allow access to start scanning", color = SecondaryText, fontSize = 13.sp)
                        Button(onClick = {
                            if (hasPermission) cameraEnabled = true else permissionLauncher.launch(Manifest.permission.CAMERA)
                        }, colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Background)) {
                            Text("OPEN CAMERA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (hasPermission && cameraEnabled) {
                    Box(modifier = Modifier.size(250.dp).border(2.dp, Green, RoundedCornerShape(24.dp)))
                    Text("CENTER THE ITEM IN THE FRAME", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Place one item inside the frame", color = SecondaryText, fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))
            if (loading) {
                CircularProgressIndicator(color = Green)
                Text("Analyzing with AI...", color = SecondaryText, modifier = Modifier.padding(top = 10.dp))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onGallery, modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Green)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SvgIcon("gallery", Modifier.size(18.dp), Green)
                            Text("Gallery", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        if (error.isNotEmpty()) {
            Text("$error", color = Danger, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("SUPPORTED MATERIALS", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
        Text("Plastic  ·  Paper  ·  Cardboard  ·  Glass  ·  Metal  ·  General waste", color = SecondaryText, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.align(Alignment.Start).padding(top = 8.dp))
    }
}

@Composable
private fun CameraPreview(onCapture: (File) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

    DisposableEffect(Unit) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            try {
                provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                provider?.unbindAll()
                provider?.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageCapture)
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbindAll() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp)) {
            Button(
                onClick = {
                    val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                    val options = ImageCapture.OutputFileOptions.Builder(file).build()
                    imageCapture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) { onCapture(file) }
                        override fun onError(exception: ImageCaptureException) { }
                    })
                },
                modifier = Modifier.size(72.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Background)
            ) {
                SvgIcon("camera", Modifier.size(31.dp), Background)
            }
        }
    }
}

@Composable
private fun ResultCard(category: String, confidence: Double) {
    val info = getWasteInfo(category)
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardColor)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("ANALYSIS RESULT", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SvgIcon(category.lowercase(), Modifier.size(42.dp), info.color)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(info.title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("AI confidence: ${"%.2f".format(Locale.US, confidence)}%", color = Green, fontSize = 13.sp)
                }
            }
            if (confidence < 60.0) {
                Text("Low confidence. Try another photo with better lighting and a single item in focus.", color = Color(0xFFFFD477), fontSize = 13.sp, lineHeight = 19.sp)
            }
            HorizontalDivider(color = Color(0xFF354435))
            Text("HOW TO RECYCLE", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(info.advice, color = Color.White, fontSize = 14.sp, lineHeight = 21.sp)
            Text("🌱  DID YOU KNOW?", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(info.fact, color = SecondaryText, fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun EcoGuideScreen() {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("ECO GUIDE", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Know what goes where.", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
        Text("A quick guide to sorting everyday materials. Always check the rules of your local recycling service.", color = SecondaryText, fontSize = 14.sp, lineHeight = 21.sp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF243A27))
        ) {
            Column(Modifier.padding(19.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SvgIcon("map-pin", Modifier.size(27.dp), Green)
                    Spacer(Modifier.width(10.dp))
                    Text("Find a recycling point", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Discover nearby recycling stations, collection points and sorting centers on Google Maps.",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Button(
                    onClick = {
                        val mapsUrl = "https://www.google.com/maps/search/?api=1&query=recycling+centers+near+me"
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl))
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Background)
                ) {
                    SvgIcon("map-pin", Modifier.size(18.dp), Background)
                    Spacer(Modifier.width(8.dp))
                    Text("OPEN GOOGLE MAPS", fontWeight = FontWeight.Bold)
                }
                Text("Google Maps uses your device location when available. Results depend on local map listings.", color = SecondaryText, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
        Text("SORTING BASICS", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        wasteCategories.forEach { category ->
            val info = getWasteInfo(category)
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = CardColor)) {
                Row(modifier = Modifier.padding(17.dp), verticalAlignment = Alignment.Top) {
                    Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(SurfaceColor), contentAlignment = Alignment.Center) {
                        SvgIcon(category, Modifier.size(27.dp), info.color)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(info.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(info.advice, color = SecondaryText, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF243A27))) {
            Column(Modifier.padding(18.dp)) {
                Text("REMEMBER", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Clean, dry and separated materials are easier to recycle. When in doubt, check your local collection guidelines.", color = Color.White, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}


@Composable
private fun ProfileScreen(history: List<ScanRecord>, onClear: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                "YOUR PROFILE",
                color = Green,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Text(
                "Your eco journey",
                color = Color.White,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    "${history.size}",
                    "Total scans",
                    Modifier.weight(1f)
                )

                StatCard(
                    "${history.map { it.category }.distinct().size}/6",
                    "Categories",
                    Modifier.weight(1f)
                )
            }
        }

        item {
            Text(
                "MATERIAL BREAKDOWN",
                color = Green,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = CardColor
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    wasteCategories.forEach { category ->
                        val info = getWasteInfo(category)
                        val count = history.count {
                            it.category.equals(category, true)
                        }

                        val fraction = if (history.isEmpty()) {
                            0f
                        } else {
                            count.toFloat() / history.size
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(info.emoji, fontSize = 20.sp)

                            Spacer(Modifier.width(10.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    info.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )

                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = Green,
                                    trackColor = Color(0xFF354435)
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            Text(
                                "$count",
                                color = Green,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SCAN HISTORY",
                    color = Green,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                if (history.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text("Clear", color = Danger)
                    }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                EmptyCard(
                    "No scans yet",
                    "Your scanned items will appear here.",
                    "📋"
                )
            }
        } else {
            items(
                items = history,
                key = { "${it.timestamp}_${it.imagePath}" }
            ) { record ->
                HistoryRow(record)
            }
        }

        item {
            Text(
                "Your history is stored on this device.",
                color = SecondaryText,
                fontSize = 11.sp
            )
        }
    }
}



@Composable
private fun HistoryRow(record: ScanRecord) {
    val info = getWasteInfo(record.category)
    val context = LocalContext.current

    val imageRequest = remember(record.imagePath) {
        record.imagePath?.let { path ->
            ImageRequest.Builder(context)
                .data(File(path))
                .size(116, 116)
                .crossfade(false)
                .build()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = CardColor
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceColor),
                contentAlignment = Alignment.Center
            ) {
                Text(info.emoji, fontSize = 25.sp)

                if (imageRequest != null && record.imagePath?.let {
                        File(it).exists()
                    } == true) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = info.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(Modifier.width(13.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    info.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Text(
                    formatDate(record.timestamp),
                    color = SecondaryText,
                    fontSize = 11.sp
                )
            }

            Text(
                "${"%.1f".format(Locale.US, record.confidence)}%",
                color = Green,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}


@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = CardColor)) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, color = Green, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text(label, color = SecondaryText, fontSize = 12.sp)
        }
    }
}

@Composable
private fun EmptyCard(title: String, subtitle: String, emoji: String) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = CardColor)) {
        Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(emoji, fontSize = 34.sp)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(subtitle, color = SecondaryText, fontSize = 12.sp)
        }
    }
}
