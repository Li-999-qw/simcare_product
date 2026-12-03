package com.simcare.backend.modules.cases.application;

import com.simcare.backend.modules.cases.dto.FileRequest;
import com.simcare.backend.platform.web.ApiException;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;

/** Preserve the original pixels; report media must not use case-cover resizing. */
@Service public class ReportFiles {
    private final Path root=Paths.get("uploads","reports").toAbsolutePath().normalize();
    public String save(long owner,FileRequest file) {
        byte[] bytes=CaseMediaService.decode(file);
        String extension=null;
        try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(readers.hasNext()) {
                ImageReader reader=readers.next();
                try {
                    reader.setInput(stream);
                    String format=reader.getFormatName().toLowerCase(Locale.ROOT);
                    if(!Arrays.asList("png","jpeg","bmp","gif").contains(format))throw invalid();
                    if(reader.getWidth(0)>8192||reader.getHeight(0)>8192||(long)reader.getWidth(0)*reader.getHeight(0)>33554432)throw invalid();
                    if(reader.read(0)==null)throw invalid();
                    extension=format.equals("jpeg")?"jpg":format;
                } finally { reader.dispose(); }
            }
        } catch(IOException e) { throw invalid(); }
        // Accept DICOM Part 10 and native datasets whose first group is a standard header group.
        if(extension==null) {
            boolean part10=bytes.length>132&&bytes[128]=='D'&&bytes[129]=='I'&&bytes[130]=='C'&&bytes[131]=='M';
            boolean nativeData=bytes.length>16&&(bytes[0]==2||bytes[0]==8)&&bytes[1]==0&&bytes[3]==0;
            if(!part10&&!nativeData)throw invalid();
            extension="dcm";
        }
        try {
            Files.createDirectories(root);
            String key=owner+"_"+UUID.randomUUID()+"."+extension;
            Files.write(root.resolve(key),bytes,StandardOpenOption.CREATE_NEW);
            return key;
        } catch(IOException e) { throw new ApiException(503,"REPORT_STORAGE_UNAVAILABLE","影像保存失败，请重试"); }
    }
    public void validate(long owner,String key) {
        if(key==null||!key.matches(owner+"_[a-f0-9-]{36}\\.(png|jpg|gif|bmp|dcm)")||!Files.isRegularFile(root.resolve(key)))
            throw new ApiException(400,"INVALID_REPORT_FILE","影像不存在或不属于当前账号");
    }
    public String read(long owner,String key) {
        validate(owner,key);
        String extension=key.substring(key.lastIndexOf('.')+1);
        String mime=extension.equals("dcm")?"application/dicom":"image/"+(extension.equals("jpg")?"jpeg":extension);
        try { return "data:"+mime+";base64,"+Base64.getEncoder().encodeToString(Files.readAllBytes(root.resolve(key))); }
        catch(IOException e) { throw new ApiException(404,"REPORT_FILE_NOT_FOUND","影像文件不存在"); }
    }
    private ApiException invalid() { return new ApiException(400,"INVALID_REPORT_FILE","请选择有效的PNG、JPEG、BMP、GIF或DICOM文件，每个文件不超过5MB"); }
}
