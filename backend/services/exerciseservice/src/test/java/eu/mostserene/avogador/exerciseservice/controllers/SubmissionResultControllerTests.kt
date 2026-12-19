package eu.mostserene.avogador.exerciseservice.controllers

import com.fasterxml.jackson.databind.ObjectMapper
import eu.mostserene.avogador.exerciseservice.controllers.mocks.CodingExerciseServiceMocks
import eu.mostserene.avogador.exerciseservice.controllers.mocks.UserCourseServiceMocks
import eu.mostserene.avogador.exerciseservice.courses.UserCourseService
import eu.mostserene.avogador.exerciseservice.exercises.ExerciseService
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExerciseService
import eu.mostserene.avogador.exerciseservice.storage.StorageService
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionResult
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionResultController
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionResultService
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionStatus
import eu.mostserene.avogador.exerciseservice.submissions.Submission
import eu.mostserene.avogador.exerciseservice.submissions.SubmissionService
import eu.mostserene.avogador.exerciseservice.testcases.TestcaseService
import eu.mostserene.avogador.exerciseservice.usertrials.UserTrial
import eu.mostserene.avogador.exerciseservice.usertrials.UserTrialService
import eu.mostserene.avogador.exerciseservice.utils.ProfileManager
import org.junit.jupiter.api.BeforeEach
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
import java.util.Date
import java.util.Optional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@WebMvcTest(SubmissionResultController::class)
@AutoConfigureMockMvc(addFilters = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SubmissionResultControllerTests : AbstractControllerTests() {
    @Autowired
    private lateinit var mvc: MockMvc

    @MockBean
    private lateinit var buildProperties: BuildProperties

    @MockBean
    private lateinit var profileManager: ProfileManager

    @MockBean
    private lateinit var submissionResultService: SubmissionResultService

    @MockBean
    private lateinit var exerciseService: ExerciseService

    @MockBean
    private lateinit var codingExerciseService: CodingExerciseService

    @MockBean
    private lateinit var userCourseService: UserCourseService

    @MockBean
    private lateinit var submissionService: SubmissionService

    @MockBean
    private lateinit var userTrialService: UserTrialService

    @MockBean
    private lateinit var storageService: StorageService

    @MockBean
    private lateinit var testcaseService: TestcaseService

    @BeforeEach
    fun setup() {
        CodingExerciseServiceMocks(codingExerciseService).setup()
        UserCourseServiceMocks(userCourseService).setup()
    }

    @Test
    fun `(200) missing and present summary rows identify user and exercise`() {
        val missingUserId = UUID.fromString("00000000-0000-0000-0000-000000000010")
        val presentUserId = UUID.fromString("00000000-0000-0000-0000-000000000011")
        val submissionId = UUID.fromString("00000000-0000-0000-0000-000000000020")
        val submission = Submission(visibleCodingExercise, presentUserId, Date())
        val idField = Submission::class.java.getDeclaredField("id")
        idField.isAccessible = true
        idField.set(submission, submissionId)

        `when`(userTrialService.getUsersFromTrial(practice))
            .thenReturn(listOf(UserTrial(missingUserId, practice, false), UserTrial(presentUserId, practice, false)))
        `when`(submissionService.getLatestSubmissionFromExerciseAndUserId(visibleCodingExercise, missingUserId))
            .thenReturn(Optional.empty())
        `when`(submissionService.getLatestSubmissionFromExerciseAndUserId(visibleCodingExercise, presentUserId))
            .thenReturn(Optional.of(submission))
        `when`(submissionResultService.getResultsFromSubmission(submission))
            .thenReturn(listOf(SubmissionResult(submission, visibleTestcase, SubmissionStatus.CORRECT)))

        val result = mvc.get("/public/exercises/coding/${visibleCodingExercise.id}/results") {
            header("User", professorHeader)
        }.andDo {
            print()
        }.andExpect {
            status { isOk() }
        }.andReturn()

        val json = ObjectMapper().readTree(result.response.contentAsString)
        assertEquals(2, json.size())

        val missing = json[0]
        assertEquals("MISSING", missing["status"].asText())
        assertEquals(missingUserId.toString(), missing["userId"].asText())
        assertEquals(visibleCodingExercise.id.toString(), missing["exerciseId"].asText())
        assertTrue(missing["submissionId"].isNull)

        val present = json[1]
        assertEquals("CORRECT", present["status"].asText())
        assertEquals(submissionId.toString(), present["submissionId"].asText())
        assertEquals(presentUserId.toString(), present["userId"].asText())
        assertEquals(visibleCodingExercise.id.toString(), present["exerciseId"].asText())
    }
}
