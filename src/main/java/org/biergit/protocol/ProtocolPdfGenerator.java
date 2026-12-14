package org.biergit.protocol;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfBoxRenderer;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder.PdfAConformance;
import org.apache.pdfbox.pdfwriter.compress.CompressParameters;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.biergit.protocol.model.Negotiation;

import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Creates PDF/A-1b compliant negotiation protocols.
 * <p>
 * PDF/A requirements handled here: embedded fonts only (no standard 14 fonts), an sRGB output
 * intent and XMP metadata (created by OpenHtmlToPDF from the HTML title/meta tags). Transparency in
 * images is removed by {@link org.biergit.protocol.image.AttachmentImageProcessor}.
 */
public class ProtocolPdfGenerator {

    public static final String FONT_FAMILY = "Noto Sans";

    private static final Pattern TIMELINE_HEADING = Pattern.compile("^timeline-heading-");
    private static final float POINTS_PER_MM = 72f / 25.4f;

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
                .withHtmlContent(html, baseUri());
        builder.useFont(font("NotoSans-Regular.ttf"), FONT_FAMILY, 400, FontStyle.NORMAL, true);
        builder.useFont(font("NotoSans-Bold.ttf"), FONT_FAMILY, 700, FontStyle.NORMAL, true);
        builder.useFont(font("NotoSans-Italic.ttf"), FONT_FAMILY, 400, FontStyle.ITALIC, true);
        try (PdfBoxRenderer renderer = builder.buildPdfRenderer();
             PDDocument document = renderer.getPdfDocument()) {
            renderer.createPDFWithoutClosing();
            maskTimelineAtPageLeadingHeadings(renderer, document);
            // PDF/A-1 uses PDF 1.4, which does not support compressed object streams.
            document.save(out, renderer.getPDFVersion() < 1.5f
                    ? CompressParameters.NO_COMPRESSION : CompressParameters.DEFAULT_COMPRESSION);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create protocol PDF", e);
        }
    }

    private static void maskTimelineAtPageLeadingHeadings(PdfBoxRenderer renderer, PDDocument document) throws IOException {
        var layoutPages = renderer.getRootBox().getLayer().getPages();
        for (var heading : renderer.findPagePositionsByID(TIMELINE_HEADING)) {
            int pageIndex = heading.getPageNo();
            if (pageIndex == 0 || heading.getElement().getAbsY() != layoutPages.get(pageIndex).getTop()) {
                continue;
            }

            // Paint across the clip edge itself, which can retain an antialiased red pixel
            // when the renderer paints the CSS line and its white mask inside the same clip.
            float top = heading.getY() + heading.getHeight();
            try (PDPageContentStream stream = new PDPageContentStream(document, document.getPage(pageIndex),
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                stream.setNonStrokingColor(Color.WHITE);
                stream.addRect(ProtocolLayout.TIMELINE_MASK_LEFT_MM * POINTS_PER_MM,
                        top - 1.2f * POINTS_PER_MM, POINTS_PER_MM, 2.2f * POINTS_PER_MM);
                stream.fill();
            }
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
