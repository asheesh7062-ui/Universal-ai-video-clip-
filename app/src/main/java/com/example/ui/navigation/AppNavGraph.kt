package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.di.AppContainer
import com.example.core.util.LocalAppStrings
import com.example.features.ai.AiToolsViewModel
import com.example.features.ai.FaceSwapScreen
import com.example.features.ai.TextToVideoScreen
import com.example.features.cloud.CloudBackupScreen
import com.example.features.editor.EditorViewModel
import com.example.features.editor.VideoEditorScreen
import com.example.features.export.ExportPublishViewModel
import com.example.features.export.ExportScreen
import com.example.features.gaming.GamingEditorScreen
import com.example.features.home.HomeScreen
import com.example.features.projects.ProjectsScreen
import com.example.features.projects.ProjectsViewModel
import com.example.features.publish.SocialPublishScreen
import com.example.features.settings.SettingsScreen
import com.example.features.subtitles.SubtitlesChaptersScreen
import com.example.features.voicestudio.VoiceStudioScreen

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun StudioAppShell(
    currentUserId: String,
    container: AppContainer,
    onSignedOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val navController = rememberNavController()

    val projectsViewModel: ProjectsViewModel = viewModel(
        key = "projects_$currentUserId",
        factory = ProjectsViewModel.provideFactory(container)
    )
    val editorViewModel: EditorViewModel = viewModel(
        key = "editor_$currentUserId",
        factory = EditorViewModel.provideFactory(container)
    )
    val aiToolsViewModel: AiToolsViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = AiToolsViewModel.provideFactory(container)
    )
    val exportPublishViewModel: ExportPublishViewModel = viewModel(
        key = "export_$currentUserId",
        factory = ExportPublishViewModel.provideFactory(container)
    )

    val settings by projectsViewModel.settings.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topDestinations = listOf(
        TopNavItem(AppRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
        TopNavItem(AppRoutes.PROJECTS, strings.navProjects, Icons.Filled.Folder, Icons.Outlined.Folder),
        TopNavItem(AppRoutes.TEXT_TO_VIDEO, strings.navAiStudio, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
        TopNavItem(AppRoutes.CLOUD_BACKUP, strings.navCloud, Icons.Filled.Cloud, Icons.Outlined.Cloud),
        TopNavItem(AppRoutes.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings)
    )

    val topRouteSet = topDestinations.map { it.route }.toSet()
    val showTopChrome = currentRoute in topRouteSet

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showTopChrome) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    topDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTop(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_rail_${dest.route}")
                        )
                    }
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!useRail && showTopChrome) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            topDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTop(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_bar_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // 1. Home Screen
                    composable(AppRoutes.HOME) {
                        HomeScreen(
                            projectsViewModel = projectsViewModel,
                            onOpenEditor = { id -> navController.navigate(AppRoutes.videoEditor(id)) },
                            onOpenGamingEditor = { id -> navController.navigate(AppRoutes.gamingEditor(id)) },
                            onOpenSubtitles = { id -> navController.navigate(AppRoutes.subtitlesChapters(id)) },
                            onOpenVoiceStudio = { id -> navController.navigate(AppRoutes.voiceStudio(id)) },
                            onOpenTextToVideo = { navController.navigate(AppRoutes.TEXT_TO_VIDEO) },
                            onOpenFaceSwap = { navController.navigate(AppRoutes.FACE_SWAP) },
                            onOpenCloudBackup = { navigateTop(AppRoutes.CLOUD_BACKUP) },
                            onOpenProjectsTab = { navigateTop(AppRoutes.PROJECTS) },
                            onOpenExport = { id -> navController.navigate(AppRoutes.export(id)) }
                        )
                    }

                    // 2. Projects Screen
                    composable(AppRoutes.PROJECTS) {
                        ProjectsScreen(
                            projectsViewModel = projectsViewModel,
                            onOpenEditor = { id -> navController.navigate(AppRoutes.videoEditor(id)) },
                            onOpenExport = { id -> navController.navigate(AppRoutes.export(id)) }
                        )
                    }

                    // 3. Settings Screen
                    composable(AppRoutes.SETTINGS) {
                        SettingsScreen(
                            projectsViewModel = projectsViewModel,
                            onSignedOut = onSignedOut
                        )
                    }

                    // 4. Cloud Backup Screen
                    composable(AppRoutes.CLOUD_BACKUP) {
                        CloudBackupScreen(
                            projectsViewModel = projectsViewModel,
                            onBack = null
                        )
                    }

                    // 5. AI Text-to-Video Screen
                    composable(AppRoutes.TEXT_TO_VIDEO) {
                        TextToVideoScreen(
                            aiToolsViewModel = aiToolsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenEditor = { id -> navController.navigate(AppRoutes.videoEditor(id)) }
                        )
                    }

                    // 6. Face Swap Screen
                    composable(AppRoutes.FACE_SWAP) {
                        FaceSwapScreen(
                            aiToolsViewModel = aiToolsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenEditor = { id -> navController.navigate(AppRoutes.videoEditor(id)) }
                        )
                    }

                    // 7. Gaming Editor Screen
                    composable(
                        route = AppRoutes.GAMING_EDITOR,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val pid = entry.arguments?.getString("projectId") ?: ""
                        GamingEditorScreen(
                            projectId = pid,
                            editorViewModel = editorViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenFullEditor = { id -> navController.navigate(AppRoutes.videoEditor(id)) },
                            onOpenExport = { id -> navController.navigate(AppRoutes.export(id)) }
                        )
                    }

                    // 8. Auto/Manual Video Editor Screen
                    composable(
                        route = AppRoutes.VIDEO_EDITOR,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val pid = entry.arguments?.getString("projectId") ?: ""
                        VideoEditorScreen(
                            projectId = pid,
                            languageCode = settings.languageCode,
                            editorViewModel = editorViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenSubtitles = { id -> navController.navigate(AppRoutes.subtitlesChapters(id)) },
                            onOpenVoiceStudio = { id -> navController.navigate(AppRoutes.voiceStudio(id)) },
                            onOpenGamingEditor = { id -> navController.navigate(AppRoutes.gamingEditor(id)) },
                            onOpenExport = { id -> navController.navigate(AppRoutes.export(id)) }
                        )
                    }

                    // 9. Subtitles & Chapters Screen
                    composable(
                        route = AppRoutes.SUBTITLES_CHAPTERS,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val pid = entry.arguments?.getString("projectId") ?: ""
                        SubtitlesChaptersScreen(
                            projectId = pid,
                            languageCode = settings.languageCode,
                            editorViewModel = editorViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 10. Voice Studio Screen
                    composable(
                        route = AppRoutes.VOICE_STUDIO,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val pid = entry.arguments?.getString("projectId") ?: ""
                        VoiceStudioScreen(
                            projectId = pid,
                            languageCode = settings.languageCode,
                            editorViewModel = editorViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 11. Export Screen
                    composable(
                        route = AppRoutes.EXPORT,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val pid = entry.arguments?.getString("projectId") ?: ""
                        ExportScreen(
                            projectId = pid,
                            defaultResolution = settings.defaultResolution,
                            defaultFps = settings.defaultFps,
                            viewModel = exportPublishViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenSocialPublish = { id -> navController.navigate(AppRoutes.socialPublish(id)) }
                        )
                    }

                    // 12. Social Publish Screen
                    composable(
                        route = AppRoutes.SOCIAL_PUBLISH,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val pid = entry.arguments?.getString("projectId") ?: ""
                        SocialPublishScreen(
                            projectId = pid,
                            languageCode = settings.languageCode,
                            viewModel = exportPublishViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
