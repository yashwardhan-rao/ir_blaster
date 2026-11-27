package dev.irblaster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.irblaster.ir.ConsumerIrTransmitter
import dev.irblaster.ui.TestFireScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val ir = ConsumerIrTransmitter(this)
        val prefs = getSharedPreferences("irblaster", MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface {
                    var saved by remember { mutableStateOf(prefs.getString("found_protocol", null)) }
                    TestFireScreen(ir, onConfirmed = {
                        prefs.edit().putString("found_protocol", it).apply()
                        saved = it
                    }, saved = saved)
                }
            }
        }
    }
}
