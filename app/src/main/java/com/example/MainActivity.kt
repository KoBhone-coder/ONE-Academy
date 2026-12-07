package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.SessionManager
import com.example.data.model.CourseModuleDto
import com.example.data.model.UserSession
import com.example.data.repository.MoodleRepository
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.GradesScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PageViewerScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SplashLoadingScreen
import com.example.ui.screens.WebViewerScreen
import com.example.ui.theme.AcademyTheme
import com.example.ui.viewmodel.AcademyViewModelFactory
import com.example.ui.viewmodel.AuthBootState
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.CourseDetailViewModel
import com.example.ui.viewmodel.CoursesViewModel
import com.example.ui.viewmodel.GradesViewModel
import com.example.ui.viewmodel.ModuleOpenEvent
import kotlinx.coroutines.launch

object AcademyRoutes {
    const val DASHBOARD = "dashboard"
    const val COURSE_DETAIL = "course_detail/{courseId}/{title}/{category}/{progress}"
    const val PAGE_VIEWER = "page_viewer/{courseId}/{moduleId}/{title}"
    const val PDF_VIEWER = "pdf_viewer/{title}/{fileUrl}/{fileName}"
    const val WEB_VIEWER = "web_viewer/{title}/{url}/{allowFallback}/{notice}"

    fun courseDetail(courseId: Int, title: String, category: String, progress: Int?): String {
        val encTitle = Uri.encode(title.ifBlank { "Course" })
        val encCat = Uri.encode(category.ifBlank { "General" })
        val progVal = progress ?: -1
        return "course_detail/$courseId/$encTitle/$encCat/$progVal"
    }

    fun pageViewer(courseId: Int, moduleId: Int, title: String): String {
        return "page_viewer/$courseId/$moduleId/${Uri.encode(title.ifBlank { "Page" })}"
    }

    fun pdfViewer(title: String, fileUrl: String, fileName: String): String {
        return "pdf_viewer/${Uri.encode(title.ifBlank { "Document" })}/${Uri.encode(fileUrl)}/${Uri.encode(fileName.ifBlank { "document.pdf" })}"
    }

    fun webViewer(
        title: String,
        url: String,
        allowFallback: Boolean = false,
        notice: String? = null
    ): String {
        val encNotice = Uri.encode(notice?.takeIf { it.isNotBlank() } ?: "-")
        return "web_viewer/${Uri.encode(title.ifBlank { "Activity" })}/${Uri.encode(url)}/$allowFallback/$encNotice"
    }
}

