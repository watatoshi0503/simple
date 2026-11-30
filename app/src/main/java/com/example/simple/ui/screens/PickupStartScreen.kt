package com.example.simple.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.simple.ui.app.SubButton
import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.model.PickupState

@Composable
fun PickupStartScreen(
    selectedDrawing: DrawingItem,
    pickupCount: Int,
    tabletInstalled: Boolean,
    equipmentReady: Boolean,
    pickupState: PickupState,
    onBack: () -> Unit = {},
    onToggleTabletInstalled: () -> Unit = {},
    onToggleEquipmentReady: () -> Unit = {},
    onStart: () -> Unit = {},
    onReturnHome: () -> Unit = {}
) {
    val canStart = tabletInstalled && equipmentReady && pickupState != PickupState.RUNNING

    val stateLabel = when (pickupState) {
        PickupState.IDLE -> "待機中"
        PickupState.READY -> "開始可能"
        PickupState.RUNNING -> "ピックアップ中"
        PickupState.COMPLETED -> "正常完了"
        PickupState.ALARM -> "異常停止"
    }

    ScreenFrame(onBack = onBack) {
        ScreenTitle("部品ピックアップ", bottomGap = 20.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.78f)
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("今回の実行回数", color = Chanel.TextMuted, fontFamily = Chanel.Font)
                        Text(
                            "${pickupCount}回",
                            color = Chanel.Black,
                            fontFamily = Chanel.Font,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1.22f)
                    .background(Chanel.OffWhite)
                    .border(1.dp, Chanel.Black)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "設備状態・開始操作",
                        color = Chanel.Black,
                        fontFamily = Chanel.Font,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("タブレット設置", color = Chanel.TextMuted, fontFamily = Chanel.Font)
                        Text(
                            if (tabletInstalled) "設置済み" else "未設置",
                            color = if (tabletInstalled) Chanel.Black else Chanel.Danger,
                            fontFamily = Chanel.Font,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("設備準備", color = Chanel.TextMuted, fontFamily = Chanel.Font)
                        Text(
                            if (equipmentReady) "準備完了" else "準備未完了",
                            color = if (equipmentReady) Chanel.Black else Chanel.Danger,
                            fontFamily = Chanel.Font,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ピックアップ状態", color = Chanel.TextMuted, fontFamily = Chanel.Font)
                        Text(
                            stateLabel,
                            color = Chanel.Black,
                            fontFamily = Chanel.Font,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubButton(
                            text = if (tabletInstalled) "設置解除" else "設置済みにする",
                            onClick = onToggleTabletInstalled,
                            modifier = Modifier.weight(1f)
                        )

                        SubButton(
                            text = if (equipmentReady) "未準備にする" else "準備完了にする",
                            onClick = onToggleEquipmentReady,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ActionButton(
                        text = if (pickupState == PickupState.COMPLETED) "もう一度スタート" else "スタート",
                        onClick = { if (canStart) onStart() },
                        modifier = Modifier.fillMaxWidth()
                    )

                    SubButton(
                        text = "ホームへ戻る",
                        onClick = onReturnHome,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
