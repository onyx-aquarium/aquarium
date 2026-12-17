package aquarium.post;

import aquarium.media.MediaService.Images;
import aquarium.media.MediaStorage;
import java.time.Instant;
import java.util.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Замена базы и диска для проверки правил: всё лежит в памяти. */
class InMemoryPosts implements PostRepository {
    final List<Post> posts = new ArrayList<>();
    final Map<UUID, Images> pending = new LinkedHashMap<>();
    private long nextId;
    boolean failInsert;

    public List<String> topics() { return List.of("коты", "собаки"); }

    public Post insert(String author, PostDraft draft, Images images) {
        if (failInsert) throw new IllegalStateException("база недоступна");
        var post = new Post(++nextId, author, draft.caption(), draft.topics(),
                draft.source(), draft.license(), images.photo(), images.thumbnail(), Instant.now());
        posts.add(post);
        return post;
    }

    public Optional<Images> removeToPending(long id, String author) {
        var found = posts.stream().filter(p -> p.id() == id && p.author().equals(author)).findFirst();
        found.ifPresent(p -> {
            posts.remove(p);
            pending.put(p.photo(), new Images(p.photo(), p.thumbnail()));
        });
        return found.map(p -> new Images(p.photo(), p.thumbnail()));
    }

    public List<Images> pending() { return List.copyOf(pending.values()); }
    public void clearPending(UUID photo) { pending.remove(photo); }
    public List<Post> recent(Instant before, long id, int limit) { return posts.stream().limit(limit).toList(); }
    public List<Post> following(String viewer, Instant before, long id, int limit) { return List.of(); }

    static class Files implements MediaStorage {
        final Map<UUID, byte[]> saved = new HashMap<>();
        public void write(UUID id, byte[] bytes) { saved.put(id, bytes); }
        public Optional<Content> read(UUID id) {
            return Optional.ofNullable(saved.get(id)).map(bytes -> new Content(bytes.length, () -> new ByteArrayInputStream(bytes)));
        }
        UUID blocked;
        public void delete(UUID id) throws IOException {
            if (id.equals(blocked)) throw new IOException("Файл занят");
            saved.remove(id);
        }
    }
}
