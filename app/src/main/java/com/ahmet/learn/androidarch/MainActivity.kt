package com.ahmet.learn.androidarch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ahmet.learn.androidarch.home.AppShell
import com.ahmet.learn.androidarch.ui.theme.LearnandroidarchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LearnandroidarchTheme {
                AppShell()
            }
        }
    }
}
