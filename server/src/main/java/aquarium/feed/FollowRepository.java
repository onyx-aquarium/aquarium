package aquarium.feed;

import java.util.List;

public interface FollowRepository {
    List<String> authors(String follower);

    /** false, если такого автора нет. Повторная подписка ничего не меняет и тоже даёт true. */
    boolean add(String follower, String author);

    void remove(String follower, String author);
}
