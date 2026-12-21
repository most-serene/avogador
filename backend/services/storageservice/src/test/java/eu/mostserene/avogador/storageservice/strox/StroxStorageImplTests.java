package eu.mostserene.avogador.storageservice.strox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StroxStorageImplTests {
    @TempDir
    Path tempDir;

    @Test
    void saveToFileWritesAtomicallyWithoutLeavingTempFiles() throws Exception {
        StroxStorageImpl storage = new StroxStorageImpl();
        Path target = tempDir.resolve("nested").resolve("submission.strox");
        Strox strox = new Strox("Main.java", new ArrayList<>(), target.toString());

        storage.saveToFile(strox);

        assertTrue(Files.exists(target));
        Strox loaded = storage.loadFromFile(target).orElseThrow();
        assertEquals("Main.java", loaded.getSourceFileName());
        try (var files = Files.list(target.getParent())) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void saveToFileHandlesRelativeTargetWithoutParent() throws Exception {
        StroxStorageImpl storage = new StroxStorageImpl();
        Path relativeTarget = Path.of("relative-" + UUID.randomUUID() + ".strox");
        try {
            storage.saveToFile(new Strox("Main.java", new ArrayList<>(), relativeTarget.toString()));

            assertTrue(Files.exists(relativeTarget));
            assertEquals("Main.java", storage.loadFromFile(relativeTarget).orElseThrow().getSourceFileName());
        } finally {
            Files.deleteIfExists(relativeTarget);
        }
    }

    @Test
    void concurrentOutputUpdatesAreAllPersisted() throws Exception {
        StroxStorageImpl storage = new StroxStorageImpl();
        Path target = tempDir.resolve("submission.strox");
        storage.saveToFile(new Strox("Main.java", new ArrayList<>(), target.toString()));

        int updates = 50;
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < updates; i++) {
                String testcaseKey = "testcase-" + i;
                futures.add(executor.submit(() -> {
                    start.await();
                    storage.saveSubmissionOutput(target, testcaseKey, "output-" + testcaseKey);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        Strox loaded = storage.loadFromFile(target).orElseThrow();
        assertEquals(updates, loaded.getOutputs().size());
        for (int i = 0; i < updates; i++) {
            String testcaseKey = "testcase-" + i;
            assertEquals("output-" + testcaseKey,
                    loaded.getOutputs().get(testcaseKey));
        }
    }
}
