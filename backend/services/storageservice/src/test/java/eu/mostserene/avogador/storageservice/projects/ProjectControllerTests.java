package eu.mostserene.avogador.storageservice.projects;

import eu.mostserene.avogador.storageservice.amqp.Sender;
import eu.mostserene.avogador.storageservice.utils.ProfileManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProjectController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectControllerTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID SUBMISSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Autowired
    private MockMvc mvc;

    @MockBean
    private Sender sender;

    @MockBean
    private BuildProperties buildProperties;

    @MockBean
    private ProfileManager profileManager;

    @Test
    void createProjectSubmission_bindsFilePartAndStoresSubmission() throws Exception {
        MockMultipartFile archive = new MockMultipartFile("file", "submission.tar.gz", "application/gzip", "archive".getBytes());
        ProjectStorage storage = mock(ProjectStorage.class);

        try (MockedStatic<ProjectStorageImpl> storageFactory = Mockito.mockStatic(ProjectStorageImpl.class)) {
            storageFactory.when(() -> ProjectStorageImpl.of(COURSE_ID, PROJECT_ID)).thenReturn(storage);

            mvc.perform(multipart("/courses/{courseId}/projects/{projectId}/submissions/{submissionId}",
                            COURSE_ID, PROJECT_ID, SUBMISSION_ID)
                            .file(archive))
                    .andExpect(status().isOk());

            verify(storage).saveSubmission(SUBMISSION_ID, archive);
            verify(sender).send("exercises", "projects.submission.save",
                    new ProjectSubmissionDTO(COURSE_ID, PROJECT_ID, SUBMISSION_ID));
        }
    }

    @Test
    void addFileToSubmission_bindsFilePartAndFilenameParameter() throws Exception {
        MockMultipartFile extra = new MockMultipartFile("file", "exec.out", "text/plain", "output".getBytes());
        ProjectStorage storage = mock(ProjectStorage.class);

        try (MockedStatic<ProjectStorageImpl> storageFactory = Mockito.mockStatic(ProjectStorageImpl.class)) {
            storageFactory.when(() -> ProjectStorageImpl.of(COURSE_ID, PROJECT_ID)).thenReturn(storage);

            mvc.perform(multipart(HttpMethod.PUT, "/courses/{courseId}/projects/{projectId}/submissions/{submissionId}",
                            COURSE_ID, PROJECT_ID, SUBMISSION_ID)
                            .file(extra)
                            .param("filename", "exec.out"))
                    .andExpect(status().isOk());

            verify(storage).addFileToSubmission(eq(SUBMISSION_ID), eq("exec.out"), any(MultipartFile.class));
        }
    }

    @Test
    void createProjectSubmission_missingFilePart_returnsBadRequest() throws Exception {
        mvc.perform(multipart("/courses/{courseId}/projects/{projectId}/submissions/{submissionId}",
                        COURSE_ID, PROJECT_ID, SUBMISSION_ID))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addFileToSubmission_missingFilePart_returnsBadRequest() throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, "/courses/{courseId}/projects/{projectId}/submissions/{submissionId}",
                        COURSE_ID, PROJECT_ID, SUBMISSION_ID)
                        .param("filename", "exec.out"))
                .andExpect(status().isBadRequest());
    }
}
