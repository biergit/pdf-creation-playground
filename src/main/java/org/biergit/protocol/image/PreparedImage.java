package org.biergit.protocol.image;

import java.util.Base64;

/**
 * An image normalised for PDF/A-1 (8 bit sRGB, no alpha channel) together with its display size.
 */
public record PreparedImage(String mediaType, byte[] data, int pixelWidth, int pixelHeight,
                            double widthMm, double heightMm) {

    public String dataUri() {
        return "data:" + mediaType + ";base64," + Base64.getEncoder().encodeToString(data);
    }
}
