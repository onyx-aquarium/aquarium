package aquarium.media.adapter.persistence;

import aquarium.media.MediaStorage;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import java.util.Optional;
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

    public Optional<Content> read(UUID id) throws IOException {
        var path = file(id);
        try {
            return Optional.of(new Content(Files.size(path), () -> Files.newInputStream(path)));
        } catch (NoSuchFileException missing) {
            return Optional.empty();
        }
    }

    public void delete(UUID id) throws IOException { Files.deleteIfExists(file(id)); }
}
