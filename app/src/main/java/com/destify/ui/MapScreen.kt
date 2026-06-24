package com.destify.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.destify.location.LocationHelper
import com.destify.network.ApiClient
import com.destify.network.SocketManager
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class MemberRoute(val name: String, val points: List<LatLng>, val distanceKm: String, val durationMin: String)

@Composable
fun MapScreen(sessionId: String, userName: String, destLat: Double, destLng: Double, destName: String, onLeave: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val destPosition = LatLng(destLat, destLng)

    var myPosition by remember { mutableStateOf<LatLng?>(null) }
    var memberRoutes by remember { mutableStateOf<List<MemberRoute>>(emptyList()) }
    var myRoute by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var infoText by remember { mutableStateOf("Session: $sessionId | $destName") }
    val memberLocations = remember { mutableStateMapOf<String, LatLng>() }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(destPosition, 7f)
    }

    // Fetch GPS location, then route + connect socket
    LaunchedEffect(Unit) {
        val loc = LocationHelper.getCurrentLocation(context)
        if (loc == null) {
            Toast.makeText(context, "Unable to get location", Toast.LENGTH_SHORT).show()
            return@LaunchedEffect
        }
        val currentPos = LatLng(loc.latitude, loc.longitude)
        myPosition = currentPos

        // Fetch my own route
        try {
            val route = withContext(Dispatchers.IO) {
                ApiClient.service.getRoute(loc.latitude, loc.longitude, destLat, destLng)
            }
            myRoute = route.coordinates.map { LatLng(it[1], it[0]) }
            infoText = "Session: $sessionId | $destName | ${route.distanceKm} km | ${route.durationMin} min"

            val bounds = LatLngBounds.Builder()
                .include(currentPos)
                .include(destPosition)
                .build()
            cameraPositionState.move(CameraUpdateFactory.newLatLngBounds(bounds, 100))
        } catch (_: Exception) {
            infoText = "Session: $sessionId | $destName | Route unavailable"
        }

        // Connect socket
        SocketManager.connect()
        SocketManager.joinRoom(sessionId, userName)
        SocketManager.sendLocation(sessionId, userName, loc.latitude, loc.longitude)

        // Listen for other members' locations
        SocketManager.on("broadcast-location") { args ->
            try {
                val data = args[0] as JSONObject
                val name = data.getString("name")
                val lat = data.getDouble("lat")
                val lng = data.getDouble("lng")
                if (name != userName) {
                    memberLocations[name] = LatLng(lat, lng)
                    // Fetch route for this member
                    scope.launch {
                        try {
                            val route = withContext(Dispatchers.IO) {
                                ApiClient.service.getRoute(lat, lng, destLat, destLng)
                            }
                            val points = route.coordinates.map { LatLng(it[1], it[0]) }
                            memberRoutes = memberRoutes.filter { it.name != name } +
                                MemberRoute(name, points, route.distanceKm, route.durationMin)
                        } catch (_: Exception) {}
                    }
                }
            } catch (_: Exception) {}
        }

        SocketManager.on("member-joined") { args ->
            try {
                val data = args[0] as JSONObject
                val name = data.getString("name")
                scope.launch {
                    Toast.makeText(context, "$name joined!", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {}
        }

        SocketManager.on("member-left") { args ->
            try {
                val data = args[0] as JSONObject
                val name = data.getString("name")
                memberLocations.remove(name)
                memberRoutes = memberRoutes.filter { it.name != name }
                scope.launch {
                    Toast.makeText(context, "$name left the session", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {}
        }

        SocketManager.on("you-arrived") { _ ->
            scope.launch { Toast.makeText(context, "🎉 You've arrived at $destName!", Toast.LENGTH_LONG).show() }
        }

        SocketManager.on("broadcast-alert") { args ->
            try {
                val data = args[0] as JSONObject
                val name = data.getString("name")
                val msg = data.getString("message")
                if (name != userName) {
                    scope.launch { Toast.makeText(context, "🚨 $msg", Toast.LENGTH_LONG).show() }
                }
            } catch (_: Exception) {}
        }
    }

    // Continuous location tracking — updates marker, route + broadcasts to session members
    LaunchedEffect(Unit) {
        var lastRouteUpdateLat = 0.0
        var lastRouteUpdateLng = 0.0
        LocationHelper.locationUpdates(context).collectLatest { loc ->
            val newPos = LatLng(loc.latitude, loc.longitude)
            myPosition = newPos
            SocketManager.sendLocation(sessionId, userName, loc.latitude, loc.longitude)

            // Re-fetch route if moved significantly (>500m from last route fetch)
            val distMoved = haversineDistance(loc.latitude, loc.longitude, lastRouteUpdateLat, lastRouteUpdateLng)
            if (distMoved > 0.5) {
                lastRouteUpdateLat = loc.latitude
                lastRouteUpdateLng = loc.longitude
                try {
                    val route = withContext(Dispatchers.IO) {
                        ApiClient.service.getRoute(loc.latitude, loc.longitude, destLat, destLng)
                    }
                    myRoute = route.coordinates.map { LatLng(it[1], it[0]) }
                    infoText = "Session: $sessionId | $destName | ${route.distanceKm} km | ${route.durationMin} min"
                } catch (_: Exception) {}
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            SocketManager.leaveRoom(sessionId, userName)
            SocketManager.disconnect()
            SocketManager.off("broadcast-location")
            SocketManager.off("member-joined")
            SocketManager.off("member-left")
            SocketManager.off("you-arrived")
            SocketManager.off("broadcast-alert")
        }
    }

    var showLeaveDialog by remember { mutableStateOf(false) }

    // Leave confirmation dialog
    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave Session") },
            text = { Text("Are you sure you want to end the session?") },
            confirmButton = {
                TextButton(onClick = {
                    showLeaveDialog = false
                    SocketManager.leaveRoom(sessionId, userName)
                    SocketManager.disconnect()
                    onLeave()
                }) { Text("Yes, Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Info bar
        Text(
            text = infoText,
            modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.8f)).padding(12.dp),
            color = Color.White, fontSize = 13.sp
        )

        // Map
        GoogleMap(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            cameraPositionState = cameraPositionState
        ) {
            // My location (bike icon)
            myPosition?.let { pos ->
                Marker(
                    state = MarkerState(position = pos),
                    title = "You ($userName)",
                    icon = bikeIcon()
                )
            }

            // Destination marker (red)
            Marker(
                state = MarkerState(position = destPosition),
                title = destName
            )

            // Other members (bike icons)
            memberLocations.forEach { (memberName, pos) ->
                Marker(
                    state = MarkerState(position = pos),
                    title = memberName,
                    icon = bikeIcon()
                )
            }

            // My route (blue)
            if (myRoute.isNotEmpty()) {
                Polyline(points = myRoute, color = Color.Blue, width = 12f)
            }

            // Other members' routes (distinct colors)
            val routeColors = listOf(Color.Red, Color(0xFF4CAF50), Color(0xFFFF9800), Color.Magenta, Color.Cyan)
            memberRoutes.forEachIndexed { index, route ->
                if (route.name != userName) {
                    Polyline(
                        points = route.points,
                        color = routeColors[index % routeColors.size],
                        width = 8f
                    )
                }
            }
        }

        // Legend
        if (memberRoutes.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color.White).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("You", color = Color.Blue, fontSize = 12.sp)
                val routeColors = listOf(Color.Red, Color(0xFF4CAF50), Color(0xFFFF9800), Color.Magenta, Color.Cyan)
                memberRoutes.filter { it.name != userName }.forEachIndexed { index, route ->
                    Text("${route.name} (${route.distanceKm}km)", color = routeColors[index % routeColors.size], fontSize = 12.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.8f)).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    SocketManager.sendAlert(sessionId, userName, "$userName sent an alert!")
                    Toast.makeText(context, "Alert sent!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) { Text("🚨 Alert") }

            OutlinedButton(
                onClick = { showLeaveDialog = true },
                modifier = Modifier.weight(1f)
            ) { Text("Leave Session") }
        }
    }
}

@Composable
private fun bikeIcon(): BitmapDescriptor {
    val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        textSize = 80f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }
    canvas.drawText("🏍️", 60f, 90f, paint)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

private fun haversineDistance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
        Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
        Math.sin(dLng / 2) * Math.sin(dLng / 2)
    return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}
