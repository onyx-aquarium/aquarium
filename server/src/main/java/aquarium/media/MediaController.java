package aquarium.media;

import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
class MediaController {
    private final MediaStorage storage;
    MediaController(MediaStorage storage) { this.storage = storage; }

    @GetMapping("/api/media/{id}")
    ResponseEntity<Resource> read(@PathVariable UUID id) {
        Resource file = storage.read(id);
        return file.isReadable() ? ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_JPEG).body(file) : ResponseEntity.notFound().build();
    }
}
