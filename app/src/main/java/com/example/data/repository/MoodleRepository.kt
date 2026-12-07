package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.SessionManager
import com.example.data.model.AutologinResult
import com.example.data.model.CourseDto
import com.example.data.model.CourseGradeUiModel
import com.example.data.model.CourseModuleDto
import com.example.data.model.CourseSectionDto
import com.example.data.model.CourseUiModel
import com.example.data.model.MoodleApiException
import com.example.data.model.UserSession
import com.example.data.remote.MoodleClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException

object MoodleUrlUtils {
    fun appendTokenToUrl(rawUrl: String?, token: String): String? {
        if (rawUrl.isNullOrBlank() || token.isBlank()) return rawUrl
        var target = rawUrl.trim()
        if (target.contains("/pluginfile.php/") && !target.contains("/webservice/pluginfile.php/")) {
            target = target.replace("/pluginfile.php/", "/webservice/pluginfile.php/")
        }
        if (target.contains("token=")) return target
        val separator = if (target.contains("?")) "&" else "?"
        return "$target${separator}token=${Uri.encode(token)}"
    }

    fun buildAutologinUrl(
        autologinBaseUrl: String,
        userId: Int,
        key: String,
        targetUrl: String
    ): String {
        return Uri.parse(autologinBaseUrl)
            .buildUpon()
            .appendQueryParameter("userid", userId.toString())
            .appendQueryParameter("key", key)
            .appendQueryParameter("urltogo", targetUrl)
            .build()
            .toString()
    }
}

