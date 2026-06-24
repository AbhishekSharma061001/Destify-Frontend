package com.destify.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.destify.location.LocationHelper
import com.destify.network.ApiClient
import com.destify.network.JoinSessionBody
import kotlinx.coroutines.launch

@Composable
fun JoinSessionScreen(onJoined: (String, String, Double, Double, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Detect current location on screen load
    var locationReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val loc = LocationHelper.getCurrentLocation(context)
        locationReady = loc != null
        if (loc == null) {
            Toast.makeText(context, "Unable to detect location", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Join Session", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(32.dp))

        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Your Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = code, onValueChange = { code = it.uppercase().take(6) },
            label = { Text("Session Code") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
        )
        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                if (name.isBlank()) { Toast.makeText(context, "Enter name", Toast.LENGTH_SHORT).show(); return@Button }
                if (code.length != 6) { Toast.makeText(context, "Enter 6-char code", Toast.LENGTH_SHORT).show(); return@Button }
                loading = true
                scope.launch {
                    // Ensure we have location before joining
                    val loc = LocationHelper.getCurrentLocation(context)
                    if (loc == null) {
                        Toast.makeText(context, "Location unavailable. Enable GPS.", Toast.LENGTH_SHORT).show()
                        loading = false
                        return@launch
                    }
                    try {
                        val session = ApiClient.service.joinSession(code, JoinSessionBody(name))
                        onJoined(session.sessionId, name, session.destLat, session.destLng, session.destName)
                    } catch (_: Exception) {
                        Toast.makeText(context, "Invalid code or network error", Toast.LENGTH_SHORT).show()
                    }
                    loading = false
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = !loading,
            shape = RoundedCornerShape(12.dp)
        ) { Text(if (loading) "Joining..." else "Join") }
    }
}
