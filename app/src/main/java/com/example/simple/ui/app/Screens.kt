package com.example.simple.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// ログイン関連
// ---------------------------------------------------------------------------

@Composable
fun LoginScreen(
    errorMessage: String,
    onLogin: (username: String, password: String) -> Unit,
    onForgotPassword: () -> Unit
) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    ScreenFrame {
        ScreenTitle("生産管理ログイン")
        FrameBox {
            FormField(
                label = "ユーザー名",
                value = user,
                onValueChange = { user = it },
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = { focusManager.moveFocus(FocusDirection.Down) }
                )
            )
            FormField(
                label = "パスワード",
                value = pass,
                onValueChange = { pass = it },
                password = true,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onNext = { onLogin(user, pass) },
                    onDone = { onLogin(user, pass) },
                    onGo = { onLogin(user, pass) },
                    onSend = { onLogin(user, pass) }
                )
            )
            ErrorMessage(errorMessage)
            ButtonBox { ActionButton("ログイン", onClick = { onLogin(user, pass) }) }
            LinkButton("パスワードを忘れた場合", onClick = onForgotPassword)
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    errorMessage: String,
    onBack: () -> Unit,
    onReset: (user: String, keyword: String, newPass: String, confirmPass: String) -> Unit
) {
    var user by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    ScreenFrame(onBack = onBack) {
        ScreenTitle("パスワード再設定")
        FrameBox {
            FormField(
                label = "ユーザー名",
                value = user,
                onValueChange = { user = it },
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "合言葉",
                value = keyword,
                onValueChange = { keyword = it },
                password = true,
                placeholder = "例）ペットの名前",
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "パスワード",
                value = newPass,
                onValueChange = { newPass = it },
                password = true,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "パスワード（確認）",
                value = confirmPass,
                onValueChange = { confirmPass = it },
                password = true,
                placeholder = "再度入力してください",
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onDone = { onReset(user, keyword, newPass, confirmPass) },
                    onGo = { onReset(user, keyword, newPass, confirmPass) }
                )
            )
            ErrorMessage(errorMessage)
            ButtonBox {
                ActionButton("再設定する", onClick = { onReset(user, keyword, newPass, confirmPass) })
            }
        }
    }
}

// ---------------------------------------------------------------------------
// ログイン後メニュー
// ---------------------------------------------------------------------------

@Composable
fun SelectMenuScreen(
    onLogout: () -> Unit,
    onDrawingReading: () -> Unit,
    onProduction: () -> Unit,
    onUserManagement: () -> Unit
) {
    ScreenFrame(onBack = onLogout, backLabel = "ログアウト") {
        // 左から「図面読み取り」「生産管理」「ユーザー管理」
        ChoiceContainer(topGap = 140.dp) {
            ChoiceCard("図面読み取り", onDrawingReading)
            ChoiceCard("生産管理", onProduction)
            ChoiceCard("ユーザー管理", onUserManagement)
        }
    }
}

// ---------------------------------------------------------------------------
// ユーザー管理
// ---------------------------------------------------------------------------

@Composable
fun UserMenuScreen(
    onBack: () -> Unit,
    onUserList: () -> Unit,
    onUserRegister: () -> Unit
) {
    ScreenFrame(onBack = onBack) {
        ScreenTitle("ユーザー管理", bottomGap = 140.dp)
        ChoiceContainer(topGap = 0.dp) {
            ChoiceCard("登録者一覧", onUserList)
            ChoiceCard("ユーザー登録", onUserRegister)
        }
    }
}

@Composable
fun UserListScreen(
    users: List<UserAccount>,
    onBack: () -> Unit
) {
    ScreenFrame(onBack = onBack) {
        ScreenTitle("登録者一覧", bottomGap = 40.dp)
        ScrollTable(
            columns = listOf(
                TableColumn("番号", width = 70.dp, emphasized = true),
                TableColumn("登録ユーザー名")
            ),
            rows = users.mapIndexed { index, user -> listOf("${index + 1}", user.username) }
        )
    }
}

@Composable
fun UserRegisterScreen(
    errorMessage: String,
    onBack: () -> Unit,
    onRegister: (user: String, pass: String, passConfirm: String, keyword: String, keywordConfirm: String) -> Unit
) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var passConfirm by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var keywordConfirm by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    ScreenFrame(onBack = onBack) {
        ScreenTitle("ユーザー登録")
        FrameBox {
            FormField(
                label = "ユーザー名",
                value = user,
                onValueChange = { user = it },
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "パスワード",
                value = pass,
                onValueChange = { pass = it },
                password = true,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "パスワード（確認）",
                value = passConfirm,
                onValueChange = { passConfirm = it },
                password = true,
                placeholder = "再度入力してください",
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "合言葉",
                value = keyword,
                onValueChange = { keyword = it },
                password = true,
                placeholder = "例）ペットの名前",
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            FormField(
                label = "合言葉（確認）",
                value = keywordConfirm,
                onValueChange = { keywordConfirm = it },
                password = true,
                placeholder = "再度入力してください",
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onDone = { onRegister(user, pass, passConfirm, keyword, keywordConfirm) },
                    onGo = { onRegister(user, pass, passConfirm, keyword, keywordConfirm) }
                )
            )
            ErrorMessage(errorMessage)
            ButtonBox {
                ActionButton(
                    "登録する",
                    onClick = { onRegister(user, pass, passConfirm, keyword, keywordConfirm) }
                )
            }
        }
    }
}

