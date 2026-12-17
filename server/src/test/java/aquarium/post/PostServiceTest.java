package aquarium.post;

import static org.junit.jupiter.api.Assertions.*;

import aquarium.media.MediaService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Правила публикации и удаления без Spring, без базы и без диска. */
class PostServiceTest {
    private final InMemoryPosts store = new InMemoryPosts();
    private final InMemoryPosts.Files files = new InMemoryPosts.Files();
    private final PostService posts = new PostService(store, new MediaService(files));

    private static MediaService.Upload photo() throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "jpeg", out);
        return new MediaService.Upload(out.size(), new ByteArrayInputStream(out.toByteArray()));
    }

    @Test void publishesAndKeepsBothFiles() throws Exception {
        var post = posts.create("alice", photo(), new PostDraft(" Кот ", List.of("коты"), "", ""));
        assertEquals("Кот", post.caption());
        assertEquals(1, store.posts.size());
        assertEquals(2, files.saved.size());
    }

    /** Пример из ролика: в списке «коты» и «собаки», одна буква превращает котов в китов. */
    @Test void catsAndWhales() throws Exception {
        posts.create("alice", photo(), new PostDraft("Кот", List.of("коты"), "", ""));
        assertThrows(InvalidPost.class, () -> posts.create("alice", photo(), new PostDraft("Кит", List.of("киты"), "", "")));
        assertEquals(1, store.posts.size());
    }

    @Test void rejectsBadInputBeforeTouchingFiles() throws Exception {
        for (var tags : List.of(List.<String>of(), List.of("коты", "коты"), List.of("нет такой"),
                List.of("коты", "собаки", "коты"))) {
            assertThrows(InvalidPost.class, () -> posts.create("alice", photo(), new PostDraft("Кот", tags, "", "")));
        }
        assertThrows(InvalidPost.class, () -> posts.create("alice", photo(), new PostDraft("  ", List.of("коты"), "", "")));
        assertTrue(files.saved.isEmpty());
        assertTrue(store.posts.isEmpty());
    }

    @Test void removesFilesWhenSavingThePostFails() throws Exception {
        store.failInsert = true;
        assertThrows(IllegalStateException.class,
                () -> posts.create("alice", photo(), new PostDraft("Кот", List.of("коты"), "", "")));
        assertTrue(files.saved.isEmpty());
    }

    @Test void onlyTheAuthorDeletes() throws Exception {
        var post = posts.create("alice", photo(), new PostDraft("Кот", List.of("коты"), "", ""));
        assertThrows(PostNotFound.class, () -> posts.delete(post.id(), "bob"));
        assertEquals(1, store.posts.size());
        assertEquals(2, files.saved.size());
    }

    @Test void deleteRemovesFilesAndClearsTheQueue() throws Exception {
        var post = posts.create("alice", photo(), new PostDraft("Кот", List.of("коты"), "", ""));
        posts.delete(post.id(), "alice");
        assertTrue(store.posts.isEmpty());
        assertTrue(files.saved.isEmpty());
        assertTrue(store.pending.isEmpty());
    }

    @Test void retryFinishesWhatWasInterrupted() throws Exception {
        var post = posts.create("alice", photo(), new PostDraft("Кот", List.of("коты"), "", ""));
        // Пост уже удалён, а файлы остались: так выглядит остановка между двумя шагами.
        store.removeToPending(post.id(), "alice");
        assertEquals(2, files.saved.size());
        posts.retryDeletions();
        assertTrue(files.saved.isEmpty());
        assertTrue(store.pending.isEmpty());
    }

    @Test void rejectsStreamLongerThanDeclared() throws Exception {
        var original = photo();
        var upload = new MediaService.Upload(1, original.content());
        var draft = new PostDraft("Кот", List.of("коты"), "", "");
        assertThrows(aquarium.media.UnsupportedImage.class, () -> posts.create("alice", upload, draft));
        assertEquals(original.size() - 2, upload.content().available());
        assertTrue(files.saved.isEmpty());
    }

    @Test void blockedFileDoesNotPreventOtherDeletions() throws Exception {
        var draft = new PostDraft("Кот", List.of("коты"), "", "");
        var first = posts.create("alice", photo(), draft);
        var second = posts.create("alice", photo(), draft);
        store.removeToPending(first.id(), "alice");
        store.removeToPending(second.id(), "alice");
        files.blocked = first.thumbnail();

        var failure = assertThrows(java.io.IOException.class, posts::retryDeletions);
        assertEquals(1, failure.getSuppressed().length);
        assertEquals(List.of(first.photo()), List.copyOf(store.pending.keySet()));
        assertEquals(List.of(first.thumbnail()), List.copyOf(files.saved.keySet()));

        files.blocked = null;
        posts.retryDeletions();
        assertTrue(files.saved.isEmpty());
        assertTrue(store.pending.isEmpty());
    }
}
