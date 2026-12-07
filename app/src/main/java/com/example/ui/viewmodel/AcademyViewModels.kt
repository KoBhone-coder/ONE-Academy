package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionManager
import com.example.data.model.CourseGradeUiModel
import com.example.data.model.CourseModuleDto
import com.example.data.model.CourseSectionDto
import com.example.data.model.CourseUiModel
import com.example.data.model.UserSession
import com.example.data.repository.MoodleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthBootState {
    data object Loading : AuthBootState
    data object Unauthenticated : AuthBootState
    data class Authenticated(val session: UserSession) : AuthBootState
}

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val baseUrl: String = SessionManager.DEFAULT_BASE_URL,
    val isEditingBaseUrl: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(private val repository: MoodleRepository) : ViewModel() {

    val bootState: StateFlow<AuthBootState> = repository.sessionFlow
        .map { session ->
            if (session == null) AuthBootState.Unauthenticated
            else AuthBootState.Authenticated(session)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AuthBootState.Loading
        )

    val isDarkMode: StateFlow<Boolean> = repository.darkModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.savedBaseUrlFlow.collect { savedUrl ->
                _loginState.update { state ->
                    if (!state.isEditingBaseUrl) state.copy(baseUrl = savedUrl) else state
                }
            }
        }
    }

    fun onUsernameChanged(value: String) {
        _loginState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _loginState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onBaseUrlChanged(value: String) {
        _loginState.update { it.copy(baseUrl = value, errorMessage = null) }
    }

    fun toggleEditBaseUrl() {
        _loginState.update { it.copy(isEditingBaseUrl = !it.isEditingBaseUrl) }
    }

    fun clearError() {
        _loginState.update { it.copy(errorMessage = null) }
    }

    fun login() {
        val current = _loginState.value
        if (current.username.isBlank() || current.password.isBlank()) {
            _loginState.update { it.copy(errorMessage = "Please enter both username and password.") }
            return
        }
        viewModelScope.launch {
            _loginState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.login(
                baseUrl = current.baseUrl,
                username = current.username,
                password = current.password
            )
            result.fold(
                onSuccess = {
                    _loginState.update {
                        it.copy(isLoading = false, password = "", errorMessage = null)
                    }
                },
                onFailure = { error ->
                    _loginState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to sign in. Check your credentials and network."
                        )
                    }
                }
            )
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkMode(enabled) }
    }

    fun refreshProfile(session: UserSession) {
        viewModelScope.launch { repository.refreshUserProfile(session) }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }
}

data class CoursesUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val allCourses: List<CourseUiModel> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val errorMessage: String? = null
) {
    val categories: List<String>
        get() = listOf("All") + allCourses.map { it.categoryName }.distinct().sorted()

    val filteredCourses: List<CourseUiModel>
        get() = allCourses.filter { course ->
            val matchesCategory = selectedCategory == "All" || course.categoryName == selectedCategory
            val query = searchQuery.trim()
            val matchesSearch = query.isEmpty() ||
                course.title.contains(query, ignoreCase = true) ||
                course.shortName.contains(query, ignoreCase = true) ||
                course.categoryName.contains(query, ignoreCase = true)
            matchesCategory && matchesSearch
        }
}

class CoursesViewModel(private val repository: MoodleRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(CoursesUiState())
    val uiState: StateFlow<CoursesUiState> = _uiState.asStateFlow()

    private var lastLoadedKey: String? = null

    fun ensureLoaded(session: UserSession) {
        val key = "${session.baseUrl}|${session.userId}|${session.token}"
        if (lastLoadedKey != key) {
            lastLoadedKey = key
            loadCourses(session, isRefresh = false)
        }
    }

    fun refresh(session: UserSession) {
        loadCourses(session, isRefresh = true)
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onCategorySelected(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun loadCourses(session: UserSession, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            repository.getEnrolledCourses(session).fold(
                onSuccess = { courses ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            allCourses = courses,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.message ?: "Failed to load enrolled courses."
                        )
                    }
                }
            )
        }
    }
}

data class CourseDetailUiState(
    val isLoading: Boolean = true,
    val sections: List<CourseSectionDto> = emptyList(),
    val expandedSectionIds: Set<Int> = emptySet(),
    val errorMessage: String? = null,
    val isResolvingAction: Boolean = false
)

sealed interface ModuleOpenEvent {
    data class OpenPage(val courseId: Int, val module: CourseModuleDto) : ModuleOpenEvent
    data class OpenWeb(
        val title: String,
        val url: String,
        val allowJsLoginFallback: Boolean = false,
        val fallbackNotice: String? = null
    ) : ModuleOpenEvent
    data class OpenPdf(val title: String, val fileUrl: String, val fileName: String) : ModuleOpenEvent
    data class OpenExternalDownload(val title: String, val fileUrl: String) : ModuleOpenEvent
    data class ShowMessage(val message: String) : ModuleOpenEvent
}

