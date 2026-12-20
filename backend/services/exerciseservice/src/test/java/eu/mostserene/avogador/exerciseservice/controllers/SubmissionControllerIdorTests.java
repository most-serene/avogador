package eu.mostserene.avogador.exerciseservice.controllers;

import eu.mostserene.avogador.exerciseservice.amqp.Sender;
import eu.mostserene.avogador.exerciseservice.courses.CourseDetailDto;
import eu.mostserene.avogador.exerciseservice.courses.CourseRole;
import eu.mostserene.avogador.exerciseservice.courses.CourseService;
import eu.mostserene.avogador.exerciseservice.courses.UserCourseService;
import eu.mostserene.avogador.exerciseservice.exercises.ExerciseService;
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExercise;
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExerciseService;
import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionResultService;
import eu.mostserene.avogador.exerciseservice.submissions.Submission;
import eu.mostserene.avogador.exerciseservice.submissions.SubmissionController;
import eu.mostserene.avogador.exerciseservice.submissions.SubmissionService;
import eu.mostserene.avogador.exerciseservice.testcases.TestcaseService;
import eu.mostserene.avogador.exerciseservice.trials.Trial;
import eu.mostserene.avogador.exerciseservice.users.UserDto;
import eu.mostserene.avogador.exerciseservice.usertrials.UserTrialService;
import eu.mostserene.avogador.exerciseservice.utils.ProfileManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SubmissionController.class)
@AutoConfigureMockMvc(addFilters = false)
class SubmissionControllerIdorTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OTHER_EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID SUBMISSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final String PROFESSOR_HEADER = "{\"id\":\"00000000-0000-0000-0000-000000000010\",\"email\":\"prof@unive.it\",\"givenName\":\"Jim\",\"familyName\":\"Halpert\",\"isProfessor\":true,\"isSuperuser\":false}";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BuildProperties buildProperties;
    @MockBean
    private ProfileManager profileManager;
    @MockBean
    private ExerciseService exerciseService;
    @MockBean
    private CodingExerciseService codingExerciseService;
    @MockBean
    private UserCourseService userCourseService;
    @MockBean
    private SubmissionService submissionService;
    @MockBean
    private SubmissionResultService submissionResultService;
    @MockBean
    private TestcaseService testcaseService;
    @MockBean
    private UserTrialService userTrialService;
    @MockBean
    private StorageService storageService;
    @MockBean
    private CourseService courseService;
    @MockBean
    private Sender sender;

    @BeforeEach
    void setup() {
        CodingExercise exercise = mock(CodingExercise.class);
        Trial trial = mock(Trial.class);
        CodingExercise otherExercise = mock(CodingExercise.class);
        Submission foreignSubmission = mock(Submission.class);

        when(exercise.getId()).thenReturn(EXERCISE_ID);
        when(exercise.getTrial()).thenReturn(trial);
        when(trial.getCourseId()).thenReturn(COURSE_ID);
        when(otherExercise.getId()).thenReturn(OTHER_EXERCISE_ID);
        when(foreignSubmission.getId()).thenReturn(SUBMISSION_ID);
        when(foreignSubmission.getExercise()).thenReturn(otherExercise);

        when(codingExerciseService.getCodingExercise(EXERCISE_ID)).thenReturn(Optional.of(exercise));
        when(userCourseService.getCourseMember(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.COLLABORATOR)));
        when(userCourseService.getCourseCollaborator(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.COLLABORATOR)));
        when(submissionService.getSubmission(SUBMISSION_ID)).thenReturn(Optional.of(foreignSubmission));
    }

    @Test
    void getForeignSubmissionUnderExercise_returnsNotFound() throws Exception {
        mvc.perform(get("/public/exercises/coding/{exerciseId}/submissions/{submissionId}", EXERCISE_ID, SUBMISSION_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());

        verify(submissionService, never()).exportToDto(any());
    }

    @Test
    void downloadForeignSubmissionUnderExercise_returnsNotFound() throws Exception {
        mvc.perform(get("/public/exercises/coding/{exerciseId}/submissions/{submissionId}/download", EXERCISE_ID, SUBMISSION_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());

        verify(storageService, never()).getSubmissionSource(any());
    }
}
