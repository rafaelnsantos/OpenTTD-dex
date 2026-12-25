package org.openttd.dex;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class GameFileImporterTest {
    private static InputStream input(String value) {
        return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("openttd-import-test");
        File directory = root.resolve("personal").toFile();
        if (!GameFileImporter.importFile(input("first"), "city.sav", directory).equals("city.sav")) {
            throw new AssertionError("Original filename not retained");
        }
        if (!GameFileImporter.importFile(input("second"), "city.sav", directory).equals("city (1).sav") ||
                !Files.readString(directory.toPath().resolve("save/city.sav")).equals("first") ||
                !Files.readString(directory.toPath().resolve("save/city (1).sav")).equals("second")) {
            throw new AssertionError("Existing save was overwritten or renamed incorrectly");
        }
        GameFileImporter.importFile(input("third"), "UPPER.SAV", directory);
        if (!GameFileImporter.importFile(input("scenario"), "island.scn", directory).equals("island.scn") ||
                !GameFileImporter.importFile(input("other"), "island.scn", directory).equals("island (1).scn") ||
                !Files.readString(directory.toPath().resolve("scenario/island.scn")).equals("scenario") ||
                !Files.readString(directory.toPath().resolve("scenario/island (1).scn")).equals("other")) {
            throw new AssertionError("Scenario imported into wrong directory or overwritten");
        }
        GameFileImporter.importFile(input("uppercase"), "MAP.SCN", directory);
        if (!Files.readString(directory.toPath().resolve("scenario/MAP.SCN")).equals("uppercase")) {
            throw new AssertionError("Uppercase scenario not imported");
        }
        for (String invalid : new String[]{"../outside.sav", "dir\\outside.scn", ".sav", ".scn", "save.zip"}) {
            try {
                GameFileImporter.importFile(input("invalid"), invalid, directory);
                throw new AssertionError("Accepted invalid filename: " + invalid);
            } catch (IOException expected) {
                // Invalid selections must not create files.
            }
        }
        try {
            GameFileImporter.importFile(new InputStream() {
                @Override
                public int read() throws IOException {
                    throw new IOException("Provider failed");
                }
            }, "broken.sav", directory);
            throw new AssertionError("Failed provider was accepted");
        } catch (IOException expected) {
            if (Files.exists(directory.toPath().resolve("save/broken.sav"))) throw new AssertionError("Partial save created");
        }
        try (java.util.stream.Stream<Path> entries = Files.list(directory.toPath().resolve("save"))) {
            if (entries.count() != 3) throw new AssertionError("Unexpected temporary or invalid files");
        }
        if (args.length > 0) {
            Path fixture = Path.of(args[0]);
            try (InputStream source = Files.newInputStream(fixture)) {
                GameFileImporter.importFile(source, "fixture.sav", directory);
            }
            if (!Arrays.equals(Files.readAllBytes(fixture), Files.readAllBytes(directory.toPath().resolve("save/fixture.sav")))) {
                throw new AssertionError("Imported save content changed");
            }
        }
        System.out.println("GameFileImporter tests passed");
    }
}
