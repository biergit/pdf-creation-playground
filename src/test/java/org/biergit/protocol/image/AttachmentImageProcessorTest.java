package org.biergit.protocol.image;

import org.biergit.protocol.TestImages;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class AttachmentImageProcessorTest {

    private final AttachmentImageProcessor processor = new AttachmentImageProcessor(150, 200);

    @Test
    void transparencyIsFlattenedOntoWhite() throws IOException {
        PreparedImage image = processor.prepare(TestImages.transparentPng());

        BufferedImage decoded = decode(image);
        assertThat(image.mediaType()).isEqualTo("image/png");
        assertThat(decoded.getColorModel().hasAlpha()).isFalse();
        assertThat(decoded.getRGB(0, 0) & 0xFFFFFF).as("fully transparent corner").isEqualTo(0xFFFFFF);
    }

    @Test
    void animatedGifIsReducedToFirstFrameAsPng() throws IOException {
        PreparedImage image = processor.prepare(TestImages.smallAnimatedGif());

        assertThat(image.mediaType()).isEqualTo("image/png");
        BufferedImage decoded = decode(image);
        // frame 1 starts orange (240,160,0), frame 2 purple
        int rgb = decoded.getRGB(10, 40);
        assertThat((rgb >> 16) & 0xFF).isGreaterThan(200);
    }

    @Test
    void smallImagesAreNotUpscaled() {
        PreparedImage image = processor.prepare(TestImages.smallAnimatedGif());

        assertThat(image.widthMm()).isCloseTo(240 * 25.4 / 96, within(0.01));
        assertThat(image.heightMm()).isCloseTo(160 * 25.4 / 96, within(0.01));
    }

    @Test
    void largeImagesAreFittedIntoTheBoxKeepingTheAspectRatio() {
        PreparedImage wide = processor.prepare(TestImages.largeLandscapeJpeg());
        PreparedImage tall = processor.prepare(TestImages.tallPortraitJpeg());

        assertThat(wide.mediaType()).isEqualTo("image/jpeg");
        assertThat(wide.widthMm()).isCloseTo(150, within(0.01));
        assertThat(wide.widthMm() / wide.heightMm()).isCloseTo(4000.0 / 2600, within(0.001));
        assertThat(tall.heightMm()).isCloseTo(200, within(0.01));
        assertThat(tall.widthMm() / tall.heightMm()).isCloseTo(1200.0 / 4800, within(0.001));
    }

    @Test
    void oversizedImagesAreDownsampledTo300Dpi() {
        PreparedImage wide = processor.prepare(TestImages.largeLandscapeJpeg());

        assertThat(wide.pixelWidth()).isEqualTo((int) Math.ceil(150 / 25.4 * 300));
    }

    @Test
    void unsupportedFormatsAreRejected() {
        byte[] bmp = {'B', 'M', 0, 0, 0, 0};

        assertThatThrownBy(() -> processor.prepare(bmp)).isInstanceOf(UnsupportedImageException.class);
    }

    private static BufferedImage decode(PreparedImage image) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(image.data()));
    }
}
