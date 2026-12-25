package org.openttd.dex;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

final class GameStorage {
    private GameStorage() {}

    static void copyExisting(File source, File destination) throws IOException {
        if (!source.exists()) return;
        if (Files.isSymbolicLink(source.toPath())) throw new IOException("Unexpected symbolic link: " + source);
        if (Files.isSymbolicLink(destination.toPath())) throw new IOException("Unexpected symbolic link: " + destination);
        if (source.isDirectory()) {
            if (!destination.isDirectory() && !destination.mkdirs()) throw new IOException("Cannot create " + destination);
            File[] children = source.listFiles();
            if (children == null) throw new IOException("Cannot list " + source);
            for (File child : children) copyExisting(child, new File(destination, child.getName()));
        } else if (source.isFile()) {
            if (destination.exists()) {
                if (!destination.isFile() || !sameContents(source, destination)) {
                    throw new IOException("Conflicting existing file: " + destination);
                }
            } else {
                Path temporary = Files.createTempFile(destination.getParentFile().toPath(), ".openttd-migrate-", ".tmp");
                try {
                    Files.copy(source.toPath(), temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temporary, destination.toPath());
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }
        } else {
            throw new IOException("Unsupported file: " + source);
        }
    }

    private static boolean sameContents(File first, File second) throws IOException {
        if (first.length() != second.length()) return false;
        try (InputStream a = new BufferedInputStream(Files.newInputStream(first.toPath()));
             InputStream b = new BufferedInputStream(Files.newInputStream(second.toPath()))) {
            int left;
            while ((left = a.read()) != -1) {
                if (left != b.read()) return false;
            }
            return b.read() == -1;
        }
    }
}
