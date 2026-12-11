package com.example.docscan

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.graphics.pdf.PdfRenderer
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton as M3OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.text.Text as MlText
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private data class ShareTarget(val label: String, val component: ComponentName, val icon: ImageBitmap)

private fun drawableToBitmap(d: android.graphics.drawable.Drawable, size: Int): Bitmap {
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    d.setBounds(0, 0, size, size)
    d.draw(c)
    return b
}


private val UiBrown = Color(0xFF6B4A2F)
private val UiSand = Color(0xFFF1E6D3)
private val UiSandLine = Color(0xFFD9C4A4)
private val UiRed = Color(0xFFA33A2A)

@Composable
private fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(), content: @Composable RowScope.() -> Unit
) {
    M3Button(
        onClick, modifier.heightIn(min = 64.dp), enabled = enabled, colors = colors,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    ) {
        val scope = this
        ProvideTextStyle(LocalTextStyle.current.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium)) { scope.content() }
    }
}

@Composable
private fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    danger: Boolean = false, content: @Composable RowScope.() -> Unit
) {
    val fg = if (danger) UiRed else UiBrown
    M3OutlinedButton(
        onClick, modifier.heightIn(min = 64.dp), enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (danger) Color(0xFFF8E3DE) else UiSand, contentColor = fg
        ),
        border = BorderStroke(1.5.dp, if (danger) Color(0xFFE2A99B) else UiSandLine),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    ) {
        val scope = this
        ProvideTextStyle(LocalTextStyle.current.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium)) { scope.content() }
    }
}

@Composable
private fun TextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    M3TextButton(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        val scope = this
        ProvideTextStyle(LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium)) { scope.content() }
    }
}

/** 一行：左边是名称，右边是下拉选择 */
@Composable
private fun DropRow(label: String, value: String, items: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.38f))
        Box(Modifier.weight(0.62f)) {
            OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text("$value  ▾") }
            DropdownMenu(open, { open = false }) {
                for ((k, t) in items) DropdownMenuItem({ Text(t) }, { open = false; onSelect(k) })
            }
        }
    }
}

@Composable
private fun DotsButton(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme.onSurface
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(20.dp)) {
            val r = 2.5f.dp.toPx()
            val x = size.width / 2
            drawCircle(c, r, Offset(x, size.height * 0.15f))
            drawCircle(c, r, Offset(x, size.height * 0.5f))
            drawCircle(c, r, Offset(x, size.height * 0.85f))
        }
    }
}

@Composable
private fun ModeButton(selected: Boolean, label: String, modifier: Modifier, onClick: () -> Unit) {
    if (selected) Button(onClick, modifier) { Text(label) }
    else OutlinedButton(onClick, modifier) { Text(label) }
}

private fun loadBitmap(f: File, maxDim: Int): Bitmap? {
    if (!f.exists()) return null
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, o)
    var s = 1
    while (o.outWidth / s > maxDim * 2 || o.outHeight / s > maxDim * 2) s *= 2
    return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
}

private fun fullFrame(bw: Float, bh: Float) =
    listOf(Offset(0f, 0f), Offset(bw, 0f), Offset(bw, bh), Offset(0f, bh))

private fun toOffsets(q: FloatArray) =
    listOf(Offset(q[0], q[1]), Offset(q[2], q[3]), Offset(q[4], q[5]), Offset(q[6], q[7]))

private fun insetFrame(bmp: Bitmap): List<Offset> {
    val bw = bmp.width.toFloat()
    val bh = bmp.height.toFloat()
    return listOf(
        Offset(bw * 0.05f, bh * 0.05f), Offset(bw * 0.95f, bh * 0.05f),
        Offset(bw * 0.95f, bh * 0.95f), Offset(bw * 0.05f, bh * 0.95f)
    )
}

/** 0-3: four corners, 4-7: edge midpoints, 8: centre */
private fun handlesOf(p: List<Offset>): List<Offset> = p + listOf(
    (p[0] + p[1]) / 2f, (p[1] + p[2]) / 2f, (p[2] + p[3]) / 2f, (p[3] + p[0]) / 2f,
    Offset((p[0].x + p[1].x + p[2].x + p[3].x) / 4f, (p[0].y + p[1].y + p[2].y + p[3].y) / 4f)
)

@Composable
private fun PageImage(f: File, maxDim: Int, rev: Int, modifier: Modifier) {
    val bmp = remember(f.path, rev, f.lastModified()) { loadBitmap(f, maxDim) }
    if (bmp != null) Image(bmp.asImageBitmap(), null, modifier, contentScale = ContentScale.Fit)
}

class MainActivity : ComponentActivity() {
    private var screen by mutableStateOf("home") // home | detail | settings | crop | review
    private var docs by mutableStateOf<List<Doc>>(emptyList())
    private var current by mutableStateOf<Doc?>(null)
    private var query by mutableStateOf("")
    private var ocrText by mutableStateOf("")
    private var excel by mutableStateOf<File?>(null)
    private var status by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var useAi by mutableStateOf(false)
    private var apiKey by mutableStateOf("")
    private var model by mutableStateOf("gemini-flash-lite-latest")
    private var showRename by mutableStateOf(false)
    private var renameText by mutableStateOf("")
    private var showDelete by mutableStateOf(false)
    private var rev by mutableStateOf(0)
    private var cameraMode by mutableStateOf("google") // google | own

    // new-scan state (nothing is saved to the library until the user taps Save)
    private var pendingSlip = false
    private var pendingCount by mutableStateOf(0)
    private var pendingVariant by mutableStateOf("orig") // orig | color | bw
    private var cropUris by mutableStateOf<List<Uri>>(emptyList())
    private var cropIndex by mutableStateOf(0)
    private var cropBmp by mutableStateOf<Bitmap?>(null)
    private var recropIndex by mutableStateOf(-1) // >= 0: adjusting the frame of an already-cropped page in the review screen
    private var cropInit by mutableStateOf<List<Offset>?>(null) // starting frame when re-adjusting
    private val pendingFrames = mutableMapOf<Int, FloatArray>() // last frame used for each page
    private var cropBase by mutableStateOf(0)   // index of the first page of the current crop batch
    private var appending = false               // the next scan / photo / pick adds pages instead of starting a new scan
    private var appendTarget by mutableStateOf<Doc?>(null) // set while adding pages to an already saved document
    private var showText by mutableStateOf(false)
    private var viewPage by mutableStateOf(0)
    private val fallbackModels = listOf(
        "gemini-flash-lite-latest", "gemini-flash-latest", "gemini-2.5-flash-lite", "gemini-3.1-flash-lite",
        "gemini-3.1-flash-lite-preview", "gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-3-flash-preview",
        "gemini-3.5-flash", "gemini-3.6-flash", "gemini-3.7-flash", "gemini-3.8-flash"
    )
    private var modelList by mutableStateOf(fallbackModels)
    private var showModels by mutableStateOf(false)
    private var viewGrid by mutableStateOf(false)
    private var sortMode by mutableStateOf("new") // new | old | name | nameDesc | pages
    private var showSort by mutableStateOf(false)
    private var selecting by mutableStateOf(false)
    private var saveDirUri by mutableStateOf<String?>(null) // null = the Downloads folder
    private var exportMode by mutableStateOf("share")   // share | save
    private var exportFormat by mutableStateOf("pdf")   // pdf | jpg
    private var exportPreset by mutableStateOf("actual") // actual | large | medium | small
    private var exportA4 by mutableStateOf(true)        // PDF pages: A4 (fit, never cropped) or same shape as the image
    private var exportName by mutableStateOf("")
    private var selectedIds by mutableStateOf<Set<String>>(emptySet())
    private var showDeleteSelected by mutableStateOf(false)
    private var pendingTitle: String? = null
    private var loadingModels by mutableStateOf(false)
    private var modelNote by mutableStateOf("")

