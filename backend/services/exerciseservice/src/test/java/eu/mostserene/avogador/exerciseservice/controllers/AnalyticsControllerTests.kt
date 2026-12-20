package eu.mostserene.avogador.exerciseservice.controllers

import com.fasterxml.jackson.databind.ObjectMapper
import eu.mostserene.avogador.exerciseservice.analytics.AnalyticsController
import eu.mostserene.avogador.exerciseservice.analytics.AnalyticsService
import eu.mostserene.avogador.exerciseservice.controllers.mocks.CodingExerciseServiceMocks
import eu.mostserene.avogador.exerciseservice.controllers.mocks.TrialServiceMocks
import eu.mostserene.avogador.exerciseservice.controllers.mocks.UserCourseServiceMocks
import eu.mostserene.avogador.exerciseservice.courses.UserCourseService
import eu.mostserene.avogador.exerciseservice.exercises.ExerciseService
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExerciseService
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionStatus
import eu.mostserene.avogador.exerciseservice.trials.TrialService
import eu.mostserene.avogador.exerciseservice.utils.NotFoundException
import eu.mostserene.avogador.exerciseservice.utils.ProfileManager
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.info.BuildProperties
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import java.util.Optional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@WebMvcTest(AnalyticsController::class)
@AutoConfigureMockMvc(addFilters = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AnalyticsControllerTests : AbstractControllerTests() {
    @Autowired
    private lateinit var mvc: MockMvc

    @MockBean
    private lateinit var buildProperties: BuildProperties

    @MockBean
    private lateinit var profileManager: ProfileManager

    @MockBean
    private lateinit var analyticsService: AnalyticsService

    @MockBean
    private lateinit var userCourseService: UserCourseService

    @MockBean
    private lateinit var trialService: TrialService

    @MockBean
    private lateinit var exerciseService: ExerciseService

    @MockBean
    private lateinit var codingExerciseService: CodingExerciseService

    @BeforeEach
    fun setup() {
        TrialServiceMocks(trialService).setup()
        UserCourseServiceMocks(userCourseService).setup()
        CodingExerciseServiceMocks(codingExerciseService).setup()
        `when`(analyticsService.getExerciseResults(visibleCodingExercise))
            .thenReturn(mapOf(SubmissionStatus.CORRECT to 2L, SubmissionStatus.WRONG_ANSWER to 1L))
    }

    @Nested
    inner class GetExerciseResults {
        @Test
        fun `(200) valid trial and exercise pair`() {
            val result = mvc.get("/public/analytics/trials/${practice.id}/exercises/${visibleCodingExercise.id}/results") {
                header("User", professorHeader)
            }.andDo {
                print()
            }.andExpect {
                status { isOk() }
            }.andReturn()

            val json = ObjectMapper().readTree(result.response.contentAsString)
            assertEquals(2, json["CORRECT"].asInt())
            assertEquals(1, json["WRONG_ANSWER"].asInt())
        }

        @Test
        fun `(400) exercise does not belong to trial`() {
            `when`(trialService.getTrialById(hiddenPractice.id))
                .thenReturn(Optional.of(hiddenPractice))

            mvc.get("/public/analytics/trials/${hiddenPractice.id}/exercises/${visibleCodingExercise.id}/results") {
                header("User", professorHeader)
            }.andDo {
                print()
            }.andExpect {
                status { isBadRequest() }
            }
        }

        @Test
        fun `(404) missing exercise reports exercise id`() {
            val missingExerciseId = UUID.fromString("00000000-0000-0000-0000-000000000099")

            val result = mvc.get("/public/analytics/trials/${practice.id}/exercises/$missingExerciseId/results") {
                header("User", professorHeader)
            }.andDo {
                print()
            }.andExpect {
                status { isNotFound() }
            }.andReturn()

            val exception = result.resolvedException
            assertTrue(exception is NotFoundException)
            assertEquals("Exercise with id: $missingExerciseId not found", exception.message)
        }
    }
}
