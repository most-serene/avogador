package eu.mostserene.avogador.exerciseservice.controllers;

import eu.mostserene.avogador.exerciseservice.courses.CourseDetailDto;
import eu.mostserene.avogador.exerciseservice.courses.CourseRole;
import eu.mostserene.avogador.exerciseservice.courses.UserCourseService;
import eu.mostserene.avogador.exerciseservice.projectservice.projects.Project;
import eu.mostserene.avogador.exerciseservice.projectservice.projects.ProjectService;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmission;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmissionController;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmissionService;
import eu.mostserene.avogador.exerciseservice.projectservice.userproject.UserProjectService;
import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import eu.mostserene.avogador.exerciseservice.users.UserDto;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProjectSubmissionController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectSubmissionControllerIdorTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OTHER_PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID SUBMISSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final String PROFESSOR_HEADER = "{\"id\":\"00000000-0000-0000-0000-000000000010\",\"email\":\"prof@unive.it\",\"givenName\":\"Jim\",\"familyName\":\"Halpert\",\"isProfessor\":true,\"isSuperuser\":false}";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BuildProperties buildProperties;
    @MockBean
    private ProfileManager profileManager;
    @MockBean
    private ProjectService projectService;
    @MockBean
    private ProjectSubmissionService projectSubmissionService;
    @MockBean
    private UserProjectService userProjectService;
    @MockBean
    private UserCourseService userCourseService;
    @MockBean
    private StorageService storageService;

    @BeforeEach
    void setup() {
        Project project = mock(Project.class);
        Project otherProject = mock(Project.class);
        ProjectSubmission foreignSubmission = mock(ProjectSubmission.class);

        when(project.getId()).thenReturn(PROJECT_ID);
        when(project.getCourseId()).thenReturn(COURSE_ID);
        when(otherProject.getId()).thenReturn(OTHER_PROJECT_ID);
        when(foreignSubmission.getId()).thenReturn(SUBMISSION_ID);
        when(foreignSubmission.getProject()).thenReturn(otherProject);

        when(projectService.getProjectById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userCourseService.getCourseMember(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.COLLABORATOR)));
        when(projectSubmissionService.getProjectSubmissionById(SUBMISSION_ID)).thenReturn(Optional.of(foreignSubmission));
    }

    @Test
    void getForeignProjectSubmissionUnderProject_returnsNotFound() throws Exception {
        mvc.perform(get("/public/projects/{projectId}/submissions/{submissionId}", PROJECT_ID, SUBMISSION_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());
    }

    @Test
    void downloadForeignProjectSubmissionUnderProject_returnsNotFound() throws Exception {
        mvc.perform(get("/public/projects/{projectId}/submissions/{submissionId}/download", PROJECT_ID, SUBMISSION_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());
        mvc.perform(get("/public/projects/{projectId}/submissions/{submissionId}/download/extra", PROJECT_ID, SUBMISSION_ID)
                        .param("filename", "tree.txt")
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());

        verify(storageService, never()).getProjectSubmissionArchive(any());
        verify(storageService, never()).getProjectSubmissionExtraFile(any(), any());
    }

    @Test
    void confirmForeignProjectSubmissionUnderProject_returnsNotFound() throws Exception {
        mvc.perform(put("/public/projects/{projectId}/submissions/{submissionId}/confirm", PROJECT_ID, SUBMISSION_ID)
                        .header("User", PROFESSOR_HEADER))
                .andExpect(status().isNotFound());

        verify(projectSubmissionService, never()).confirmSubmission(any());
    }
}
