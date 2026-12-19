package eu.mostserene.avogador.exerciseservice.controllers;

import eu.mostserene.avogador.exerciseservice.courses.CourseDetailDto;
import eu.mostserene.avogador.exerciseservice.courses.CourseRole;
import eu.mostserene.avogador.exerciseservice.courses.CourseService;
import eu.mostserene.avogador.exerciseservice.courses.UserCourseService;
import eu.mostserene.avogador.exerciseservice.projectservice.notebookprojects.NotebookKernel;
import eu.mostserene.avogador.exerciseservice.projectservice.notebookprojects.NotebookProject;
import eu.mostserene.avogador.exerciseservice.projectservice.notebookprojects.NotebookProjectController;
import eu.mostserene.avogador.exerciseservice.projectservice.notebookprojects.NotebookProjectService;
import eu.mostserene.avogador.exerciseservice.projectservice.projects.Project;
import eu.mostserene.avogador.exerciseservice.projectservice.projects.ProjectService;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmissionService;
import eu.mostserene.avogador.exerciseservice.projectservice.userproject.UserProjectService;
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

import java.lang.reflect.Field;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotebookProjectController.class)
@AutoConfigureMockMvc(addFilters = false)
class NotebookProjectControllerMassAssignmentTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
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
    private NotebookProjectService notebookProjectService;
    @MockBean
    private UserProjectService userProjectService;
    @MockBean
    private CourseService courseService;
    @MockBean
    private UserCourseService userCourseService;
    @MockBean
    private ProjectSubmissionService projectSubmissionService;

    private NotebookProject storedProject;

    @BeforeEach
    void setup() throws Exception {
        storedProject = new NotebookProject(COURSE_ID, "Old name", "Old description", false,
                new Date(System.currentTimeMillis() + 60000), NotebookKernel.IPYKERNEL);
        Field id = Project.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(storedProject, PROJECT_ID);

        when(projectService.getProjectById(PROJECT_ID)).thenReturn(Optional.of(storedProject));
        when(userCourseService.getCourseCollaborator(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.ADMIN)));
        when(notebookProjectService.updateProject(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void updatePersistsStoredProjectAndIgnoresCourseIdKernelAndUnknownFields() throws Exception {
        String body = "{\"id\":\"" + PROJECT_ID + "\",\"courseId\":\"" + OTHER_COURSE_ID
                + "\",\"name\":\"New name\",\"description\":\"New description\",\"canSubmit\":true,"
                + "\"kernel\":null,\"unknownField\":\"ignored\"}";

        mvc.perform(put("/public/projects/notebook/{projectId}", PROJECT_ID)
                        .header("User", PROFESSOR_HEADER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        verify(notebookProjectService).updateProject(same(storedProject));
        assertEquals("New name", storedProject.getName());
        assertEquals("New description", storedProject.getDescription());
        assertEquals(true, storedProject.getCanSubmit());
        assertEquals(COURSE_ID, storedProject.getCourseId());
        assertEquals(NotebookKernel.IPYKERNEL, storedProject.getKernel());
        assertNotNull(storedProject.getId());
    }
}
