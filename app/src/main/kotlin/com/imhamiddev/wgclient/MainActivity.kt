package com.imhamiddev.wgclient

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.imhamiddev.wgclient.ui.AppRoot
import com.imhamiddev.wgclient.ui.MainViewModel
import com.imhamiddev.wgclient.ui.WgTheme

class MainActivity : AppCompatActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            WgTheme { AppRoot(vm) }
        }
    }
}
