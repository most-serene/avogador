package eu.mostserene.avogador.exerciseservice.projectservice.projectsubmissions;

import eu.mostserene.avogador.exerciseservice.projectservice.projects.Project;
import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import eu.mostserene.avogador.exerciseservice.storage.TreeNode;
import eu.mostserene.avogador.exerciseservice.users.UserDto;
import eu.mostserene.avogador.exerciseservice.utils.LoggerColors;
import eu.mostserene.avogador.exerciseservice.utils.NotFoundException;
import eu.mostserene.avogador.exerciseservice.utils.SafeArchiveExtractor;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.rauschig.jarchivelib.Archiver;
import org.rauschig.jarchivelib.ArchiverFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Transactional
@Service
public class ProjectSubmissionServiceImpl implements ProjectSubmissionService {

    @Autowired
    private ProjectSubmissionRepository repository;

    @Autowired
    private StorageService storageService;

    @Override
    public ProjectSubmission createSubmission(Project project, UserDto user, MultipartFile file) {
        ProjectSubmission submission = repository.save(new ProjectSubmission(project, user.getId()));

        if (submission.getTimestamp().after(project.getDeadline())) {
            // TODO: we should to something if a user submits after the deadline
            log.warn(LoggerColors.warn("Submitting after deadline"));
        }
        // storageService.deleteProjectSubmission(submission);
        /* TODO: to optimize storage, we could delete the previous submission files
                however we'd loose all the extra files linked to that submission, like evaluations,
                reports and stuff like that
         */

        try {
            Pair<File, String> pair = convertZipToTarGz(submission, file);
            File submissionFile = pair.getLeft();
            String submissionFileTree = pair.getRight();
            storageService.createProjectSubmission(submission, submissionFile, submissionFileTree);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return submission;
    }

    private Pair<File, String> convertZipToTarGz(ProjectSubmission submission, MultipartFile file) throws IOException {
        File tempDir = Files.createTempDirectory(submission.getId().toString()).toFile();
        try {
            File zipArchive = new File(tempDir + "/archive.zip");
            file.transferTo(zipArchive);

            File projectDirectory = new File(tempDir + "/project");
            SafeArchiveExtractor.extractZip(zipArchive, projectDirectory);

            Archiver tarGzArchiver = ArchiverFactory.createArchiver("tar", "gz");
            tarGzArchiver.create("project", tempDir, projectDirectory);

            return Pair.of(new File(tempDir + "/project.tar.gz"),
                    TreeNode.renderDirectoryTree(TreeNode.createDirTree(projectDirectory))
            );
        } catch (IOException | RuntimeException e) {
            FileUtils.deleteQuietly(tempDir);
            throw e;
        }
    }

    @Override
    public Optional<ProjectSubmission> getProjectSubmissionById(UUID submissionId) {
        return repository.findById(submissionId);
    }

    @Override
    public ProjectSubmission setProjectSubmissionStatus(UUID submissionId, ProjectStatus status) {
        ProjectSubmission submission = getProjectSubmissionById(submissionId)
                .orElseThrow(NotFoundException::new);

        submission.setStatus(status);

        return repository.save(submission);
    }

    @Override
    public List<ProjectSubmission> getUserSubmissions(Project project, UUID userId) {
        return repository.findByProject_IdAndUserId(project.getId(), userId);
    }

    @Override
    public List<ProjectSubmission> getUsersLastProjectSubmissions(Project project, List<UUID> users) {
        return users.stream()
                .map(userId -> repository.findFirstByProject_IdAndUserIdOrderByTimestampDesc(project.getId(), userId))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();
    }

    @Override
    public List<ProjectSubmission> getLatestUserSubmissions(Project project, UUID userId) {
        return repository.findFirstByProject_IdAndUserIdOrderByTimestampDesc(project.getId(), userId)
                .stream().toList();
    }

    @Override
    public ProjectSubmission confirmSubmission(ProjectSubmission submission) {
        if (!ProjectStatus.SUCCESS.equals(submission.getStatus())) {
            throw new IllegalStateException("A ProjectSubmission can be confirmed only if its status is SUCCESS");
        }

        submission.setStatus(ProjectStatus.CONFIRMED);
        return repository.save(submission);
    }

    @Override
    public ProjectSubmission revertConfirmedSubmission(ProjectSubmission submission) {
        if (!ProjectStatus.CONFIRMED.equals(submission.getStatus())) {
            throw new IllegalStateException("A ProjectSubmission status can be reverted only if it is CONFIRMED");
        }

        submission.setStatus(ProjectStatus.SUCCESS);
        return repository.save(submission);
    }
}
