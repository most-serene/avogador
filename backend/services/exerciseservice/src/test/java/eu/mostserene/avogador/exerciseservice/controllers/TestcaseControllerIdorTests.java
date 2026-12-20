package eu.mostserene.avogador.exerciseservice.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import eu.mostserene.avogador.exerciseservice.courses.CourseDetailDto;
import eu.mostserene.avogador.exerciseservice.courses.CourseRole;
import eu.mostserene.avogador.exerciseservice.courses.UserCourseService;
import eu.mostserene.avogador.exerciseservice.exercises.ExerciseService;
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExercise;
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExerciseService;
import eu.mostserene.avogador.exerciseservice.testcases.Testcase;
import eu.mostserene.avogador.exerciseservice.testcases.TestcaseController;
import eu.mostserene.avogador.exerciseservice.testcases.TestcaseDetailDto;
import eu.mostserene.avogador.exerciseservice.testcases.TestcaseService;
import eu.mostserene.avogador.exerciseservice.trials.Trial;
import eu.mostserene.avogador.exerciseservice.trials.TrialService;
import eu.mostserene.avogador.exerciseservice.users.UserDto;
import eu.mostserene.avogador.exerciseservice.utils.ProfileManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TestcaseController.class)
@AutoConfigureMockMvc(addFilters = false)
class TestcaseControllerIdorTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TRIAL_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID OTHER_EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID FOREIGN_TESTCASE_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final String PROFESSOR_HEADER = "{\"id\":\"00000000-0000-0000-0000-000000000010\",\"email\":\"prof@unive.it\",\"givenName\":\"Jim\",\"familyName\":\"Halpert\",\"isProfessor\":true,\"isSuperuser\":false}";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BuildProperties buildProperties;
    @MockBean
    private ProfileManager profileManager;
    @MockBean
    private TestcaseService testcaseService;
    @MockBean
    private ExerciseService exerciseService;
    @MockBean
    private CodingExerciseService codingExerciseService;
    @MockBean
    private TrialService trialService;
    @MockBean
    private UserCourseService userCourseService;

    private Testcase foreignTestcase;

    @BeforeEach
    void setup() {
        CodingExercise exercise = mock(CodingExercise.class);
        Trial trial = mock(Trial.class);
        CodingExercise otherExercise = mock(CodingExercise.class);
        foreignTestcase = mock(Testcase.class);

        when(exercise.getId()).thenReturn(EXERCISE_ID);
        when(exercise.getTrial()).thenReturn(trial);
        when(trial.getId()).thenReturn(TRIAL_ID);
        when(trial.getCourseId()).thenReturn(COURSE_ID);
        when(otherExercise.getId()).thenReturn(OTHER_EXERCISE_ID);
        when(foreignTestcase.getId()).thenReturn(FOREIGN_TESTCASE_ID);
        when(foreignTestcase.getExercise()).thenReturn(otherExercise);

        when(codingExerciseService.getCodingExercise(EXERCISE_ID)).thenReturn(Optional.of(exercise));
        when(trialService.getTrialById(TRIAL_ID)).thenReturn(Optional.of(trial));
        when(userCourseService.getCourseCollaborator(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.ADMIN)));
        when(userCourseService.getCourseMember(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.ADMIN)));
        when(testcaseService.getSimpleTestcase(FOREIGN_TESTCASE_ID)).thenReturn(Optional.of(foreignTestcase));
        when(testcaseService.getTestcase(any(), eq(FOREIGN_TESTCASE_ID))).thenReturn(Optional.empty());
    }

    @Test
    void getForeignTestcase_underAnotherExercise_returnsNotFound() throws Exception {
        mvc.perform(get("/public/exercises/coding/{exerciseId}/testcases/{testcaseId}", EXERCISE_ID, FOREIGN_TESTCASE_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());

        verify(testcaseService).getTestcase(any(), eq(FOREIGN_TESTCASE_ID));
    }

    @Test
    void updateForeignTestcase_underAnotherExercise_returnsNotFoundAndDoesNotUpdate() throws Exception {
        TestcaseDetailDto dto = new TestcaseDetailDto(FOREIGN_TESTCASE_ID, EXERCISE_ID, true, 1, "in", "out");
        mvc.perform(put("/public/exercises/coding/{exerciseId}/testcases", EXERCISE_ID)
                        .header("User", PROFESSOR_HEADER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(dto)))
                .andExpect(status().isNotFound());

        verify(testcaseService, never()).updateTestcase(any(), any());
    }

    @Test
    void deleteForeignTestcase_underAnotherExercise_returnsNotFoundAndDoesNotDelete() throws Exception {
        mvc.perform(delete("/public/exercises/coding/{exerciseId}/testcases/{testcaseId}", EXERCISE_ID, FOREIGN_TESTCASE_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());

        verify(testcaseService, never()).deleteTestcase(any(), any());
    }
}
