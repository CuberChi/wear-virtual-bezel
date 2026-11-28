package com.cuberchi.virtualbezel

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.cuberchi.virtualbezel.bezel.isBezelServiceEnabled
import com.cuberchi.virtualbezel.data.SettingsStore
import com.cuberchi.virtualbezel.ui.BezelApp
import com.cuberchi.virtualbezel.ui.VirtualBezelTheme

class MainActivity : ComponentActivity() {

    private val serviceEnabled = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val store = SettingsStore.get(this)
        setContent {
            val enabled by serviceEnabled
            VirtualBezelTheme {
                BezelApp(
                    store = store,
                    serviceEnabled = enabled,
                    onOpenAccessibilitySettings = ::openAccessibilitySettings,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have just come back from the system accessibility screen.
        serviceEnabled.value = isBezelServiceEnabled()
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
            .onFailure {
                Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_SHORT).show()
            }
    }
}
