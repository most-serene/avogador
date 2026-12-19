package eu.mostserene.avogador.executorservice.utils;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarConstants;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;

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

    @Test
    void duplicateTarEntryFailurePreservesPreviouslyExtractedFile() throws IOException {
        File archive = tempDir.resolve("duplicate.tar.gz").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(
                new GzipCompressorOutputStream(new FileOutputStream(archive)))) {
            for (String content : new String[]{"first", "second"}) {
                byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
                TarArchiveEntry entry = new TarArchiveEntry("dup.txt");
                entry.setSize(bytes.length);
                tar.putArchiveEntry(entry);
                tar.write(bytes);
                tar.closeArchiveEntry();
            }
        }
        File destination = tempDir.resolve("duplicate-out").toFile();

        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTarGz(archive, destination));
        assertEquals("first", Files.readString(destination.toPath().resolve("dup.txt")));
    }

    @Test
    void rejectsZipEntryWithUnsupportedUnixFileType() throws IOException {
        int[] unsupportedModes = {0010600, 0020600, 0060600, 0140600};
        for (int i = 0; i < unsupportedModes.length; i++) {
            File archive = tempDir.resolve("unsupported-" + i + ".zip").toFile();
            try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(archive)) {
                addZipEntry(zip, "special", "data".getBytes(StandardCharsets.UTF_8), unsupportedModes[i]);
            }
            File destination = tempDir.resolve("unsupported-out-" + i).toFile();

            assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(archive, destination));
            assertFalse(Files.exists(destination.toPath().resolve("special")));
        }
    }

    @Test
    void noArgExtractionUsesConfiguredSystemPropertyLimits() throws IOException {
        File twoEntries = tempDir.resolve("configured-count.zip").toFile();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(twoEntries)) {
            addZipEntry(zip, "a.txt", "a".getBytes(StandardCharsets.UTF_8), 0);
            addZipEntry(zip, "b.txt", "b".getBytes(StandardCharsets.UTF_8), 0);
        }
        File largeEntry = tempDir.resolve("configured-size.zip").toFile();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(largeEntry)) {
            addZipEntry(zip, "large.txt", new byte[50], 0);
        }

        String previousEntries = System.getProperty("avogador.archive.maxEntries");
        String previousEntryBytes = System.getProperty("avogador.archive.maxEntryBytes");
        String previousTotalBytes = System.getProperty("avogador.archive.maxTotalBytes");
        try {
            System.setProperty("avogador.archive.maxEntries", "1");
            System.setProperty("avogador.archive.maxEntryBytes", "100");
            System.setProperty("avogador.archive.maxTotalBytes", "1000");
            assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(twoEntries,
                    tempDir.resolve("configured-count-out").toFile()));

            System.setProperty("avogador.archive.maxEntries", "10");
            System.setProperty("avogador.archive.maxEntryBytes", "10");
            System.setProperty("avogador.archive.maxTotalBytes", "1000");
            assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(largeEntry,
                    tempDir.resolve("configured-entry-out").toFile()));

            System.setProperty("avogador.archive.maxEntries", "10");
            System.setProperty("avogador.archive.maxEntryBytes", "100");
            System.setProperty("avogador.archive.maxTotalBytes", "20");
            assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(largeEntry,
                    tempDir.resolve("configured-total-out").toFile()));
        } finally {
            restoreProperty("avogador.archive.maxEntries", previousEntries);
            restoreProperty("avogador.archive.maxEntryBytes", previousEntryBytes);
            restoreProperty("avogador.archive.maxTotalBytes", previousTotalBytes);
        }
    }

    private void restoreProperty(String key, String previousValue) {
        if (previousValue == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, previousValue);
        }
    }

    private void addZipEntry(ZipArchiveOutputStream zip, String entryName, byte[] content, int unixMode) throws IOException {
        ZipArchiveEntry entry = new ZipArchiveEntry(entryName);
        if (unixMode != 0) {
            entry.setUnixMode(unixMode);
        }
        entry.setMethod(ZipEntry.DEFLATED);
        zip.putArchiveEntry(entry);
        zip.write(content);
        zip.closeArchiveEntry();
    }
}
