package org.biergit.protocol;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Generates sample pictures in all supported formats, including edge cases. */
public final class TestImages {

    private TestImages() {
    }

    /** Wide landscape photo-like JPEG, much larger than the page. */
    public static byte[] largeLandscapeJpeg() {
        return write(picture(4000, 2600, BufferedImage.TYPE_INT_RGB, "Large JPEG 4000x2600", new Color(30, 90, 160)), "jpeg");
    }

    /** Very tall portrait image that must be scaled down to the page height. */
    public static byte[] tallPortraitJpeg() {
        return write(picture(1200, 4800, BufferedImage.TYPE_INT_RGB, "Tall JPEG 1200x4800", new Color(20, 130, 70)), "jpeg");
    }

    /** Extremely tall and narrow image (natural size 79 x 1587 mm). */
    public static byte[] veryTallNarrowPng() {
        return write(picture(300, 6000, BufferedImage.TYPE_INT_RGB, "Narrow", new Color(160, 40, 120)), "png");
    }

    /** PNG with an alpha channel (PDF/A-1 forbids transparency). */
    public static byte[] transparentPng() {
        BufferedImage img = new BufferedImage(800, 500, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(208, 2, 27, 160));
        g.fillOval(50, 50, 400, 400);
        g.setColor(new Color(30, 90, 160, 200));
        g.fillRect(350, 100, 400, 300);
        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 36));
        g.drawString("Transparent PNG", 260, 470);
        g.dispose();
        return write(img, "png");
    }

    /** Small, animated GIF with two frames (only the first one is used). */
    public static byte[] smallAnimatedGif() {
        BufferedImage first = picture(240, 160, BufferedImage.TYPE_INT_RGB, "GIF frame 1", new Color(240, 160, 0));
        BufferedImage second = picture(240, 160, BufferedImage.TYPE_INT_RGB, "GIF frame 2", new Color(120, 0, 160));
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            writer.prepareWriteSequence(null);
            for (BufferedImage frame : new BufferedImage[]{first, second}) {
                IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame), null);
                String format = metadata.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
                IIOMetadataNode gce = new IIOMetadataNode("GraphicControlExtension");
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("delayTime", "50");
                gce.setAttribute("transparentColorIndex", "0");
                root.appendChild(gce);
                metadata.setFromTree(format, root);
                writer.writeToSequence(new IIOImage(frame, null, metadata), null);
            }
            writer.endWriteSequence();
            ios.flush();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
    }

    public static byte[] mediumPng() {
        return write(picture(900, 700, BufferedImage.TYPE_INT_RGB, "PNG 900x700", new Color(90, 90, 90)), "png");
    }

    private static BufferedImage picture(int w, int h, int type, String label, Color color) {
        BufferedImage img = new BufferedImage(w, h, type);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, color, w, h, Color.WHITE));
        g.fillRect(0, 0, w, h);
        g.setColor(Color.BLACK);
        g.setStroke(new java.awt.BasicStroke(Math.max(2, w / 200f)));
        g.drawRect(0, 0, w - 1, h - 1);
        g.drawLine(0, 0, w, h);
        g.drawLine(w, 0, 0, h);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(14, w / 16)));
        g.drawString(label, w / 20, h / 2);
        g.dispose();
        return img;
    }

    private static byte[] write(BufferedImage img, String format) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(img, format, out)) {
                throw new IllegalStateException("No writer for " + format);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
