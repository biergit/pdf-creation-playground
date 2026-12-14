package org.biergit.protocol.model;

import java.util.Objects;

/**
 * A picture attached to the negotiation. The image type (GIF, PNG, JPEG) is detected from the
 * content, not from the file name.
 */
public record Attachment(String fileName, String caption, byte[] data) {

    public Attachment {
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(data, "data");
        data = data.clone();
    }

    @Override
    public byte[] data() {
        return data.clone();
    }
}
