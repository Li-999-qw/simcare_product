package com.simcare.backend;

import com.google.code.kaptcha.Producer;
import com.simcare.backend.platform.config.CaptchaConfiguration;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CaptchaConfigurationTest {
    @Test
    void generatesNumericCaptchaAndDistortedImageOnJava8() {
        Producer producer = new CaptchaConfiguration().captchaProducer();
        String answer = producer.createText();
        assertTrue(answer.matches("[2-9]{4}"));
        BufferedImage image = producer.createImage(answer);
        assertNotNull(image);
        assertEquals(180, image.getWidth());
        assertEquals(56, image.getHeight());
    }
}
