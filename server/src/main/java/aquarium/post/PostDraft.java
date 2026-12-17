package aquarium.post;

import java.util.HashSet;
import java.util.List;

public record PostDraft(String caption, List<String> topics, String source, String license) {
    public static final int CAPTION_LIMIT = 280;
    public static final int SOURCE_LIMIT = 500;
    public static final int LICENSE_LIMIT = 120;
    public static final int TOPIC_LIMIT = 2;

    public PostDraft {
        if (caption == null || caption.isBlank() || caption.length() > CAPTION_LIMIT
                || source == null || source.length() > SOURCE_LIMIT
                || license == null || license.length() > LICENSE_LIMIT
                || topics == null || topics.isEmpty() || topics.size() > TOPIC_LIMIT
                || topics.stream().anyMatch(t -> t == null || t.isBlank())
                || new HashSet<>(topics).size() != topics.size()
                || (caption + source + license).contains("\0"))
            throw new InvalidPost();
        caption = caption.strip();
        topics = List.copyOf(topics);
        source = source.strip();
        license = license.strip();
    }
}
