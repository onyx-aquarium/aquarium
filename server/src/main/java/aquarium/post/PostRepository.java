package aquarium.post;

import aquarium.media.MediaService.Images;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PostRepository {
    List<String> topics();

    Post insert(String author, PostDraft draft, Images images);

    /** Удаляет пост и в той же операции записывает его файлы в очередь на очистку. Пусто, если поста нет или он чужой. */
    Optional<Images> removeToPending(long id, String author);

    List<Images> pending();

    void clearPending(UUID photo);

    List<Post> recent(Instant before, long id, int limit);

    List<Post> following(String viewer, Instant before, long id, int limit);
}
