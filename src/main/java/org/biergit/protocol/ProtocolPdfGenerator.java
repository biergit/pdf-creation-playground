package org.biergit.protocol;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder.PdfAConformance;
import org.biergit.protocol.model.Negotiation;

import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Objects;

/**
 * Creates PDF/A-1b compliant negotiation protocols.
 * <p>
 * PDF/A requirements handled here: embedded fonts only (no standard 14 fonts), an sRGB output
 * intent and XMP metadata (created by OpenHtmlToPDF from the HTML title/meta tags). Transparency in
 * images is removed by {@link org.biergit.protocol.image.AttachmentImageProcessor}.
 */
public class ProtocolPdfGenerator {

    public static final String FONT_FAMILY = "Noto Sans";

    private final ProtocolHtmlRenderer htmlRenderer;
    private final PdfAConformance conformance;

    public ProtocolPdfGenerator() {
        this(new ProtocolHtmlRenderer(), PdfAConformance.PDFA_1_B);
    }

    public ProtocolPdfGenerator(ProtocolHtmlRenderer htmlRenderer, PdfAConformance conformance) {
        this.htmlRenderer = Objects.requireNonNull(htmlRenderer);
        this.conformance = Objects.requireNonNull(conformance);
    }

    public byte[] generate(Negotiation negotiation) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        generate(negotiation, out);
        return out.toByteArray();
    }

    public void generate(Negotiation negotiation, OutputStream out) {
        String html = htmlRenderer.render(negotiation);
        PdfRendererBuilder builder = new PdfRendererBuilder()
                .useFastMode()
                .usePdfAConformance(conformance)
                .useColorProfile(SRGB_PROFILE)
                .withProducer("pdf-creation-playground")
                .withHtmlContent(html, baseUri())
                .toStream(out);
        builder.useFont(font("NotoSans-Regular.ttf"), FONT_FAMILY, 400, FontStyle.NORMAL, true);
        builder.useFont(font("NotoSans-Bold.ttf"), FONT_FAMILY, 700, FontStyle.NORMAL, true);
        builder.useFont(font("NotoSans-Italic.ttf"), FONT_FAMILY, 400, FontStyle.ITALIC, true);
        try {
            builder.run();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create protocol PDF", e);
        }
    }

    private static final byte[] SRGB_PROFILE = ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData();

    private static com.openhtmltopdf.extend.FSSupplier<InputStream> font(String name) {
        return () -> Objects.requireNonNull(
                ProtocolPdfGenerator.class.getResourceAsStream("/fonts/" + name), "Missing font " + name);
    }

    private static String baseUri() {
        return Objects.requireNonNull(ProtocolPdfGenerator.class.getResource("/templates/")).toExternalForm();
    }
}
