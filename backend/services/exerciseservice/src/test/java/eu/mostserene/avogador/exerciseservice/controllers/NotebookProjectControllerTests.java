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
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmission;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmissionService;
import eu.mostserene.avogador.exerciseservice.projectservice.userproject.UserProject;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Field;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotebookProjectController.class)
@AutoConfigureMockMvc(addFilters = false)
class NotebookProjectControllerTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final String USER_HEADER = "{\"id\":\"" + USER_ID + "\",\"email\":\"student@stud.unive.it\",\"givenName\":\"Andy\",\"familyName\":\"Bernard\",\"isProfessor\":false,\"isSuperuser\":false}";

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

    private NotebookProject notebookProject;

    @BeforeEach
    void setup() throws Exception {
        notebookProject = new NotebookProject(COURSE_ID, "Project", "Description", true, new Date(System.currentTimeMillis() + 60000), NotebookKernel.IPYKERNEL);
        Field id = Project.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(notebookProject, PROJECT_ID);

        when(notebookProjectService.getNotebookProject(PROJECT_ID)).thenReturn(Optional.of(notebookProject));
        when(userCourseService.getCourseMember(eq(COURSE_ID), any(UserDto.class)))
                .thenReturn(Optional.of(new CourseDetailDto(COURSE_ID, "Course", "2024", false, CourseRole.STUDENT)));
        when(userProjectService.getUserProject(eq(notebookProject), any(UserDto.class)))
                .thenReturn(Optional.of(new UserProject(USER_ID, notebookProject)));
        when(projectSubmissionService.getUserSubmissions(eq(notebookProject), eq(USER_ID))).thenReturn(List.of());
        when(projectSubmissionService.createSubmission(eq(notebookProject), any(UserDto.class), any(MultipartFile.class)))
                .thenReturn(new ProjectSubmission(notebookProject, USER_ID));
    }

    @Test
    void createNotebookProjectSubmission_bindsProjectMultipartPart() throws Exception {
        MockMultipartFile archive = new MockMultipartFile("project", "project.zip", "application/zip", "zip-content".getBytes());
        mvc.perform(multipart("/public/projects/notebook/{projectId}/submissions", PROJECT_ID)
                        .file(archive)
                        .header("User", USER_HEADER))
                .andExpect(status().isOk());

        verify(projectSubmissionService).createSubmission(eq(notebookProject), any(UserDto.class), eq(archive));
    }

    @Test
    void createNotebookProjectSubmission_missingProjectPart_returnsBadRequest() throws Exception {
        mvc.perform(multipart("/public/projects/notebook/{projectId}/submissions", PROJECT_ID)
                        .header("User", USER_HEADER))
                .andExpect(status().isBadRequest());
    }
}
