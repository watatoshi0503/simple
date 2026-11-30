package com.example.simple

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.simple.network.NetworkConfig
import com.example.simple.ui.app.SimpleApp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 横画面固定（AndroidManifest.xml の screenOrientation と二重で指定）。
        // 端末の自動回転がONでも縦向きにはならず、回転してもActivityは作り直されない。
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        NetworkConfig.init(applicationContext)

        enableEdgeToEdge()

        setContent {
            SimpleApp()
        }
    }
}
