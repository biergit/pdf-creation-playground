package org.biergit.protocol;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.biergit.protocol.model.Negotiation;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Checks the rendered timeline by scanning the pixel column at the centre of the red line
 * (page margin 20 mm + 4 mm). Every red stretch in that column is either a dot or a line.
 */
class TimelineTest {

    private static final float DPI = 300;
    private static final int LINE_X = px(20 + 4);
    private static final int CONTENT_TOP = px(30);
    private static final int CONTENT_BOTTOM = px(297 - 22);
    private static final int DOT = px(5);

    private final ProtocolPdfGenerator generator = new ProtocolPdfGenerator();

    @Test
    void nothingIsDrawnAboveTheFirstDot() throws IOException {
        byte[] pdf = generator.generate(SampleNegotiations.full());
        Run firstDot = runs(pdf, 0).getFirst();
        BufferedImage page = render(pdf, 0);

        assertThat(firstDot.isDot()).isTrue();
        // the 1 mm white ring sits directly above the dot fill (excluding its anti-aliased edge)
        for (int y = firstDot.start() - px(3); y < firstDot.start() - px(0.5); y++) {
            assertThat(isWhite(page.getRGB(LINE_X, y))).as("white ring/background above the first dot at y=%d", y).isTrue();
        }
    }

    @Test
    void lineConnectsTheDotsAndContinuesToThePageBottomWhenTheNextTitleIsOnTheNextPage() throws IOException {
        // Page 1 contains sections 1-3, the title of section 4 is moved to page 2.
        List<Run> runs = runs(generator.generate(SampleNegotiations.full()), 0);

        assertThat(runs).extracting(Run::isDot).containsExactly(true, false, true, false, true, false);
        for (int i = 1; i < runs.size() - 1; i++) {
            assertThat(runs.get(i).start()).as("line starts below dot (white ring only)")
                    .isCloseTo(runs.get(i - 1).end(), within(px(1.2)));
            assertThat(runs.get(i + 1).start()).as("line ends at next dot (white ring only)")
                    .isCloseTo(runs.get(i).end(), within(px(1.2)));
        }
        assertThat(runs.getLast().end()).as("line reaches the bottom of the content area")
                .isCloseTo(CONTENT_BOTTOM, within(2));
    }

    @Test
    void lineContinuesAcrossPageBreaksWithinASection() throws IOException {
        byte[] pdf = generator.generate(SampleNegotiations.longDuties());

        assertThat(runs(pdf, 0).getLast().end()).isCloseTo(CONTENT_BOTTOM, within(2));
        assertThat(runs(pdf, 1).getFirst().start()).as("line starts at the top of the next page").isEqualTo(CONTENT_TOP);
        assertThat(runs(pdf, 1).getLast().end()).as("section 4 moved to page 3").isCloseTo(CONTENT_BOTTOM, within(2));
    }

    @Test
    void nothingIsDrawnBelowTheLastDot() throws IOException {
        byte[] pdf = generator.generate(SampleNegotiations.full());

        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFRenderer renderer = new PDFRenderer(document);
            // Page 2 starts with the last section (attachments).
            assertThat(runs(renderer.renderImageWithDPI(1, DPI))).singleElement().matches(Run::isDot);
            for (int pageIndex = 2; pageIndex < document.getNumberOfPages(); pageIndex++) {
                assertThat(runs(renderer.renderImageWithDPI(pageIndex, DPI)))
                        .as("timeline gutter on page %d", pageIndex + 1).isEmpty();
            }
        }
    }

    @Test
    void singleSectionHasNoLine() throws IOException {
        Negotiation minimal = SampleNegotiations.minimal();

        assertThat(runs(generator.generate(minimal), 0)).singleElement().matches(Run::isDot);
    }

    record Run(int start, int end) {
        boolean isDot() {
            // dot fill (5 mm) is drawn in red, surrounded by its white ring
            return Math.abs(end - start - DOT) <= 2;
        }
    }

    /** Red stretches in the timeline column (below the page header). */
    private static List<Run> runs(byte[] pdf, int pageIndex) throws IOException {
        return runs(render(pdf, pageIndex));
    }

    private static List<Run> runs(BufferedImage page) {
        List<Run> runs = new ArrayList<>();
        int start = -1;
        for (int y = CONTENT_TOP; y <= page.getHeight(); y++) {
            boolean ink = y < page.getHeight() && isRed(page.getRGB(LINE_X, y));
            if (ink && start < 0) {
                start = y;
            } else if (!ink && start >= 0) {
                runs.add(new Run(start, y));
                start = -1;
            }
        }
        return runs;
    }

    private static BufferedImage render(byte[] pdf, int pageIndex) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFRenderer(document).renderImageWithDPI(pageIndex, DPI);
        }
    }

    private static boolean isRed(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return r - g > 60 && r - b > 60;
    }

    private static boolean isWhite(int rgb) {
        return ((rgb >> 16) & 0xFF) > 245 && ((rgb >> 8) & 0xFF) > 245 && (rgb & 0xFF) > 245;
    }

    private static int px(double mm) {
        return (int) Math.round(mm / 25.4 * DPI);
    }
}
