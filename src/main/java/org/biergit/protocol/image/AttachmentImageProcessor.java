package org.biergit.protocol.image;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Prepares attachment pictures for embedding into a PDF/A-1 document.
 * <ul>
 *     <li>PDF/A-1 forbids transparency (soft masks), so any alpha channel is flattened onto white.</li>
 *     <li>All images are converted to 8 bit sRGB (matches the document's output intent).</li>
 *     <li>Animated GIFs are reduced to their first frame.</li>
 *     <li>The display size is fitted into the given box (aspect ratio kept, never upscaled), so an
 *     image always fits on a single page and can therefore never be split.</li>
 *     <li>Images with far more pixels than needed for {@link #MAX_DPI} are downsampled.</li>
 * </ul>
 */
public class AttachmentImageProcessor {

    /** Natural size of an image is derived from the CSS reference resolution. */
    static final double SOURCE_DPI = 96.0;
    static final double MAX_DPI = 300.0;
    private static final float JPEG_QUALITY = 0.92f;

    private final double maxWidthMm;
    private final double maxHeightMm;

    public AttachmentImageProcessor(double maxWidthMm, double maxHeightMm) {
        this.maxWidthMm = maxWidthMm;
        this.maxHeightMm = maxHeightMm;
    }

    public PreparedImage prepare(byte[] data) {
        ImageFormat format = ImageFormat.detect(data)
                .orElseThrow(() -> new UnsupportedImageException("Only GIF, PNG and JPEG images are supported"));
        BufferedImage source = read(data);

        double naturalWidthMm = source.getWidth() * 25.4 / SOURCE_DPI;
        double naturalHeightMm = source.getHeight() * 25.4 / SOURCE_DPI;
        double scale = Math.min(1.0, Math.min(maxWidthMm / naturalWidthMm, maxHeightMm / naturalHeightMm));
        double widthMm = naturalWidthMm * scale;
        double heightMm = naturalHeightMm * scale;

        int maxPixelWidth = (int) Math.ceil(widthMm / 25.4 * MAX_DPI);
        double pixelScale = Math.min(1.0, (double) maxPixelWidth / source.getWidth());
        int pixelWidth = Math.max(1, (int) Math.round(source.getWidth() * pixelScale));
        int pixelHeight = Math.max(1, (int) Math.round(source.getHeight() * pixelScale));

        BufferedImage rgb = toOpaqueRgb(source, pixelWidth, pixelHeight);
        return format == ImageFormat.JPEG
                ? new PreparedImage("image/jpeg", writeJpeg(rgb), pixelWidth, pixelHeight, widthMm, heightMm)
                : new PreparedImage("image/png", writePng(rgb), pixelWidth, pixelHeight, widthMm, heightMm);
    }

    private static BufferedImage read(byte[] data) {
        try {
            // For (animated) GIFs ImageIO.read returns the first frame.
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null) {
                throw new UnsupportedImageException("Image could not be decoded");
            }
            return image;
        } catch (IOException e) {
            throw new UnsupportedImageException("Image could not be decoded: " + e.getMessage(), e);
        }
    }

    private static BufferedImage toOpaqueRgb(BufferedImage source, int width, int height) {
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    private static byte[] writePng(BufferedImage image) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] writeJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(ios);
            writer.write(null, new IIOImage(image, null, null), param);
            ios.flush();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
    }
}