class MoodleRepository(
    private val context: Context,
    private val sessionManager: SessionManager
) {
    val sessionFlow: Flow<UserSession?> = sessionManager.sessionFlow
    val savedBaseUrlFlow: Flow<String> = sessionManager.savedBaseUrlFlow
    val darkModeFlow: Flow<Boolean> = sessionManager.darkModeFlow

    suspend fun login(baseUrl: String, username: String, password: String): Result<UserSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalizedUrl = SessionManager.normalizeBaseUrl(baseUrl)
                val api = MoodleClientFactory.getService(normalizedUrl)
                val tokenResponse = api.loginForToken(
                    username = username.trim(),
                    password = password
                )
                val token = tokenResponse.token
                if (!tokenResponse.error.isNullOrBlank() || token.isNullOrBlank()) {
                    throw MoodleApiException(
                        errorCode = tokenResponse.errorCode,
                        message = tokenResponse.error ?: "Invalid username or password. Please try again."
                    )
                }

                val siteInfo = api.getSiteInfo(token)
                val session = UserSession(
                    baseUrl = normalizedUrl,
                    token = token,
                    privateToken = tokenResponse.privateToken.orEmpty(),
                    userId = siteInfo.userId,
                    username = siteInfo.username.ifBlank { username.trim() },
                    password = password,
                    fullName = siteInfo.fullName.ifBlank {
                        "${siteInfo.firstName} ${siteInfo.lastName}".trim().ifBlank { username.trim() }
                    },
                    siteName = siteInfo.siteName.ifBlank { "Our New Era Academy" },
                    userPictureUrl = MoodleUrlUtils.appendTokenToUrl(siteInfo.userPictureUrl, token).orEmpty()
                )
                sessionManager.saveSession(session)
                session
            }
        }

    suspend fun refreshUserProfile(session: UserSession): Result<UserSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = MoodleClientFactory.getService(session.baseUrl)
                val siteInfo = api.getSiteInfo(session.token)
                val updated = session.copy(
                    userId = siteInfo.userId,
                    username = siteInfo.username.ifBlank { session.username },
                    fullName = siteInfo.fullName.ifBlank { session.fullName },
                    siteName = siteInfo.siteName.ifBlank { session.siteName },
                    userPictureUrl = MoodleUrlUtils.appendTokenToUrl(siteInfo.userPictureUrl, session.token)
                        ?: session.userPictureUrl
                )
                sessionManager.saveSession(updated)
                updated
            }
        }

    suspend fun getEnrolledCourses(session: UserSession): Result<List<CourseUiModel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = MoodleClientFactory.getService(session.baseUrl)
                coroutineScope {
                    val coursesDeferred = async { api.getUsersCourses(session.token, session.userId) }
                    val categoriesDeferred = async {
                        runCatching { api.getCourseCategories(session.token) }.getOrDefault(emptyList())
                    }
                    val courses = coursesDeferred.await()
                    val categoryMap = categoriesDeferred.await().associate { it.id to it.name }
                    courses.map { dto -> dto.toUiModel(session.token, categoryMap) }
                }
            }
        }

    suspend fun getCourseContents(session: UserSession, courseId: Int): Result<List<CourseSectionDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = MoodleClientFactory.getService(session.baseUrl)
                api.getCourseContents(session.token, courseId)
                    .filter { it.visible != 0 }
                    .map { section ->
                        section.copy(
                            modules = section.modules.orEmpty()
                                .filter { it.userVisible != false && it.visible != 0 }
                        )
                    }
            }
        }

    suspend fun getPageHtmlContent(
        session: UserSession,
        courseId: Int,
        module: CourseModuleDto
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (module.modName.equals("label", ignoreCase = true)) {
                val labelHtml = module.description.orEmpty()
                return@runCatching if (labelHtml.isNotBlank()) {
                    injectTokenIntoHtmlUrls(labelHtml, session.token)
                } else {
                    "<p>${module.name}</p>"
                }
            }

            val api = MoodleClientFactory.getService(session.baseUrl)
            val pagesResp = runCatching { api.getPagesByCourses(session.token, courseId) }.getOrNull()
            val matchedPage = pagesResp?.pages?.firstOrNull {
                it.courseModule == module.id || (module.instance != null && it.id == module.instance)
            }
            if (matchedPage != null && (matchedPage.content.isNotBlank() || !matchedPage.intro.isNullOrBlank())) {
                val combined = buildString {
                    if (!matchedPage.intro.isNullOrBlank()) {
                        append(matchedPage.intro)
                    }
                    append(matchedPage.content)
                }
                return@runCatching injectTokenIntoHtmlUrls(combined, session.token)
            }

            val htmlContentItem = module.contents.orEmpty().firstOrNull {
                it.mimeType?.contains("html", ignoreCase = true) == true ||
                    it.fileName?.endsWith(".html", ignoreCase = true) == true
            }
            val fileUrl = htmlContentItem?.fileUrl
            if (!fileUrl.isNullOrBlank()) {
                val authenticatedUrl = MoodleUrlUtils.appendTokenToUrl(fileUrl, session.token)!!
                val request = Request.Builder().url(authenticatedUrl).build()
                MoodleClientFactory.okHttpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bodyStr = resp.body?.string().orEmpty()
                        if (bodyStr.isNotBlank()) {
                            return@runCatching injectTokenIntoHtmlUrls(bodyStr, session.token)
                        }
                    }
                }
            }

            val fallbackDesc = module.description.orEmpty()
            if (fallbackDesc.isNotBlank()) {
                injectTokenIntoHtmlUrls(fallbackDesc, session.token)
            } else {
                "<p>No page content available.</p>"
            }
        }
    }

    suspend fun getCourseGrades(session: UserSession): Result<List<CourseGradeUiModel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = MoodleClientFactory.getService(session.baseUrl)
                coroutineScope {
                    val gradesDeferred = async { api.getCourseGrades(session.token, session.userId) }
                    val coursesDeferred = async {
                        runCatching { api.getUsersCourses(session.token, session.userId) }
                            .getOrDefault(emptyList())
                    }
                    val categoriesDeferred = async {
                        runCatching { api.getCourseCategories(session.token) }.getOrDefault(emptyList())
                    }
                    val grades = gradesDeferred.await().grades.orEmpty()
                    val courseMap = coursesDeferred.await().associateBy { it.id }
                    val categoryMap = categoriesDeferred.await().associate { it.id to it.name }

                    grades.map { gradeDto ->
                        val course = courseMap[gradeDto.courseId]
                        val categoryName = course?.courseCategory?.takeIf { it.isNotBlank() }
                            ?: course?.categoryId?.let { categoryMap[it] }
                            ?: "General"
                        CourseGradeUiModel(
                            courseId = gradeDto.courseId,
                            courseTitle = course?.displayName?.takeIf { it.isNotBlank() }
                                ?: course?.fullName?.takeIf { it.isNotBlank() }
                                ?: "Course #${gradeDto.courseId}",
                            courseShortName = course?.shortName.orEmpty(),
                            categoryName = categoryName,
                            gradeDisplay = gradeDto.grade?.takeIf { it.isNotBlank() && it != "-" } ?: "Not graded",
                            rawGrade = gradeDto.rawGrade,
                            rank = gradeDto.rank
                        )
                    }
                }
            }
        }

    suspend fun resolveAuthenticatedWebUrl(session: UserSession, targetUrl: String): AutologinResult =
        withContext(Dispatchers.IO) {
            if (session.privateToken.isBlank()) {
                return@withContext AutologinResult(
                    targetUrl = targetUrl,
                    usedAutologin = false,
                    fallbackReason = "Server did not issue a mobile private token; using web sign-in fallback."
                )
            }

            val autologinAttempt = runCatching {
                MoodleClientFactory.getService(session.baseUrl)
                    .getAutologinKey(session.token, session.privateToken)
            }

            autologinAttempt.fold(
                onSuccess = { resp ->
                    val key = resp.key
                    val autologinUrl = resp.autologinUrl
                    if (!key.isNullOrBlank() && !autologinUrl.isNullOrBlank()) {
                        AutologinResult(
                            targetUrl = MoodleUrlUtils.buildAutologinUrl(
                                autologinBaseUrl = autologinUrl,
                                userId = session.userId,
                                key = key,
                                targetUrl = targetUrl
                            ),
                            usedAutologin = true
                        )
                    } else {
                        AutologinResult(
                            targetUrl = targetUrl,
                            usedAutologin = false,
                            fallbackReason = "Autologin key was empty; using web sign-in fallback."
                        )
                    }
                },
                onFailure = { error ->
                    AutologinResult(
                        targetUrl = targetUrl,
                        usedAutologin = false,
                        fallbackReason = error.message ?: "Autologin key unavailable; using web sign-in fallback."
                    )
                }
            )
        }

    suspend fun downloadFileToCache(
        session: UserSession,
        fileUrl: String,
        suggestedFileName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val authUrl = MoodleUrlUtils.appendTokenToUrl(fileUrl, session.token)
                ?: throw IOException("Invalid file URL")
            val downloadsDir = File(context.cacheDir, "moodle_files").apply { mkdirs() }
            val safeName = suggestedFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "resource_${System.currentTimeMillis()}" }
            val targetFile = File(downloadsDir, safeName)

            val request = Request.Builder().url(authUrl).build()
            MoodleClientFactory.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Failed to download file (HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("Empty file response")
                targetFile.outputStream().use { output ->
                    body.byteStream().copyTo(output)
                }
            }
            targetFile
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        sessionManager.setDarkMode(enabled)
    }

    suspend fun updateBaseUrl(baseUrl: String) {
        sessionManager.updateBaseUrl(baseUrl)
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }

    private fun CourseDto.toUiModel(token: String, categoryMap: Map<Int, String>): CourseUiModel {
        val rawImage = courseImage?.takeIf { it.isNotBlank() }
            ?: overviewFiles?.firstOrNull {
                it.mimeType?.startsWith("image/") == true ||
                    it.fileName?.matches(Regex(".*\\.(png|jpg|jpeg|webp|gif)$", RegexOption.IGNORE_CASE)) == true
            }?.fileUrl
        val resolvedCategory = courseCategory?.takeIf { it.isNotBlank() }
            ?: categoryId?.let { categoryMap[it] }
            ?: "Academy Course"

        return CourseUiModel(
            id = id,
            shortName = shortName,
            title = displayName?.takeIf { it.isNotBlank() } ?: fullName,
            categoryName = resolvedCategory,
            progressPercent = progress?.toInt()?.coerceIn(0, 100),
            isCompleted = completed == true,
            thumbnailUrl = MoodleUrlUtils.appendTokenToUrl(rawImage, token),
            summaryHtml = summary.orEmpty()
        )
    }

    private fun injectTokenIntoHtmlUrls(html: String, token: String): String {
        val encodedToken = Uri.encode(token)
        return html.replace(
            Regex("(https?://[^\"'\\s>]+/pluginfile\\.php/[^\"'\\s>]+)")
        ) { match ->
            val url = match.value.replace("/pluginfile.php/", "/webservice/pluginfile.php/")
            if (url.contains("token=")) url
            else if (url.contains("?")) "$url&token=$encodedToken"
            else "$url?token=$encodedToken"
        }
    }
}
