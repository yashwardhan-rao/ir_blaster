package dev.irblaster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.irblaster.ui.RemoteScreen
import dev.irblaster.ui.RemoteViewModel
import dev.irblaster.ui.TestFireScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ctx = LocalContext.current
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            MaterialTheme(colorScheme = scheme) {
                Surface {
                    val vm: RemoteViewModel = viewModel()
                    var findingFormat by remember { mutableStateOf(false) }
                    if (findingFormat) {
                        BackHandler { findingFormat = false }
                        Column {
                            TextButton(onClick = { findingFormat = false }, Modifier.safeDrawingPadding().padding(start = 8.dp)) {
                                Text("← Back to remote")
                            }
                            TestFireScreen(vm.ir, onConfirmed = { vm.setProtocol(it) }, saved = vm.current?.protocolId)
                        }
                    } else {
                        RemoteScreen(vm, onFindFormat = { findingFormat = true })
                    }
                }
            }
        }
    }
}
