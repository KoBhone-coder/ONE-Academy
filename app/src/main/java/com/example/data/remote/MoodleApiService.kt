package com.example.data.remote

import com.example.data.model.AutologinKeyResponseDto
import com.example.data.model.CourseCategoryDto
import com.example.data.model.CourseDto
import com.example.data.model.CourseGradesResponseDto
import com.example.data.model.CourseSectionDto
import com.example.data.model.PagesByCoursesResponseDto
import com.example.data.model.SiteInfoDto
import com.example.data.model.TokenResponseDto
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface MoodleApiService {

    @FormUrlEncoded
    @POST("login/token.php")
    suspend fun loginForToken(
        @Field("username") username: String,
        @Field("password") password: String,
        @Field("service") service: String = "moodle_mobile_app"
    ): TokenResponseDto

    @GET("webservice/rest/server.php")
    suspend fun getSiteInfo(
        @Query("wstoken") token: String,
        @Query("wsfunction") function: String = "core_webservice_get_site_info",
        @Query("moodlewsrestformat") format: String = "json"
    ): SiteInfoDto

    @GET("webservice/rest/server.php")
    suspend fun getUsersCourses(
        @Query("wstoken") token: String,
        @Query("userid") userId: Int,
        @Query("wsfunction") function: String = "core_enrol_get_users_courses",
        @Query("moodlewsrestformat") format: String = "json"
    ): List<CourseDto>

    @GET("webservice/rest/server.php")
    suspend fun getCourseCategories(
        @Query("wstoken") token: String,
        @Query("wsfunction") function: String = "core_course_get_categories",
        @Query("moodlewsrestformat") format: String = "json"
    ): List<CourseCategoryDto>

    @GET("webservice/rest/server.php")
    suspend fun getCourseContents(
        @Query("wstoken") token: String,
        @Query("courseid") courseId: Int,
        @Query("wsfunction") function: String = "core_course_get_contents",
        @Query("moodlewsrestformat") format: String = "json"
    ): List<CourseSectionDto>

    @GET("webservice/rest/server.php")
    suspend fun getPagesByCourses(
        @Query("wstoken") token: String,
        @Query("courseids[0]") courseId: Int,
        @Query("wsfunction") function: String = "mod_page_get_pages_by_courses",
        @Query("moodlewsrestformat") format: String = "json"
    ): PagesByCoursesResponseDto

    @GET("webservice/rest/server.php")
    suspend fun getCourseGrades(
        @Query("wstoken") token: String,
        @Query("userid") userId: Int,
        @Query("wsfunction") function: String = "gradereport_overview_get_course_grades",
        @Query("moodlewsrestformat") format: String = "json"
    ): CourseGradesResponseDto

    @FormUrlEncoded
    @POST("webservice/rest/server.php")
    suspend fun getAutologinKey(
        @Field("wstoken") token: String,
        @Field("privatetoken") privateToken: String,
        @Field("wsfunction") function: String = "tool_mobile_get_autologin_key",
        @Field("moodlewsrestformat") format: String = "json"
    ): AutologinKeyResponseDto
}
