# simple

生産管理システム（index.html）をAndroid(Jetpack Compose)にしたアプリ。
ログイン後の左端に「図面読み取り」ボタンがあり、src.zip の「図面読取・部品ピックアップ」をそのまま使います。

## 開く
Android Studio → Open → この `simple` フォルダを選択 → Gradle Sync

## 画面の流れ
ログイン → [図面読み取り | 生産管理 | ユーザー管理]
- 図面読み取り: カメラ撮影 → 表検出/OCR → 確認・登録 → 部品確認 → ピックアップ開始
- 生産管理: 過去の図面 / 機械内の部品個数 / 部品単価(登録・一覧)
- ユーザー管理: 登録者一覧 / ユーザー登録

初期ユーザー: `G1` / パスワード `G1` / 合言葉 `G1`

## 横画面固定
- AndroidManifest.xml: `screenOrientation="landscape"` + `configChanges`
- MainActivity.kt: `requestedOrientation = SCREEN_ORIENTATION_LANDSCAPE`
- targetSdk は 35 のまま（36にするとAndroid 16のタブレットで向き固定が無視されます）

## 図面読み取りのサーバー接続先
`app/src/main/java/com/example/simple/network/NetworkConfig.kt` の
`DEFAULT_HOST` / `DEFAULT_PORT`（既定 192.168.3.106:8000）
