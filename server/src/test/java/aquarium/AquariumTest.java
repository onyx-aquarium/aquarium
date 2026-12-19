package aquarium;

import aquarium.account.AccountService;
import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.GpsDirectory;
import jakarta.servlet.Filter;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class AquariumTest {
    @Autowired WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") Filter security;
    @Autowired AccountService accounts;
    @Autowired JdbcClient db;
    @Value("${media.root}") Path root;
    private MockMvc api;
    private MockHttpSession session;
    private String csrf;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void prepare() throws Exception {
        assertEquals("jdbc:postgresql://test-db:5432/aquarium", context.getEnvironment()
                .getProperty("spring.datasource.url"));
        db.sql("truncate posts, follows, accounts").update();
        api = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        login("alice");
    }

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private void login(String user) throws Exception {
        var password = accounts.create(user, true);
        var start = api.perform(get("/api/session")).andExpect(status().isOk()).andReturn();
        session = (MockHttpSession) start.getRequest().getSession();
        api.perform(post("/api/login").session(session).param("username", user)
                .param("password", password).header("X-CSRF-TOKEN", body(start).get("csrf").asString()))
                .andExpect(status().isNoContent());
        csrf = body(api.perform(get("/api/session").session(session)).andReturn()).get("csrf").asString();
    }

    private ResultActions upload(byte[] bytes) throws Exception {
        return api.perform(multipart("/api/posts")
                .file(new MockMultipartFile("file","image.jpg","image/jpeg",bytes))
                .param("caption","Кот").param("topics","коты")
                .session(session).header("X-CSRF-TOKEN",csrf));
    }

    private byte[] image() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40,20,BufferedImage.TYPE_INT_RGB),"jpeg",output);
        return output.toByteArray();
    }

    @Test void validatesPublicationBeforeDecodingImage() throws Exception {
        for (String caption : List.of(" ", "x".repeat(281))) {
            api.perform(multipart("/api/posts")
                    .file("file", new byte[]{1}).param("caption", caption).param("topics", "коты")
                    .session(session).header("X-CSRF-TOKEN", csrf))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.status").value(400));
        }
        api.perform(multipart("/api/posts").param("caption", "Кот").param("topics", "коты")
                .session(session).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isBadRequest());
        assertEquals(0, db.sql("select count(*) from posts").query(Integer.class).single());
    }

    @Test void acceptsTwoTopicsAndNormalizesMetadata() throws Exception {
        var post = body(api.perform(multipart("/api/posts").file("file", image())
                .param("caption", " Кот ").param("topics", "коты", "город")
                .param("source", " автор ").param("license", " CC0 ")
                .session(session).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isCreated()).andReturn());
        assertEquals("Кот", post.get("caption").asString());
        assertEquals("город", post.get("topics").get(1).asString());
        assertEquals("автор", post.get("source").asString());
        assertEquals("CC0", post.get("license").asString());
    }

    @Test void supportsMediaRangesAndMissingFiles() throws Exception {
        var post = body(upload(image()).andExpect(status().isCreated()).andReturn());
        api.perform(get("/api/media/" + post.get("photo").asString()).session(session).header("Range", "bytes=0-1"))
                .andExpect(status().isPartialContent())
                .andExpect(content().bytes(new byte[]{(byte) 0xff, (byte) 0xd8}));
        api.perform(get("/api/media/" + UUID.randomUUID()).session(session)).andExpect(status().isNotFound());
    }

    @Test void accessAndLogout() throws Exception {
        var post = body(upload(image()).andExpect(status().isCreated()).andReturn());
        api.perform(get("/api/feed")).andExpect(status().isUnauthorized());
        api.perform(get("/api/media/" + post.get("photo").asString())).andExpect(status().isUnauthorized());
        api.perform(post("/api/logout").session(session)).andExpect(status().isForbidden());
        api.perform(post("/api/logout").session(session).header("X-CSRF-TOKEN",csrf))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
    }

    @Test void ownerOnly() throws Exception {
        long id = body(upload(image()).andReturn()).get("id").asLong();
        login("bob");
        api.perform(delete("/api/posts/" + id).session(session).header("X-CSRF-TOKEN",csrf))
                .andExpect(status().isNotFound());
        assertEquals(1, db.sql("select count(*) from posts").query(Integer.class).single());
    }

    @Test void rejectsFakeJpeg() throws Exception {
        upload("not a photo".getBytes()).andExpect(status().isUnsupportedMediaType());
    }

    @Test void failuresAreUniformAndLimited() throws Exception {
        accounts.create("limited", false);
        // An unknown name answers like a wrong password; after five mistakes the next guess waits.
        for (int i = 0; i < 7; i++) {
            api.perform(post("/api/login").servletPath("/api/login").session(session)
                    .param("username", i == 0 ? "unknown" : "limited").param("password","wrong")
                    .header("X-CSRF-TOKEN",csrf))
                    .andExpect(status().is(i == 6 ? 429 : 401))
                    .andExpect(content().string(""));
        }
    }

    @Test void removesBothFiles() throws Exception {
        var post = body(upload(image()).andReturn());
        var paths = List.of("photo","thumbnail").stream()
                .map(key -> root.resolve(post.get(key).asString() + ".jpg")).toList();
        assertTrue(paths.stream().allMatch(Files::exists));
        api.perform(delete("/api/posts/" + post.get("id").asLong()).session(session)
                .header("X-CSRF-TOKEN",csrf)).andExpect(status().isNoContent());
        assertTrue(paths.stream().allMatch(Files::notExists));
    }

    @Test void sameTimestamp() throws Exception {
        db.sql("""
                insert into posts(author,caption,topic,source,license,photo,thumbnail,created_at)
                select 'alice',n::text,'коты','','',gen_random_uuid(),gen_random_uuid(),now()
                from generate_series(1,30) n
                """).update();
        var expected = db.sql("select id from posts order by id desc").query(Long.class).list();
        var ids = new ArrayList<Long>();
        String url = "/api/feed";
        for (int page = 0; page < 3; page++) {
            var result = body(api.perform(get(url).session(session)).andExpect(status().isOk()).andReturn());
            for (var item : result.get("items")) ids.add(item.get("post").get("id").asLong());
            if (page == 2) assertTrue(result.get("next").isNull());
            else url = "/api/feed?cursor=" + result.get("next").asString();
        }
        assertEquals(expected, ids);
    }

    private ResultActions follow(String author) throws Exception {
        return api.perform(put("/api/follows/" + author).session(session).header("X-CSRF-TOKEN",csrf));
    }

    @Test void followsAreUniqueAndReal() throws Exception {
        accounts.create("bob", true);
        follow("bob").andExpect(status().isNoContent());
        follow("bob").andExpect(status().isNoContent());
        follow("alice").andExpect(status().isBadRequest());
        follow("nobody").andExpect(status().isNotFound());
        assertEquals(1, db.sql("select count(*) from follows").query(Integer.class).single());
        api.perform(delete("/api/follows/bob").session(session).header("X-CSRF-TOKEN",csrf))
                .andExpect(status().isNoContent());
        assertEquals(0, body(api.perform(get("/api/follows").session(session)).andReturn()).size());
        api.perform(get("/api/follows")).andExpect(status().isUnauthorized());
        api.perform(get("/api/feed?source=unknown").session(session)).andExpect(status().isBadRequest());
    }

    /** Быстрый запрос обязан вернуть ту же ленту, что и простой: в том числе когда всю страницу занял один автор. */
    @Test void followingFeedMatchesSimpleQuery() throws Exception {
        for (int i = 1; i <= 5; i++) accounts.create("author" + i, true);
        db.sql("""
                insert into posts(author,caption,topic,source,license,photo,thumbnail,created_at)
                select 'author' || a, n::text, 'коты','','',gen_random_uuid(),gen_random_uuid(),
                    timestamptz '2026-01-01' + interval '1 hour' * (case a when 1 then 1000 else 0 end + n / 2)
                from generate_series(1,5) a, generate_series(1,23) n
                """).update();
        for (int i = 1; i <= 4; i++) follow("author" + i).andExpect(status().isNoContent());
        var expected = db.sql("""
                select id from posts where author in (select author from follows where follower='alice')
                order by created_at desc, id desc
                """).query(Long.class).list();
        var ids = new ArrayList<Long>();
        String url = "/api/feed?source=following", next = "";
        while (next != null) {
            var page = body(api.perform(get(url + next).session(session)).andExpect(status().isOk()).andReturn());
            for (var item : page.get("items")) ids.add(item.get("post").get("id").asLong());
            next = page.get("next").isNull() ? null : "&cursor=" + page.get("next").asString();
        }
        assertEquals(92, expected.size());
        assertEquals(expected, ids);
    }

    @Test void appliesRotationAndStripsGps() throws Exception {
        // TIFF offsets are relative to the first MM byte. GPS IFD starts at 38.
        var t = ByteBuffer.allocate(140);
        t.putInt(0x4d4d002a).putInt(8).putShort((short)2);
        t.putInt(0x01120003).putInt(1).putInt(6 << 16);
        t.putInt(0x88250004).putInt(1).putInt(38).putInt(0);
        t.putShort((short)4);
        t.putInt(0x00010002).putInt(2).putInt('N' << 24);
        t.putInt(0x00020005).putInt(3).putInt(92);
        t.putInt(0x00030002).putInt(2).putInt('E' << 24);
        t.putInt(0x00040005).putInt(3).putInt(116).putInt(0);
        for (int value : new int[]{52,12,0,21,0,0}) t.putInt(value).putInt(1);
        byte[] jpeg = image();
        var data = new ByteArrayOutputStream();
        data.write(jpeg,0,2);
        data.write(new byte[]{-1,-31,0,(byte)148,'E','x','i','f',0,0});
        data.write(t.array());
        data.write(jpeg,2,jpeg.length-2);
        var input = data.toByteArray();
        assertNotNull(ImageMetadataReader.readMetadata(new ByteArrayInputStream(input))
                .getFirstDirectoryOfType(GpsDirectory.class).getGeoLocation());
        var post = body(upload(input).andExpect(status().isCreated()).andReturn());
        for (String key : List.of("photo","thumbnail")) {
            var bytes = api.perform(get("/api/media/" + post.get(key).asString()).session(session))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            assertFalse(ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes))
                    .containsDirectoryOfType(GpsDirectory.class));
            assertEquals(20, ImageIO.read(new ByteArrayInputStream(bytes)).getWidth());
        }
    }
}
