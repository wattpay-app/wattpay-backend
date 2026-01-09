package com.wattpay.wattpay_backend.helpers;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Paths;
import java.util.Base64;

public class ImageUtil {

    public static String saveBase64Image(
            String base64Image,
            String uploadDir,
            String fileName
    ) {
        try {
            // Remove data URI prefix if present
            if (base64Image.contains(",")) {
                base64Image = base64Image.split(",")[1];
            }

            byte[] imageBytes = Base64.getDecoder().decode(base64Image);

            File file = Paths.get(uploadDir, fileName).toFile();

            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(imageBytes);
            }

            return "/uploads/profile_photos/" + fileName;

        } catch (Exception e) {
            throw new RuntimeException("Failed to save profile image", e);
        }
    }
}
