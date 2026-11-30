package com.example.simple.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.simple.ui.app.ActionButton
import com.example.simple.ui.app.Chanel
import com.example.simple.ui.app.ErrorMessage
import com.example.simple.ui.app.ScreenFrame
import com.example.simple.ui.app.ScreenTitle
import com.example.simple.ui.app.SubButton
import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.ocr.DrawingDraft
import com.example.simple.ui.ocr.DrawingOcrEngine
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.opencv.android.OpenCVLoader

/** カメラ撮影〜表検出〜OCR認識・編集の流れの段階 */
private enum class CameraScreenStage {
    PREVIEW,
    REVIEW,
    RESULT,
    EDIT,
    CONFIRM
}

/** 手入力編集用の部品行データクラス */
private data class EditablePartRow(
    val id: String = java.util.UUID.randomUUID().toString(),
    var index: String = "",
    var sym: String = "",
    var partName: String = "",
    var peaces: String = ""
)

/** 認識・構造化されたデータモデル */
private data class RecognizedOcrData(
    val partNo: String,
    val parts: List<EditablePartRow>
) {
    fun toFormattedString(): String {
        val symWidth = maxOf(16, parts.maxOfOrNull { it.sym.length } ?: 0)
        val nameWidth = maxOf(11, parts.maxOfOrNull { it.partName.length } ?: 0)
        val fmt = "%-5s | %-${symWidth}s | %-${nameWidth}s | %-6s\n"

        val output = StringBuilder()
        output.append("[PART No.]\n")
        output.append(partNo.ifBlank { "未検出" }).append("\n\n")

        output.append("[部品表]\n")
        output.append(String.format(fmt, "INDEX", "SYM.", "PART NAME", "PEACES"))
        output.append("-".repeat(6))
            .append("+").append("-".repeat(symWidth + 2))
            .append("+").append("-".repeat(nameWidth + 2))
            .append("+").append("-".repeat(7)).append("\n")

        if (parts.isEmpty()) {
            output.append("対象の部品が検出されませんでした。\n")
        } else {
            for (p in parts) {
                output.append(
                    String.format(
                        fmt,
                        p.index, p.sym, p.partName, p.peaces
                    )
                )
            }
        }
        return output.toString()
    }
}

