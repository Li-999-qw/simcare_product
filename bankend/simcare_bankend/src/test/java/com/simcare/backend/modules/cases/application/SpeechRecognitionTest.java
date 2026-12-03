package com.simcare.backend.modules.cases.application;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.*;import java.util.Base64;
import com.simcare.backend.platform.web.ApiException;
class SpeechRecognitionTest {
 @Test void validatesMono16kWav(){byte[] bytes=new byte[32044];ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);b.putInt(0,0x46464952);b.putInt(8,0x45564157);b.putInt(12,0x20746d66);b.putInt(16,16);b.putShort(20,(short)1);b.putShort(22,(short)1);b.putInt(24,16000);b.putShort(34,(short)16);b.putInt(36,0x61746164);b.putInt(40,32000);assertEquals(bytes.length,SpeechRecognitionService.validate(Base64.getEncoder().encodeToString(bytes)).length);b.putInt(24,48000);assertThrows(ApiException.class,()->SpeechRecognitionService.validate(Base64.getEncoder().encodeToString(bytes)));assertThrows(ApiException.class,()->SpeechRecognitionService.validate("invalid"));}
 @Test void rejectsUnauthenticatedUser(){assertThrows(ApiException.class,()->new SpeechRecognitionService(null,null,null).recognize(null,""));}
}