@Composable
fun UserRegisterCompleteScreen(onBack: () -> Unit) {
    ScreenFrame(onBack = onBack) {
        CompleteBox("登録が完了しました", onBack)
    }
}

// ---------------------------------------------------------------------------
// 生産管理
// ---------------------------------------------------------------------------

@Composable
fun ProductionMenuScreen(
    onBack: () -> Unit,
    onDrawingHistory: () -> Unit,
    onPartsCount: () -> Unit,
    onPartsPrice: () -> Unit
) {
    ScreenFrame(onBack = onBack) {
        ScreenTitle("生産管理画面", bottomGap = 140.dp)
        ChoiceContainer(topGap = 0.dp) {
            ChoiceCard("過去の図面", onDrawingHistory)
            ChoiceCard("機械内の部品個数", onPartsCount)
            ChoiceCard("部品単価", onPartsPrice)
        }
    }
}

@Composable
fun PartsCountScreen(
    percentages: List<String>,
    onBack: () -> Unit,
    onRecheck: () -> Unit
) {
    ScreenFrame(
        onBack = onBack,
        bottomRight = {
            SubButton(
                text = "再検査",
                onClick = onRecheck,
                modifier = Modifier.height(90.dp)
            )
        }
    ) {
        ScreenTitle("機械内の部品個数", bottomGap = 40.dp)
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 790.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            percentages.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    rowItems.forEach { value ->
                        val displayText = when {
                            value.contains("%") || value.contains("g") || value.contains("G") || value == "---" || value == "－" -> value
                            value.toIntOrNull() != null || value.toDoubleOrNull() != null -> "$value %"
                            else -> value
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(67.dp)
                                .background(Chanel.White)
                                .border(1.dp, Chanel.Black)
                                .padding(end = 20.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = displayText,
                                color = Chanel.Black,
                                fontFamily = Chanel.Font,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 部品単価
// ---------------------------------------------------------------------------

@Composable
fun PartsPriceMenuScreen(
    onBack: () -> Unit,
    onRegister: () -> Unit,
    onList: () -> Unit
) {
    ScreenFrame(onBack = onBack) {
        ScreenTitle("部品単価画面", bottomGap = 140.dp)
        ChoiceContainer(topGap = 0.dp) {
            ChoiceCard("部品単価登録", onRegister)
            ChoiceCard("部品単価一覧", onList)
        }
    }
}

@Composable
fun PartsPriceListScreen(
    parts: List<PartEntry>,
    onBack: () -> Unit
) {
    ScreenFrame(onBack = onBack) {
        ScreenTitle("部品単価図面一覧", bottomGap = 35.dp)
        ScrollTable(
            columns = listOf(
                TableColumn("部品名"),
                TableColumn("購入金額"),
                TableColumn("購入部品数"),
                TableColumn("1部品の値段"),
                TableColumn("現在の個数")
            ),
            rows = parts.map { listOf(it.name, it.price, it.count, it.unitPrice, it.current) }
        )
    }
}

/** 数値入力欄（type="number" 相当）に入れてよい文字だけ通す */
private fun String.numericOnly(): String = filter { it.isDigit() || it == '.' || it == '-' || it == '+' || it == 'e' || it == 'E' }

@Composable
fun PartsRegisterScreen(
    errorMessage: String,
    onBack: () -> Unit,
    onRegister: (name: String, price: String, count: String, unitPrice: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("") }
    val unitPrice = calcUnitPrice(price, count)

    ScreenFrame(
        onBack = onBack,
        bottomRight = {
            ActionButton(
                text = "登録",
                onClick = { onRegister(name, price, count, unitPrice) },
                minWidth = 110.dp,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    ) {
        ScreenTitle("部品単価登録", bottomGap = 40.dp)

        val columns = listOf(
            TableColumn("部品名"),
            TableColumn("購入金額"),
            TableColumn("購入部品数"),
            TableColumn("1部品の値段（自動計算）")
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
        ) {
            TableHeaderRow(columns)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                TableCell(width = null, background = Chanel.White, lineColor = Chanel.BorderLight, leftLine = true) {
                    ChanelTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "手打ち入力",
                        bare = true
                    )
                }
                TableCell(width = null, background = Chanel.White, lineColor = Chanel.BorderLight, leftLine = false) {
                    ChanelTextField(
                        value = price,
                        onValueChange = { price = it.numericOnly() },
                        placeholder = "手打ち入力",
                        keyboardType = KeyboardType.Decimal,
                        bare = true
                    )
                }
                TableCell(width = null, background = Chanel.White, lineColor = Chanel.BorderLight, leftLine = false) {
                    ChanelTextField(
                        value = count,
                        onValueChange = { count = it.numericOnly() },
                        placeholder = "手打ち入力",
                        keyboardType = KeyboardType.Decimal,
                        bare = true
                    )
                }
                TableCell(width = null, background = Chanel.AutoCell, lineColor = Chanel.BorderLight, leftLine = false) {
                    ChanelTextField(
                        value = unitPrice,
                        onValueChange = {},
                        placeholder = "自動計算",
                        readOnly = true,
                        bare = true,
                        bold = true
                    )
                }
            }
        }

        ErrorMessage(errorMessage)
    }
}

@Composable
fun PartsRegisterCompleteScreen(onBack: () -> Unit) {
    ScreenFrame(onBack = onBack) {
        CompleteBox("登録されました", onBack)
    }
}
