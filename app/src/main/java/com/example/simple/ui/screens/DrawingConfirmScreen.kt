package com.example.simple.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simple.network.DrawingRegisterError
import com.example.simple.network.DrawingRegisterException
import com.example.simple.network.DrawingRegisterResult
import com.example.simple.network.NetworkConfig
import com.example.simple.network.registerDrawing
import com.example.simple.ui.app.ActionButton
import com.example.simple.ui.app.Chanel
import com.example.simple.ui.app.ErrorMessage
import com.example.simple.ui.app.ScreenTitle
import com.example.simple.ui.app.SubButton
import com.example.simple.ui.data.SampleData
import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.model.RequiredPart
import com.example.simple.ui.ocr.DrawingDraft
import com.example.simple.ui.ocr.DrawingDraftEditor
import com.example.simple.ui.ocr.OcrPartRow
import com.example.simple.ui.ocr.PartField
import kotlinx.coroutines.launch

private data class PartRowUi(
    val id: Long,
    val indexNoText: String,
    val quantityText: String
)

private sealed class RegisterState {
    object Idle : RegisterState()
    object Sending : RegisterState()
    data class Success(val result: DrawingRegisterResult) : RegisterState()
    data class Failed(val error: DrawingRegisterError, val attemptedDraft: DrawingDraft) : RegisterState()
}

internal fun canRetryImmediately(error: DrawingRegisterError): Boolean =
    error is DrawingRegisterError.Network || error is DrawingRegisterError.ServerError

internal fun displayMessageFor(error: DrawingRegisterError): String =
    when (error) {
        is DrawingRegisterError.AlreadyRegistered ->
            error.message + "\nすでに登録済みです。図面番号を直して再登録する場合は、図面番号を変えてください。"

        is DrawingRegisterError.PartCountMismatch ->
            error.message + "\n登録はされていますが件数が合いません。サーバー担当に確認してください。"

        else -> error.message
    }

