package org.biergit.protocol;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFStreamEngine;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.util.Matrix;
import org.biergit.protocol.model.Attachment;
import org.biergit.protocol.model.Negotiation;
import org.junit.jupiter.api.Test;

import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.data.Percentage.withPercentage;

class ProtocolPdfGeneratorTest {

    private static final float MM = 72f / 25.4f;
    private final ProtocolPdfGenerator generator = new ProtocolPdfGenerator();

    @Test
    void fullProtocolIsPdfA1bCompliant() throws Exception {
        PdfAssertions.assertPdfA1bCompliant(generator.generate(SampleNegotiations.full()));
    }

    @Test
    void minimalProtocolIsPdfA1bCompliant() throws Exception {
        PdfAssertions.assertPdfA1bCompliant(generator.generate(SampleNegotiations.minimal()));
    }

    @Test
    void omittedSectionsAreNotRenderedAndNumberingIsConsecutive() throws IOException {
        String minimal = text(generator.generate(SampleNegotiations.minimal()));
        assertThat(minimal).contains("1.Reasonfornegotiation").doesNotContain("Duties", "Attachments", "2.");

        String withoutB = text(generator.generate(SampleNegotiations.withoutAttachments()));
        assertThat(withoutB)
                .contains("1.Reasonfornegotiation", "2.DutiesforACMEComponentsGmbH")
                .doesNotContain("DutiesforGlobex", "Attachments");
    }

    @Test
    void everyAttachmentIsDrawnExactlyOnceInsideThePageContentArea() throws IOException {
        Negotiation negotiation = SampleNegotiations.full();
        List<DrawnImage> images = drawnImages(generator.generate(negotiation));

        Rectangle2D.Float contentArea = new Rectangle2D.Float(20 * MM, 22 * MM, 170 * MM, 245 * MM);
        // A split image would be drawn (clipped) on two pages.
        assertThat(images)
                .hasSize(negotiation.attachments().size())
                .allSatisfy(image -> {
                    assertThat(contentArea.contains(image.bounds()))
                            .as("image on page %d at %s inside %s", image.page(), image.bounds(), contentArea).isTrue();
                    assertThat(image.hasSoftMask()).as("PDF/A-1 forbids soft masks").isFalse();
                    assertThat(image.bitsPerComponent()).isEqualTo(8);
                    assertThat(image.drawnAspectRatio()).as("aspect ratio kept")
                            .isCloseTo(image.pixelAspectRatio(), withPercentage(1));
                });
    }

    @Test
    void manyLargeImagesAreNeverSplit() throws Exception {
        Attachment[] attachments = IntStream.range(0, 6)
                .mapToObj(i -> new Attachment("img" + i + ".jpg", "Image " + i,
                        i % 2 == 0 ? TestImages.tallPortraitJpeg() : TestImages.largeLandscapeJpeg()))
                .toArray(Attachment[]::new);

        byte[] pdf = generator.generate(withAttachments(attachments));

        assertThat(drawnImages(pdf)).hasSize(attachments.length);
        PdfAssertions.assertPdfA1bCompliant(pdf);
    }

    @Test
    void tallNarrowImageWithVeryLongCaptionIsNotCut() throws Exception {
        String longCaption = IntStream.rangeClosed(1, 40).mapToObj(i -> "Caption line " + i)
                .collect(java.util.stream.Collectors.joining("\n"));
        Negotiation negotiation = withAttachments(
                new Attachment("narrow.png", longCaption, TestImages.veryTallNarrowPng()),
                new Attachment("tall.jpg", longCaption, TestImages.tallPortraitJpeg()));

        byte[] pdf = generator.generate(negotiation);

        Rectangle2D.Float contentArea = new Rectangle2D.Float(20 * MM, 22 * MM, 170 * MM, 245 * MM);
        assertThat(drawnImages(pdf))
                .hasSize(2)
                .allSatisfy(image -> assertThat(contentArea.contains(image.bounds())).isTrue())
                .first().satisfies(image ->
                        assertThat(image.bounds().getHeight()).as("scaled to max height")
                                .isCloseTo(ProtocolLayout.MAX_IMAGE_HEIGHT_MM * MM, within(1.0)));
        PdfAssertions.assertPdfA1bCompliant(pdf);
    }

    @Test
    void firstAttachmentSharesPageWithPrecedingSectionWhenItFits() throws IOException {
        Negotiation base = SampleNegotiations.minimal();
        Negotiation negotiation = new Negotiation(base.title(), base.date(), base.location(),
                base.partyA(), base.partyB(), base.reason(), List.of("Send the meeting agenda."), null,
                List.of(new Attachment("status.gif", "Small image", TestImages.smallAnimatedGif())));
        byte[] pdf = generator.generate(negotiation);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
        }
        assertThat(text(pdf)).contains("2.DutiesforACMEComponentsGmbH", "3.Attachments");
        assertThat(drawnImages(pdf)).extracting(DrawnImage::page).containsExactly(1);
    }

    private static Negotiation withAttachments(Attachment... attachments) {
        Negotiation base = SampleNegotiations.minimal();
        return new Negotiation(base.title(), base.date(), base.location(), base.partyA(), base.partyB(),
                base.reason(), null, null, List.of(attachments));
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            // Whitespace is removed because the text stripper inserts spaces inconsistently.
            return new PDFTextStripper().getText(document).replaceAll("[ \\t]+", "");
        }
    }

    record DrawnImage(int page, Rectangle2D.Float bounds, boolean hasSoftMask, int bitsPerComponent,
                      int pixelWidth, int pixelHeight) {

        double pixelAspectRatio() {
            return (double) pixelWidth / pixelHeight;
        }

        double drawnAspectRatio() {
            return bounds.getWidth() / bounds.getHeight();
        }
    }

    private static List<DrawnImage> drawnImages(byte[] pdf) throws IOException {
        List<DrawnImage> result = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                int pageNumber = i + 1;
                PDPage page = document.getPage(i);
                new PDFStreamEngine() {
                    {
                        addOperator(new org.apache.pdfbox.contentstream.operator.state.Concatenate(this));
                        addOperator(new org.apache.pdfbox.contentstream.operator.state.Save(this));
                        addOperator(new org.apache.pdfbox.contentstream.operator.state.Restore(this));
                        addOperator(new org.apache.pdfbox.contentstream.operator.state.SetMatrix(this));
                    }

                    @Override
                    protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
                        if ("Do".equals(operator.getName())) {
                            PDXObject xObject = getResources().getXObject((COSName) operands.getFirst());
                            if (xObject instanceof PDImageXObject image) {
                                Matrix ctm = getGraphicsState().getCurrentTransformationMatrix();
                                Rectangle2D.Float bounds = new Rectangle2D.Float(ctm.getTranslateX(), ctm.getTranslateY(),
                                        ctm.getScalingFactorX(), ctm.getScalingFactorY());
                                result.add(new DrawnImage(pageNumber, bounds,
                                        image.getCOSObject().containsKey(COSName.SMASK), image.getBitsPerComponent(),
                                        image.getWidth(), image.getHeight()));
                            }
                            return;
                        }
                        super.processOperator(operator, operands);
                    }
                }.processPage(page);
            }
        }
        return result;
    }
}
