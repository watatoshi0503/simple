package com.example.simple.ui.app

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.simple.network.BoxWeightResponse
import com.example.simple.network.NetworkConfig
import com.example.simple.network.fetchLatestWeights
import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.model.PickupState
import com.example.simple.ui.screens.CameraScreen
import com.example.simple.ui.screens.DrawingAndPartsScreen
import com.example.simple.ui.screens.DrawingPartsConfirmationScreen
import com.example.simple.ui.screens.DrawingSelectionScreen
import com.example.simple.ui.screens.PickupStartScreen
import kotlinx.coroutines.delay

/** アプリ内の全画面 */
private enum class Screen {
    LOGIN,
    FORGOT_PASSWORD,
    SELECT_MENU,

    // ユーザー管理
    USER_MENU,
    USER_REGISTER,
    USER_LIST,
    USER_REGISTER_COMPLETE,

    // 生産管理
    PRODUCTION_MENU,
    DRAWING_HISTORY,
    PARTS_COUNT,
    PARTS_PRICE_MENU,
    PARTS_PRICE_LIST,
    PARTS_REGISTER,
    PARTS_REGISTER_COMPLETE,

    // 図面読み取り（図面読取・部品ピックアップ）
    CAMERA,
    DRAWING_SELECTION,
    PARTS_CONFIRMATION,
    PICKUP_START
}

private fun backTarget(screen: Screen): Screen = when (screen) {
    Screen.LOGIN -> Screen.LOGIN
    Screen.FORGOT_PASSWORD -> Screen.LOGIN
    Screen.SELECT_MENU -> Screen.LOGIN
    Screen.USER_MENU -> Screen.SELECT_MENU
    Screen.USER_REGISTER -> Screen.USER_MENU
    Screen.USER_LIST -> Screen.USER_MENU
    Screen.USER_REGISTER_COMPLETE -> Screen.USER_MENU
    Screen.PRODUCTION_MENU -> Screen.SELECT_MENU
    Screen.DRAWING_HISTORY -> Screen.PRODUCTION_MENU
    Screen.PARTS_COUNT -> Screen.PRODUCTION_MENU
    Screen.PARTS_PRICE_MENU -> Screen.PRODUCTION_MENU
    Screen.PARTS_PRICE_LIST -> Screen.PARTS_PRICE_MENU
    Screen.PARTS_REGISTER -> Screen.PARTS_PRICE_MENU
    Screen.PARTS_REGISTER_COMPLETE -> Screen.PARTS_PRICE_MENU
    Screen.CAMERA -> Screen.SELECT_MENU
    Screen.DRAWING_SELECTION -> Screen.SELECT_MENU
    Screen.PARTS_CONFIRMATION -> Screen.DRAWING_SELECTION
    Screen.PICKUP_START -> Screen.PARTS_CONFIRMATION
}

