package eu.mostserene.avogador.storageservice.exercises;

import eu.mostserene.avogador.storageservice.FileSystemRoot;
import eu.mostserene.avogador.storageservice.strox.Strox;
import eu.mostserene.avogador.storageservice.strox.StroxStorage;
import eu.mostserene.avogador.storageservice.strox.StroxStorageImpl;
import eu.mostserene.avogador.storageservice.testcases.TestcaseResponseTDO;
import eu.mostserene.avogador.storageservice.utils.*;
import eu.mostserene.avogador.storageservice.utils.FileNotFoundException;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Getter
@Slf4j
public class ExerciseStorageImpl implements ExerciseStorage {
    private final UUID courseId;
    private final UUID trialId;
    private final UUID exerciseId;

    private static final FileSystemRoot fileSystemRoot = FileSystemRoot.getInstance();

    public static ExerciseStorage of(@NotNull UUID courseId, @NotNull UUID trialId, @NotNull UUID exerciseId) {
        return new ExerciseStorageImpl(courseId, trialId, exerciseId);
    }

    private ExerciseStorageImpl(UUID courseId, UUID trialId, UUID exerciseId) {
        this.courseId = courseId;
        this.trialId = trialId;
        this.exerciseId = exerciseId;
    }

    public File getBaseDirectory() {
        return new File(fileSystemRoot.getFileSystemRoot() + "/courses/" +
                getCourseId().toString() + "/trials/" + getTrialId().toString());
    }

    @Override
    public void create() {
        File exerciseFolder = new File(getBaseDirectory() + "/" + getExerciseId().toString());
        if (exerciseFolder.mkdirs()) {
            log.info(LoggerColors.success("Exercise " + getExerciseId() + ": folder created"));
        } else {
            throw new FileCreationFailed("Exercise " + getExerciseId() + ": folder creation failed");
        }

        File submissionsFolder = getSubmissionsFolder();
        if (submissionsFolder.mkdirs()) {
            log.info(LoggerColors.success("Exercise " + getExerciseId() + ": submissions folder created"));
        } else {
            throw new FileCreationFailed("Exercise " + getExerciseId() + ": submissions folder creation failed");
        }

        File testcasesFolder = getTestcasesFolder();
        if (testcasesFolder.mkdirs()) {
            log.info(LoggerColors.success("Exercise " + getExerciseId() + ": testcases folder created"));
        } else {
            throw new FileCreationFailed("Exercise " + getExerciseId() + ": testcases folder creation failed");
        }
    }

    @Override
    public File get() {
        return new File(getBaseDirectory() + "/" + getExerciseId().toString());
    }

    private File getSubmissionsFolder() {
        return new File(get().toString() + "/submissions");
    }

    private File getTestcasesFolder() {
        return new File(get().toString() + "/testcases");
    }

    @Override
    public void saveTemplate(Strox template) {
        StroxStorage storage = new StroxStorageImpl();
        template.setPath(get().toString() + "/template.strox");
        storage.saveToFile(template);
    }

    @Override
    public Optional<Strox> getTemplate() {
        StroxStorage storage = new StroxStorageImpl();
        return storage.loadFromFile(Path.of(get().toString() + "/template.strox"));
    }

    @Override
    public void saveSubmission(UUID submissionId, Strox submission) {
        StroxStorage stroxStorage = new StroxStorageImpl();
        File submissionFolder = createSubmissionFolder(submissionId);
        submission.setPath(submissionFolder + "/submission.strox");
        submission.setOutputs(new HashMap<>());
        stroxStorage.saveToFile(submission);
    }

    @Override
    public Optional<Strox> getSubmissionStrox(UUID submissionId) {
        StroxStorage stroxStorage = new StroxStorageImpl();
        return stroxStorage.loadFromFile(Path.of(getSubmissionsFolder() + "/" + submissionId + "/submission.strox"));
    }

    @Override
    public Optional<File> getSubmissionCode(UUID submissionId) {
        File submissionFolder = new File(getSubmissionsFolder() + "/" + submissionId);

        Strox submission = (new StroxStorageImpl())
                .loadFromFile(Path.of(submissionFolder + "/submission.strox"))
                .orElseThrow(() -> new FileNotFoundException("Strox of submission " + submissionId + " not found"));

        String sourceCode = Strox.merge(getTemplate()
                        .orElseThrow(() -> new FileNotFoundException("Template of exercise " + getExerciseId() + " not found")), submission)
                .generateSourceCode();

        Path tempRoot = null;
        try {
            tempRoot = Files.createTempDirectory("avogador-submission-" + submissionId + "-");
            Path sourceDir = Files.createDirectories(tempRoot.resolve("source"));
            Files.writeString(sourceDir.resolve(submission.getSourceFileName()), sourceCode);
            return Optional.of(CompressionUtils.createTarGzipFolder(sourceDir));
        } catch (IOException e) {
            deleteTempDirectory(tempRoot);
            return Optional.empty();
        } catch (RuntimeException e) {
            deleteTempDirectory(tempRoot);
            throw e;
        }
    }

    @Override
    public void saveTestcase(UUID testcaseId, String input, String output) {
        File inputFile = new File(getTestcasesFolder() + "/" + testcaseId + ".in");
        File outputFile = new File(getTestcasesFolder() + "/" + testcaseId + ".out");

        try {
            Files.writeString(inputFile.toPath(), input);
            Files.writeString(outputFile.toPath(), output);
        } catch (IOException e) {
            throw new FileCreationFailed("Testcase " + testcaseId + ": testcase files creation failed");
        }
    }

