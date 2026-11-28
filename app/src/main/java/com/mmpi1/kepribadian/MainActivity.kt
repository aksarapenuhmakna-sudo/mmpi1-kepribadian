package com.mmpi1.kepribadian

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mmpi1.kepribadian.data.Storage
import com.mmpi1.kepribadian.ui.MmpiApp
import com.mmpi1.kepribadian.ui.MmpiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Ganti dari tema splash ke tema aplikasi sebelum UI dibuat.
        setTheme(R.style.Theme_MMPI1)
        super.onCreate(savedInstanceState)
        val storage = Storage(applicationContext)
        setContent {
            MmpiTheme {
                MmpiApp(storage)
            }
        }
    }
}
