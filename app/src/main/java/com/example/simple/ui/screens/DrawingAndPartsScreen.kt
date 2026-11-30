package com.example.simple.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simple.network.DrawingFetchException
import com.example.simple.network.fetchDrawingDetail as networkFetchDrawingDetail
import com.example.simple.network.fetchDrawingList as networkFetchDrawingList
import com.example.simple.ui.app.Chanel
import com.example.simple.ui.app.ErrorMessage
import com.example.simple.ui.app.ScreenFrame
import com.example.simple.ui.app.ScreenTitle
import com.example.simple.ui.app.ScrollTable
import com.example.simple.ui.app.SubButton
import com.example.simple.ui.app.TableColumn
import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.model.RequiredPart
import kotlinx.coroutines.launch

private sealed class DrawingListState {
    object Loading : DrawingListState()
    data class Loaded(val drawings: List<DrawingItem>) : DrawingListState()
    data class Failed(val message: String) : DrawingListState()
}

private sealed class DrawingDetailState {
    object Loading : DrawingDetailState()
    data class Loaded(val parts: List<RequiredPart>) : DrawingDetailState()
    data class Failed(val message: String) : DrawingDetailState()
}

private fun fetchFailureMessage(throwable: Throwable, fallback: String): String =
    (throwable as? DrawingFetchException)?.error?.message ?: fallback

@Composable
fun DrawingAndPartsScreen(
    onBack: () -> Unit = {},
    fetchDrawingList: suspend () -> Result<List<DrawingItem>> = { networkFetchDrawingList() },
    fetchDrawingDetail: suspend (String) -> Result<List<RequiredPart>> = { number -> networkFetchDrawingDetail(number) }
) {
    var searchText by remember { mutableStateOf("") }
    var selectedDrawing by remember { mutableStateOf<DrawingItem?>(null) }
    var listState by remember { mutableStateOf<DrawingListState>(DrawingListState.Loading) }
    val detailCache = remember { mutableStateMapOf<String, DrawingDetailState>() }

    val coroutineScope = rememberCoroutineScope()

    fun loadList() {
        listState = DrawingListState.Loading
        coroutineScope.launch {
            val result = fetchDrawingList()
            listState = result.fold(
                onSuccess = { drawings ->
                    if (selectedDrawing == null) {
                        selectedDrawing = drawings.firstOrNull()
                    }
                    DrawingListState.Loaded(drawings)
                },
                onFailure = { throwable ->
                    DrawingListState.Failed(fetchFailureMessage(throwable, "図面一覧を取得できませんでした。"))
                }
            )
        }
    }

    fun loadDetail(drawingNumber: String, force: Boolean) {
        if (!force && detailCache[drawingNumber] is DrawingDetailState.Loaded) return
        detailCache[drawingNumber] = DrawingDetailState.Loading
        coroutineScope.launch {
            val result = fetchDrawingDetail(drawingNumber)
            detailCache[drawingNumber] = result.fold(
                onSuccess = { DrawingDetailState.Loaded(it) },
                onFailure = { throwable ->
                    DrawingDetailState.Failed(fetchFailureMessage(throwable, "部品情報を取得できませんでした。"))
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        loadList()
    }

    val selectedDrawingNumber = selectedDrawing?.drawingNumber
    LaunchedEffect(selectedDrawingNumber) {
        selectedDrawingNumber?.let { loadDetail(it, force = false) }
    }

    val drawings = (listState as? DrawingListState.Loaded)?.drawings.orEmpty()
    val filteredDrawings = drawings.filter { drawing ->
        searchText.isBlank() || drawing.drawingNumber.contains(searchText, ignoreCase = true)
    }

    ScreenFrame(onBack = onBack) {
        ScreenTitle("過去の図面・部品一覧", bottomGap = 20.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.82f)
                    .fillMaxHeight()
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "図面一覧",
                        color = Chanel.Black,
                        fontFamily = Chanel.Font,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("図面番号で検索") },
                        singleLine = true
                    )

                    when (val s = listState) {
                        is DrawingListState.Loading -> Text("読み込み中…", fontFamily = Chanel.Font)
                        is DrawingListState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ErrorMessage(s.message)
                            SubButton(text = "再試行", onClick = { loadList() }, modifier = Modifier.fillMaxWidth())
                        }

                        is DrawingListState.Loaded -> if (s.drawings.isEmpty()) {
                            Text("登録されている図面がありません。", fontFamily = Chanel.Font, color = Chanel.TextMuted)
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredDrawings, key = { it.drawingNumber }) { drawing ->
                                    val isSelected = drawing.drawingNumber == selectedDrawing?.drawingNumber
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) Chanel.Gold else Chanel.White)
                                            .border(1.dp, Chanel.Black)
                                            .clickable { selectedDrawing = drawing }
                                            .padding(14.dp)
                                    ) {
                                        Text(
                                            text = drawing.drawingNumber,
                                            color = if (isSelected) Chanel.White else Chanel.TextMain,
                                            fontFamily = Chanel.Font,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1.18f)
                    .fillMaxHeight()
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "必要部品 ${selectedDrawingNumber?.let { "($it)" } ?: ""}",
                        color = Chanel.Black,
                        fontFamily = Chanel.Font,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val detailState = selectedDrawingNumber?.let { detailCache[it] }
                    when {
                        selectedDrawing == null -> Text("図面を選択してください。", fontFamily = Chanel.Font, color = Chanel.TextMuted)
                        detailState == null || detailState is DrawingDetailState.Loading -> Text("読み込み中…", fontFamily = Chanel.Font)
                        detailState is DrawingDetailState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ErrorMessage(detailState.message)
                            SubButton(text = "再試行", onClick = { selectedDrawingNumber.let { loadDetail(it, force = true) } }, modifier = Modifier.fillMaxWidth())
                        }

                        detailState is DrawingDetailState.Loaded -> if (detailState.parts.isEmpty()) {
                            Text("この図面には部品が登録されていません。", fontFamily = Chanel.Font, color = Chanel.TextMuted)
                        } else {
                            ScrollTable(
                                columns = listOf(
                                    TableColumn("INDEX", width = 80.dp, emphasized = true),
                                    TableColumn("SYM"),
                                    TableColumn("部品名"),
                                    TableColumn("数量", width = 80.dp)
                                ),
                                rows = detailState.parts.map { listOf("${it.index}", it.sym, it.partName, "${it.quantity}") }
                            )
                        }
                    }
                }
            }
        }
    }
}
