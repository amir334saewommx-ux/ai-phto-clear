package com.aiphotocleaner.app

import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var pendingDeleteUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CleanerScreen(
            onDeleteOriginal = { uri -> deleteOriginal(uri) }
        ) }
    }

    private fun deleteOriginal(uri: Uri) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val request = MediaStore.createDeleteRequest(contentResolver, listOf(uri))
                val intent = IntentSenderRequest.Builder(request.intentSender).build()
                deleteLauncher.launch(intent)
            } else {
                contentResolver.delete(uri, null, null)
            }
        } catch (_: Exception) {
            // Android may require user approval before deleting a photo owned by another app.
        }
    }

    private val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { /* Android reports the result; the saved cleaned copy remains safe either way. */ }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleanerScreen(onDeleteOriginal: (Uri) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("آماده پاک‌سازی تصاویر") }
    var details by remember { mutableStateOf("یک یا چند تصویر انتخاب کنید.") }
    var cleanedCount by remember { mutableIntStateOf(0) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                busy = true
                var success = 0
                var failed = 0
                for (uri in uris) {
                    status = "در حال پاک‌سازی تصویر..."
                    val result = withContext(Dispatchers.IO) { cleanAndSave(context, uri) }
                    if (result != null) {
                        success++
                        // Delete only after the clean replacement has been fully saved.
                        onDeleteOriginal(uri)
                    } else failed++
                }
                cleanedCount += success
                status = if (failed == 0) "عملیات پایان یافت" else "عملیات با خطاهایی روبه‌رو شد"
                details = "موفق: $success   ناموفق: $failed\nنسخه پاک‌سازی‌شده در گالری ذخیره شد. حذف نسخه اصلی ممکن است به تأیید اندروید نیاز داشته باشد."
                busy = false
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF72B7FF),
            secondary = Color(0xFF69D5B0),
            background = Color(0xFF101827),
            surface = Color(0xFF1D2D43)
        )
    ) {
        Scaffold(containerColor = Color(0xFF101827)) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("پاک‌ساز عکس", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("حذف اطلاعات پنهان تصاویر", color = Color(0xFFB9C9DB), fontSize = 13.sp)
                    }
                    Icon(Icons.Filled.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
                }
                Spacer(Modifier.height(24.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2D43))
                ) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = Color(0xFF72B7FF), modifier = Modifier.size(54.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(status, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(details, color = Color(0xFFB9C9DB), fontSize = 13.sp)
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { picker.launch(arrayOf("image/*")) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(9.dp))
                            Text("انتخاب تصاویر")
                        }
                        if (busy) {
                            Spacer(Modifier.height(14.dp))
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                FeatureRow(Icons.Filled.Security, "حذف اطلاعات EXIF، GPS و سایر متادیتاهای جاسازی‌شده")
                FeatureRow(Icons.Filled.Bolt, "پردازش روی خود گوشی و بدون اینترنت")
                FeatureRow(Icons.Filled.HighQuality, "حفظ ابعاد تصویر؛ خروجی JPEG با کیفیت بالا")
                FeatureRow(Icons.Filled.Save, "ذخیره نسخه پاک‌سازی‌شده در گالری")
                FeatureRow(Icons.Filled.FindReplace, "درخواست حذف عکس اصلی پس از ذخیره موفق")
                Spacer(Modifier.height(18.dp))
                Text("تعداد تصاویر پاک‌سازی‌شده: $cleanedCount", color = Color(0xFF9FB2C8), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text("پاک‌سازی متادیتا به معنی ناشناس‌سازی محتوای خود تصویر نیست.", color = Color(0xFF8296AE), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFF72B7FF), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = Color.White, fontSize = 14.sp)
    }
}

private fun cleanAndSave(context: android.content.Context, source: Uri): Uri? {
    return try {
        val bitmap = context.contentResolver.openInputStream(source)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return null

        val name = "Clean_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AI Photo Cleaner")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val outputUri = context.contentResolver.insert(collection, values) ?: run {
            bitmap.recycle()
            return null
        }
        val wrote = context.contentResolver.openOutputStream(outputUri, "w")?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
        } ?: false
        bitmap.recycle()

        if (!wrote) {
            context.contentResolver.delete(outputUri, null, null)
            return null
        }
        val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        context.contentResolver.update(outputUri, publish, null, null)
        outputUri
    } catch (_: Exception) {
        null
    }
}
