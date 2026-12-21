package com.luminascan.app

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.luminascan.app.feature.batch.BatchScreen
import com.luminascan.app.feature.batch.BatchViewModel
import com.luminascan.app.feature.camera.CameraScreen
import com.luminascan.app.feature.camera.CameraViewModel
import com.luminascan.app.feature.editor.EditorScreen
import com.luminascan.app.feature.editor.EditorViewModel
import com.luminascan.app.feature.home.HomeScreen
import com.luminascan.app.feature.home.HomeViewModel
import com.luminascan.app.ui.theme.LuminaTheme

/**
 * 单 Activity 入口。
 *
 * @author AI-Generated
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            LuminaTheme {
                LuminaNavHost()
            }
        }
    }
}

/**
 * 应用导航图：首页、相机、编辑页。
 *
 * @author AI-Generated
 */
@Composable
fun LuminaNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val application = context.applicationContext as Application
    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.factory(application)
            )
            HomeScreen(
                viewModel = homeViewModel,
                onStartScan = { navController.navigate(ROUTE_CAMERA) },
                onOpenPage = { pageId -> navController.navigate("$ROUTE_EDITOR_PREFIX$pageId") }
            )
        }
        composable(ROUTE_CAMERA) {
            val cameraViewModel: CameraViewModel = viewModel(
                factory = CameraViewModel.factory(application)
            )
            CameraScreen(
                viewModel = cameraViewModel,
                onClose = { navController.popBackStack() },
                onCaptured = { pageId ->
                    navController.navigate("$ROUTE_EDITOR_PREFIX$pageId") {
                        popUpTo(ROUTE_HOME)
                    }
                },
                onBatchCaptured = { pageIds ->
                    val path = pageIds.joinToString(SEPARATOR_IDS)
                    navController.navigate("$ROUTE_BATCH_PREFIX$path") {
                        popUpTo(ROUTE_HOME)
                    }
                },
                onOpenLastPage = { pageId ->
                    navController.navigate("$ROUTE_EDITOR_PREFIX$pageId") {
                        popUpTo(ROUTE_HOME)
                    }
                }
            )
        }
        composable(
            route = ROUTE_BATCH,
            arguments = listOf(navArgument(ARG_PAGE_IDS) { type = NavType.StringType })
        ) { backStackEntry ->
            val rawIds = backStackEntry.arguments?.getString(ARG_PAGE_IDS).orEmpty()
            val pageIds = rawIds.split(SEPARATOR_IDS).filter { it.isNotBlank() }
            val batchViewModel: BatchViewModel = viewModel(
                key = "batch_${rawIds.hashCode()}",
                factory = BatchViewModel.factory(application, pageIds)
            )
            BatchScreen(
                viewModel = batchViewModel,
                onBackHome = { navController.popBackStack(ROUTE_HOME, false) },
                onOpenPage = { pageId -> navController.navigate("$ROUTE_EDITOR_PREFIX$pageId") }
            )
        }
        composable(
            route = ROUTE_EDITOR,
            arguments = listOf(navArgument(ARG_PAGE_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val pageId = backStackEntry.arguments?.getString(ARG_PAGE_ID).orEmpty()
            val editorViewModel: EditorViewModel = viewModel(
                key = "editor_$pageId",
                factory = EditorViewModel.factory(application, pageId)
            )
            EditorScreen(
                viewModel = editorViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

private const val ARG_PAGE_ID = "pageId"
private const val ARG_PAGE_IDS = "pageIds"
private const val ROUTE_HOME = "home"
private const val ROUTE_CAMERA = "camera"
private const val ROUTE_EDITOR = "editor/{$ARG_PAGE_ID}"
private const val ROUTE_EDITOR_PREFIX = "editor/"
private const val ROUTE_BATCH = "batch/{$ARG_PAGE_IDS}"
private const val ROUTE_BATCH_PREFIX = "batch/"
private const val SEPARATOR_IDS = "."
