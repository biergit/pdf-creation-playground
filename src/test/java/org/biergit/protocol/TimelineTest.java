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
 * Checks the rendered timeline by scanning for black dots and red line segments at the centre
 * of the gutter (page margin 20 mm + 4 mm).
 */
class TimelineTest {

    private static final float DPI = 300;
    private static final int LINE_X = px(20 + 4);
    private static final int CONTENT_TOP = px(30);
    // On the first page of the fixtures the metadata occupies the gutter above the timeline.
    private static final int FIRST_PAGE_SCAN_TOP = px(70);
    private static final int CONTENT_BOTTOM = px(297 - 22);
    private static final int DOT = px(3);

    private final ProtocolPdfGenerator generator = new ProtocolPdfGenerator();

    @Test
    void nothingIsDrawnAboveTheFirstDot() throws IOException {
        byte[] pdf = generator.generate(SampleNegotiations.full());
        Run firstDot = runs(pdf, 0).getFirst();
        BufferedImage page = render(pdf, 0);

        assertThat(firstDot.isDot()).isTrue();
        // The gutter above the first dot is white (excluding the anti-aliased dot edge).
        for (int y = firstDot.start() - px(3); y < firstDot.start() - px(0.5); y++) {
            assertThat(isWhite(page.getRGB(LINE_X, y))).as("white ring/background above the first dot at y=%d", y).isTrue();
        }
    }

    @Test
    void lineConnectsTheDotsAndContinuesToThePageBottomWhenTheNextTitleIsOnTheNextPage() throws IOException {
        // Page 1 contains sections 1-3, the title of section 4 is moved to page 2.
        List<Run> runs = runs(generator.generate(SampleNegotiations.full()), 0);

        assertThat(runs).extracting(Run::ink)
                .containsExactly(Ink.BLACK, Ink.RED, Ink.BLACK, Ink.RED, Ink.BLACK, Ink.RED);
        assertThat(runs).filteredOn(run -> run.ink() == Ink.BLACK).allMatch(Run::isDot);
        for (int i = 1; i < runs.size(); i++) {
            assertThat(runs.get(i).start() - runs.get(i - 1).end()).as("halo before timeline run %d", i)
                    .isCloseTo(px(1), within(2));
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
            BufferedImage lastDotPage = renderer.renderImageWithDPI(1, DPI);
            assertThat(runs(lastDotPage, 1)).singleElement().matches(Run::isDot);
            // Look for faint red both at the page clip edge and where the masks meet.
            List<Integer> redRows = new ArrayList<>();
            for (int y = CONTENT_TOP - px(0.5); y < CONTENT_TOP + px(8); y++) {
                for (int x = LINE_X - px(0.5); x <= LINE_X + px(0.5); x++) {
                    int rgb = lastDotPage.getRGB(x, y);
                    int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                    if (r - g > 4 && r - b > 4) {
                        redRows.add(y);
                        break;
                    }
                }
            }
            assertThat(redRows).as("red pixels around the page-leading last dot").isEmpty();
            for (int pageIndex = 2; pageIndex < document.getNumberOfPages(); pageIndex++) {
                assertThat(runs(renderer.renderImageWithDPI(pageIndex, DPI), pageIndex))
                        .as("timeline gutter on page %d", pageIndex + 1).isEmpty();
            }
        }
    }

    @Test
    void lineReachesTheLastDotHaloOnTheSamePage() throws IOException {
        List<Run> runs = runs(generator.generate(SampleNegotiations.withoutAttachments()), 0);

        assertThat(runs).extracting(Run::ink).containsExactly(Ink.BLACK, Ink.RED, Ink.BLACK);
        assertThat(runs.getLast().start() - runs.get(1).end()).isCloseTo(px(1), within(2));
    }

    @Test
    void singleSectionHasNoLine() throws IOException {
        Negotiation minimal = SampleNegotiations.minimal();

        assertThat(runs(generator.generate(minimal), 0)).singleElement().matches(Run::isDot);
    }

    @Test
    void sectionIconsAreDrawnBesideTheDots() throws IOException {
        try (PDDocument document = Loader.loadPDF(generator.generate(SampleNegotiations.full()))) {
            PDFRenderer renderer = new PDFRenderer(document);
            for (int pageIndex = 0; pageIndex < 2; pageIndex++) {
                BufferedImage page = renderer.renderImageWithDPI(pageIndex, DPI);
                List<Run> dots = runs(page, pageIndex).stream().filter(Run::isDot).toList();
                assertThat(dots).hasSize(pageIndex == 0 ? 3 : 1);
                for (Run dot : dots) {
                    int centre = (dot.start() + dot.end()) / 2;
                    List<Integer> inkRows = new ArrayList<>();
                    for (int y = centre - px(3.5); y < centre + px(3.5); y++) {
                        for (int x = px(33.6); x < px(38.1); x++) {
                            if (inkAt(page.getRGB(x, y)) == Ink.BLACK) {
                                inkRows.add(y);
                                break;
                            }
                        }
                    }
                    assertThat(inkRows).as("icon beside dot at y=%d on page %d", centre, pageIndex + 1)
                            .isNotEmpty();
                    assertThat((inkRows.getFirst() + inkRows.getLast()) / 2).isCloseTo(centre, within(px(0.5)));
                }
            }
        }
    }

    enum Ink { NONE, RED, BLACK }

    record Run(int start, int end, Ink ink) {
        boolean isDot() {
            return ink == Ink.BLACK && Math.abs(end - start - DOT) <= 2;
        }
    }

    /** Red and black stretches in the timeline column (below the page header). */
    private static List<Run> runs(byte[] pdf, int pageIndex) throws IOException {
        return runs(render(pdf, pageIndex), pageIndex);
    }

    private static List<Run> runs(BufferedImage page, int pageIndex) {
        List<Run> runs = new ArrayList<>();
        int start = pageIndex == 0 ? FIRST_PAGE_SCAN_TOP : CONTENT_TOP;
        Ink previous = Ink.NONE;
        for (int y = start; y <= page.getHeight(); y++) {
            Ink ink = y < page.getHeight() ? inkAt(page.getRGB(LINE_X, y)) : Ink.NONE;
            if (ink != previous) {
                if (previous != Ink.NONE) {
                    runs.add(new Run(start, y, previous));
                }
                start = y;
                previous = ink;
            }
        }
        return runs;
    }

    private static BufferedImage render(byte[] pdf, int pageIndex) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFRenderer(document).renderImageWithDPI(pageIndex, DPI);
        }
    }

    private static Ink inkAt(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        if (r - g > 60 && r - b > 60) {
            return Ink.RED;
        }
        return r < 80 && g < 80 && b < 80 ? Ink.BLACK : Ink.NONE;
    }

    private static boolean isWhite(int rgb) {
        return ((rgb >> 16) & 0xFF) > 245 && ((rgb >> 8) & 0xFF) > 245 && (rgb & 0xFF) > 245;
    }

    private static int px(double mm) {
        return (int) Math.round(mm / 25.4 * DPI);
    }
}
