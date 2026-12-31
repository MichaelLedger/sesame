package dev.sesame

import android.security.NetworkSecurityPolicy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.net.URI

@Composable
fun ServerPrompt(previous: String?, emulator: Boolean, connect: (PhotoServer) -> Unit) {
    var input by rememberSaveable(previous) { mutableStateOf(previous.orEmpty()) }
    val server = remember(input) { PhotoServer.parse(input) }
    val allowed = server != null && NetworkSecurityPolicy.getInstance()
        .isCleartextTrafficPermitted(URI(server.origin).host)
    val focus = LocalFocusManager.current
    fun submit() {
        if (server != null && allowed) {
            focus.clearFocus()
            connect(server)
        }
    }

    Column(
        Modifier.safeDrawingPadding().imePadding().padding(top = 64.dp)
            .widthIn(max = 440.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(if (previous == null) "Connect to your Mac" else "Photos unavailable",
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            if (emulator) "On your Mac, start the server with npm run android:server and use the Android Emulator address."
            else "Join the same Wi-Fi as your Mac. In Terminal, start the server with npm run android:server and enter the device address it prints.",
            textAlign = TextAlign.Center
        )
        OutlinedTextField(
            value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Server address") },
            placeholder = { Text(if (emulator) PhotoServer.EMULATOR else "192.168.1.20:8787") },
            singleLine = true, isError = input.isNotBlank() && !allowed,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submit() })
        )
        if (input.isNotBlank() && !allowed) {
            Text(if (server == null) "Enter a private IPv4 address and optional port."
                else "Use the debug build for a local Wi-Fi connection.", color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = { submit() }, enabled = allowed) {
            Text(if (previous == null) "Connect" else "Retry")
        }
    }
}
