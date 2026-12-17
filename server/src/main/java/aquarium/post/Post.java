package aquarium.post;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Post(long id, String author, String caption, List<String> topics, String source,
                   String license, UUID photo, UUID thumbnail, Instant createdAt) {}
