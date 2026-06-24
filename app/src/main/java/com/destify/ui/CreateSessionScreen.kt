package com.destify.ui

import android.location.Geocoder
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.destify.location.LocationHelper
import com.destify.network.ApiClient
import com.destify.network.CreateSessionBody
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun CreateSessionScreen(onSessionCreated: (String, String, Double, Double, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var destName by remember { mutableStateOf("") }
    var selectedDest by remember { mutableStateOf<LatLng?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Detect current location on screen load
    var myLocation by remember { mutableStateOf<LatLng?>(null) }
    LaunchedEffect(Unit) {
        val loc = LocationHelper.getCurrentLocation(context)
        if (loc != null) {
            myLocation = LatLng(loc.latitude, loc.longitude)
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(20.5937, 78.9629), 5f)
    }

    // Center map on user's location once detected
    LaunchedEffect(myLocation) {
        myLocation?.let {
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(it, 8f))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen map as background
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            onMapClick = { latLng ->
                selectedDest = latLng
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        try {
                            val geocoder = Geocoder(context, Locale.getDefault())
                            geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)
                        } catch (_: Exception) { null }
                    }
                    if (!result.isNullOrEmpty()) {
                        val addr = result[0]
                        destName = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: addr.featureName ?: ""
                    }
                }
            }
        ) {
            selectedDest?.let {
                Marker(state = MarkerState(position = it), title = destName.ifBlank { "Destination" })
            }
        }

        // Overlay controls at the top
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(16.dp)
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Your Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = destName, onValueChange = { destName = it },
                label = { Text("Search Destination (e.g. Manali)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            try {
                                val geocoder = Geocoder(context, Locale.getDefault())
                                geocoder.getFromLocationName(destName, 1)
                            } catch (_: Exception) { null }
                        }
                        if (!result.isNullOrEmpty()) {
                            val addr = result[0]
                            val pos = LatLng(addr.latitude, addr.longitude)
                            selectedDest = pos
                            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(pos, 12f))
                        } else {
                            Toast.makeText(context, "Location not found", Toast.LENGTH_SHORT).show()
                        }
                    }
                })
            )
            Spacer(Modifier.height(4.dp))
            Text("Search or tap on map", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }

        // Start Session button at the bottom
        Button(
            onClick = {
                if (name.isBlank()) { Toast.makeText(context, "Enter your name", Toast.LENGTH_SHORT).show(); return@Button }
                if (selectedDest == null) { Toast.makeText(context, "Select destination", Toast.LENGTH_SHORT).show(); return@Button }
                loading = true
                scope.launch {
                    try {
                        val body = CreateSessionBody(
                            hostName = name,
                            destName = destName,
                            destLat = selectedDest!!.latitude,
                            destLng = selectedDest!!.longitude
                        )
                        val session = ApiClient.service.createSession(body)
                        onSessionCreated(session.sessionId, name, session.destLat, session.destLng, session.destName)
                    } catch (e: Exception) {
                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                    loading = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .height(56.dp),
            enabled = !loading,
            shape = RoundedCornerShape(28.dp)
        ) {
            Text(if (loading) "Creating..." else "Start Session")
        }
    }
}
