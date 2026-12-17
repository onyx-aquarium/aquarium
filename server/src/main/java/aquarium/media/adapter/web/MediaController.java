package aquarium.media.adapter.web;

import aquarium.media.MediaStorage;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
class MediaController {
    private final MediaStorage storage;
    MediaController(MediaStorage storage) { this.storage = storage; }

    @GetMapping("/api/media/{id}")
    ResponseEntity<Resource> read(@PathVariable UUID id) throws IOException {
        var file = storage.read(id);
        if (file.isEmpty()) return ResponseEntity.notFound().build();
        var content = file.get();
        // Для Range каждый участок файла должен открываться заново.
        Resource resource = new AbstractResource() {
            @Override public String getDescription() { return id + ".jpg"; }
            @Override public long contentLength() { return content.size(); }
            @Override public InputStream getInputStream() throws IOException { return content.stream().open(); }
        };
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_JPEG).body(resource);
    }
}