@Composable
fun DrawingConfirmScreen(
    initialDraft: DrawingDraft,
    onBackToResult: () -> Unit,
    onNextDrawing: (DrawingItem) -> Unit = {},
    onBusyChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf(initialDraft) }
    var partRowsUi by remember {
        mutableStateOf(
            initialDraft.parts.mapIndexed { index, part ->
                PartRowUi(
                    id = index.toLong(),
                    indexNoText = part.indexNo?.toString().orEmpty(),
                    quantityText = part.quantity?.toString().orEmpty()
                )
            }
        )
    }
    var nextRowId by remember { mutableStateOf(initialDraft.parts.size.toLong()) }
    var registerState by remember { mutableStateOf<RegisterState>(RegisterState.Idle) }

    val warnings = remember(draft) { DrawingDraftEditor.warningsOf(draft) }
    val isBusy = registerState is RegisterState.Sending || registerState is RegisterState.Success
    val canSubmit = warnings.isEmpty() && !isBusy && when (val state = registerState) {
        is RegisterState.Failed -> canRetryImmediately(state.error) || draft != state.attemptedDraft
        else -> true
    }

    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isBusy) {
        onBusyChange(isBusy)
    }

    DisposableEffect(Unit) {
        onDispose { onBusyChange(false) }
    }

    var showResultDialog by remember { mutableStateOf(false) }
    LaunchedEffect(registerState) {
        showResultDialog = registerState is RegisterState.Success || registerState is RegisterState.Failed
    }

    fun updateIndexNoText(rowIndex: Int, text: String) {
        partRowsUi = partRowsUi.toMutableList().also {
            it[rowIndex] = it[rowIndex].copy(indexNoText = text)
        }
        draft = DrawingDraftEditor.withPartField(draft, rowIndex, PartField.INDEX_NO, text)
    }

    fun updateQuantityText(rowIndex: Int, text: String) {
        partRowsUi = partRowsUi.toMutableList().also {
            it[rowIndex] = it[rowIndex].copy(quantityText = text)
        }
        draft = DrawingDraftEditor.withPartField(draft, rowIndex, PartField.QUANTITY, text)
    }

    fun addRow() {
        draft = DrawingDraftEditor.addRow(draft)
        partRowsUi = partRowsUi + PartRowUi(id = nextRowId, indexNoText = "", quantityText = "")
        nextRowId += 1
    }

    fun deleteRow(rowIndex: Int) {
        draft = DrawingDraftEditor.deleteRow(draft, rowIndex)
        partRowsUi = partRowsUi.filterIndexed { index, _ -> index != rowIndex }
    }

    fun submit() {
        registerState = RegisterState.Sending
        coroutineScope.launch {
            val result = registerDrawing(draft)
            registerState = result.fold(
                onSuccess = { res ->
                    val requiredParts = draft.parts.mapIndexed { index, part ->
                        RequiredPart(
                            index = part.indexNo ?: (index + 1),
                            sym = part.sym,
                            partName = part.partName,
                            quantity = part.quantity ?: 1
                        )
                    }
                    SampleData.registerDrawingParts(draft.drawingNumber, requiredParts)
                    RegisterState.Success(res)
                },
                onFailure = { throwable ->
                    val error = (throwable as? DrawingRegisterException)?.error
                        ?: DrawingRegisterError.Unexpected(-1)
                    RegisterState.Failed(error, draft)
                }
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenTitle("図面情報の確認・登録", bottomGap = 20.dp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Chanel.OffWhite)
                .border(1.dp, Chanel.Black)
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "図面情報",
                    color = Chanel.Black,
                    fontFamily = Chanel.Font,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = draft.drawingNumber,
                    onValueChange = { draft = DrawingDraftEditor.withDrawingNumber(draft, it) },
                    label = { Text("図面番号") },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Chanel.OffWhite)
                .border(1.dp, Chanel.Black)
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "部品一覧",
                        color = Chanel.Black,
                        fontFamily = Chanel.Font,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${draft.parts.size}件",
                        color = Chanel.TextMuted,
                        fontFamily = Chanel.Font,
                        fontSize = 14.sp
                    )
                }

                draft.parts.forEachIndexed { index, part ->
                    key(partRowsUi[index].id) {
                        PartRowEditor(
                            part = part,
                            rowUi = partRowsUi[index],
                            enabled = !isBusy,
                            onIndexNoChange = { updateIndexNoText(index, it) },
                            onSymChange = { draft = DrawingDraftEditor.withPartField(draft, index, PartField.SYM, it) },
                            onPartNameChange = { draft = DrawingDraftEditor.withPartField(draft, index, PartField.PART_NAME, it) },
                            onQuantityChange = { updateQuantityText(index, it) },
                            onDelete = { deleteRow(index) }
                        )
                    }
                }

                SubButton(
                    text = "＋ 行を追加",
                    onClick = { addRow() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (warnings.isNotEmpty()) {
            ErrorMessage(warnings.joinToString("\n"))
        }

        RegisterResultPanel(
            registerState = registerState,
            drawingNumber = draft.drawingNumber,
            onNextDrawing = onNextDrawing
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubButton(
                text = "結果に戻る",
                onClick = onBackToResult,
                modifier = Modifier.weight(1f)
            )

            ActionButton(
                text = "登録",
                onClick = { if (canSubmit) submit() },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showResultDialog) {
        when (val state = registerState) {
            is RegisterState.Success -> AlertDialog(
                onDismissRequest = {},
                title = { Text("登録完了", fontFamily = Chanel.Font, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "図面の送信・登録が完了しました。\n(図面ID: ${state.result.drawingId}、部品数: ${state.result.partCount}件)",
                        fontFamily = Chanel.Font
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showResultDialog = false
                        onNextDrawing(DrawingItem(draft.drawingNumber))
                    }) {
                        Text("ピックアップへ", color = Chanel.Black, fontWeight = FontWeight.Bold)
                    }
                }
            )

            is RegisterState.Failed -> AlertDialog(
                onDismissRequest = { showResultDialog = false },
                title = { Text("登録に失敗しました", fontFamily = Chanel.Font, fontWeight = FontWeight.Bold) },
                text = { Text(displayMessageFor(state.error), fontFamily = Chanel.Font) },
                confirmButton = {
                    TextButton(onClick = { showResultDialog = false }) {
                        Text("閉じる", color = Chanel.Black)
                    }
                }
            )

            else -> Unit
        }
    }
}

@Composable
private fun PartRowEditor(
    part: OcrPartRow,
    rowUi: PartRowUi,
    enabled: Boolean,
    onIndexNoChange: (String) -> Unit,
    onSymChange: (String) -> Unit,
    onPartNameChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = rowUi.indexNoText,
            onValueChange = onIndexNoChange,
            label = { Text("INDEX") },
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(0.6f),
            singleLine = true
        )

        OutlinedTextField(
            value = part.sym,
            onValueChange = onSymChange,
            label = { Text("SYM") },
            enabled = enabled,
            modifier = Modifier.weight(1.0f),
            singleLine = true
        )

        OutlinedTextField(
            value = part.partName,
            onValueChange = onPartNameChange,
            label = { Text("PART NAME") },
            enabled = enabled,
            modifier = Modifier.weight(1.4f),
            singleLine = true
        )

        OutlinedTextField(
            value = rowUi.quantityText,
            onValueChange = onQuantityChange,
            label = { Text("個数") },
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(0.6f),
            singleLine = true
        )

        SubButton(
            text = "削除",
            onClick = onDelete,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun RegisterResultPanel(
    registerState: RegisterState,
    drawingNumber: String,
    onNextDrawing: (DrawingItem) -> Unit
) {
    when (registerState) {
        is RegisterState.Idle -> Unit

        is RegisterState.Sending -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "サーバーへ送信中…",
                color = Chanel.Black,
                fontFamily = Chanel.Font,
                fontSize = 14.sp
            )
            CircularProgressIndicator(color = Chanel.Black, modifier = Modifier.size(24.dp))
        }

        is RegisterState.Success -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "登録完了しました",
                color = Chanel.Black,
                fontFamily = Chanel.Font,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            ActionButton(
                text = "ピックアップへ進む",
                onClick = { onNextDrawing(DrawingItem(drawingNumber)) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        is RegisterState.Failed -> ErrorMessage(displayMessageFor(registerState.error))
    }
}
