package com.example

import com.example.data.local.SessionManager
import com.example.data.model.CourseUiModel
import com.example.data.repository.MoodleUrlUtils
import com.example.ui.viewmodel.CoursesUiState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MoodleLogicTest {

    @Test
    fun normalizeBaseUrl_addsHttpsAndTrailingSlash() {
        assertEquals(
            "https://oneacademy.moodiy.school/",
            SessionManager.normalizeBaseUrl("oneacademy.moodiy.school")
        )
        assertEquals(
            "https://oneacademy.moodiy.school/",
            SessionManager.normalizeBaseUrl("https://oneacademy.moodiy.school")
        )
        assertEquals(
            SessionManager.DEFAULT_BASE_URL,
            SessionManager.normalizeBaseUrl("   ")
        )
    }

    @Test
    fun appendTokenToUrl_rewritesPluginfileAndAppendsToken() {
        val raw = "https://oneacademy.moodiy.school/pluginfile.php/15/course/overviewfiles/cover.png"
        val result = MoodleUrlUtils.appendTokenToUrl(raw, "abc123")
        assertEquals(
            "https://oneacademy.moodiy.school/webservice/pluginfile.php/15/course/overviewfiles/cover.png?token=abc123",
            result
        )
    }

    @Test
    fun appendTokenToUrl_preservesExistingQueryParams() {
        val raw = "https://oneacademy.moodiy.school/webservice/pluginfile.php/9/mod_resource/content/1/doc.pdf?forcedownload=1"
        val result = MoodleUrlUtils.appendTokenToUrl(raw, "tok999")
        assertEquals(
            "https://oneacademy.moodiy.school/webservice/pluginfile.php/9/mod_resource/content/1/doc.pdf?forcedownload=1&token=tok999",
            result
        )
    }

    @Test
    fun coursesUiState_filtersByQueryAndCategory() {
        val courses = listOf(
            CourseUiModel(1, "MATH101", "Calculus I", "Mathematics", 45, false, null, ""),
            CourseUiModel(2, "CS201", "Data Structures", "Computer Science", 80, false, null, ""),
            CourseUiModel(3, "CS101", "Intro to Programming", "Computer Science", 100, true, null, "")
        )
        val state = CoursesUiState(
            isLoading = false,
            allCourses = courses,
            searchQuery = "data",
            selectedCategory = "Computer Science"
        )
        assertEquals(listOf("All", "Computer Science", "Mathematics"), state.categories)
        assertEquals(1, state.filteredCourses.size)
        assertEquals(2, state.filteredCourses.first().id)
    }

    @Test
    fun buildAutologinUrl_appendsUserIdKeyAndUrlToGo() {
        val result = MoodleUrlUtils.buildAutologinUrl(
            autologinBaseUrl = "https://oneacademy.moodiy.school/admin/tool/mobile/autologin.php",
            userId = 42,
            key = "secretkey123",
            targetUrl = "https://oneacademy.moodiy.school/mod/quiz/view.php?id=99"
        )
        assertEquals(
            "https://oneacademy.moodiy.school/admin/tool/mobile/autologin.php?userid=42&key=secretkey123&urltogo=https%3A%2F%2Foneacademy.moodiy.school%2Fmod%2Fquiz%2Fview.php%3Fid%3D99",
            result
        )
    }
}
