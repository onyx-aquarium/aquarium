package aquarium.media;

import java.io.IOException;
import java.util.UUID;
import java.io.InputStream;
import java.util.Optional;

public interface MediaStorage {
    void write(UUID id, byte[] bytes) throws IOException;
    Optional<Content> read(UUID id) throws IOException;

    record Content(long size, Opener stream) {}

    @FunctionalInterface
    interface Opener {
        InputStream open() throws IOException;
    }

    void delete(UUID id) throws IOException;
}