private enum class HomeTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    COURSES(R.string.nav_courses, Icons.Rounded.Book, Icons.Outlined.Book, "tab_courses"),
    GRADES(R.string.nav_grades, Icons.Rounded.Grade, Icons.Outlined.Grade, "tab_grades"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sessionManager = SessionManager(applicationContext)
        val repository = MoodleRepository(applicationContext, sessionManager)
        val factory = AcademyViewModelFactory(repository)

        setContent {
            val authViewModel: AuthViewModel = viewModel(factory = factory)
            val bootState by authViewModel.bootState.collectAsStateWithLifecycle()
            val loginState by authViewModel.loginState.collectAsStateWithLifecycle()
            val isDarkMode by authViewModel.isDarkMode.collectAsStateWithLifecycle()

            AcademyTheme(darkTheme = isDarkMode) {
                when (val auth = bootState) {
                    AuthBootState.Loading -> {
                        SplashLoadingScreen()
                    }

                    AuthBootState.Unauthenticated -> {
                        LoginScreen(
                            state = loginState,
                            onUsernameChanged = authViewModel::onUsernameChanged,
                            onPasswordChanged = authViewModel::onPasswordChanged,
                            onBaseUrlChanged = authViewModel::onBaseUrlChanged,
                            onToggleEditBaseUrl = authViewModel::toggleEditBaseUrl,
                            onLoginClick = authViewModel::login
                        )
                    }

                    is AuthBootState.Authenticated -> {
                        AuthenticatedAcademyApp(
                            session = auth.session,
                            isDarkMode = isDarkMode,
                            repository = repository,
                            factory = factory,
                            onToggleDarkMode = authViewModel::setDarkMode,
                            onLogout = authViewModel::logout
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAcademyApp(
    session: UserSession,
    isDarkMode: Boolean,
    repository: MoodleRepository,
    factory: AcademyViewModelFactory,
    onToggleDarkMode: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val coursesViewModel: CoursesViewModel = viewModel(factory = factory)
    val gradesViewModel: GradesViewModel = viewModel(factory = factory)
    val courseDetailViewModel: CourseDetailViewModel = viewModel(factory = factory)

    var selectedModule by remember { mutableStateOf<CourseModuleDto?>(null) }

    NavHost(
        navController = navController,
        startDestination = AcademyRoutes.DASHBOARD,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(260)
            ) + fadeIn(tween(260))
        },
        exitTransition = {
            fadeOut(tween(180))
        },
        popEnterTransition = {
            fadeIn(tween(200))
        },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(260)
            ) + fadeOut(tween(260))
        }
    ) {
        composable(AcademyRoutes.DASHBOARD) {
            var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
            val currentTab = HomeTab.entries[selectedTabIndex]

            val coursesState by coursesViewModel.uiState.collectAsStateWithLifecycle()
            val gradesState by gradesViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(session.userId, session.token) {
                coursesViewModel.ensureLoaded(session)
                gradesViewModel.ensureLoaded(session)
            }

            LaunchedEffect(coursesState.errorMessage) {
                val msg = coursesState.errorMessage
                if (!msg.isNullOrBlank() && coursesState.allCourses.isNotEmpty()) {
                    snackbarHostState.showSnackbar(msg)
                    coursesViewModel.clearError()
                }
            }

            LaunchedEffect(gradesState.errorMessage) {
                val msg = gradesState.errorMessage
                if (!msg.isNullOrBlank() && gradesState.grades.isNotEmpty()) {
                    snackbarHostState.showSnackbar(msg)
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 1.dp
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.one_academy_logo),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                HomeTab.entries.forEachIndexed { index, tab ->
                                    val selected = selectedTabIndex == index
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTabIndex = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                HomeTab.entries.forEachIndexed { index, tab ->
                                    val selected = selectedTabIndex == index
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTabIndex = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (currentTab) {
                                HomeTab.COURSES -> {
                                    val firstName = session.fullName
                                        .trim()
                                        .split(" ")
                                        .firstOrNull()
                                        .orEmpty()
                                    CoursesScreen(
                                        uiState = coursesState,
                                        studentFirstName = firstName,
                                        onSearchQueryChanged = coursesViewModel::onSearchQueryChanged,
                                        onCategorySelected = coursesViewModel::onCategorySelected,
                                        onRefresh = { coursesViewModel.refresh(session) },
                                        onCourseClick = { course ->
                                            navController.navigate(
                                                AcademyRoutes.courseDetail(
                                                    courseId = course.id,
                                                    title = course.title,
                                                    category = course.categoryName,
                                                    progress = course.progressPercent
                                                )
                                            )
                                        }
                                    )
                                }

                                HomeTab.GRADES -> {
                                    GradesScreen(
                                        uiState = gradesState,
                                        onRefresh = { gradesViewModel.refresh(session) }
                                    )
                                }

                                HomeTab.PROFILE -> {
                                    ProfileScreen(
                                        session = session,
                                        isDarkMode = isDarkMode,
                                        onToggleDarkMode = onToggleDarkMode,
                                        onLogout = onLogout
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        composable(
            route = AcademyRoutes.COURSE_DETAIL,
            arguments = listOf(
                navArgument("courseId") { type = NavType.IntType },
                navArgument("title") { type = NavType.StringType },
                navArgument("category") { type = NavType.StringType },
                navArgument("progress") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getInt("courseId") ?: 0
            val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
            val category = Uri.decode(backStackEntry.arguments?.getString("category").orEmpty())
            val rawProgress = backStackEntry.arguments?.getInt("progress") ?: -1
            val progress = rawProgress.takeIf { it >= 0 }

            val detailState by courseDetailViewModel.uiState.collectAsStateWithLifecycle()
            val pendingEvent by courseDetailViewModel.pendingEvent.collectAsStateWithLifecycle()

            LaunchedEffect(courseId, session.userId) {
                courseDetailViewModel.loadCourseContents(session, courseId)
            }

            LaunchedEffect(pendingEvent) {
                when (val event = pendingEvent) {
                    is ModuleOpenEvent.OpenPage -> {
                        selectedModule = event.module
                        courseDetailViewModel.consumePendingEvent()
                        navController.navigate(
                            AcademyRoutes.pageViewer(
                                courseId = event.courseId,
                                moduleId = event.module.id,
                                title = event.module.name
                            )
                        )
                    }

                    is ModuleOpenEvent.OpenPdf -> {
                        courseDetailViewModel.consumePendingEvent()
                        navController.navigate(
                            AcademyRoutes.pdfViewer(
                                title = event.title,
                                fileUrl = event.fileUrl,
                                fileName = event.fileName
                            )
                        )
                    }

                    is ModuleOpenEvent.OpenWeb -> {
                        courseDetailViewModel.consumePendingEvent()
                        navController.navigate(
                            AcademyRoutes.webViewer(
                                title = event.title,
                                url = event.url,
                                allowFallback = event.allowJsLoginFallback,
                                notice = event.fallbackNotice
                            )
                        )
                    }

                    is ModuleOpenEvent.OpenExternalDownload -> {
                        courseDetailViewModel.consumePendingEvent()
                        val launched = runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(event.fileUrl))
                            )
                        }.isSuccess
                        if (!launched) {
                            scope.launch {
                                snackbarHostState.showSnackbar("No app available to open ${event.title}.")
                            }
                        }
                    }

                    is ModuleOpenEvent.ShowMessage -> {
                        courseDetailViewModel.consumePendingEvent()
                        scope.launch {
                            snackbarHostState.showSnackbar(event.message)
                        }
                    }

                    null -> Unit
                }
            }

            CourseDetailScreen(
                courseTitle = title,
                courseCategory = category,
                progressPercent = progress,
                uiState = detailState,
                onBackClick = { navController.popBackStack() },
                onRefresh = { courseDetailViewModel.loadCourseContents(session, courseId, forceRefresh = true) },
                onToggleSection = courseDetailViewModel::toggleSection,
                onModuleClick = { module ->
                    courseDetailViewModel.onModuleClicked(session, courseId, module)
                }
            )
        }

        composable(
            route = AcademyRoutes.PAGE_VIEWER,
            arguments = listOf(
                navArgument("courseId") { type = NavType.IntType },
                navArgument("moduleId") { type = NavType.IntType },
                navArgument("title") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getInt("courseId") ?: 0
            val moduleId = backStackEntry.arguments?.getInt("moduleId") ?: 0
            val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
            val detailState by courseDetailViewModel.uiState.collectAsStateWithLifecycle()

            val resolvedModule = remember(moduleId, detailState.sections, selectedModule) {
                selectedModule?.takeIf { it.id == moduleId }
                    ?: detailState.sections.flatMap { it.modules.orEmpty() }
                        .firstOrNull { it.id == moduleId }
                    ?: CourseModuleDto(id = moduleId, name = title, modName = "page")
            }

            PageViewerScreen(
                title = title,
                courseId = courseId,
                module = resolvedModule,
                session = session,
                repository = repository,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(
            route = AcademyRoutes.PDF_VIEWER,
            arguments = listOf(
                navArgument("title") { type = NavType.StringType },
                navArgument("fileUrl") { type = NavType.StringType },
                navArgument("fileName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
            val fileUrl = Uri.decode(backStackEntry.arguments?.getString("fileUrl").orEmpty())
            val fileName = Uri.decode(backStackEntry.arguments?.getString("fileName").orEmpty())

            PdfViewerScreen(
                title = title,
                fileUrl = fileUrl,
                fileName = fileName,
                session = session,
                repository = repository,
                onOpenExternally = { authedUrl ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authedUrl)))
                    }
                },
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(
            route = AcademyRoutes.WEB_VIEWER,
            arguments = listOf(
                navArgument("title") { type = NavType.StringType },
                navArgument("url") { type = NavType.StringType },
                navArgument("allowFallback") { type = NavType.BoolType },
                navArgument("notice") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
            val url = Uri.decode(backStackEntry.arguments?.getString("url").orEmpty())
            val allowFallback = backStackEntry.arguments?.getBoolean("allowFallback") ?: false
            val rawNotice = Uri.decode(backStackEntry.arguments?.getString("notice").orEmpty())
            val notice = rawNotice.takeIf { it.isNotBlank() && it != "-" }

            WebViewerScreen(
                title = title,
                url = url,
                allowJsLoginFallback = allowFallback,
                fallbackUsername = session.username,
                fallbackPassword = session.password,
                fallbackNotice = notice,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
