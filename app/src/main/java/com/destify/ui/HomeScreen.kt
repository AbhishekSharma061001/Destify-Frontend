package com.destify.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(onCreateSession: () -> Unit, onJoinSession: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Destify", fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Travel Together, Stay Connected", fontSize = 16.sp)
        Spacer(Modifier.height(48.dp))

        Button(onClick = onCreateSession, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Create Session", fontSize = 18.sp)
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onJoinSession, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Join Session", fontSize = 18.sp)
        }
    }
}
