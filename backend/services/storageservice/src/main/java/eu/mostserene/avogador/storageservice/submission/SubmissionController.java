package eu.mostserene.avogador.storageservice.submission;

import eu.mostserene.avogador.storageservice.exercises.ExerciseStorage;
import eu.mostserene.avogador.storageservice.exercises.ExerciseStorageImpl;
import eu.mostserene.avogador.storageservice.strox.Strox;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.compress.utils.IOUtils;
import org.apache.commons.io.FileUtils;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/courses/{courseId}/trials/{trialId}/exercises/{exerciseId}/submissions")
public class SubmissionController {

    @PatchMapping("/source")
    private ResponseEntity<Resource> getSubmissions(@PathVariable UUID courseId, @PathVariable UUID trialId,
                                                    @PathVariable UUID exerciseId, @RequestBody List<UUID> submissionIds) {

        ExerciseStorage exerciseStorage = ExerciseStorageImpl.of(courseId, trialId, exerciseId);
        File archive = exerciseStorage.getSubmissionsCode(submissionIds);
        try {
            InputStream archiveStream = Files.newInputStream(archive.toPath(), StandardOpenOption.DELETE_ON_CLOSE);
            InputStream cleanupStream = new FilterInputStream(archiveStream) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        FileUtils.deleteQuietly(archive.toPath().getParent().toFile());
                    }
                }
            };
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"submissions.tar.gz\"")
                    .body(new InputStreamResource(cleanupStream));
        } catch (IOException e) {
            FileUtils.deleteQuietly(archive.toPath().getParent().toFile());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot read submissions archive");
        }
    }

    @GetMapping("/{submissionId}/source")
    private ResponseEntity<Resource> getSourceCode(@PathVariable UUID courseId, @PathVariable UUID trialId,
                                                   @PathVariable UUID exerciseId, @PathVariable UUID submissionId) {
        ExerciseStorage exerciseStorage = ExerciseStorageImpl.of(courseId, trialId, exerciseId);

        File submissionCode = exerciseStorage.getSubmissionCode(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission " + submissionId + " code not found"));

        try {
            InputStream inputStream = Files.newInputStream(submissionCode.toPath(), StandardOpenOption.DELETE_ON_CLOSE);
            InputStream cleanupStream = new FilterInputStream(inputStream) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        FileUtils.deleteQuietly(submissionCode.toPath().getParent().toFile());
                    }
                }
            };
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"submission.tar.gz\"")
                    .body(new InputStreamResource(cleanupStream));
        } catch (IOException e) {
            FileUtils.deleteQuietly(submissionCode.toPath().getParent().toFile());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Submission " + submissionId + " an internal server error has occurred while exporting the code ");
        }
    }

    @GetMapping("/{submissionId}/strox")
    private Strox getStroxSubmission(@PathVariable UUID courseId, @PathVariable UUID trialId, @PathVariable UUID exerciseId, @PathVariable UUID submissionId) {
        Strox submission = ExerciseStorageImpl.of(courseId, trialId, exerciseId)
                .getSubmissionStrox(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission " + submissionId + " strox not found"));
        submission.setPath(null);
        return submission;
    }
}
