package com.example.simple.ui.app

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** 登録ユーザー（HTML版 usersList と同じ項目） */
data class UserAccount(
    val username: String,
    val password: String,
    val keyword: String
)

/** 登録部品（HTML版 partsList と同じ項目。値はすべて文字列で保持する） */
data class PartEntry(
    val name: String,
    val price: String,
    val count: String,
    val unitPrice: String,
    val current: String
)

/**
 * HTML版の localStorage 相当。SharedPreferences にJSONで保存する。
 */
class AppStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun loadUsers(): List<UserAccount> =
        load(KEY_USERS, object : TypeToken<List<UserAccount>>() {}.type)
            ?: listOf(UserAccount(username = "G1", password = "G1", keyword = "G1"))

    fun saveUsers(users: List<UserAccount>) {
        prefs.edit().putString(KEY_USERS, gson.toJson(users)).apply()
    }

    fun loadParts(): List<PartEntry> =
        load(KEY_PARTS, object : TypeToken<List<PartEntry>>() {}.type)
            ?: listOf(
                PartEntry(
                    name = "部品A",
                    price = "1000",
                    count = "10",
                    unitPrice = "100",
                    current = "5"
                )
            )

    fun saveParts(parts: List<PartEntry>) {
        prefs.edit().putString(KEY_PARTS, gson.toJson(parts)).apply()
    }

    private fun <T> load(key: String, type: java.lang.reflect.Type): List<T>? {
        val json = prefs.getString(key, null) ?: return null
        return try {
            gson.fromJson<List<T>>(json, type)
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val PREFS_NAME = "simple_app"
        const val KEY_USERS = "usersList"
        const val KEY_PARTS = "partsList"
    }
}
