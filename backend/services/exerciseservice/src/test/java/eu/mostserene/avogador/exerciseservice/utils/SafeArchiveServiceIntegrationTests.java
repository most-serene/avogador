package eu.mostserene.avogador.exerciseservice.utils;

import eu.mostserene.avogador.exerciseservice.antiplagiarism.AntiPlagiarismServiceImpl;
import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExercise;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmission;
import eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions.ProjectSubmissionServiceImpl;
import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SafeArchiveServiceIntegrationTests {
    @TempDir
    Path tempDir;

    @Test
    void projectSubmissionConvertsValidZipAndRejectsTraversalZip() throws Exception {
        ProjectSubmissionServiceImpl service = new ProjectSubmissionServiceImpl();
        ProjectSubmission submission = new ProjectSubmission();
        java.lang.reflect.Field id = ProjectSubmission.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(submission, UUID.randomUUID());

        byte[] validZip = zipBytes("project/hello.txt", "hello".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile validUpload = new MockMultipartFile("project", "project.zip", "application/zip", validZip);
        Method convert = ProjectSubmissionServiceImpl.class.getDeclaredMethod("convertZipToTarGz", ProjectSubmission.class, org.springframework.web.multipart.MultipartFile.class);
        convert.setAccessible(true);

        @SuppressWarnings("unchecked")
        Pair<File, String> result = (Pair<File, String>) convert.invoke(service, submission, validUpload);
        try {
            assertNotNull(result.getLeft());
            assertTrue(result.getLeft().exists());
            assertTrue(result.getRight().contains("hello.txt"));
        } finally {
            FileUtils.deleteQuietly(result.getLeft().getParentFile());
        }

        byte[] maliciousZip = zipBytes("../evil.txt", "evil".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile maliciousUpload = new MockMultipartFile("project", "project.zip", "application/zip", maliciousZip);
        InvocationTargetException exception = assertThrows(InvocationTargetException.class,
                () -> convert.invoke(service, submission, maliciousUpload));
        assertTrue(exception.getCause() instanceof IOException);
    }

    @Test
    void plagiarismArchiveExtractionUsesSafeExtractor() throws Exception {
        StorageService storageService = mock(StorageService.class);
        AntiPlagiarismServiceImpl service = new AntiPlagiarismServiceImpl();
        ReflectionTestUtils.setField(service, "storageService", storageService);

        File archive = tempDir.resolve("submissions.tar.gz").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(
                new GzipCompressorOutputStream(new FileOutputStream(archive)))) {
            TarArchiveEntry directory = new TarArchiveEntry("submission-1/");
            tar.putArchiveEntry(directory);
            tar.closeArchiveEntry();
            byte[] content = "class Main {}".getBytes(StandardCharsets.UTF_8);
            TarArchiveEntry file = new TarArchiveEntry("submission-1/Main.java");
            file.setSize(content.length);
            tar.putArchiveEntry(file);
            tar.write(content);
            tar.closeArchiveEntry();
        }
        when(storageService.getExerciseLatestSubmissionsSources(any(CodingExercise.class), any()))
                .thenReturn(new ByteArrayResource(Files.readAllBytes(archive.toPath())));

        File workDir = tempDir.resolve("work").toFile();
        workDir.mkdirs();
        Method unpack = AntiPlagiarismServiceImpl.class.getDeclaredMethod(
                "getAndUnpackSubmissions", CodingExercise.class, List.class, File.class);
        unpack.setAccessible(true);
        File extracted = (File) unpack.invoke(service, mock(CodingExercise.class), List.of(UUID.randomUUID()), workDir);

        assertEquals("class Main {}", Files.readString(extracted.toPath().resolve("submission-1/Main.java")));
    }

    private byte[] zipBytes(String name, byte[] content) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(bytes)) {
            ZipArchiveEntry entry = new ZipArchiveEntry(name);
            zip.putArchiveEntry(entry);
            zip.write(content);
            zip.closeArchiveEntry();
        }
        return bytes.toByteArray();
    }
}