    @Override
    public Optional<TestcaseResponseTDO> getTestcase(UUID testcaseId) {
        File inputTestcase = new File(getTestcasesFolder() + "/" + testcaseId + ".in");
        File outputTestcase = new File(getTestcasesFolder() + "/" + testcaseId + ".out");

        if (!inputTestcase.exists() && !outputTestcase.exists()) return Optional.empty();

        if (!inputTestcase.exists() || !outputTestcase.exists()) {
            throw new IllegalStateException("A partial testcase is stored");
        }

        try {
            TestcaseResponseTDO testcaseResponseTDO = new TestcaseResponseTDO(testcaseId,
                    Files.readString(inputTestcase.toPath()), Files.readString(outputTestcase.toPath()));

            return Optional.of(testcaseResponseTDO);
        } catch (IOException e) {
            throw new RuntimeException("Cannot read testcase files");
        }
    }

    @Override
    public Optional<File> getTestcases() {
        if (!getTestcasesFolder().exists()) {
            throw new FileNotFoundException("Exercise " + getExerciseId() + ": Testcases folder not found");
        }

        if (List.of(Objects.requireNonNull(getTestcasesFolder().listFiles())).isEmpty()) {
            return Optional.empty();
        }

        try {
            return Optional.of(CompressionUtils.createTarGzipFolder(getTestcasesFolder().toPath()));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private File createSubmissionFolder(UUID submissionId) {
        File submissionFolder = new File(getSubmissionsFolder() + "/" + submissionId);
        if (!submissionFolder.exists()) {
            if (submissionFolder.mkdirs()) {
                log.info(LoggerColors.success("Submission " + submissionId + ": folder created"));
            } else {
                throw new FileCreationFailed("Submission " + submissionId + ": folder creation failed");
            }
        }

        File sourceCodeFolder = new File(submissionFolder + "/source");
        if (!sourceCodeFolder.exists()) {
            if (sourceCodeFolder.mkdirs()) {
                log.info(LoggerColors.success("Submission " + submissionId + ": sourcecode folder created"));
            } else {
                throw new FileCreationFailed("Submission " + submissionId + ": soucecode folder creation failed");
            }
        }

        return submissionFolder;
    }

    @Override
    public void delete() {
        try {
            FileUtils.deleteDirectory(get());
        } catch (IOException e) {
            log.error(LoggerColors.error(e.getMessage()));
            log.error(LoggerColors.error("Exercise " + getExerciseId() + ": exercise deletion failed"));
            LoggerUtils.logErrorToSentry(e);
        }
    }

    @Override
    public void deleteTestcase(UUID testcaseId) {
        File inputFile = new File(getTestcasesFolder() + "/" + testcaseId + ".in");
        File outputFile = new File(getTestcasesFolder() + "/" + testcaseId + ".out");

        try {
            Files.deleteIfExists(inputFile.toPath());
            Files.deleteIfExists(outputFile.toPath());
        } catch (IOException e) {
            throw new FileDeletionFailed("Testcase " + testcaseId + ": testcase files deletion failed");
        }
    }

    @Override
    public File getSubmissionsCode(List<UUID> submissionIds) {
        Path tempRoot = null;
        try {
            tempRoot = Files.createTempDirectory("avogador-submissions-");
            Path exportingDir = Files.createDirectories(tempRoot.resolve("submissions"));
            Strox template = getTemplate()
                    .orElseThrow(() -> new FileNotFoundException("Template of exercise " + getExerciseId() + " not found"));

            File[] submissionFolders = getSubmissionsFolder().listFiles();
            if (submissionFolders != null) {
                for (File submissionFolder : submissionFolders) {
                    if (!submissionFolder.isDirectory()) continue;
                    final UUID submissionUuid;
                    try {
                        submissionUuid = UUID.fromString(submissionFolder.getName());
                    } catch (IllegalArgumentException e) {
                        log.warn(LoggerColors.warn("Ignoring non-UUID submission folder " + submissionFolder.getName()));
                        continue;
                    }
                    if (!submissionIds.contains(submissionUuid)) continue;

                    Strox submission = (new StroxStorageImpl())
                            .loadFromFile(Path.of(submissionFolder + "/submission.strox"))
                            .orElseThrow(() -> new FileNotFoundException("Strox of submission " + submissionFolder.getName() + " not found"));
                    String sourceCode = Strox.merge(template, submission).generateSourceCode();
                    Path exportingSubmissionDirectory = Files.createDirectories(exportingDir.resolve(submissionFolder.getName()));
                    Files.writeString(exportingSubmissionDirectory.resolve(submission.getSourceFileName()), sourceCode);
                }
            }

            return CompressionUtils.createTarGzipFolder(exportingDir);
        } catch (IOException e) {
            deleteTempDirectory(tempRoot);
            throw new RuntimeException(e);
        } catch (RuntimeException e) {
            deleteTempDirectory(tempRoot);
            throw e;
        }
    }

    @Override
    public void saveSimilarityReport(byte[] similarityReportBytes) {
        File archive = new File(get() + "/similarity.json");
        try {
            Files.write(archive.toPath(), similarityReportBytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public Optional<File> getSimilarityReport() {
        File archive = new File(get() + "/similarity.json");
        return archive.exists() ? Optional.of(archive) : Optional.empty();
    }

    private static void deleteTempDirectory(Path tempRoot) {
        if (tempRoot != null) {
            FileUtils.deleteQuietly(tempRoot.toFile());
        }
    }
}
