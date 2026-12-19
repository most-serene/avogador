package eu.mostserene.avogador.exerciseservice.utils;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeArchiveExtractorTests {
    @TempDir
    Path tempDir;

    @Test
    void extractsValidZip() throws IOException {
        File archive = tempDir.resolve("valid.zip").toFile();
        writeZip(archive, "dir/hello.txt", "hello zip".getBytes(StandardCharsets.UTF_8));
        File destination = tempDir.resolve("out").toFile();

        SafeArchiveExtractor.extractZip(archive, destination);

        assertEquals("hello zip", Files.readString(destination.toPath().resolve("dir/hello.txt")));
    }

    @Test
    void extractsValidTarGz() throws IOException {
        File archive = tempDir.resolve("valid.tar.gz").toFile();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(
                new GzipCompressorOutputStream(new FileOutputStream(archive)))) {
            TarArchiveEntry directory = new TarArchiveEntry("dir/");
            tar.putArchiveEntry(directory);
            tar.closeArchiveEntry();
            byte[] content = "hello tar".getBytes(StandardCharsets.UTF_8);
            TarArchiveEntry file = new TarArchiveEntry("dir/hello.txt");
            file.setSize(content.length);
            tar.putArchiveEntry(file);
            tar.write(content);
            tar.closeArchiveEntry();
        }
        File destination = tempDir.resolve("out").toFile();

        SafeArchiveExtractor.extractTarGz(archive, destination);

        assertEquals("hello tar", Files.readString(destination.toPath().resolve("dir/hello.txt")));
    }

    @Test
    void rejectsZipPathTraversalAndAbsoluteAndBackslashPaths() throws IOException {
        for (String name : new String[]{"../evil.txt", "/tmp/evil.txt", "..\\evil.txt"}) {
            File archive = tempDir.resolve("malicious-" + Math.abs(name.hashCode()) + ".zip").toFile();
            writeZip(archive, name, "evil".getBytes(StandardCharsets.UTF_8));
            File destination = tempDir.resolve("out-" + Math.abs(name.hashCode())).toFile();

            assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(archive, destination));
            assertFalse(tempDir.resolve("evil.txt").toFile().exists());
        }
    }

    @Test
    void rejectsZipSymlinkEntry() throws IOException {
        File archive = tempDir.resolve("symlink.zip").toFile();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(archive)) {
            ZipArchiveEntry entry = new ZipArchiveEntry("link");
            entry.setUnixMode(0120777);
            zip.putArchiveEntry(entry);
            zip.write("/etc/passwd".getBytes(StandardCharsets.UTF_8));
            zip.closeArchiveEntry();
        }
        File destination = tempDir.resolve("out").toFile();

        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(archive, destination));
        assertFalse(Files.exists(destination.toPath().resolve("link")));
    }

    @Test
    void rejectsTarGzPathTraversal() throws IOException {
        File archive = tempDir.resolve("traversal.tar.gz").toFile();
        writeTarGz(archive, new Entry("../evil.txt", "evil".getBytes(StandardCharsets.UTF_8), TarConstants.LF_NORMAL, null));
        File destination = tempDir.resolve("out").toFile();

        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTarGz(archive, destination));
        assertFalse(tempDir.resolve("evil.txt").toFile().exists());
    }

    @Test
    void rejectsTarGzSymbolicAndHardLinks() throws IOException {
        File symlinkArchive = tempDir.resolve("symlink.tar.gz").toFile();
        writeTarGz(symlinkArchive, new Entry("link", new byte[0], TarConstants.LF_SYMLINK, "/etc/passwd"));
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTarGz(symlinkArchive, tempDir.resolve("out1").toFile()));

        File hardlinkArchive = tempDir.resolve("hardlink.tar.gz").toFile();
        writeTarGz(hardlinkArchive, new Entry("hard", new byte[0], TarConstants.LF_LINK, "target"));
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTarGz(hardlinkArchive, tempDir.resolve("out2").toFile()));
    }

    @Test
    void enforcesEntryCountPerEntryAndTotalExpandedSizeLimits() throws IOException {
        File manyEntries = tempDir.resolve("many.zip").toFile();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(manyEntries)) {
            addZipEntry(zip, "a.txt", "a".getBytes(StandardCharsets.UTF_8));
            addZipEntry(zip, "b.txt", "b".getBytes(StandardCharsets.UTF_8));
        }
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(manyEntries,
                tempDir.resolve("out-count").toFile(), new SafeArchiveExtractor.Limits(1, 100, 1000)));

        File largeEntry = tempDir.resolve("large.zip").toFile();
        writeZip(largeEntry, "large.txt", new byte[50]);
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(largeEntry,
                tempDir.resolve("out-entry").toFile(), new SafeArchiveExtractor.Limits(10, 10, 1000)));

        File totalTooLarge = tempDir.resolve("total.zip").toFile();
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(totalTooLarge)) {
            addZipEntry(zip, "a.txt", new byte[50]);
            addZipEntry(zip, "b.txt", new byte[50]);
        }
        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractZip(totalTooLarge,
                tempDir.resolve("out-total").toFile(), new SafeArchiveExtractor.Limits(10, 60, 80)));
        assertFalse(Files.exists(tempDir.resolve("out-total").resolve("b.txt")));
    }

    @Test
    void enforcesTarGzExpandedSizeLimits() throws IOException {
        File archive = tempDir.resolve("large.tar.gz").toFile();
        writeTarGz(archive, new Entry("large.bin", new byte[50], TarConstants.LF_NORMAL, null));

        assertThrows(IOException.class, () -> SafeArchiveExtractor.extractTarGz(archive,
                tempDir.resolve("out").toFile(), new SafeArchiveExtractor.Limits(10, 10, 1000)));
    }

    private void writeZip(File archive, String entryName, byte[] content) throws IOException {
        try (ZipArchiveOutputStream zip = new ZipArchiveOutputStream(archive)) {
            addZipEntry(zip, entryName, content);
        }
    }

    private void addZipEntry(ZipArchiveOutputStream zip, String entryName, byte[] content) throws IOException {
        ZipArchiveEntry entry = new ZipArchiveEntry(entryName);
        entry.setMethod(ZipEntry.DEFLATED);
        zip.putArchiveEntry(entry);
        zip.write(content);
        zip.closeArchiveEntry();
    }

    private record Entry(String name, byte[] content, byte linkFlag, String linkName) {
    }

    private void writeTarGz(File archive, Entry entry) throws IOException {
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(
                new GzipCompressorOutputStream(new FileOutputStream(archive)))) {
            TarArchiveEntry tarEntry = new TarArchiveEntry(entry.name(), entry.linkFlag());
            if (entry.linkName() != null) {
                tarEntry.setLinkName(entry.linkName());
            }
            if (entry.linkFlag() == TarConstants.LF_NORMAL) {
                tarEntry.setSize(entry.content().length);
            }
            tar.putArchiveEntry(tarEntry);
            if (entry.content().length > 0) {
                tar.write(entry.content());
            }
            tar.closeArchiveEntry();
        }
    }
}
