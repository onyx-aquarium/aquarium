package aquarium.post;

import aquarium.media.MediaService;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

public class PostService {
    private final PostRepository posts;
    private final MediaService media;

    public PostService(PostRepository posts, MediaService media) {
        this.posts = posts;
        this.media = media;
    }

    public List<String> topics() { return posts.topics(); }

    public Post create(String author, MediaService.Upload upload, PostDraft draft) throws IOException {
        if (!topics().containsAll(draft.topics())) throw new InvalidPost();
        var ids = media.save(upload);
        try {
            return posts.insert(author, draft, ids);
        } catch (RuntimeException e) {
            try { media.delete(ids); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
            throw e;
        }
    }

    public void delete(long id, String author) throws IOException {
        // Запись на очистку должна пережить остановку между удалением поста и удалением файлов.
        cleanup(posts.removeToPending(id, author).orElseThrow(PostNotFound::new));
    }

    public void retryDeletions() throws IOException {
        IOException failures = null;
        for (var pair : posts.pending()) {
            try {
                cleanup(pair);
            } catch (IOException error) {
                if (failures == null) failures = new IOException("Не удалось удалить часть файлов");
                failures.addSuppressed(error);
            }
        }
        if (failures != null) throw failures;
    }

    private void cleanup(MediaService.Images images) throws IOException {
        media.delete(images);
        posts.clearPending(images.photo());
    }

    public List<Post> recent(Instant before, long id, int limit) { return posts.recent(before, id, limit); }

    public List<Post> following(String viewer, Instant before, long id, int limit) {
        return posts.following(viewer, before, id, limit);
    }
}
