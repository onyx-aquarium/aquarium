package aquarium.media;

import com.drew.imaging.*;
import com.drew.metadata.exif.ExifIFD0Directory;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MediaService {
    public record Images(UUID photo, UUID thumbnail) {}
    private final MediaStorage storage;
    private final Semaphore slots = new Semaphore(2);

    MediaService(MediaStorage storage) { this.storage = storage; }

    public Images save(MultipartFile upload) throws IOException {
        if (upload.isEmpty() || upload.getSize() > 12L * 1024 * 1024) throw invalid();
        if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        try {
            var bytes = upload.getBytes();
            var image = decode(bytes);
            int orientation = orientation(bytes);
            var photo = encode(image, orientation, 1920);
            var thumb = encode(image, orientation, 320);
            var ids = new Images(UUID.randomUUID(), UUID.randomUUID());
            try {
                storage.write(ids.photo(), photo);
                storage.write(ids.thumbnail(), thumb);
                return ids;
            } catch (IOException error) {
                try { delete(ids); } catch (IOException cleanup) { error.addSuppressed(cleanup); }
                throw error;
            }
        } finally {
            slots.release();
        }
    }

    public void delete(Images images) throws IOException {
        storage.delete(images.photo());
        storage.delete(images.thumbnail());
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    private static BufferedImage decode(byte[] bytes) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                if (!reader.getFormatName().matches("(?i)jpeg|png")) throw invalid();
                reader.setInput(input, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || (long) w * h > 50_000_000L || Math.max(w,h) > 16000)
                    throw invalid();
                int step = Math.max(1, Math.max(w,h) / 1920);
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, params);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, null, e);
        }
    }

    private static int orientation(byte[] bytes) {
        try {
            var metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes));
            var dir = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            Integer value = dir == null ? null : dir.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
            return value == null ? 1 : value;
        } catch (ImageProcessingException | IOException e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, null, e);
        }
    }

    private static byte[] encode(BufferedImage input, int orientation, int limit) throws IOException {
        double scale = Math.min(1, (double) limit / Math.max(input.getWidth(), input.getHeight()));
        int w = Math.max(1, (int) Math.round(input.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(input.getHeight() * scale));
        boolean swap = orientation >= 5 && orientation <= 8;
        var target = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        var g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            switch (orientation) {
                case 2 -> { g.translate(w, 0); g.scale(-1, 1); }
                case 3 -> { g.translate(w, h); g.rotate(Math.PI); }
                case 4 -> { g.translate(0, h); g.scale(1, -1); }
                case 5 -> { g.rotate(Math.PI / 2); g.scale(1, -1); }
                case 6 -> { g.translate(h, 0); g.rotate(Math.PI / 2); }
                case 7 -> { g.translate(h, w); g.rotate(Math.PI / 2); g.scale(-1, 1); }
                case 8 -> { g.translate(0, w); g.rotate(-Math.PI / 2); }
            }
            g.drawImage(input, 0, 0, w, h, Color.BLACK, null);
        } finally {
            g.dispose();
        }
        var output = new ByteArrayOutputStream();
        if (!ImageIO.write(target, "jpeg", output)) throw new IOException("Нет кодировщика JPEG");
        return output.toByteArray();
    }
}
