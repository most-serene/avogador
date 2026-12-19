package eu.mostserene.avogador.executorservice.utils;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarConstants;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SafeArchiveExtractorTests {
    @TempDir
    Path tempDir;

    @Test
    void extractsValidTarAndTarGz() throws IOException {
        File tarArchive = tempDir.resolve("program.tar").toFile();
        byte[] content = "executable".getBytes(StandardCharsets.UTF_8);
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(new FileOutputStream(tarArchive))) {
            TarArchiveEntry entry = new TarArchiveEntry("execution");
            entry.setSize(content.length);
            tar.putArchiveEntry(entry);
            tar.write(content);
            tar.closeArchiveEntry();
        }
        File tarDestination = tempDir.resolve("tar-out").toFile();

        SafeArchiveExtractor.extractTar(tarArchive, tarDestination);

        assertEquals("executable", Files.readString(tarDestination.toPath().resolve("execution")));

        File tarGzArchive = tempDir.resolve("code.tar.gz").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(
                new GzipCompressorOutputStream(new FileOutputStream(tarGzArchive)))) {
            TarArchiveEntry entry = new TarArchiveEntry("Main.java");
            entry.setSize(content.length);
            tar.putArchiveEntry(entry);
            tar.write(content);
            tar.closeArchiveEntry();
        }
        File tarGzDestination = tempDir.resolve("targz-out").toFile();

        SafeArchiveExtractor.extractTarGz(tarGzArchive, tarGzDestination);

        assertEquals("executable", Files.readString(tarGzDestination.toPath().resolve("Main.java")));
    }

    @Test
    void rejectsTraversalSymlinkAndSizeLimits() throws IOException {
        File traversal = tempDir.resolve("traversal.tar").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(new FileOutputStream(traversal))) {
            byte[] content = "evil".getBytes(StandardCharsets.UTF_8);
            TarArchiveEntry entry = new TarArchiveEntry("../evil.txt");
            entry.setSize(content.length);
            tar.putArchiveEntry(entry);
            tar.write(content);
            tar.closeArchiveEntry();
        }
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTar(traversal, tempDir.resolve("out").toFile()));
        assertFalse(tempDir.resolve("evil.txt").toFile().exists());

        File symlink = tempDir.resolve("symlink.tar").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(new FileOutputStream(symlink))) {
            TarArchiveEntry entry = new TarArchiveEntry("link", TarConstants.LF_SYMLINK);
            entry.setLinkName("/etc/passwd");
            tar.putArchiveEntry(entry);
            tar.closeArchiveEntry();
        }
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTar(symlink, tempDir.resolve("symlink-out").toFile()));

        File large = tempDir.resolve("large.tar").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(new FileOutputStream(large))) {
            TarArchiveEntry entry = new TarArchiveEntry("large.bin");
            entry.setSize(50);
            tar.putArchiveEntry(entry);
            tar.write(new byte[50]);
            tar.closeArchiveEntry();
        }
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTar(large,
                tempDir.resolve("large-out").toFile(), new SafeArchiveExtractor.Limits(10, 10, 1000)));
    }
}
