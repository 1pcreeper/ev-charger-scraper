package project.domain.service.storage;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.bo.FileInspectionBO;
import project.domain.model.entity.enums.FileMediaKind;
import project.domain.model.exception.PropertyInvalidException;
import project.domain.properties.FileStorageProperties;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

@Service
public class FileInspectionService {
    private final FileStorageProperties properties;

    @Autowired
    public FileInspectionService(FileStorageProperties properties) {
        this.properties = properties;
    }

    public FileInspectionBO inspect(byte[] bytes) {
        if (isPdf(bytes)) {
            return new FileInspectionBO(FileMediaKind.PDF, "application/pdf");
        }
        inspectImage(bytes);
        if (isPng(bytes)) {
            return new FileInspectionBO(FileMediaKind.IMAGE, "image/png");
        }
        if (isJpeg(bytes)) {
            return new FileInspectionBO(FileMediaKind.IMAGE, "image/jpeg");
        }
        throw new PropertyInvalidException("Supported image formats are PNG and JPEG");
    }

    private boolean isPdf(byte[] bytes) {
        return bytes.length >= 5
                && new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-");
    }

    private boolean isPng(byte[] bytes) {
        return bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 'P'
                && bytes[2] == 'N'
                && bytes[3] == 'G';
    }

    private boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3
                && bytes[0] == (byte) 0xff
                && bytes[1] == (byte) 0xd8;
    }

    private void inspectImage(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw new PropertyInvalidException("Unsupported or invalid file bytes");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new PropertyInvalidException("Unsupported or invalid file bytes");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || width > properties.getMaxImageDimension()
                        || height > properties.getMaxImageDimension()) {
                    throw new PropertyInvalidException("Image dimensions are invalid or too large");
                }
                if (reader.read(0) == null) {
                    throw new PropertyInvalidException("Unsupported or invalid file bytes");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof PropertyInvalidException invalid) {
                throw invalid;
            }
            throw new PropertyInvalidException("Unsupported or invalid file bytes");
        }
    }
}
