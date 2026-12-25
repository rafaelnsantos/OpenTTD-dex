package org.openttd.dex;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

final class GameFileImporter {
    private GameFileImporter() {}

    static String importFile(InputStream source, String name, File personalDirectory) throws IOException {
        if (name == null || name.contains("/") || name.contains("\\") || name.length() <= 4) {
            throw new IOException("Not a valid .sav or .scn filename");
        }
        String extension = name.substring(name.length() - 4);
        String lowercaseExtension = extension.toLowerCase(Locale.ROOT);
        if (!lowercaseExtension.equals(".sav") && !lowercaseExtension.equals(".scn")) {
            throw new IOException("Not a valid .sav or .scn filename");
        }
        File directory = new File(personalDirectory, lowercaseExtension.equals(".scn") ? "scenario" : "save");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create destination directory");

        Path temporary = Files.createTempFile(directory.toPath(), ".openttd-import-", ".tmp");
        try {
            Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
            String base = name.substring(0, name.length() - 4);
            for (int suffix = 0; suffix < 10000; suffix++) {
                String candidate = suffix == 0 ? name : base + " (" + suffix + ")" + extension;
                try {
                    Files.move(temporary, directory.toPath().resolve(candidate));
                    return candidate;
                } catch (FileAlreadyExistsException ignored) {
                    // Keep the existing save and try a different name.
                }
            }
            throw new IOException("Too many files with this name");
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