    private val prefs by lazy { getSharedPreferences("cfg", MODE_PRIVATE) }

    private val scanLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { r ->
        if (r.resultCode == RESULT_OK) onScanResult(r.data) else appending = false
    }

    private val pickImages = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) startCrop(uris.take(20), false) else appending = false
    }

    private val pickSaveDir = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (e: Exception) {
            }
            saveDirUri = uri.toString()
            prefs.edit().putString("saveDir", uri.toString()).apply()
        }
    }

    private val importPdf = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importPdfFile(uri)
    }

    private val importImages = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) importImageFiles(uris.take(50))
    }

    private var photoFile: File? = null
    private var photoSlip = false
    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val f = photoFile
        if (ok && f != null && f.exists()) startCrop(listOf(Uri.fromFile(f)), photoSlip) else appending = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useAi = prefs.getBoolean("ai", false)
        apiKey = prefs.getString("key", "") ?: ""
        model = prefs.getString("model", "gemini-flash-lite-latest") ?: "gemini-flash-lite-latest"
        cameraMode = prefs.getString("camera", "google") ?: "google"
        viewGrid = prefs.getBoolean("grid", false)
        saveDirUri = prefs.getString("saveDir", null)
        sortMode = prefs.getString("sort", "new") ?: "new"
        docs = DocStore.list(this)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF6B4A2F), onPrimary = Color.White,
                    secondary = Color(0xFF3F7D5A), onSecondary = Color.White,
                    background = Color(0xFFFBF6EC), onBackground = Color(0xFF3B2A1E),
                    surface = Color(0xFFFBF6EC), onSurface = Color(0xFF3B2A1E),
                    surfaceVariant = Color(0xFFF1E6D3), onSurfaceVariant = Color(0xFF6B4A2F),
                    surfaceContainerHigh = Color(0xFFF6EEDF), surfaceContainer = Color(0xFFF6EEDF),
                    outline = Color(0xFFD9C4A4), outlineVariant = Color(0xFFE6D8BF),
                    error = Color(0xFFA33A2A), onError = Color.White
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFFFBF6EC)) {
                    BackHandler(enabled = screen != "home" || selecting) {
                        if (screen == "home") { selecting = false; selectedIds = emptySet() }
                        else if (screen == "crop" && recropIndex >= 0) cancelRecrop()
                        else if (screen == "crop" || screen == "review") discardPending()
                        else if (screen == "page" || screen == "export") screen = "detail"
                        else screen = "home"
                    }
                    val doc = current
                    val cb = cropBmp
                    when {
                        screen == "settings" -> SettingsScreen()
                        screen == "review" -> ReviewScreen()
                        screen == "crop" && cb != null -> CropScreen(cb)
                        screen == "export" && doc != null -> ExportScreen(doc)
                        screen == "page" && doc != null -> PageScreen(doc)
                        screen == "detail" && doc != null -> DetailScreen(doc)
                        else -> HomeScreen()
                    }
                    if (showRename) AlertDialog(
                        onDismissRequest = { showRename = false },
                        confirmButton = {
                            TextButton({ renameCurrent(); showRename = false }) { Text(stringResource(R.string.dialog_ok)) }
                        },
                        dismissButton = {
                            TextButton({ showRename = false }) { Text(stringResource(R.string.dialog_cancel)) }
                        },
                        title = { Text(stringResource(R.string.dialog_rename_title)) },
                        text = { OutlinedTextField(renameText, { renameText = it }, singleLine = true) }
                    )
                    if (showDelete) AlertDialog(
                        onDismissRequest = { showDelete = false },
                        confirmButton = {
                            TextButton({ deleteCurrent(); showDelete = false }) { Text(stringResource(R.string.btn_delete)) }
                        },
                        dismissButton = {
                            TextButton({ showDelete = false }) { Text(stringResource(R.string.dialog_cancel)) }
                        },
                        title = { Text(stringResource(R.string.dialog_delete_title)) },
                        text = { Text(stringResource(R.string.dialog_delete_msg)) }
                    )
                    if (showDeleteSelected) AlertDialog(
                        onDismissRequest = { showDeleteSelected = false },
                        confirmButton = {
                            TextButton({ deleteSelected(); showDeleteSelected = false }) { Text(stringResource(R.string.btn_delete)) }
                        },
                        dismissButton = {
                            TextButton({ showDeleteSelected = false }) { Text(stringResource(R.string.dialog_cancel)) }
                        },
                        title = { Text(stringResource(R.string.dialog_delete_many_title, selectedIds.size)) },
                        text = { Text(stringResource(R.string.dialog_delete_msg)) }
                    )
                    if (showSort) AlertDialog(
                        onDismissRequest = { showSort = false },
                        confirmButton = {
                            TextButton({ showSort = false }) { Text(stringResource(R.string.dialog_cancel)) }
                        },
                        title = { Text(stringResource(R.string.menu_sort)) },
                        text = {
                            Column {
                                for ((k, label) in listOf(
                                    "new" to R.string.sort_new, "old" to R.string.sort_old,
                                    "name" to R.string.sort_name, "nameDesc" to R.string.sort_name_desc,
                                    "pages" to R.string.sort_pages
                                )) {
                                    Text(
                                        (if (sortMode == k) "✓  " else "      ") + stringResource(label),
                                        Modifier.fillMaxWidth()
                                            .clickable {
                                                sortMode = k
                                                prefs.edit().putString("sort", k).apply()
                                                showSort = false
                                            }
                                            .padding(vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    )
                    if (showModels) AlertDialog(
                        onDismissRequest = { showModels = false },
                        confirmButton = {
                            TextButton({ showModels = false }) { Text(stringResource(R.string.dialog_cancel)) }
                        },
                        title = { Text(stringResource(R.string.models_title)) },
                        text = {
                            Column {
                                Text(
                                    if (loadingModels) stringResource(R.string.models_loading) else modelNote,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                                    items(modelList, key = { it }) { m ->
                                        Text(
                                            if (m == model) "$m  ✓" else m,
                                            Modifier.fillMaxWidth()
                                                .clickable {
                                                    model = m
                                                    prefs.edit().putString("model", m).apply()
                                                    showModels = false
                                                }
                                                .padding(vertical = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    // ---------------- Screens ----------------
    @Composable
    private fun HomeScreen() {
        var menu by remember { mutableStateOf(false) }
        val shown = docs.filter {
            query.isBlank() || it.title.contains(query, true) || it.text.contains(query, true)
        }.let { l ->
            when (sortMode) {
                "old" -> l.sortedBy { it.created }
                "name" -> l.sortedBy { it.title.lowercase() }
                "nameDesc" -> l.sortedByDescending { it.title.lowercase() }
                "pages" -> l.sortedByDescending { it.pages }
                else -> l.sortedByDescending { it.created }
            }
        }
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (selecting) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.selected_count, selectedIds.size),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                    )
                    TextButton({ selectedIds = shown.map { it.id }.toSet() }) { Text(stringResource(R.string.btn_select_all)) }
                    TextButton({ selecting = false; selectedIds = emptySet() }) { Text(stringResource(R.string.dialog_cancel)) }
                }
            } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton({ screen = "settings" }) { Text(stringResource(R.string.btn_settings)) }
                TextButton({ finishAndRemoveTask() }) { Text(stringResource(R.string.btn_quit)) }
                Box {
                    DotsButton { menu = true }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(stringResource(R.string.menu_select)) }, {
                            menu = false
                            selecting = true
                            selectedIds = emptySet()
                        })
                        DropdownMenuItem(
                            { Text(stringResource(if (viewGrid) R.string.menu_view_list else R.string.menu_view_grid)) },
                            {
                                viewGrid = !viewGrid
                                prefs.edit().putBoolean("grid", viewGrid).apply()
                                menu = false
                            }
                        )
                        DropdownMenuItem({ Text(stringResource(R.string.menu_sort)) }, { menu = false; showSort = true })
                        DropdownMenuItem({ Text(stringResource(R.string.menu_import_pdf)) }, { menu = false; importPdf.launch("application/pdf") })
                        DropdownMenuItem({ Text(stringResource(R.string.menu_import_images)) }, { menu = false; importImages.launch("image/*") })
                    }
                }
            }
            if (status.isNotEmpty()) Text(status)
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_hint)) }, singleLine = true
            )
            if (shown.isEmpty()) Text(stringResource(R.string.empty_library))
            if (viewGrid) {
                LazyVerticalGrid(
                    GridCells.Fixed(2), Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    gridItems(shown, key = { it.id }) { d -> DocCell(d) }
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shown, key = { it.id }) { d -> DocRow(d) }
                }
            }
            if (selecting) {
                Button(
                    { showDeleteSelected = true }, Modifier.fillMaxWidth(), enabled = selectedIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text(stringResource(R.string.btn_delete_selected, selectedIds.size)) }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ newScan(true, false) }, Modifier.weight(1f), enabled = !busy) {
                        Text(stringResource(R.string.btn_camera))
                    }
                    Button({ newScan(false, false) }, Modifier.weight(1f), enabled = !busy) {
                        Text(stringResource(R.string.btn_image))
                    }
                }
                OutlinedButton({ newScan(true, true) }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(stringResource(R.string.btn_scan_slip))
                }
            }
        }
    }

    @Composable
    private fun DocMenu(d: Doc, expanded: Boolean, onDismiss: () -> Unit) {
        DropdownMenu(expanded, onDismiss) {
            DropdownMenuItem({ Text(stringResource(R.string.btn_rename)) }, {
                onDismiss()
                current = d
                renameText = d.title
                showRename = true
            })
            DropdownMenuItem({ Text(stringResource(R.string.btn_delete)) }, {
                onDismiss()
                current = d
                showDelete = true
            })
        }
    }

    @Composable
    private fun DocRow(d: Doc) {
        var open by remember { mutableStateOf(false) }
        val date = remember(d.created) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(d.created))
        }
        Row(
            Modifier.fillMaxWidth()
                .pointerInput(d.id, selecting) {
                    detectTapGestures(
                        onLongPress = { if (!selecting) { selecting = true; selectedIds = setOf(d.id) } },
                        onTap = { if (selecting) toggleSelect(d.id) else openDoc(d) }
                    )
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selecting) Checkbox(selectedIds.contains(d.id), { toggleSelect(d.id) })
            PageImage(d.page(0), 160, rev, Modifier.size(64.dp, 80.dp))
            Column(Modifier.weight(1f)) {
                Text(d.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(stringResource(R.string.doc_meta, date, d.pages), style = MaterialTheme.typography.bodySmall)
            }
            if (!selecting) Box {
                DotsButton { open = true }
                DocMenu(d, open) { open = false }
            }
        }
    }

    @Composable
    private fun DocCell(d: Doc) {
        var open by remember { mutableStateOf(false) }
        Column(
            Modifier.fillMaxWidth().pointerInput(d.id, selecting) {
                detectTapGestures(
                    onLongPress = { if (!selecting) { selecting = true; selectedIds = setOf(d.id) } },
                    onTap = { if (selecting) toggleSelect(d.id) else openDoc(d) }
                )
            }
        ) {
            PageImage(d.page(0), 300, rev, Modifier.fillMaxWidth().height(170.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selecting) Checkbox(selectedIds.contains(d.id), { toggleSelect(d.id) })
                Column(Modifier.weight(1f)) {
                    Text(d.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(stringResource(R.string.pages_count, d.pages), style = MaterialTheme.typography.bodySmall)
                }
                if (!selecting) Box {
                    DotsButton { open = true }
                    DocMenu(d, open) { open = false }
                }
            }
        }
    }

    /** Manual selection frame: drag the four corners, then the area is straightened. */
    @Composable
    private fun CropScreen(bmp: Bitmap) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        var pts by remember(bmp) { mutableStateOf(cropInit ?: insetFrame(bmp)) }
        var detecting by remember(bmp) { mutableStateOf(cropInit == null) }
        var touched by remember(bmp) { mutableStateOf(false) }
        var autoMode by remember(bmp) { mutableStateOf(0) }
        val scope = rememberCoroutineScope()
        // 先显示一个普通的框，同时在后台自动检测文件位置，检测到就移过去（除非你已经开始拖动了）
        LaunchedEffect(bmp) {
            if (cropInit == null) {
                val q = withContext(Dispatchers.Default) { DocDetect.find(bmp, 0) }
                if (q != null && !touched) pts = toOffsets(q)
            }
            detecting = false
        }
        var active by remember(bmp) { mutableStateOf(-1) }
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (recropIndex >= 0) stringResource(R.string.recrop_title, recropIndex + 1)
                else stringResource(R.string.crop_title, cropIndex - cropBase + 1, cropUris.size),
                style = MaterialTheme.typography.titleMedium
            )
            Text(stringResource(R.string.crop_hint), style = MaterialTheme.typography.bodySmall)
            if (detecting) Text(stringResource(R.string.crop_detecting), style = MaterialTheme.typography.bodySmall)
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val boxW = constraints.maxWidth.toFloat()
                val boxH = constraints.maxHeight.toFloat()
                val scale = minOf(boxW / bw, boxH / bh)
                val offX = (boxW - bw * scale) / 2f
                val offY = (boxH - bh * scale) / 2f
                val imageBmp = remember(bmp) { bmp.asImageBitmap() }
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                Canvas(
                    Modifier.fillMaxSize().pointerInput(bmp, scale) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val hs = handlesOf(pts).map { Offset(offX + it.x * scale, offY + it.y * scale) }
                                val d = hs.map { (it - start).getDistance() }
                                val m = d.indices.minByOrNull { d[it] } ?: -1
                                active = if (m >= 0 && d[m] < 90f) m else -1
                                if (active >= 0) touched = true
                            },
                            onDrag = { change, amt ->
                                val a = active
                                if (a >= 0) {
                                    change.consume()
                                    // 0-3 corner, 4-7 edge dot (moves its two corners), 8 centre (moves everything)
                                    val idx = when {
                                        a < 4 -> listOf(a)
                                        a < 8 -> listOf(a - 4, (a - 3) % 4)
                                        else -> listOf(0, 1, 2, 3)
                                    }
                                    val dx = (amt.x / scale).coerceIn(idx.maxOf { -pts[it].x }, idx.minOf { bw - pts[it].x })
                                    val dy = (amt.y / scale).coerceIn(idx.maxOf { -pts[it].y }, idx.minOf { bh - pts[it].y })
                                    pts = pts.mapIndexed { i, p -> if (i in idx) Offset(p.x + dx, p.y + dy) else p }
                                }
                            },
                            onDragEnd = { active = -1 },
                            onDragCancel = { active = -1 }
                        )
                    }
                ) {
                    val sp = pts.map { Offset(offX + it.x * scale, offY + it.y * scale) }
                    for (i in 0..3) drawLine(Color(0xFF0E7C7B), sp[i], sp[(i + 1) % 4], strokeWidth = 5f)
                    val hs = handlesOf(pts).map { Offset(offX + it.x * scale, offY + it.y * scale) }
                    for (i in 4..7) {
                        drawCircle(Color.White, 16f, hs[i])
                        drawCircle(Color(0xFF0E7C7B), 10f, hs[i])
                    }
                    drawCircle(Color.White, 28f, hs[8])
                    drawCircle(Color(0xFF0E7C7B), 22f, hs[8])
                    for (i in 0..3) drawCircle(Color(0xFFFFB703), 24f, hs[i])

                    // 放大镜：拖动时显示手指下面被挡住的地方，放在不会被手指挡住的角落
                    val act = active
                    if (act >= 0) {
                        val rad = 130f
                        val zoom = scale * 4f
                        val target = handlesOf(pts)[act]
                        val ts = Offset(offX + target.x * scale, offY + target.y * scale)
                        val leftC = Offset(rad + 16f, rad + 16f)
                        val rightC = Offset(boxW - rad - 16f, rad + 16f)
                        val mc = if ((ts - leftC).getDistance() < rad * 2.4f) rightC else leftC
                        val circle = Path().apply { addOval(Rect(center = mc, radius = rad)) }
                        drawCircle(Color.Black, rad + 4f, mc)
                        clipPath(circle) {
                            withTransform({
                                translate(mc.x, mc.y)
                                scale(zoom, zoom, Offset.Zero)
                                translate(-target.x, -target.y)
                            }) {
                                drawImage(imageBmp)
                                for (i in 0..3) drawLine(Color(0xFF4DB6AC), pts[i], pts[(i + 1) % 4], strokeWidth = 3f / zoom)
                            }
                        }
                        drawCircle(Color.White, rad, mc, style = Stroke(width = 4f))
                        drawLine(Color.Red, Offset(mc.x - 18f, mc.y), Offset(mc.x + 18f, mc.y), strokeWidth = 2f)
                        drawLine(Color.Red, Offset(mc.x, mc.y - 18f), Offset(mc.x, mc.y + 18f), strokeWidth = 2f)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({
                    // 每按一次换一种检测方法：只用 GrabCut → 只用边缘 → 自动 …
                    autoMode = when (autoMode) { 0 -> 2; 2 -> 1; else -> 0 }
                    val mode = autoMode
                    scope.launch {
                        detecting = true
                        val q = withContext(Dispatchers.Default) { DocDetect.find(bmp, mode) }
                        detecting = false
                        if (q != null) pts = toOffsets(q)
                        else Toast.makeText(this@MainActivity, getString(R.string.crop_auto_fail), Toast.LENGTH_SHORT).show()
                    }
                }, Modifier.weight(1f), enabled = !detecting) { Text(stringResource(R.string.btn_auto_crop)) }
                OutlinedButton({ pts = fullFrame(bw, bh) }, Modifier.weight(1f)) {
                    Text(stringResource(R.string.btn_no_crop))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ if (recropIndex >= 0) cancelRecrop() else discardPending() }, Modifier.weight(1f)) {
                    Text(stringResource(R.string.dialog_cancel))
                }
                Button({ onCropDone(pts.flatMap { listOf(it.x, it.y) }.toFloatArray()) }, Modifier.weight(1f)) {
                    Text(stringResource(R.string.btn_use_crop))
                }
            }
        }
    }

    /** Choose which version to keep: original / enhanced / black-and-white text. */
    @Composable
    private fun ReviewScreen() {
        val r = rev
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.review_title), style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeButton(pendingVariant == "orig", stringResource(R.string.v_orig), Modifier.weight(1f)) { setVariant("orig") }
                ModeButton(pendingVariant == "color", stringResource(R.string.v_color), Modifier.weight(1f)) { setVariant("color") }
                ModeButton(pendingVariant == "bw", stringResource(R.string.v_bw), Modifier.weight(1f)) { setVariant("bw") }
            }
            Text(
                stringResource(
                    when (pendingVariant) {
                        "color" -> R.string.v_color_desc
                        "bw" -> R.string.v_bw_desc
                        else -> R.string.v_orig_desc
                    }
                ),
                style = MaterialTheme.typography.bodySmall
            )
            if (busy) Text(status)
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (i in 0 until pendingCount) {
                    OutlinedButton({ recrop(i) }, Modifier.fillMaxWidth(), enabled = !busy) {
                        Text(stringResource(R.string.btn_adjust_frame))
                    }
                    PageImage(pendingFile(pendingVariant, i), 1200, r, Modifier.fillMaxWidth())
                }
            }
            OutlinedButton({ printPending() }, Modifier.fillMaxWidth(), enabled = !busy) {
                Text(stringResource(R.string.btn_print))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ addPages(true) }, Modifier.weight(1f), enabled = !busy) { Text(stringResource(R.string.add_camera)) }
                OutlinedButton({ addPages(false) }, Modifier.weight(1f), enabled = !busy) { Text(stringResource(R.string.add_image)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ discardPending() }, Modifier.weight(1f)) { Text(stringResource(R.string.btn_discard)) }
                Button({ saveReview() }, Modifier.weight(1f), enabled = !busy) { Text(stringResource(R.string.btn_save_doc)) }
            }
        }
    }

    @Composable
    private fun DetailScreen(doc: Doc) {
        val r = rev
        Column(
            Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ screen = "home" }) { Text(stringResource(R.string.btn_back)) }
                Text(doc.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
            }
            if (status.isNotEmpty()) Text(status)

            // 所有页面合并在一份文档里，用缩略图显示，点一页可以放大查看
            for (rowStart in 0 until doc.pages step 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in 0 until 2) {
                        val i = rowStart + c
                        if (i < doc.pages) {
                            Column(Modifier.weight(1f).clickable { viewPage = i; screen = "page" }) {
                                PageImage(doc.page(i), 400, r, Modifier.fillMaxWidth())
                                Text("${i + 1}", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Column(Modifier.weight(1f)) {}
                        }
                    }
                }
            }

            Text(stringResource(R.string.sec_add_pages), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ beginAppend(doc); addPages(true) }, Modifier.weight(1f), enabled = !busy) {
                    Text(stringResource(R.string.add_camera))
                }
                OutlinedButton({ beginAppend(doc); addPages(false) }, Modifier.weight(1f), enabled = !busy) {
                    Text(stringResource(R.string.add_image))
                }
            }

            Text(stringResource(R.string.sec_export), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ openExport(doc, "share") }, Modifier.weight(1f)) { Text(stringResource(R.string.btn_share)) }
                OutlinedButton({ openExport(doc, "save") }, Modifier.weight(1f)) { Text(stringResource(R.string.btn_save)) }
            }
            OutlinedButton({ printPdf(doc) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.btn_print))
            }

            Text(stringResource(R.string.sec_text), style = MaterialTheme.typography.titleSmall)
            Button({ textToExcel(doc) }, Modifier.fillMaxWidth(), enabled = !busy) {
                Text(stringResource(R.string.btn_text_excel))
            }
            if (showText && ocrText.isNotEmpty()) {
                OutlinedTextField(
                    ocrText, { ocrText = it; excel = null },
                    Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.label_result)) },
                    minLines = 8
                )
                Button({ makeExcel(doc) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_make_excel)) }
                OutlinedButton({ runOcr(false) }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(stringResource(R.string.btn_recognize_again))
                }
            }
            if (excel != null) {
                OutlinedButton({ shareFile(excel!!, XLSX) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_share_excel)) }
                OutlinedButton({ saveExcel(doc) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_save_excel)) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ renameText = doc.title; showRename = true }, Modifier.weight(1f)) {
                    Text(stringResource(R.string.btn_rename))
                }
                OutlinedButton({ showDelete = true }, Modifier.weight(1f), danger = true) {
                    Text(stringResource(R.string.btn_delete))
                }
            }
        }
    }

    /** 分享 / 保存共用的一页：选格式、改文件名、选大小 */
    @Composable
    private fun ExportScreen(doc: Doc) {
        val share = exportMode == "share"
        val mime = if (exportFormat == "pdf") "application/pdf" else "image/jpeg"
        val multi = exportFormat == "jpg" && doc.pages > 1
        val actualBytes = remember(exportFormat, doc.pages, rev) {
            if (exportFormat == "pdf") doc.pdf.length() else (0 until doc.pages).sumOf { doc.page(it).length() }
        }
        val actualMb = String.format(Locale.US, "%.2f MB", actualBytes / 1048576.0)
        var targets by remember { mutableStateOf<List<ShareTarget>>(emptyList()) }
        LaunchedEffect(exportFormat, doc.pages, share) {
            if (share) targets = withContext(Dispatchers.Default) { loadTargets(multi, mime) }
        }
        val formats = listOf("pdf" to stringResource(R.string.fmt_pdf), "jpg" to stringResource(R.string.fmt_jpg))
        val sizes = listOf(
            "actual" to stringResource(R.string.size_actual, actualMb),
            "large" to stringResource(R.string.size_large),
            "medium" to stringResource(R.string.size_medium),
            "small" to stringResource(R.string.size_small)
        )
        Column(
            Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ screen = "detail" }) { Text(stringResource(R.string.btn_back)) }
                Text(
                    stringResource(if (share) R.string.btn_share else R.string.btn_save),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (status.isNotEmpty()) Text(status)
            DropRow(stringResource(R.string.lbl_format), formats.first { it.first == exportFormat }.second, formats) {
                exportFormat = it
                prefs.edit().putString("exportFmt", it).apply()
            }
            OutlinedTextField(
                exportName, { exportName = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.lbl_filename)) }, singleLine = true
            )
            if (exportFormat == "pdf") {
                val pageSizes = listOf("a4" to stringResource(R.string.page_a4), "image" to stringResource(R.string.page_image))
                DropRow(
                    stringResource(R.string.lbl_page_size),
                    pageSizes.first { it.first == (if (exportA4) "a4" else "image") }.second, pageSizes
                ) {
                    exportA4 = it == "a4"
                    prefs.edit().putBoolean("exportA4", exportA4).apply()
                }
            }
            DropRow(stringResource(R.string.lbl_size), sizes.first { it.first == exportPreset }.second, sizes) { exportPreset = it }
            if (share) {
                Text(stringResource(R.string.share_apps), style = MaterialTheme.typography.titleSmall)
                for (t in targets) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !busy) { doShare(t.component) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Image(t.icon, null, Modifier.size(40.dp))
                        Text(t.label, style = MaterialTheme.typography.titleMedium)
                    }
                }
                OutlinedButton({ doShare(null) }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(stringResource(R.string.btn_more_apps))
                }
            } else {
                Button({ doSave() }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(stringResource(R.string.btn_save_downloads, saveLocationLabel()))
                }
            }
        }
    }

    /** 放大查看某一页 */
    @Composable
    private fun PageScreen(doc: Doc) {
        val r = rev
        val i = viewPage.coerceIn(0, maxOf(0, doc.pages - 1))
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ screen = "detail" }) { Text(stringResource(R.string.btn_back)) }
                Text(
                    stringResource(R.string.page_of, i + 1, doc.pages),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                )
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                PageImage(doc.page(i), 1600, r, Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ viewPage = i - 1 }, Modifier.weight(1f), enabled = i > 0) {
                    Text(stringResource(R.string.btn_prev))
                }
                OutlinedButton({ viewPage = i + 1 }, Modifier.weight(1f), enabled = i < doc.pages - 1) {
                    Text(stringResource(R.string.btn_next))
                }
            }
        }
    }

    @Composable
    private fun SettingsScreen() {
        Column(
            Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ screen = "home" }) { Text(stringResource(R.string.btn_back)) }
                Text(stringResource(R.string.btn_settings), style = MaterialTheme.typography.titleMedium)
            }
            if (status.isNotEmpty()) Text(status)
            Text(stringResource(R.string.mode_title), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val pick = { ai: Boolean -> useAi = ai; prefs.edit().putBoolean("ai", ai).apply() }
                ModeButton(!useAi, stringResource(R.string.mode_local), Modifier.weight(1f)) { pick(false) }
                ModeButton(useAi, stringResource(R.string.mode_ai), Modifier.weight(1f)) { pick(true) }
            }
            Text(
                stringResource(if (useAi) R.string.mode_ai_desc else R.string.mode_local_desc),
                style = MaterialTheme.typography.bodySmall
            )
            Text(stringResource(R.string.slip_note), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.setting_camera_title), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val pickCam = { m: String -> cameraMode = m; prefs.edit().putString("camera", m).apply() }
                ModeButton(cameraMode == "own", stringResource(R.string.cam_own), Modifier.weight(1f)) { pickCam("own") }
                ModeButton(cameraMode == "google", stringResource(R.string.cam_google), Modifier.weight(1f)) { pickCam("google") }
            }
            Text(
                stringResource(if (cameraMode == "own") R.string.cam_own_desc else R.string.cam_google_desc),
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                apiKey, { apiKey = it; prefs.edit().putString("key", it).apply() },
                Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.hint_key)) },
                singleLine = true, visualTransformation = PasswordVisualTransformation()
            )
            OutlinedTextField(
                model, { model = it; prefs.edit().putString("model", it).apply() },
                Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.hint_model)) },
                singleLine = true
            )
            OutlinedButton({ chooseModel() }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.btn_choose_model))
            }
            Text(stringResource(R.string.model_hint), style = MaterialTheme.typography.bodySmall)

            Text(stringResource(R.string.setting_save_title), style = MaterialTheme.typography.titleSmall)
            Text(saveLocationLabel(), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.setting_save_desc), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ pickSaveDir.launch(null) }, Modifier.weight(1f)) {
                    Text(stringResource(R.string.btn_change_folder))
                }
                if (saveDirUri != null) {
                    OutlinedButton({ saveDirUri = null; prefs.edit().remove("saveDir").apply() }, Modifier.weight(1f)) {
                        Text(stringResource(R.string.btn_reset_folder))
                    }
                }
            }
        }
    }

    // ---------------- New scan: pending files ----------------
    private fun pendingFile(variant: String, i: Int) =
        File(File(cacheDir, "pending/$variant").apply { mkdirs() }, "page_${i + 1}.jpg")

    private fun clearPending() {
        File(cacheDir, "pending").deleteRecursively()
        pendingFrames.clear()
        pendingTitle = null
    }

    private fun discardPending() {
        clearPending()
        cropBmp = null
        cropInit = null
        recropIndex = -1
        pendingCount = 0
        screen = if (appendTarget != null) "detail" else "home"
        appendTarget = null
    }

    /** Review screen: go back to the frame editor for one page, before saving. */
    private fun recrop(i: Int) {
        val src = pendingFile("src", i)
        if (!src.exists()) pendingFile("orig", i).copyTo(src, overwrite = true)
        val b = BitmapFactory.decodeFile(src.path) ?: return
        cropInit = pendingFrames[i]?.let { toOffsets(it) } ?: fullFrame(b.width.toFloat(), b.height.toFloat())
        recropIndex = i
        cropBmp = b
        screen = "crop"
    }

    private fun cancelRecrop() {
        recropIndex = -1
        cropBmp = null
        cropInit = null
        screen = "review"
    }

    private fun startCamera(slip: Boolean) {
        if (slip && apiKey.isBlank()) {
            status = getString(R.string.status_slip_need_key)
            screen = "settings"
            return
        }
        if (cameraMode == "own") openCamera(slip) else startScan(slip)
    }

    private fun openCamera(slip: Boolean) {
        val f = File(File(cacheDir, "shared").apply { mkdirs() }, "photo_${System.currentTimeMillis()}.jpg")
        photoFile = f
        photoSlip = slip
        status = ""
        takePicture.launch(FileProvider.getUriForFile(this, "$packageName.fileprovider", f))
    }

    private fun startScan(slip: Boolean) {
        if (slip && apiKey.isBlank()) {
            status = getString(R.string.status_slip_need_key)
            screen = "settings"
            return
        }
        pendingSlip = slip
        status = ""
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(20)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE) // crop / rotate only, no filters
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(this)
            .addOnSuccessListener { scanLauncher.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { status = getString(R.string.status_scan_fail, it.message ?: "") }
    }

    private fun onScanResult(data: Intent?) {
        val append = appending
        appending = false
        val res = GmsDocumentScanningResult.fromActivityResultIntent(data)
        val uris = res?.pages?.map { it.imageUri } ?: emptyList()
        if (uris.isNotEmpty()) {
            val base = if (append) pendingCount else 0
            if (!append) clearPending()
            uris.forEachIndexed { i, u ->
                contentResolver.openInputStream(u)!!.use { input ->
                    pendingFile("orig", base + i).outputStream().use { input.copyTo(it) }
                }
            }
            startReview(base + uris.size)
        }
    }

    private fun startCrop(uris: List<Uri>, slip: Boolean) {
        val append = appending
        appending = false
        if (!append) {
            clearPending()
            pendingSlip = slip
        }
        cropInit = null
        recropIndex = -1
        status = ""
        cropBase = if (append) pendingCount else 0
        cropUris = uris
        cropIndex = cropBase
        loadCrop()
    }

    /** 首页按钮：开始一次全新的扫描 */
    private fun newScan(camera: Boolean, slip: Boolean) {
        appending = false
        appendTarget = null
        if (camera) startCamera(slip) else pickImages.launch("image/*")
    }

    /** 文档页面：准备往已保存的文档里加页 */
    private fun beginAppend(doc: Doc) {
        clearPending()
        pendingCount = 0
        pendingSlip = false
        appendTarget = doc
    }

    /** 继续添加页面（预览页或文档页都用这个） */
    private fun addPages(camera: Boolean) {
        appending = true
        if (camera) startCamera(pendingSlip) else pickImages.launch("image/*")
    }

    private fun decodeForCrop(uri: Uri): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val m = maxOf(info.size.width, info.size.height)
            var s = 1
            while (m / s > 3000) s *= 2
            if (s > 1) decoder.setTargetSampleSize(s)
        }
    } catch (e: Exception) {
        null
    }

    private fun loadCrop() {
        val b = decodeForCrop(cropUris[cropIndex - cropBase])
        if (b == null) {
            status = getString(R.string.status_scan_fail, "image")
            discardPending()
        } else {
            cropBmp = b
            screen = "crop"
        }
    }

    private fun onCropDone(pts: FloatArray) {
        val src = cropBmp ?: return
        val out = Enhance.warp(src, pts)
        if (recropIndex >= 0) {
            // re-adjusting from the review screen: replace this page and refresh its previews
            val i = recropIndex
            pendingFile("orig", i).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            out.recycle()
            pendingFile("color", i).delete()
            pendingFile("bw", i).delete()
            pendingFrames[i] = pts
            recropIndex = -1
            cropBmp = null
            cropInit = null
            screen = "review"
            ensureVariant(pendingVariant)
            return
        }
        // keep the uncropped photo so the frame can be adjusted again before saving
        pendingFile("src", cropIndex).outputStream().use { src.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        pendingFile("orig", cropIndex).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        out.recycle()
        pendingFrames[cropIndex] = pts
        cropIndex++
        if (cropIndex - cropBase < cropUris.size) loadCrop() else startReview(cropBase + cropUris.size)
    }

    private fun startReview(count: Int) {
        pendingCount = count
        pendingVariant = prefs.getString("variant", "orig") ?: "orig"
        cropBmp = null
        screen = "review"
        ensureVariant(pendingVariant)
    }

    private fun setVariant(v: String) {
        pendingVariant = v
        prefs.edit().putString("variant", v).apply()
        ensureVariant(v)
    }

    private fun variantReady(v: String) = (0 until pendingCount).all { pendingFile(v, it).exists() }

    private fun ensureVariant(v: String) {
        rev++
        if (v == "orig" || variantReady(v)) return
        lifecycleScope.launch {
            busy = true
            status = getString(R.string.status_cleaning)
            try {
                withContext(Dispatchers.Default) {
                    for (i in 0 until pendingCount) {
                        if (pendingFile(v, i).exists()) continue
                        val src = BitmapFactory.decodeFile(pendingFile("orig", i).path) ?: continue
                        val out = if (v == "color") Enhance.enhanceColor(src) else Enhance.clean(src, false)
                        src.recycle()
                        pendingFile(v, i).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                        out.recycle()
                    }
                }
            } catch (e: Throwable) {
                status = getString(R.string.status_clean_fail, e.message ?: "")
            }
            busy = false
            rev++
        }
    }

    private fun saveReview() {
        val v = if (variantReady(pendingVariant)) pendingVariant else "orig"
        val count = pendingCount
        val target = appendTarget
        val title = pendingTitle ?: getString(
            R.string.default_title,
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        )
        lifecycleScope.launch {
            busy = true
            var saved: Doc? = null
            try {
                saved = withContext(Dispatchers.IO) {
                    val files = (0 until count).map { Uri.fromFile(pendingFile(v, it)) }
                    val d = if (target != null) DocStore.append(this@MainActivity, target, files)
                    else DocStore.create(this@MainActivity, files, null, title)
                    PdfWriter.write((0 until d.pages).map { d.page(it) }, d.pdf)
                    d
                }
            } catch (e: Throwable) {
                status = getString(R.string.status_scan_fail, e.message ?: "")
            }
            busy = false
            if (saved != null) {
                clearPending()
                appendTarget = null
                docs = DocStore.list(this@MainActivity)
                openDoc(saved)
                if (pendingSlip) runOcr(true)
            }
        }
    }

    // ---------------- Library actions ----------------
    private fun openDoc(doc: Doc) {
        current = doc
        ocrText = ""
        showText = false
        excel = null
        status = ""
        screen = "detail"
    }

    private fun renameCurrent() {
        val doc = current ?: return
        val t = renameText.trim()
        if (t.isNotEmpty()) {
            val d = doc.copy(title = t)
            DocStore.save(d)
            current = d
            docs = DocStore.list(this)
        }
    }

    private fun toggleSelect(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    /** 一次删除所有勾选的文档 */
    private fun deleteSelected() {
        val ids = selectedIds
        docs.filter { it.id in ids }.forEach { DocStore.delete(it) }
        docs = DocStore.list(this)
        if (current?.let { it.id in ids } == true) current = null
        selecting = false
        selectedIds = emptySet()
    }

    private fun deleteCurrent() {
        current?.let { DocStore.delete(it) }
        docs = DocStore.list(this)
        current = null
        ocrText = ""
        excel = null
        screen = "home"
    }

    private fun printPdf(doc: Doc) {
        lifecycleScope.launch {
            busy = true
            try {
                val f = File(shareDir(), "print_doc.pdf")
                withContext(Dispatchers.IO) { PdfWriter.write((0 until doc.pages).map { doc.page(it) }, f, true) }
                printFile(f, doc.title)
            } catch (e: Throwable) {
                status = getString(R.string.status_export_fail, e.message ?: "")
            }
            busy = false
        }
    }

    /** 保存之前也可以直接打印当前选的这一种效果 */
    private fun printPending() {
        val v = if (variantReady(pendingVariant)) pendingVariant else "orig"
        val count = pendingCount
        lifecycleScope.launch {
            busy = true
            try {
                val f = File(shareDir(), "print_preview.pdf")
                withContext(Dispatchers.IO) { PdfWriter.write((0 until count).map { pendingFile(v, it) }, f, true) }
                printFile(f, getString(R.string.title))
            } catch (e: Throwable) {
                status = getString(R.string.status_scan_fail, e.message ?: "")
            }
            busy = false
        }
    }

    /** 用 Android 自带的打印界面打印一份 PDF */
    private fun printFile(file: File, title: String) {
        val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
        val name = "${safeName(title)}.pdf"
        pm.print(title, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
                callback.onLayoutFinished(
                    PrintDocumentInfo.Builder(name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN).build(), true
                )
            }

            override fun onWrite(
                pages: Array<out PageRange>?, destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?, callback: WriteResultCallback
            ) {
                try {
                    file.inputStream().use { i ->
                        FileOutputStream(destination.fileDescriptor).use { o -> i.copyTo(o) }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }, null)
    }

    // ---------------- OCR ----------------
    // On-device OCR: group text lines into rows / cells by position
    private suspend fun ocr(uris: List<Uri>): List<List<String>> {
        val rec = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        val out = mutableListOf<List<String>>()
        try {
            for ((i, uri) in uris.withIndex()) {
                val text = rec.process(InputImage.fromFilePath(this, uri)).await()
                val lines = text.textBlocks.flatMap { it.lines }
                    .filter { it.boundingBox != null }
                    .sortedBy { it.boundingBox!!.centerY() }
                val rows = mutableListOf<MutableList<MlText.Line>>()
                for (l in lines) {
                    val b = l.boundingBox!!
                    val last = rows.lastOrNull()
                    val avgY = last?.map { it.boundingBox!!.centerY() }?.average()
                    if (last != null && abs(b.centerY() - avgY!!) < b.height() * 0.6) last.add(l)
                    else rows.add(mutableListOf(l))
                }
                rows.forEach { r -> out.add(r.sortedBy { it.boundingBox!!.left }.map { it.text }) }
                if (i < uris.lastIndex) out.add(emptyList())
            }
        } finally {
            rec.close()
        }
        return out
    }

    private fun runOcr(forceAi: Boolean) {
        val doc = current ?: return
        val ai = useAi || forceAi
        lifecycleScope.launch {
            busy = true
            showText = true
            status = getString(if (ai) R.string.status_ocr_ai else R.string.status_ocr_local)
            try {
                val uris = (0 until doc.pages).map { Uri.fromFile(doc.page(it)) }
                val text = if (ai) {
                    if (apiKey.isBlank()) throw Exception(getString(R.string.err_need_key))
                    withContext(Dispatchers.IO) {
                        uris.joinToString("\n\n") {
                            GeminiOcr.recognize(this@MainActivity, it, apiKey.trim(), model.trim())
                        }
                    }
                } else {
                    ocr(uris).joinToString("\n") { it.joinToString(" | ") }
                }
                val d = doc.copy(text = text)
                DocStore.save(d)
                current = d
                docs = DocStore.list(this@MainActivity)
                ocrText = text
                excel = null
                status = getString(if (text.isBlank()) R.string.status_ocr_empty else R.string.status_ocr_done)
            } catch (e: Exception) {
                status = getString(R.string.status_ocr_fail, e.message ?: "")
            } finally {
                busy = false
            }
        }
    }

    /** 点「文字转 Excel」时才显示文字：有保存过的文字就直接显示，没有才去识别 */
    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    /** 导入 PDF：每一页转成图片，然后进入「选择保存方式」 */
    private fun importPdfFile(uri: Uri) {
        appending = false
        appendTarget = null
        pendingSlip = false
        lifecycleScope.launch {
            busy = true
            status = getString(R.string.status_importing)
            var count = 0
            var name: String? = null
            try {
                count = withContext(Dispatchers.IO) {
                    clearPending()
                    name = displayName(uri)
                    val tmp = File(cacheDir, "import.pdf")
                    contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                    val pfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    val n = minOf(renderer.pageCount, 50)
                    for (i in 0 until n) {
                        val p = renderer.openPage(i)
                        val w = 1600
                        val h = (w.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        p.close()
                        pendingFile("orig", i).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                        bmp.recycle()
                    }
                    renderer.close()
                    pfd.close()
                    tmp.delete()
                    n
                }
            } catch (e: Throwable) {
                status = getString(R.string.status_import_fail, e.message ?: "")
            }
            busy = false
            if (count > 0) {
                pendingTitle = name?.removeSuffix(".pdf")?.removeSuffix(".PDF")
                status = ""
                startReview(count)
            }
        }
    }

    /** 导入图片：不裁剪，原样作为页面，然后进入「选择保存方式」 */
    private fun importImageFiles(uris: List<Uri>) {
        appending = false
        appendTarget = null
        pendingSlip = false
        lifecycleScope.launch {
            busy = true
            status = getString(R.string.status_importing)
            var count = 0
            try {
                count = withContext(Dispatchers.IO) {
                    clearPending()
                    var k = 0
                    for (u in uris) {
                        val b = decodeForCrop(u) ?: continue
                        pendingFile("orig", k).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                        b.recycle()
                        k++
                    }
                    k
                }
            } catch (e: Throwable) {
                status = getString(R.string.status_import_fail, e.message ?: "")
            }
            busy = false
            if (count > 0) {
                status = ""
                startReview(count)
            }
        }
    }

    /** 打开模型列表：有密钥就向 Google 查询最新的可用模型，查不到就用内置的名称 */
    private fun chooseModel() {
        showModels = true
        if (apiKey.isBlank()) {
            modelNote = getString(R.string.models_offline)
            return
        }
        lifecycleScope.launch {
            loadingModels = true
            try {
                val list = withContext(Dispatchers.IO) { GeminiOcr.listModels(apiKey.trim()) }
                if (list.isNotEmpty()) {
                    modelList = list
                    modelNote = getString(R.string.models_live)
                } else {
                    modelNote = getString(R.string.models_offline)
                }
            } catch (e: Exception) {
                modelNote = getString(R.string.models_offline) + " (" + (e.message ?: "") + ")"
            }
            loadingModels = false
        }
    }

    private fun textToExcel(doc: Doc) {
        showText = true
        excel = null
        if (doc.text.isNotBlank()) {
            ocrText = doc.text
            status = ""
        } else {
            runOcr(false)
        }
    }

    private fun makeExcel(doc: Doc) {
        val rows = ocrText.lines().map { l ->
            if (l.isBlank()) emptyList() else l.split("|").map { it.trim() }
        }
        val f = File(shareDir(), "${safeName(doc.title)}.xlsx")
        XlsxWriter.write(rows, f, getString(R.string.sheet_name))
        excel = f
        status = getString(R.string.status_excel_ready)
    }

    // ---------------- Share / save ----------------
    private fun shareDir() = File(cacheDir, "shared").apply { mkdirs() }

    private fun safeName(s: String) = s.replace(Regex("[\\\\/:*?\"<>|]"), "_")

    private fun shareFile(f: File, mime: String) {
        val u = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, u)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(i, getString(R.string.chooser_share)))
    }

    /** 当前保存位置的显示名称 */
    private fun saveLocationLabel(): String {
        val saved = saveDirUri ?: return getString(R.string.loc_downloads)
        return try {
            val id = DocumentsContract.getTreeDocumentId(Uri.parse(saved)) // 例如 primary:Documents/Scans
            val vol = id.substringBefore(":")
            val path = id.substringAfter(":", "")
            val root = if (vol == "primary") getString(R.string.loc_internal) else getString(R.string.loc_other_storage)
            if (path.isEmpty()) root else "$root/$path"
        } catch (e: Exception) {
            saved
        }
    }

    /** 保存到用户选的文件夹；选的文件夹不能用就改存到「下载」。返回实际保存的位置名称。 */
    private fun saveFile(name: String, mime: String, toast: Boolean = true, write: (java.io.OutputStream) -> Unit): String {
        var where = getString(R.string.loc_downloads)
        var done = false
        val tree = saveDirUri
        if (tree != null) {
            try {
                val treeUri = Uri.parse(tree)
                val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
                val created = DocumentsContract.createDocument(contentResolver, parent, mime, name)
                if (created != null) {
                    contentResolver.openOutputStream(created)!!.use(write)
                    where = saveLocationLabel()
                    done = true
                }
            } catch (e: Exception) {
                done = false
            }
            if (!done) Toast.makeText(this, getString(R.string.status_folder_missing), Toast.LENGTH_LONG).show()
        }
        if (!done) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri == null) {
                Toast.makeText(this, getString(R.string.toast_save_fail), Toast.LENGTH_SHORT).show()
                return where
            }
            contentResolver.openOutputStream(uri)!!.use(write)
            where = getString(R.string.loc_downloads)
        }
        if (toast) Toast.makeText(this, getString(R.string.toast_saved, where, name), Toast.LENGTH_LONG).show()
        return where
    }

    private fun openExport(doc: Doc, mode: String) {
        exportMode = mode
        exportFormat = prefs.getString("exportFmt", "pdf") ?: "pdf"
        exportPreset = "actual"
        exportA4 = prefs.getBoolean("exportA4", true)
        exportName = doc.title
        status = ""
        screen = "export"
    }

    private fun scaledJpeg(src: File, dst: File, maxDim: Int, quality: Int) {
        val b = BitmapFactory.decodeFile(src.path) ?: return
        val k = minOf(1f, maxDim.toFloat() / maxOf(b.width, b.height))
        val o = if (k < 1f) Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true) else b
        dst.outputStream().use { o.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        if (o !== b) o.recycle()
        b.recycle()
    }

    /** 按选择的格式、大小、文件名，生成要分享或保存的文件（放在缓存里） */
    private fun prepareExport(doc: Doc, fmt: String, preset: String, base: String, a4: Boolean): List<File> {
        val dir = File(cacheDir, "shared/export").apply { deleteRecursively(); mkdirs() }
        val name = safeName(base.trim()).ifBlank { "document" }
        val (maxDim, q) = when (preset) {
            "large" -> 2000 to 88
            "medium" -> 1400 to 80
            "small" -> 900 to 70
            else -> 0 to 0
        }
        fun page(i: Int, dst: File) {
            if (maxDim == 0) doc.page(i).copyTo(dst, overwrite = true) else scaledJpeg(doc.page(i), dst, maxDim, q)
        }
        return if (fmt == "pdf") {
            val out = File(dir, "$name.pdf")
            if (maxDim == 0 && !a4 && doc.pdf.exists()) {
                doc.pdf.copyTo(out, overwrite = true)
            } else if (maxDim == 0) {
                PdfWriter.write((0 until doc.pages).map { doc.page(it) }, out, a4)
            } else {
                val tmp = (0 until doc.pages).map { i -> File(dir, "p$i.jpg").also { page(i, it) } }
                PdfWriter.write(tmp, out, a4)
                tmp.forEach { it.delete() }
            }
            listOf(out)
        } else {
            (0 until doc.pages).map { i ->
                File(dir, if (doc.pages == 1) "$name.jpg" else "${name}_${i + 1}.jpg").also { page(i, it) }
            }
        }
    }

    /** 手机里能接收这种文件的应用（分享列表） */
    private fun loadTargets(multi: Boolean, mime: String): List<ShareTarget> {
        val intent = Intent(if (multi) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply { type = mime }
        val pm = packageManager
        return try {
            pm.queryIntentActivities(intent, 0)
                .filter { it.activityInfo.packageName != packageName }
                .map { ri ->
                    ShareTarget(
                        ri.loadLabel(pm).toString(),
                        ComponentName(ri.activityInfo.packageName, ri.activityInfo.name),
                        drawableToBitmap(ri.loadIcon(pm), 96).asImageBitmap()
                    )
                }
                .sortedBy { it.label.lowercase() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** target 为空时，用系统自带的分享窗口 */
    private fun doShare(target: ComponentName?) {
        val doc = current ?: return
        val fmt = exportFormat
        val preset = exportPreset
        val nm = exportName
        val a4 = exportA4
        lifecycleScope.launch {
            busy = true
            status = getString(R.string.status_preparing)
            try {
                val files = withContext(Dispatchers.IO) { prepareExport(doc, fmt, preset, nm, a4) }
                val uris = files.map { FileProvider.getUriForFile(this@MainActivity, "$packageName.fileprovider", it) }
                val i = if (uris.size == 1) {
                    Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
                } else {
                    Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)) }
                }
                i.type = if (fmt == "pdf") "application/pdf" else "image/jpeg"
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                status = ""
                if (target != null) {
                    i.component = target
                    startActivity(i)
                } else {
                    startActivity(Intent.createChooser(i, getString(R.string.chooser_share)))
                }
            } catch (e: Throwable) {
                status = getString(R.string.status_export_fail, e.message ?: "")
            }
            busy = false
        }
    }

    private fun doSave() {
        val doc = current ?: return
        val fmt = exportFormat
        val preset = exportPreset
        val nm = exportName
        val a4 = exportA4
        lifecycleScope.launch {
            busy = true
            status = getString(R.string.status_preparing)
            try {
                val files = withContext(Dispatchers.IO) { prepareExport(doc, fmt, preset, nm, a4) }
                val mime = if (fmt == "pdf") "application/pdf" else "image/jpeg"
                var where = ""
                for (f in files) where = saveFile(f.name, mime, false) { out -> f.inputStream().use { it.copyTo(out) } }
                Toast.makeText(this@MainActivity, getString(R.string.toast_saved_n, files.size, where), Toast.LENGTH_LONG).show()
                status = ""
                screen = "detail"
            } catch (e: Throwable) {
                status = getString(R.string.status_export_fail, e.message ?: "")
            }
            busy = false
        }
    }

    private fun savePdf(doc: Doc) {
        saveFile("${safeName(doc.title)}.pdf", "application/pdf") { out ->
            doc.pdf.inputStream().use { it.copyTo(out) }
        }
    }

    private fun saveExcel(doc: Doc) {
        val f = excel ?: return
        saveFile("${safeName(doc.title)}.xlsx", XLSX) { out -> f.inputStream().use { it.copyTo(out) } }
    }

    companion object {
        const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }
}
