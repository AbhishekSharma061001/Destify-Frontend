package com.destify

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.destify.ui.CreateSessionScreen
import com.destify.ui.HomeScreen
import com.destify.ui.JoinSessionScreen
import com.destify.ui.MapScreen
import java.net.URLEncoder
import java.net.URLDecoder

class MainActivity : ComponentActivity() {

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* permissions granted or denied — screens handle the fallback */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )

        setContent {
            MaterialTheme {
                Surface {
                    val navController = rememberNavController()
                    NavHost(navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                onCreateSession = { navController.navigate("create") },
                                onJoinSession = { navController.navigate("join") }
                            )
                        }
                        composable("create") {
                            CreateSessionScreen { sessionId, name, destLat, destLng, destName ->
                                val encoded = URLEncoder.encode(destName, "UTF-8")
                                navController.navigate("map/$sessionId/$name/$destLat/$destLng/$encoded")
                            }
                        }
                        composable("join") {
                            JoinSessionScreen { sessionId, name, destLat, destLng, destName ->
                                val encoded = URLEncoder.encode(destName, "UTF-8")
                                navController.navigate("map/$sessionId/$name/$destLat/$destLng/$encoded")
                            }
                        }
                        composable(
                            "map/{sessionId}/{name}/{destLat}/{destLng}/{destName}",
                            arguments = listOf(
                                navArgument("sessionId") { type = NavType.StringType },
                                navArgument("name") { type = NavType.StringType },
                                navArgument("destLat") { type = NavType.StringType },
                                navArgument("destLng") { type = NavType.StringType },
                                navArgument("destName") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val args = backStackEntry.arguments!!
                            MapScreen(
                                sessionId = args.getString("sessionId")!!,
                                userName = args.getString("name")!!,
                                destLat = args.getString("destLat")!!.toDouble(),
                                destLng = args.getString("destLng")!!.toDouble(),
                                destName = URLDecoder.decode(args.getString("destName")!!, "UTF-8"),
                                onLeave = {
                                    navController.popBackStack("home", inclusive = false)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
