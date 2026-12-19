package eu.mostserene.avogador.exerciseservice.utils;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Enumeration;

public final class SafeArchiveExtractor {
    public static final Limits DEFAULT_LIMITS = new Limits(10_000, 64L * 1024 * 1024, 256L * 1024 * 1024);

    private SafeArchiveExtractor() {
    }

    public record Limits(int maxEntries, long maxEntryBytes, long maxTotalBytes) {
        public Limits {
            if (maxEntries <= 0 || maxEntryBytes <= 0 || maxTotalBytes <= 0) {
                throw new IllegalArgumentException("Archive limits must be positive");
            }
        }
    }

    public static void extractZip(File archive, File destination) throws IOException {
        extractZip(archive, destination, DEFAULT_LIMITS);
    }

    public static void extractZip(File archive, File destination, Limits limits) throws IOException {
        Path destinationRoot = prepareDestination(destination);
        byte[] buffer = new byte[8192];

        try (ZipFile zipFile = new ZipFile(archive)) {
            Enumeration<ZipArchiveEntry> entries = zipFile.getEntries();
            int entryCount = 0;
            long totalBytes = 0;

            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                entryCount = countEntry(entryCount, limits);
                if (entry.isUnixSymlink()) {
                    throw new IOException("Symbolic links are not allowed in archives");
                }

                Path target = resolveEntryPath(destinationRoot, entry.getName());
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                ensureNotRoot(target, destinationRoot);
                validateDeclaredSize(entry.getSize(), totalBytes, limits);
                Files.createDirectories(target.getParent());
                try (InputStream entryInput = zipFile.getInputStream(entry)) {
                    totalBytes = copyEntry(entryInput, target, buffer, limits, totalBytes);
                }
            }
        }
    }

    public static void extractTar(File archive, File destination) throws IOException {
        extractTar(archive, destination, false, DEFAULT_LIMITS);
    }

    public static void extractTarGz(File archive, File destination) throws IOException {
        extractTar(archive, destination, true, DEFAULT_LIMITS);
    }

    public static void extractTarGz(File archive, File destination, Limits limits) throws IOException {
        extractTar(archive, destination, true, limits);
    }

    public static void extractTar(File archive, File destination, Limits limits) throws IOException {
        extractTar(archive, destination, false, limits);
    }

    private static void extractTar(File archive, File destination, boolean gzip, Limits limits) throws IOException {
        Path destinationRoot = prepareDestination(destination);
        byte[] buffer = new byte[8192];

        try (InputStream fileInput = new BufferedInputStream(new FileInputStream(archive));
             InputStream archiveInput = gzip ? new GzipCompressorInputStream(fileInput) : fileInput;
             TarArchiveInputStream tarInput = new TarArchiveInputStream(archiveInput)) {
            TarArchiveEntry entry;
            int entryCount = 0;
            long totalBytes = 0;

            while ((entry = tarInput.getNextTarEntry()) != null) {
                entryCount = countEntry(entryCount, limits);
                if (entry.isSymbolicLink() || entry.isLink()) {
                    throw new IOException("Links are not allowed in archives");
                }
                if (!entry.isDirectory() && !entry.isFile()) {
                    throw new IOException("Unsupported archive entry type: " + entry.getName());
                }

                Path target = resolveEntryPath(destinationRoot, entry.getName());
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                ensureNotRoot(target, destinationRoot);
                validateDeclaredSize(entry.getSize(), totalBytes, limits);
                Files.createDirectories(target.getParent());
                totalBytes = copyEntry(tarInput, target, buffer, limits, totalBytes);
            }
        }
    }

    private static Path prepareDestination(File destination) throws IOException {
        Path destinationRoot = destination.toPath().toAbsolutePath().normalize();
        Files.createDirectories(destinationRoot);
        return destinationRoot;
    }

    private static int countEntry(int currentCount, Limits limits) throws IOException {
        int nextCount = currentCount + 1;
        if (nextCount > limits.maxEntries()) {
            throw new IOException("Archive exceeds maximum entry count of " + limits.maxEntries());
        }
        return nextCount;
    }

    private static Path resolveEntryPath(Path destinationRoot, String entryName) throws IOException {
        if (entryName == null || entryName.isEmpty()) {
            throw new IOException("Archive entry has an empty name");
        }
        if (entryName.indexOf('\0') >= 0 || entryName.indexOf('\\') >= 0) {
            throw new IOException("Archive entry has an invalid path");
        }
        if (entryName.startsWith("/") || Paths.get(entryName).isAbsolute()) {
            throw new IOException("Archive entry has an absolute path: " + entryName);
        }

        Path target = destinationRoot.resolve(entryName).normalize();
        if (!target.startsWith(destinationRoot)) {
            throw new IOException("Archive entry escapes destination: " + entryName);
        }
        return target;
    }

    private static void ensureNotRoot(Path target, Path destinationRoot) throws IOException {
        if (target.equals(destinationRoot)) {
            throw new IOException("Archive file entry cannot target the destination root");
        }
    }

    private static void validateDeclaredSize(long declaredSize, long totalBytes, Limits limits) throws IOException {
        if (declaredSize < 0) {
            return;
        }
        if (declaredSize > limits.maxEntryBytes()) {
            throw new IOException("Archive entry exceeds maximum size of " + limits.maxEntryBytes() + " bytes");
        }
        if (totalBytes + declaredSize > limits.maxTotalBytes()) {
            throw new IOException("Archive exceeds maximum expanded size of " + limits.maxTotalBytes() + " bytes");
        }
    }

    private static long copyEntry(InputStream input, Path target, byte[] buffer, Limits limits, long totalBytes) throws IOException {
        long written = 0;
        try (OutputStream output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                written += read;
                if (written > limits.maxEntryBytes()) {
                    throw new IOException("Archive entry exceeds maximum size of " + limits.maxEntryBytes() + " bytes");
                }
                if (totalBytes + written > limits.maxTotalBytes()) {
                    throw new IOException("Archive exceeds maximum expanded size of " + limits.maxTotalBytes() + " bytes");
                }
                output.write(buffer, 0, read);
            }
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(target);
            throw e;
        }
        return totalBytes + written;
    }
}
