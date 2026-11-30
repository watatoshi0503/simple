package com.example.simple.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simple.ui.app.ActionButton
import com.example.simple.ui.app.Chanel
import com.example.simple.ui.app.ScreenFrame
import com.example.simple.ui.app.ScreenTitle
import com.example.simple.ui.app.ScrollTable
import com.example.simple.ui.app.TableColumn
import com.example.simple.ui.data.SampleData
import com.example.simple.ui.model.DrawingItem

@Composable
fun DrawingPartsConfirmationScreen(
    selectedDrawing: DrawingItem,
    onBack: () -> Unit = {},
    onProceedToPickup: () -> Unit = {}
) {
    val parts = SampleData.partsForDrawing(selectedDrawing.drawingNumber)

    ScreenFrame(onBack = onBack) {
        ScreenTitle("図面・必要部品確認", bottomGap = 20.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.72f)
                    .fillMaxHeight()
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "選択中の図面",
                        color = Chanel.Black,
                        fontFamily = Chanel.Font,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("図面番号", color = Chanel.TextMuted, fontFamily = Chanel.Font)
                        Text(
                            selectedDrawing.drawingNumber,
                            color = Chanel.Black,
                            fontFamily = Chanel.Font,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "※ 表示数量はスタートボタン1回分です。",
                        color = Chanel.TextMuted,
                        fontFamily = Chanel.Font,
                        fontSize = 13.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1.28f)
                    .fillMaxHeight()
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "必要部品 (${parts.size}種類)",
                            color = Chanel.Black,
                            fontFamily = Chanel.Font,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )

                        ScrollTable(
                            columns = listOf(
                                TableColumn("INDEX", width = 80.dp, emphasized = true),
                                TableColumn("SYM"),
                                TableColumn("部品名"),
                                TableColumn("数量", width = 80.dp)
                            ),
                            rows = parts.map { listOf("${it.index}", it.sym, it.partName, "${it.quantity}") }
                        )
                    }

                    ActionButton(
                        text = "この内容で設置・開始へ進む",
                        onClick = onProceedToPickup,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
