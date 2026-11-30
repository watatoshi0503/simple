package com.example.simple.network

import android.content.Context
import android.content.SharedPreferences

/**
 * サーバーおよびPLCのホスト・ポートを保持する。
 * SharedPreferencesに保存して端末ごとに変更できるようにしている。
 * 設定・接続確認画面の入力欄と値を共有する。
 */
object NetworkConfig {
    const val DEFAULT_HOST = "192.168.3.106"
    const val DEFAULT_PORT = "8000"

    const val DEFAULT_PLC_HOST = "192.168.3.149"
    const val DEFAULT_PLC_PORT = "1502"

    private const val PREFS_NAME = "network_config"
    private const val KEY_HOST = "server_host"
    private const val KEY_PORT = "server_port"
    private const val KEY_PLC_HOST = "plc_host"
    private const val KEY_PLC_PORT = "plc_port"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentHost = prefs.getString(KEY_HOST, null)
        if (currentHost == null || currentHost == "192.168.2.106" || currentHost == "192.168.3.107") {
            prefs.edit().putString(KEY_HOST, DEFAULT_HOST).apply()
        }
    }

    var host: String
        get() = if (::prefs.isInitialized) {
            prefs.getString(KEY_HOST, DEFAULT_HOST) ?: DEFAULT_HOST
        } else {
            DEFAULT_HOST
        }
        set(value) {
            if (::prefs.isInitialized) {
                prefs.edit().putString(KEY_HOST, value).apply()
            }
        }

    var port: String
        get() = if (::prefs.isInitialized) {
            prefs.getString(KEY_PORT, DEFAULT_PORT) ?: DEFAULT_PORT
        } else {
            DEFAULT_PORT
        }
        set(value) {
            if (::prefs.isInitialized) {
                prefs.edit().putString(KEY_PORT, value).apply()
            }
        }

    var plcHost: String
        get() = if (::prefs.isInitialized) {
            prefs.getString(KEY_PLC_HOST, DEFAULT_PLC_HOST) ?: DEFAULT_PLC_HOST
        } else {
            DEFAULT_PLC_HOST
        }
        set(value) {
            if (::prefs.isInitialized) {
                prefs.edit().putString(KEY_PLC_HOST, value).apply()
            }
        }

    var plcPort: String
        get() = if (::prefs.isInitialized) {
            prefs.getString(KEY_PLC_PORT, DEFAULT_PLC_PORT) ?: DEFAULT_PLC_PORT
        } else {
            DEFAULT_PLC_PORT
        }
        set(value) {
            if (::prefs.isInitialized) {
                prefs.edit().putString(KEY_PLC_PORT, value).apply()
            }
        }

    val baseUrl: String
        get() = "http://$host:$port"
}
