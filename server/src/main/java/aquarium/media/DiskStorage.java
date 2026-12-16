package aquarium.media;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.stereotype.Component;

@Component
class DiskStorage implements MediaStorage {
    private final Path directory;

    DiskStorage(@Value("${media.root}") Path directory) throws IOException {
        this.directory = Files.createDirectories(directory);
    }

    private Path file(UUID id) { return directory.resolve(id + ".jpg"); }

    public void write(UUID id, byte[] bytes) throws IOException {
        Files.write(file(id), bytes, StandardOpenOption.CREATE_NEW);
    }

    public Resource read(UUID id) { return new FileSystemResource(file(id)); }

    public void delete(UUID id) throws IOException { Files.deleteIfExists(file(id)); }
}
