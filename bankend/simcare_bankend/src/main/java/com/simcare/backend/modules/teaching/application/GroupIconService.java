package com.simcare.backend.modules.teaching.application;

import com.simcare.backend.platform.web.ApiException;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;

@Service
public class GroupIconService {
    private static final Set<String> KEYS = new HashSet<>(Arrays.asList(
        "bone", "heart", "lungs", "brain", "stethoscope", "medical-kit",
        "book", "graduation", "microscope", "hospital", "users", "clipboard"));

    public void validateKey(String key) {
        if (!KEYS.contains(key)) throw invalid();
    }

    /** Decode actual raster data before allocating an image, then store only re-encoded PNG. */
    public String normalize(String dataUrl) {
        if (dataUrl == null || dataUrl.isEmpty()) return null;
        if (!(dataUrl.startsWith("data:image/png;base64,") || dataUrl.startsWith("data:image/jpeg;base64,"))) throw invalid();
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1)); }
        catch (IllegalArgumentException error) { throw invalid(); }
        if (bytes.length > 2 * 1024 * 1024) throw invalid();
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw invalid();
            ImageReader reader = readers.next();
            BufferedImage source;
            try {
                reader.setInput(stream, true, true);
                String format = reader.getFormatName();
                if (!"png".equalsIgnoreCase(format) && !"jpeg".equalsIgnoreCase(format)) throw invalid();
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 4096 || height > 4096) throw invalid();
                source = reader.read(0);
            } finally { reader.dispose(); }
            BufferedImage result = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = result.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                int side = Math.min(source.getWidth(), source.getHeight());
                int x = (source.getWidth() - side) / 2;
                int y = (source.getHeight() - side) / 2;
                graphics.drawImage(source, 0, 0, 256, 256, x, y, x + side, y + side, null);
            } finally { graphics.dispose(); }
            try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                ImageIO.write(result, "png", output);
                return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
            }
        } catch (IOException error) { throw invalid(); }
    }

    private ApiException invalid() {
        return new ApiException(400, "INVALID_ICON", "请选择内置图标，或上传2MB以内、尺寸不超过4096像素的PNG/JPEG图片");
    }
}
