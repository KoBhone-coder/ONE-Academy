package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.io.IOException

class MoodleApiException(
    val errorCode: String?,
    override val message: String
) : IOException(message)

@JsonClass(generateAdapter = true)
data class MoodleErrorDto(
    @Json(name = "exception") val exception: String? = null,
    @Json(name = "errorcode") val errorCode: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null
)

@JsonClass(generateAdapter = true)
data class TokenResponseDto(
    @Json(name = "token") val token: String? = null,
    @Json(name = "privatetoken") val privateToken: String? = null,
    @Json(name = "error") val error: String? = null,
    @Json(name = "errorcode") val errorCode: String? = null
)

@JsonClass(generateAdapter = true)
data class SiteInfoDto(
    @Json(name = "sitename") val siteName: String = "",
    @Json(name = "username") val username: String = "",
    @Json(name = "firstname") val firstName: String = "",
    @Json(name = "lastname") val lastName: String = "",
    @Json(name = "fullname") val fullName: String = "",
    @Json(name = "lang") val lang: String? = null,
    @Json(name = "userid") val userId: Int = 0,
    @Json(name = "siteurl") val siteUrl: String = "",
    @Json(name = "userpictureurl") val userPictureUrl: String? = null,
    @Json(name = "release") val release: String? = null,
    @Json(name = "version") val version: String? = null
)

@JsonClass(generateAdapter = true)
data class CourseOverviewFileDto(
    @Json(name = "filename") val fileName: String? = null,
    @Json(name = "fileurl") val fileUrl: String? = null,
    @Json(name = "mimetype") val mimeType: String? = null
)

@JsonClass(generateAdapter = true)
data class CourseDto(
    @Json(name = "id") val id: Int,
    @Json(name = "shortname") val shortName: String = "",
    @Json(name = "fullname") val fullName: String = "",
    @Json(name = "displayname") val displayName: String? = null,
    @Json(name = "enrolledusercount") val enrolledUserCount: Int? = null,
    @Json(name = "idnumber") val idNumber: String? = null,
    @Json(name = "visible") val visible: Int? = null,
    @Json(name = "summary") val summary: String? = null,
    @Json(name = "format") val format: String? = null,
    @Json(name = "startdate") val startDate: Long? = null,
    @Json(name = "enddate") val endDate: Long? = null,
    @Json(name = "category") val categoryId: Int? = null,
    @Json(name = "coursecategory") val courseCategory: String? = null,
    @Json(name = "progress") val progress: Double? = null,
    @Json(name = "completed") val completed: Boolean? = null,
    @Json(name = "courseimage") val courseImage: String? = null,
    @Json(name = "overviewfiles") val overviewFiles: List<CourseOverviewFileDto>? = null
)

@JsonClass(generateAdapter = true)
data class CourseCategoryDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String = ""
)

@JsonClass(generateAdapter = true)
data class CourseSectionDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String? = null,
    @Json(name = "visible") val visible: Int? = null,
    @Json(name = "summary") val summary: String? = null,
    @Json(name = "section") val section: Int? = null,
    @Json(name = "modules") val modules: List<CourseModuleDto>? = null
)

@JsonClass(generateAdapter = true)
data class CourseModuleDto(
    @Json(name = "id") val id: Int,
    @Json(name = "url") val url: String? = null,
    @Json(name = "name") val name: String = "",
    @Json(name = "instance") val instance: Int? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "visible") val visible: Int? = null,
    @Json(name = "uservisible") val userVisible: Boolean? = null,
    @Json(name = "modicon") val modIcon: String? = null,
    @Json(name = "modname") val modName: String = "",
    @Json(name = "modplural") val modPlural: String? = null,
    @Json(name = "completion") val completion: Int? = null,
    @Json(name = "completiondata") val completionData: CompletionDataDto? = null,
    @Json(name = "contents") val contents: List<ModuleContentDto>? = null
)

@JsonClass(generateAdapter = true)
data class CompletionDataDto(
    @Json(name = "state") val state: Int? = null,
    @Json(name = "timecompleted") val timeCompleted: Long? = null
)

@JsonClass(generateAdapter = true)
data class ModuleContentDto(
    @Json(name = "type") val type: String? = null,
    @Json(name = "filename") val fileName: String? = null,
    @Json(name = "filepath") val filePath: String? = null,
    @Json(name = "filesize") val fileSize: Long? = null,
    @Json(name = "fileurl") val fileUrl: String? = null,
    @Json(name = "mimetype") val mimeType: String? = null,
    @Json(name = "content") val content: String? = null
)

@JsonClass(generateAdapter = true)
data class PagesByCoursesResponseDto(
    @Json(name = "pages") val pages: List<MoodlePageDto>? = null
)

@JsonClass(generateAdapter = true)
data class MoodlePageDto(
    @Json(name = "id") val id: Int,
    @Json(name = "coursemodule") val courseModule: Int,
    @Json(name = "course") val course: Int,
    @Json(name = "name") val name: String = "",
    @Json(name = "intro") val intro: String? = null,
    @Json(name = "content") val content: String = ""
)

@JsonClass(generateAdapter = true)
data class CourseGradesResponseDto(
    @Json(name = "grades") val grades: List<CourseGradeDto>? = null
)

@JsonClass(generateAdapter = true)
data class CourseGradeDto(
    @Json(name = "courseid") val courseId: Int,
    @Json(name = "grade") val grade: String? = null,
    @Json(name = "rawgrade") val rawGrade: String? = null,
    @Json(name = "rank") val rank: Int? = null
)

@JsonClass(generateAdapter = true)
data class AutologinKeyResponseDto(
    @Json(name = "key") val key: String? = null,
    @Json(name = "autologinurl") val autologinUrl: String? = null
)

data class UserSession(
    val baseUrl: String,
    val token: String,
    val privateToken: String,
    val userId: Int,
    val username: String,
    val password: String = "",
    val fullName: String,
    val siteName: String,
    val userPictureUrl: String
)

data class AutologinResult(
    val targetUrl: String,
    val usedAutologin: Boolean,
    val fallbackReason: String? = null
)

data class CourseUiModel(
    val id: Int,
    val shortName: String,
    val title: String,
    val categoryName: String,
    val progressPercent: Int?,
    val isCompleted: Boolean,
    val thumbnailUrl: String?,
    val summaryHtml: String
)

data class CourseGradeUiModel(
    val courseId: Int,
    val courseTitle: String,
    val courseShortName: String,
    val categoryName: String,
    val gradeDisplay: String,
    val rawGrade: String?,
    val rank: Int?
)