@Composable
fun SimpleApp() {
    val context = LocalContext.current
    val store = remember { AppStore(context) }

    var screen by remember { mutableStateOf(Screen.LOGIN) }
    var errorMessage by remember { mutableStateOf("") }

    // 保存データ（HTML版の usersList / partsList 相当）
    val users = remember { mutableStateListOf<UserAccount>().apply { addAll(store.loadUsers()) } }
    val parts = remember { mutableStateListOf<PartEntry>().apply { addAll(store.loadParts()) } }

    // 機械内の部品個数（12マス）
    var percentages by remember { mutableStateOf(List(12) { "---" }) }

    // 3秒ごとの最新重量・残量データ通信（IP: 192.168.3.107）
    LaunchedEffect(Unit) {
        NetworkConfig.init(context)
        var receivedAtMillis = SystemClock.elapsedRealtime()
        var latestBoxes = emptyList<BoxWeightResponse>()
        while (true) {
            val result = fetchLatestWeights()
            val nowMillis = SystemClock.elapsedRealtime()
            result.fold(
                onSuccess = { response ->
                    latestBoxes = response
                    receivedAtMillis = nowMillis
                },
                onFailure = {
                    // エラー時は何もしないかそのまま維持
                }
            )
            val elapsedMillis = nowMillis - receivedAtMillis
            val firstBox = latestBoxes.firstOrNull()
            val newValue = if (firstBox != null) {
                val effAge = firstBox.ageSeconds + elapsedMillis / 1000.0
                if (effAge > 30.0) {
                    "---"
                } else if (firstBox.percent != null) {
                    "${firstBox.percent} %"
                } else {
                    String.format(java.util.Locale.US, "%.1f g", firstBox.weightG)
                }
            } else {
                "---"
            }

            percentages = percentages.toMutableList().also { list ->
                if (list.isNotEmpty()) {
                    list[0] = newValue
                }
            }

            delay(3000L)
        }
    }

    // 図面読み取り〜ピックアップの状態
    var selectedDrawing by remember { mutableStateOf<DrawingItem?>(null) }
    // 部品確認画面へ来た元の画面（戻るボタンで一つ前に戻すため）
    var confirmationOrigin by remember { mutableStateOf(Screen.CAMERA) }
    var pickupCount by remember { mutableIntStateOf(0) }
    var pickupState by remember { mutableStateOf(PickupState.IDLE) }
    var tabletInstalled by remember { mutableStateOf(false) }
    var equipmentReady by remember { mutableStateOf(true) }

    fun navigate(target: Screen) {
        screen = target
        errorMessage = ""
    }

    fun backTargetOf(current: Screen): Screen =
        if (current == Screen.PARTS_CONFIRMATION) confirmationOrigin else backTarget(current)

    fun refreshPickupState() {
        pickupState = if (tabletInstalled && equipmentReady) PickupState.READY else PickupState.IDLE
    }

    // 端末の戻る操作は、各画面の「戻る」ボタンと同じ動き（ログイン画面ではアプリ終了）
    BackHandler(enabled = screen != Screen.LOGIN) {
        navigate(backTargetOf(screen))
    }

    when (screen) {
        Screen.LOGIN -> LoginScreen(
            errorMessage = errorMessage,
            onLogin = { user, pass ->
                val found = users.any { it.username == user && it.password == pass }
                if (found) {
                    navigate(Screen.SELECT_MENU)
                } else {
                    errorMessage = "ユーザー名・パスワードが違います"
                }
            },
            onForgotPassword = { navigate(Screen.FORGOT_PASSWORD) }
        )

        Screen.FORGOT_PASSWORD -> ForgotPasswordScreen(
            errorMessage = errorMessage,
            onBack = { navigate(Screen.LOGIN) },
            onReset = { user, keyword, newPass, confirmPass ->
                val index = users.indexOfFirst { it.username == user && it.keyword == keyword }
                if (index < 0) {
                    errorMessage = "ユーザー名・合言葉が違います"
                } else if (newPass.isEmpty() || newPass != confirmPass) {
                    errorMessage = "パスワードが一致しません"
                } else {
                    users[index] = users[index].copy(password = newPass)
                    store.saveUsers(users.toList())
                    navigate(Screen.LOGIN)
                }
            }
        )

        Screen.SELECT_MENU -> SelectMenuScreen(
            onLogout = { navigate(Screen.LOGIN) },
            onDrawingReading = { navigate(Screen.CAMERA) },
            onProduction = { navigate(Screen.PRODUCTION_MENU) },
            onUserManagement = { navigate(Screen.USER_MENU) }
        )

        // ---- ユーザー管理 ----
        Screen.USER_MENU -> UserMenuScreen(
            onBack = { navigate(Screen.SELECT_MENU) },
            onUserList = { navigate(Screen.USER_LIST) },
            onUserRegister = { navigate(Screen.USER_REGISTER) }
        )

        Screen.USER_LIST -> UserListScreen(
            users = users,
            onBack = { navigate(Screen.USER_MENU) }
        )

        Screen.USER_REGISTER -> UserRegisterScreen(
            errorMessage = errorMessage,
            onBack = { navigate(Screen.USER_MENU) },
            onRegister = { user, pass, passConfirm, keyword, keywordConfirm ->
                if (user.isEmpty() || pass.isEmpty() || keyword.isEmpty() ||
                    pass != passConfirm || keyword != keywordConfirm
                ) {
                    errorMessage = "入力内容に誤りがあるか、確認用と一致しません"
                } else {
                    users.add(UserAccount(username = user, password = pass, keyword = keyword))
                    store.saveUsers(users.toList())
                    navigate(Screen.USER_REGISTER_COMPLETE)
                }
            }
        )

        Screen.USER_REGISTER_COMPLETE -> UserRegisterCompleteScreen(
            onBack = { navigate(Screen.USER_MENU) }
        )

        // ---- 生産管理 ----
        Screen.PRODUCTION_MENU -> ProductionMenuScreen(
            onBack = { navigate(Screen.SELECT_MENU) },
            onDrawingHistory = { navigate(Screen.DRAWING_HISTORY) },
            onPartsCount = { navigate(Screen.PARTS_COUNT) },
            onPartsPrice = { navigate(Screen.PARTS_PRICE_MENU) }
        )

        // 過去に登録した図面の一覧と部品表
        Screen.DRAWING_HISTORY -> DrawingAndPartsScreen(
            onBack = { navigate(Screen.PRODUCTION_MENU) }
        )

        Screen.PARTS_COUNT -> PartsCountScreen(
            percentages = percentages,
            onBack = { navigate(Screen.PRODUCTION_MENU) },
            onRecheck = { percentages = List(12) { "通信中" } }
        )

        Screen.PARTS_PRICE_MENU -> PartsPriceMenuScreen(
            onBack = { navigate(Screen.PRODUCTION_MENU) },
            onRegister = { navigate(Screen.PARTS_REGISTER) },
            onList = { navigate(Screen.PARTS_PRICE_LIST) }
        )

        Screen.PARTS_PRICE_LIST -> PartsPriceListScreen(
            parts = parts,
            onBack = { navigate(Screen.PARTS_PRICE_MENU) }
        )

        Screen.PARTS_REGISTER -> PartsRegisterScreen(
            errorMessage = errorMessage,
            onBack = { navigate(Screen.PARTS_PRICE_MENU) },
            onRegister = { name, price, count, unitPrice ->
                if (name.isNotEmpty() && price.isNotEmpty() && count.isNotEmpty() && unitPrice.isNotEmpty()) {
                    parts.add(
                        PartEntry(
                            name = name,
                            price = price,
                            count = count,
                            unitPrice = unitPrice,
                            current = "---"
                        )
                    )
                    store.saveParts(parts.toList())
                    navigate(Screen.PARTS_REGISTER_COMPLETE)
                } else {
                    errorMessage = "＊登録項目が正しく入力されていません"
                }
            }
        )

        Screen.PARTS_REGISTER_COMPLETE -> PartsRegisterCompleteScreen(
            onBack = { navigate(Screen.PARTS_PRICE_MENU) }
        )

        // ---- 図面読み取り・部品ピックアップ ----
        Screen.CAMERA -> CameraScreen(
            onBack = { navigate(Screen.SELECT_MENU) },
            onProceedToPickup = { drawing ->
                confirmationOrigin = Screen.CAMERA
                selectedDrawing = drawing
                pickupCount = 0
                pickupState = PickupState.IDLE
                navigate(Screen.PARTS_CONFIRMATION)
            }
        )

        Screen.DRAWING_SELECTION -> DrawingSelectionScreen(
            onBack = { navigate(Screen.SELECT_MENU) },
            onDrawingSelected = { drawing ->
                confirmationOrigin = Screen.DRAWING_SELECTION
                selectedDrawing = drawing
                pickupCount = 0
                pickupState = PickupState.IDLE
                navigate(Screen.PARTS_CONFIRMATION)
            }
        )

        Screen.PARTS_CONFIRMATION -> {
            val drawing = selectedDrawing
            if (drawing != null) {
                DrawingPartsConfirmationScreen(
                    selectedDrawing = drawing,
                    onBack = { navigate(confirmationOrigin) },
                    onProceedToPickup = {
                        refreshPickupState()
                        navigate(Screen.PICKUP_START)
                    }
                )
            } else {
                DrawingSelectionScreen(
                    onBack = { navigate(Screen.SELECT_MENU) },
                    onDrawingSelected = { drawingItem ->
                        selectedDrawing = drawingItem
                        navigate(Screen.PARTS_CONFIRMATION)
                    }
                )
            }
        }

        Screen.PICKUP_START -> {
            val drawing = selectedDrawing
            if (drawing != null) {
                PickupStartScreen(
                    selectedDrawing = drawing,
                    pickupCount = pickupCount,
                    tabletInstalled = tabletInstalled,
                    equipmentReady = equipmentReady,
                    pickupState = pickupState,
                    onBack = { navigate(Screen.PARTS_CONFIRMATION) },
                    onToggleTabletInstalled = {
                        tabletInstalled = !tabletInstalled
                        refreshPickupState()
                    },
                    onToggleEquipmentReady = {
                        equipmentReady = !equipmentReady
                        refreshPickupState()
                    },
                    onStart = {
                        if (tabletInstalled && equipmentReady) {
                            pickupState = PickupState.RUNNING

                            // 画面モックでは、PLC応答を待たず即時完了として扱う。
                            pickupCount += 1
                            pickupState = PickupState.COMPLETED
                        }
                    },
                    onReturnHome = { navigate(Screen.SELECT_MENU) }
                )
            } else {
                DrawingSelectionScreen(
                    onBack = { navigate(Screen.SELECT_MENU) },
                    onDrawingSelected = { drawingItem ->
                        selectedDrawing = drawingItem
                        navigate(Screen.PARTS_CONFIRMATION)
                    }
                )
            }
        }
    }
}
