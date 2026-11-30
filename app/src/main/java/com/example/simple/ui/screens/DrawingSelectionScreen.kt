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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simple.ui.app.ActionButton
import com.example.simple.ui.app.Chanel
import com.example.simple.ui.app.ScreenFrame
import com.example.simple.ui.app.ScreenTitle
import com.example.simple.ui.data.SampleData
import com.example.simple.ui.model.DrawingItem

@Composable
fun DrawingSelectionScreen(
    drawings: List<DrawingItem> = SampleData.drawings,
    onBack: () -> Unit = {},
    onDrawingSelected: (DrawingItem) -> Unit = {}
) {
    var searchText by remember { mutableStateOf("") }
    var selectedDrawing by remember { mutableStateOf<DrawingItem?>(null) }

    val filteredDrawings = drawings.filter { drawing ->
        searchText.isBlank() || drawing.drawingNumber.contains(searchText, ignoreCase = true)
    }

    ScreenFrame(onBack = onBack) {
        ScreenTitle("図面選択", bottomGap = 20.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight()
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "図面一覧 (${filteredDrawings.size}件)",
                        color = Chanel.Black,
                        fontFamily = Chanel.Font,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("検索") },
                        placeholder = { Text("例：DWG-001") },
                        singleLine = true
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = filteredDrawings,
                            key = { it.drawingNumber }
                        ) { drawing ->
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

            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .fillMaxHeight()
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "選択内容",
                            color = Chanel.Black,
                            fontFamily = Chanel.Font,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (selectedDrawing == null) {
                            Text(
                                text = "左側の一覧から図面を1件選択してください。",
                                color = Chanel.TextMuted,
                                fontFamily = Chanel.Font,
                                fontSize = 14.sp
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("図面番号", color = Chanel.TextMuted, fontFamily = Chanel.Font)
                                Text(
                                    selectedDrawing!!.drawingNumber,
                                    color = Chanel.Black,
                                    fontFamily = Chanel.Font,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    ActionButton(
                        text = "この図面を選択",
                        onClick = { selectedDrawing?.let(onDrawingSelected) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