class CourseDetailViewModel(private val repository: MoodleRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(CourseDetailUiState())
    val uiState: StateFlow<CourseDetailUiState> = _uiState.asStateFlow()

    private val _pendingEvent = MutableStateFlow<ModuleOpenEvent?>(null)
    val pendingEvent: StateFlow<ModuleOpenEvent?> = _pendingEvent.asStateFlow()

    private var loadedCourseKey: String? = null

    fun loadCourseContents(session: UserSession, courseId: Int, forceRefresh: Boolean = false) {
        val key = "${session.userId}:$courseId"
        if (!forceRefresh && loadedCourseKey == key && _uiState.value.sections.isNotEmpty()) return
        loadedCourseKey = key

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getCourseContents(session, courseId).fold(
                onSuccess = { sections ->
                    val defaultExpanded = sections
                        .filter { !it.modules.isNullOrEmpty() }
                        .take(2)
                        .map { it.id }
                        .toSet()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            sections = sections,
                            expandedSectionIds = if (it.expandedSectionIds.isEmpty()) defaultExpanded else it.expandedSectionIds,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to load course modules."
                        )
                    }
                }
            )
        }
    }

    fun toggleSection(sectionId: Int) {
        _uiState.update { state ->
            val updated = if (sectionId in state.expandedSectionIds) {
                state.expandedSectionIds - sectionId
            } else {
                state.expandedSectionIds + sectionId
            }
            state.copy(expandedSectionIds = updated)
        }
    }

    fun onModuleClicked(session: UserSession, courseId: Int, module: CourseModuleDto) {
        when (module.modName.lowercase()) {
            "page", "label" -> {
                _pendingEvent.value = ModuleOpenEvent.OpenPage(courseId, module)
            }
            "url" -> {
                val contentUrl = module.contents?.firstOrNull { !it.fileUrl.isNullOrBlank() }?.fileUrl
                val targetUrl = contentUrl ?: module.url
                if (targetUrl.isNullOrBlank()) {
                    _pendingEvent.value = ModuleOpenEvent.ShowMessage("No URL available for this item.")
                    return
                }
                val isMoodlePage = targetUrl.startsWith(session.baseUrl, ignoreCase = true) &&
                    targetUrl.contains("/mod/url/view.php", ignoreCase = true)
                if (isMoodlePage) {
                    openAuthenticatedWebModule(session, module.name, targetUrl)
                } else {
                    _pendingEvent.value = ModuleOpenEvent.OpenWeb(
                        title = module.name,
                        url = targetUrl,
                        allowJsLoginFallback = false
                    )
                }
            }
            "resource" -> {
                val primaryFile = module.contents?.firstOrNull { !it.fileUrl.isNullOrBlank() }
                val fileUrl = primaryFile?.fileUrl
                if (fileUrl.isNullOrBlank()) {
                    val moduleWebUrl = module.url
                    if (!moduleWebUrl.isNullOrBlank()) {
                        openAuthenticatedWebModule(session, module.name, moduleWebUrl)
                    } else {
                        _pendingEvent.value = ModuleOpenEvent.ShowMessage("File URL is unavailable.")
                    }
                    return
                }
                val fileName = primaryFile.fileName ?: module.name
                val isPdf = primaryFile.mimeType?.contains("pdf", ignoreCase = true) == true ||
                    fileName.endsWith(".pdf", ignoreCase = true)
                val isHtml = primaryFile.mimeType?.contains("html", ignoreCase = true) == true ||
                    fileName.endsWith(".html", ignoreCase = true)

                val authedUrl = com.example.data.repository.MoodleUrlUtils.appendTokenToUrl(
                    fileUrl,
                    session.token
                ) ?: fileUrl

                when {
                    isPdf -> _pendingEvent.value = ModuleOpenEvent.OpenPdf(module.name, fileUrl, fileName)
                    isHtml -> _pendingEvent.value = ModuleOpenEvent.OpenWeb(
                        title = module.name,
                        url = authedUrl,
                        allowJsLoginFallback = false
                    )
                    else -> _pendingEvent.value = ModuleOpenEvent.OpenExternalDownload(module.name, authedUrl)
                }
            }
            else -> {
                val targetUrl = module.url ?: module.contents?.firstOrNull { !it.fileUrl.isNullOrBlank() }?.fileUrl
                if (!targetUrl.isNullOrBlank()) {
                    openAuthenticatedWebModule(session, module.name, targetUrl)
                } else {
                    _pendingEvent.value = ModuleOpenEvent.ShowMessage("This module cannot be opened on mobile.")
                }
            }
        }
    }

    private fun openAuthenticatedWebModule(session: UserSession, title: String, targetUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingAction = true) }
            val result = repository.resolveAuthenticatedWebUrl(session, targetUrl)
            _uiState.update { it.copy(isResolvingAction = false) }
            _pendingEvent.value = ModuleOpenEvent.OpenWeb(
                title = title,
                url = result.targetUrl,
                allowJsLoginFallback = true,
                fallbackNotice = result.fallbackReason
            )
        }
    }

    fun consumePendingEvent() {
        _pendingEvent.value = null
    }
}

data class GradesUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val grades: List<CourseGradeUiModel> = emptyList(),
    val errorMessage: String? = null
)

class GradesViewModel(private val repository: MoodleRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(GradesUiState())
    val uiState: StateFlow<GradesUiState> = _uiState.asStateFlow()

    private var lastLoadedKey: String? = null

    fun ensureLoaded(session: UserSession) {
        val key = "${session.baseUrl}|${session.userId}|${session.token}"
        if (lastLoadedKey != key) {
            lastLoadedKey = key
            loadGrades(session, isRefresh = false)
        }
    }

    fun refresh(session: UserSession) {
        loadGrades(session, isRefresh = true)
    }

    private fun loadGrades(session: UserSession, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }
            repository.getCourseGrades(session).fold(
                onSuccess = { grades ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            grades = grades,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.message ?: "Failed to load course grades."
                        )
                    }
                }
            )
        }
    }
}

class AcademyViewModelFactory(
    private val repository: MoodleRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) -> AuthViewModel(repository) as T
            modelClass.isAssignableFrom(CoursesViewModel::class.java) -> CoursesViewModel(repository) as T
            modelClass.isAssignableFrom(CourseDetailViewModel::class.java) -> CourseDetailViewModel(repository) as T
            modelClass.isAssignableFrom(GradesViewModel::class.java) -> GradesViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
