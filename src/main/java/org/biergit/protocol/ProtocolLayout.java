package org.biergit.protocol;

/**
 * Geometry of the protocol layout in millimetres. Must be kept in sync with the CSS in
 * {@code templates/protocol.html}.
 */
public final class ProtocolLayout {

    /** A4 width 210 mm minus 2 x 20 mm page margin. */
    public static final double CONTENT_WIDTH_MM = 170.0;
    /** A4 height 297 mm minus 30 mm top and 22 mm bottom margin. */
    public static final double CONTENT_HEIGHT_MM = 245.0;
    /** Section indentation: margin + timeline border + padding. */
    public static final double SECTION_INDENT_MM = 3.7 + 0.6 + 9.3;
    /** Left edge of the 1 mm white timeline mask, including the page margin. */
    static final float TIMELINE_MASK_LEFT_MM = 20 + 3.5f;

    /** Space for the first caption lines and the section title, which are kept together with an image. */
    private static final double RESERVED_HEIGHT_MM = 35.0;

    /** Safety margin for the renderer's internal rounding of mm values. */
    private static final double ROUNDING_SAFETY_MM = 1.0;

    public static final double MAX_IMAGE_WIDTH_MM = CONTENT_WIDTH_MM - SECTION_INDENT_MM - ROUNDING_SAFETY_MM;
    public static final double MAX_IMAGE_HEIGHT_MM = CONTENT_HEIGHT_MM - RESERVED_HEIGHT_MM;

    private ProtocolLayout() {
    }
}