@Composable
fun CameraScreen(
    onBack: () -> Unit = {},
    onProceedToPickup: (DrawingItem) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            OpenCVLoader.initLocal() || OpenCVLoader.initDebug()
        } catch (t: Throwable) {
            // OpenCV loader safety catch
        }
    }

    var stage by remember { mutableStateOf(CameraScreenStage.PREVIEW) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var croppedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var recognizedText by remember { mutableStateOf<String?>(null) }
    var isRecognizing by remember { mutableStateOf(false) }

    // 手入力編集用 State
    var editablePartNo by remember { mutableStateOf("") }
    var editableParts by remember { mutableStateOf<List<EditablePartRow>>(emptyList()) }

    // 確認・登録画面(DrawingConfirmScreen)連携用 State
    var pendingDraft by remember { mutableStateOf<DrawingDraft?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val latinRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    DisposableEffect(Unit) {
        onDispose { latinRecognizer.close() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            errorMessage = "カメラの権限が許可されていないため、撮影できません。"
        }
    }

    // 戻る操作は、ホームではなく撮影フローの一つ前の段階に戻す（最初の段階ではアプリ側の戻るに任せる）
    val stepBack: () -> Unit = {
        when (stage) {
            CameraScreenStage.PREVIEW -> onBack()
            CameraScreenStage.REVIEW -> stage = CameraScreenStage.PREVIEW
            CameraScreenStage.RESULT -> stage = CameraScreenStage.REVIEW
            CameraScreenStage.EDIT -> stage = CameraScreenStage.RESULT
            CameraScreenStage.CONFIRM -> stage = CameraScreenStage.RESULT
        }
    }
    val backBlocked = stage == CameraScreenStage.CONFIRM && isSubmitting
    BackHandler(enabled = stage != CameraScreenStage.PREVIEW || backBlocked) {
        if (!backBlocked) stepBack()
    }

    ScreenFrame(
        onBack = if (backBlocked) null else stepBack
    ) {
        when (stage) {
            CameraScreenStage.PREVIEW -> {
                ScreenTitle("図面撮影・OCR", bottomGap = 12.dp)
                if (!hasCameraPermission) {
                    PermissionRequiredContent(
                        errorMessage = errorMessage,
                        onRequestPermission = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    )
                } else {
                    CameraPreviewContent(
                        onImageCaptureReady = { imageCapture = it },
                        onCaptured = { bitmap ->
                            capturedBitmap = bitmap
                            errorMessage = null
                            stage = CameraScreenStage.REVIEW
                        },
                        onError = { message -> errorMessage = message },
                        imageCapture = imageCapture
                    )
                }
            }

            CameraScreenStage.REVIEW -> {
                ScreenTitle("撮影図面の確認", bottomGap = 12.dp)
                val bitmap = capturedBitmap
                if (bitmap != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "撮影した図面を確認し、「表を自動検出」を押してください",
                            color = Chanel.TextMuted,
                            fontFamily = Chanel.Font,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .aspectRatio(4f / 3f)
                                .clipToBounds()
                                .border(1.dp, Chanel.Black)
                                .background(Chanel.OffWhite)
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "撮影した図面",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }

                        errorMessage?.let { message ->
                            ErrorMessage(message)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .padding(top = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SubButton(
                                text = "撮り直す",
                                onClick = {
                                    capturedBitmap = null
                                    errorMessage = null
                                    stage = CameraScreenStage.PREVIEW
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ActionButton(
                                text = "表を自動検出",
                                onClick = {
                                    stage = CameraScreenStage.RESULT
                                    isRecognizing = true
                                    recognizedText = null
                                    errorMessage = null

                                    coroutineScope.launch {
                                        try {
                                            val ocrResult = DrawingOcrEngine.recognizeDrawing(
                                                originalBitmap = bitmap,
                                                recognizer = latinRecognizer
                                            )
                                            val parts = ocrResult.rows.map { row ->
                                                EditablePartRow(
                                                    index = row.index,
                                                    sym = row.sym,
                                                    partName = row.partName,
                                                    peaces = row.peaces
                                                )
                                            }
                                            val ocrData = RecognizedOcrData(
                                                partNo = ocrResult.partNo,
                                                parts = parts
                                            )
                                            croppedBitmap = ocrResult.debugBitmap
                                            editablePartNo = ocrData.partNo
                                            editableParts = ocrData.parts
                                            recognizedText = ocrData.toFormattedString()
                                            isRecognizing = false
                                        } catch (ce: CancellationException) {
                                            throw ce
                                        } catch (t: Throwable) {
                                            croppedBitmap = bitmap
                                            isRecognizing = false
                                            errorMessage = "文字認識に失敗しました: ${t.message ?: t::class.simpleName}"
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Text("画像がありません", fontFamily = Chanel.Font)
                }
            }

            CameraScreenStage.RESULT -> {
                ScreenTitle("OCR認識結果", bottomGap = 12.dp)
                val cropped = croppedBitmap
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (cropped != null) {
                        Text(
                            text = "検出・補正された表領域（赤枠：PEACES読み取り範囲、青枠：その他読取列）",
                            color = Chanel.Black,
                            fontFamily = Chanel.Font,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                                .border(1.dp, Chanel.Black)
                                .background(Chanel.OffWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = cropped.asImageBitmap(),
                                contentDescription = "検出された表領域",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }

                    when {
                        isRecognizing -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                CircularProgressIndicator(color = Chanel.Black)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "表および図面番号を検出・認識しています…",
                                    fontFamily = Chanel.Font,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        errorMessage != null -> {
                            ErrorMessage(errorMessage.orEmpty())
                        }

                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Chanel.OffWhite)
                                    .border(1.dp, Chanel.Black)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = recognizedText.takeUnless { it.isNullOrBlank() }
                                        ?: "文字を認識できませんでした。",
                                    color = Chanel.TextMain,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActionButton(
                            text = "確認・登録へ",
                            onClick = {
                                pendingDraft = toDrawingDraft(
                                    editablePartNo,
                                    editableParts.map { RawPartRow(it.index, it.sym, it.partName, it.peaces) }
                                )
                                stage = CameraScreenStage.CONFIRM
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SubButton(
                                text = "再撮影",
                                onClick = {
                                    capturedBitmap = null
                                    croppedBitmap = null
                                    recognizedText = null
                                    errorMessage = null
                                    stage = CameraScreenStage.PREVIEW
                                },
                                modifier = Modifier.weight(1f)
                            )

                            SubButton(
                                text = "編集",
                                onClick = {
                                    stage = CameraScreenStage.EDIT
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            CameraScreenStage.EDIT -> {
                ScreenTitle("OCR結果の編集", bottomGap = 12.dp)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Chanel.OffWhite)
                            .border(1.dp, Chanel.Black)
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "図面番号 (PART No.)",
                                color = Chanel.Black,
                                fontFamily = Chanel.Font,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = editablePartNo,
                                onValueChange = { editablePartNo = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("PART No.") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Chanel.OffWhite)
                            .border(1.dp, Chanel.Black)
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "部品表 (パーツリスト)",
                                color = Chanel.Black,
                                fontFamily = Chanel.Font,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )

                            editableParts.forEachIndexed { index, part ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = part.index,
                                        onValueChange = { newVal ->
                                            editableParts = editableParts.toMutableList().also {
                                                it[index] = it[index].copy(index = newVal)
                                            }
                                        },
                                        modifier = Modifier.weight(0.6f),
                                        label = { Text("INDEX") },
                                        singleLine = true
                                    )

                                    OutlinedTextField(
                                        value = part.sym,
                                        onValueChange = { newVal ->
                                            editableParts = editableParts.toMutableList().also {
                                                it[index] = it[index].copy(sym = newVal)
                                            }
                                        },
                                        modifier = Modifier.weight(1.0f),
                                        label = { Text("SYM") },
                                        singleLine = true
                                    )

                                    OutlinedTextField(
                                        value = part.partName,
                                        onValueChange = { newVal ->
                                            editableParts = editableParts.toMutableList().also {
                                                it[index] = it[index].copy(partName = newVal)
                                            }
                                        },
                                        modifier = Modifier.weight(1.4f),
                                        label = { Text("PART NAME") },
                                        singleLine = true
                                    )

                                    OutlinedTextField(
                                        value = part.peaces,
                                        onValueChange = { newVal ->
                                            editableParts = editableParts.toMutableList().also {
                                                it[index] = it[index].copy(peaces = newVal)
                                            }
                                        },
                                        modifier = Modifier.weight(0.6f),
                                        label = { Text("PEACES") },
                                        singleLine = true
                                    )

                                    SubButton(
                                        text = "削除",
                                        onClick = {
                                            editableParts = editableParts.filterIndexed { i, _ -> i != index }
                                        }
                                    )
                                }
                            }

                            SubButton(
                                text = "＋ 行を追加",
                                onClick = { editableParts = editableParts + EditablePartRow() },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    ActionButton(
                        text = "完了",
                        onClick = {
                            recognizedText = RecognizedOcrData(editablePartNo, editableParts).toFormattedString()
                            stage = CameraScreenStage.RESULT
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CameraScreenStage.CONFIRM -> {
                val draft = pendingDraft
                if (draft != null) {
                    DrawingConfirmScreen(
                        initialDraft = draft,
                        onBackToResult = { stage = CameraScreenStage.RESULT },
                        onNextDrawing = { drawingItem ->
                            capturedBitmap = null
                            croppedBitmap = null
                            recognizedText = null
                            errorMessage = null
                            pendingDraft = null
                            onProceedToPickup(drawingItem)
                        },
                        onBusyChange = { busy -> isSubmitting = busy }
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRequiredContent(
    errorMessage: String?,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ErrorMessage(errorMessage ?: "図面を撮影するには、カメラへのアクセスを許可してください。")
        Spacer(modifier = Modifier.height(16.dp))
        ActionButton(
            text = "カメラを許可する",
            onClick = onRequestPermission
        )
    }
}

@Composable
private fun CameraPreviewContent(
    imageCapture: ImageCapture?,
    onImageCaptureReady: (ImageCapture) -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // カメラ領域（さっきまでの領域の大きさを完全に復元）
        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .aspectRatio(4f / 3f)
                .clipToBounds()
                .border(1.dp, Chanel.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FIT_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = CameraXPreview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                .build()

                            cameraProvider.unbindAll()
                            val camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture
                            )
                            boundCamera = camera
                            onImageCaptureReady(capture)

                            val scaleGestureDetector = ScaleGestureDetector(
                                ctx,
                                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                                        val cam = boundCamera ?: return false
                                        val zoomState = cam.cameraInfo.zoomState.value ?: return false
                                        val currentZoom = zoomState.zoomRatio
                                        val newZoom = (currentZoom * detector.scaleFactor)
                                            .coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                                        cam.cameraControl.setZoomRatio(newZoom)
                                        return true
                                    }
                                }
                            )
                            val tapGestureDetector = GestureDetector(
                                ctx,
                                object : GestureDetector.SimpleOnGestureListener() {
                                    override fun onSingleTapUp(e: MotionEvent): Boolean {
                                        val cam = boundCamera ?: return false
                                        val point = previewView.meteringPointFactory.createPoint(e.x, e.y)
                                        val action = FocusMeteringAction.Builder(
                                            point,
                                            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                        ).build()
                                        cam.cameraControl.startFocusAndMetering(action)
                                        return true
                                    }
                                }
                            )

                            previewView.setOnTouchListener { _, event ->
                                scaleGestureDetector.onTouchEvent(event)
                                if (!scaleGestureDetector.isInProgress) {
                                    tapGestureDetector.onTouchEvent(event)
                                }
                                true
                            }

                        } catch (e: Exception) {
                            onError("カメラの起動に失敗しました: ${e.message}")
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )
        }

        Spacer(modifier = Modifier.width(20.dp))

        // 右側に配置したシンプルで綺麗な撮影ボタン
        ActionButton(
            text = "撮影",
            onClick = {
                val capture = imageCapture ?: return@ActionButton
                capture.takePicture(
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            val bitmap = imageProxyToBitmap(image)
                            image.close()
                            onCaptured(bitmap)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            onError("撮影に失敗しました: ${exception.message}")
                        }
                    }
                )
            },
            modifier = Modifier.width(120.dp)
        )
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    val rotation = image.imageInfo.rotationDegrees
    return if (rotation != 0) {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } else {
        bitmap
    }
}
