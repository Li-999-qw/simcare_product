
package com.simcare.backend;
import com.simcare.backend.modules.teaching.application.GroupIconService;
import com.simcare.backend.platform.web.ApiException;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GroupIconServiceTest {
    private final GroupIconService icons=new GroupIconService();
    private String data(BufferedImage image) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(image,"png",out);
        return "data:image/png;base64,"+Base64.getEncoder().encodeToString(out.toByteArray());
    }
    @Test void rejectsUnsupportedAndInvalidImages() {
        assertThrows(ApiException.class,()->icons.validateKey("custom"));
        assertThrows(ApiException.class,()->icons.normalize("data:image/svg+xml;base64,PHN2Zy8+"));
        assertThrows(ApiException.class,()->icons.normalize("data:image/png;base64,YWJj"));
        assertThrows(ApiException.class,()->icons.normalize("data:image/png;base64,%%%"));
    }
    @Test void normalizesRasterTo256SquarePng() throws Exception {
        String value=icons.normalize(data(new BufferedImage(600,400,BufferedImage.TYPE_INT_RGB)));
        BufferedImage image=ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(value.substring(value.indexOf(',')+1))));
        assertEquals(256,image.getWidth());assertEquals(256,image.getHeight());
    }
    @Test void rejectsOversizedDimensionsBeforeReadingPixels() throws Exception {
        String value=data(new BufferedImage(4097,1,BufferedImage.TYPE_INT_RGB));
        assertThrows(ApiException.class,()->icons.normalize(value));
    }
}
