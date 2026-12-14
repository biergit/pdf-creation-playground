package org.biergit.protocol;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.biergit.protocol.model.Negotiation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Line breaks and spaces entered by the user must be visible in the PDF exactly as entered. */
class WhitespacePreservationTest {

    private static final String REASON = "Line one\nLine two\n\n\n    Indented line\nX  Y    Z\r\nWindows line";

    private static List<TextPosition> glyphs;

    @BeforeAll
    static void render() throws IOException {
        Negotiation base = SampleNegotiations.minimal();
        Negotiation negotiation = new Negotiation(base.title(), base.date(), base.location(), base.partyA(),
                base.partyB(), REASON, List.of("Duty\n   with indented second line"), null, null);
        byte[] pdf = new ProtocolPdfGenerator().generate(negotiation);
        glyphs = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            new PDFTextStripper() {
                @Override
                protected void processTextPosition(TextPosition text) {
                    glyphs.add(text);
                }
            }.getText(document);
        }
    }

    @Test
    void singleLineBreaksStartANewLine() {
        assertThat(lineHeightBetween("Line one", "Line two")).isGreaterThan(5f);
        assertThat(find("Line one").getXDirAdj()).isCloseTo(find("Line two").getXDirAdj(), within(0.01f));
    }

    @Test
    void emptyLinesAreKept() {
        float lineHeight = lineHeightBetween("Line one", "Line two");
        // two empty lines between "Line two" and "Indented line"
        assertThat(lineHeightBetween("Line two", "Indented")).isCloseTo(3 * lineHeight, within(0.5f));
    }

    @Test
    void leadingAndRepeatedSpacesAreKept() {
        float space = find("Y").getXDirAdj() - find("X").getXDirAdj() - find("X").getWidthDirAdj();
        float fourSpaces = find("Z").getXDirAdj() - find("Y").getXDirAdj() - find("Y").getWidthDirAdj();
        assertThat(fourSpaces).isCloseTo(2 * space, within(0.5f)); // 4 spaces vs 2 spaces
        assertThat(find("Indented").getXDirAdj() - find("Line one").getXDirAdj()).isCloseTo(2 * space, within(0.5f));
    }

    @Test
    void windowsLineBreaksWork() {
        assertThat(lineHeightBetween("X  Y", "Windows")).isCloseTo(lineHeightBetween("Line one", "Line two"), within(0.5f));
    }

    @Test
    void lineBreaksInDutiesAreKept() {
        assertThat(lineHeightBetween("Duty", "with indented")).isGreaterThan(5f);
        assertThat(find("with indented").getXDirAdj()).isGreaterThan(find("Duty").getXDirAdj());
    }

    private static float lineHeightBetween(String first, String second) {
        return find(second).getYDirAdj() - find(first).getYDirAdj();
    }

    /** First glyph of the first occurrence of {@code text} (ignoring spaces, which may not be glyphs). */
    private static TextPosition find(String text) {
        String needle = text.replace(" ", "");
        StringBuilder all = new StringBuilder();
        List<TextPosition> visible = new ArrayList<>();
        for (TextPosition glyph : glyphs) {
            if (!glyph.getUnicode().isBlank()) {
                all.append(glyph.getUnicode());
                visible.add(glyph);
            }
        }
        int index = all.indexOf(needle);
        assertThat(index).as("text '%s' in PDF", text).isNotNegative();
        return visible.get(index);
    }
}
