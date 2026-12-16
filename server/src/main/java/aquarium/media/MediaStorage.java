package aquarium.media;

import java.io.IOException;
import java.util.UUID;
import org.springframework.core.io.Resource;

public interface MediaStorage {
    void write(UUID id, byte[] bytes) throws IOException;
    Resource read(UUID id);
    void delete(UUID id) throws IOException;
}
