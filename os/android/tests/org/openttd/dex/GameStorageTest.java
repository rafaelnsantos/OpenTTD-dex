package org.openttd.dex;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class GameStorageTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("openttd-storage-test");
        File oldDir = root.resolve("old").toFile();
        File newDir = root.resolve("new").toFile();
        GameStorage.copyExisting(oldDir, newDir);
        if (newDir.exists()) throw new AssertionError("Missing source created destination");

        Files.createDirectories(oldDir.toPath().resolve("save/autosave"));
        Files.writeString(oldDir.toPath().resolve("save/game.sav"), "saved game");
        Files.writeString(oldDir.toPath().resolve("save/autosave/auto.sav"), "autosave");
        GameStorage.copyExisting(oldDir, newDir);
        GameStorage.copyExisting(oldDir, newDir);
        if (!Files.readString(newDir.toPath().resolve("save/game.sav")).equals("saved game") ||
                !Files.readString(newDir.toPath().resolve("save/autosave/auto.sav")).equals("autosave")) {
            throw new AssertionError("Nested saves were not preserved");
        }

        Path existing = newDir.toPath().resolve("save/game.sav");
        Files.writeString(existing, "other save");
        try {
            GameStorage.copyExisting(oldDir, newDir);
            throw new AssertionError("Conflicting save was accepted");
        } catch (IOException expected) {
            if (!Files.readString(existing).equals("other save")) throw new AssertionError("Save overwritten");
        }
        System.out.println("GameStorage tests passed");
    }
}
