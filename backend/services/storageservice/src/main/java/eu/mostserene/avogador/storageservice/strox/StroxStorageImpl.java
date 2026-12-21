package eu.mostserene.avogador.storageservice.strox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.util.concurrent.Striped;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Optional;
import java.util.concurrent.locks.Lock;

@Service
public class StroxStorageImpl implements StroxStorage {
    private static final Striped<Lock> PATH_LOCKS = Striped.lock(64);

    @Override
    public void saveToFile(Strox strox) {
        ObjectMapper mapper = new ObjectMapper();
        Path target = Path.of(strox.getPath());
        Path tempFile = null;
        try {
            String content = mapper.writeValueAsString(strox);
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tempDirectory = parent != null ? parent : Path.of(".").toAbsolutePath().normalize();
            tempFile = Files.createTempFile(tempDirectory, target.getFileName().toString(), ".tmp");
            Files.writeString(tempFile, content);
            try {
                Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
            tempFile = null;
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup of the temporary file.
                }
            }
        }
    }

    @Override
    public void saveSubmissionOutput(Path path, String testcaseId, String output) {
        Lock lock = PATH_LOCKS.get(path.toAbsolutePath().normalize());
        lock.lock();
        try {
            Strox strox = loadFromFile(path)
                    .orElseThrow(() -> new RuntimeException("Strox " + path + " not found"));
            if (strox.getOutputs() == null) {
                strox.setOutputs(new HashMap<>());
            }
            strox.getOutputs().put(testcaseId, output);
            saveToFile(strox);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Optional<Strox> loadFromFile(Path path) {
        ObjectMapper mapper = new ObjectMapper();
        try {
            if (!path.toFile().exists()) return Optional.empty();
            return Optional.of(mapper.readValue(Files.readString(path), Strox.class));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

}
