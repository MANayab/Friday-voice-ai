package io.github.manayab.friday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.manayab.friday.core.commands.CommandRouteResult
import io.github.manayab.friday.core.commands.FridayCommandRouter
import io.github.manayab.friday.core.tools.FlashlightOffTool
import io.github.manayab.friday.core.tools.FlashlightOnTool
import io.github.manayab.friday.core.tools.ToolRegistry
import io.github.manayab.friday.core.tools.ToolResult
import io.github.manayab.friday.core.tools.TimerTool

class MainActivity : ComponentActivity() {
    private var resultMessage by mutableStateOf("Type a command, then tap Run.")
    private var timerScheduler: AndroidTimerScheduler? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scheduler = AndroidTimerScheduler()
        timerScheduler = scheduler

        setContent {
            var command by remember { mutableStateOf("") }
            val router = remember { FridayCommandRouter() }
            val registry = remember {
                val flashlight = AndroidFlashlightController(this)
                ToolRegistry().apply {
                    register(FlashlightOnTool(flashlight))
                    register(FlashlightOffTool(flashlight))
                    register(TimerTool(scheduler) { resultMessage = "Timer finished." })
                }
            }

            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Friday command test", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(
                            value = command,
                            onValueChange = { command = it },
                            label = { Text("English, Hindi or Hinglish command") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Button(onClick = {
                            resultMessage = when (val routed = router.route(command)) {
                                is CommandRouteResult.Routed -> when (
                                    val result = registry.execute(routed.call)
                                ) {
                                    is ToolResult.Success -> result.message
                                    is ToolResult.Error -> "Error: ${result.reason}"
                                    is ToolResult.Denied -> "Denied: ${result.reason}"
                                }
                                is CommandRouteResult.Ambiguous -> "Not run: ${routed.reason}"
                                CommandRouteResult.Unknown -> "Not run: I did not understand that command."
                            }
                        }) {
                            Text("Run")
                        }
                        Text(resultMessage, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Timer is in-process and may stop if Friday is closed or its process is stopped. No background service is included.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        timerScheduler?.cancel()
        timerScheduler = null
        super.onDestroy()
    }
}
