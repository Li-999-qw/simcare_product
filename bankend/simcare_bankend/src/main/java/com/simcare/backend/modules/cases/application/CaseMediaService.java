package com.simcare.backend.modules.cases.application;
import com.simcare.backend.platform.web.ApiException;
import com.simcare.backend.modules.cases.dto.FileRequest;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;
@Service public class CaseMediaService  {
    private final Path root=Paths.get("uploads","cases").toAbsolutePath().normalize();
    public static byte[] decode(FileRequest f) {
        try {
            byte[] b=Base64.getDecoder().decode(f.content);
            if(b.length>5*1024*1024)throw invalid();
            return b;
        }
        catch(IllegalArgumentException e) {
            throw invalid();
        }
    }
    private static ApiException invalid() {
        return new ApiException(400,"INVALID_FILE","文件格式错误或超过5MB限制");
    }
    public String save(long owner,FileRequest f) {
        byte[] bytes=decode(f);
        try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())throw invalid();
            ImageReader r=readers.next();
            BufferedImage source;
            try {
                r.setInput(stream);
                String type=r.getFormatName();
                if(!type.equalsIgnoreCase("png")&&!type.equalsIgnoreCase("jpeg"))throw invalid();
                int w=r.getWidth(0),h=r.getHeight(0);
                if(w<1||h<1||w>4096||h>4096)throw invalid();
                source=r.read(0);
            }
            finally {
                r.dispose();
            }
            double scale=Math.min(1,960.0/Math.max(source.getWidth(),source.getHeight()));
            BufferedImage output=new BufferedImage(Math.max(1,(int)(source.getWidth()*scale)),Math.max(1,(int)(source.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);
            Graphics2D g=output.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0,0,output.getWidth(),output.getHeight());
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(source,0,0,output.getWidth(),output.getHeight(),null);
            }
            finally {
                g.dispose();
            }
            Files.createDirectories(root);
            String key=owner+"_"+UUID.randomUUID()+".jpg";
            try(OutputStream out=Files.newOutputStream(root.resolve(key),StandardOpenOption.CREATE_NEW)) {
                ImageIO.write(output,"jpg",out);
            }
            return key;
        }
        catch(IOException e) {
            throw new ApiException(503,"IMAGE_STORAGE_UNAVAILABLE","图片保存失败，请稍后重试");
        }
    }
    public void validate(long owner,String key) {
        if(key==null||key.isEmpty())return;
        if(!key.matches(owner+"_[a-f0-9-]{36}\\.jpg")||!Files.isRegularFile(root.resolve(key)))throw new ApiException(400,"INVALID_IMAGE","图片不存在或不属于当前账号，请重新上传");
    }
    public String read(long owner,String key) {
        validate(owner,key);
        if(key==null||key.isEmpty())return "";
        try {
            return "data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(Files.readAllBytes(root.resolve(key)));
        }
        catch(IOException e) {
            throw new ApiException(404,"IMAGE_NOT_FOUND","图片不存在");
        }
    }
}
