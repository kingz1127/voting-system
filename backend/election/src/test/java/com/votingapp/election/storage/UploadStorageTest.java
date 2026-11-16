package com.votingapp.election.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UploadStorageTest {

    private static final String NAME = "3f2b8c1e-5a6d-4e7f-9a0b-1c2d3e4f5a6b.png";

    @TempDir
    Path dir;

    @Test
    void deletesTheFileBehindAPublicUrl() throws Exception {
        Path file = Files.createFile(dir.resolve(NAME));
        UploadStorage storage = new UploadStorage(dir.toString());

        assertTrue(storage.deleteByRef("http://localhost:8080/uploads/candidate-photos/" + NAME));
        assertFalse(Files.exists(file));
    }

    @Test
    void missingFileIsNotAnError() {
        UploadStorage storage = new UploadStorage(dir.toString());
        assertFalse(storage.deleteByRef("http://localhost:8080/uploads/candidate-photos/" + NAME));
    }

    @Test
    void refusesNamesThatAreNotGeneratedUploadNames() throws Exception {
        Path victim = Files.createFile(dir.resolve("important.txt"));
        UploadStorage storage = new UploadStorage(dir.toString());

        assertFalse(storage.deleteByRef("http://host/uploads/important.txt"));
        assertFalse(storage.deleteByRef("http://host/uploads/../important.txt"));
        assertFalse(storage.deleteByRef("..\\" + "important.txt"));
        assertFalse(storage.deleteByRef(null));
        assertFalse(storage.deleteByRef("   "));
        assertTrue(Files.exists(victim));
    }
}
