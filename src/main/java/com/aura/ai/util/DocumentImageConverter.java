package com.aura.ai.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

@Slf4j
public class DocumentImageConverter {

    private static final int MAX_WIDTH = 1024;
    private static final int PDF_DPI = 120;

    private DocumentImageConverter() {}

    public static byte[] convertToImage(MultipartFile file) {
        try {
            String contentType = file.getContentType();

            if (contentType != null && contentType.equals("application/pdf")) {
                return convertPdfToImage(file);
            }

            if (contentType != null && contentType.startsWith("image/")) {
                return resizeIfNeeded(file.getBytes());
            }

            try (InputStream is = file.getInputStream()) {
                BufferedImage image = ImageIO.read(is);
                if (image != null) {
                    image = scaleDown(image);
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    ImageIO.write(image, "jpg", baos);
                    return baos.toByteArray();
                }
            }

            log.warn("Could not convert file to image, sending raw bytes. Content-Type: {}", contentType);
            return file.getBytes();
        } catch (Exception e) {
            log.error("Failed to convert file to image: {}", e.getMessage(), e);
            return null;
        }
    }

    public static byte[] convertPdfToImage(MultipartFile file) {
        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, PDF_DPI);
            image = scaleDown(image);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            log.info("Converted PDF first page to JPG image ({} bytes, {}x{})",
                    baos.size(), image.getWidth(), image.getHeight());
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to convert PDF to image: {}", e.getMessage(), e);
            return null;
        }
    }

    private static byte[] resizeIfNeeded(byte[] imageBytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (image == null) return imageBytes;
            if (image.getWidth() <= MAX_WIDTH) return imageBytes;
            image = scaleDown(image);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            log.info("Resized image from original to {}x{} ({} bytes)",
                    image.getWidth(), image.getHeight(), baos.size());
            return baos.toByteArray();
        } catch (Exception e) {
            log.warn("Failed to resize image, using original: {}", e.getMessage());
            return imageBytes;
        }
    }

    private static BufferedImage scaleDown(BufferedImage original) {
        if (original.getWidth() <= MAX_WIDTH) return original;
        double scale = (double) MAX_WIDTH / original.getWidth();
        int newWidth = MAX_WIDTH;
        int newHeight = (int) (original.getHeight() * scale);
        BufferedImage resized = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resized.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(original, 0, 0, newWidth, newHeight, null);
        g.dispose();
        return resized;
    }
}
