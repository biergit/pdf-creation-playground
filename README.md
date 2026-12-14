# Negotiation protocol PDF/A-1b generator

Creates PDF/A-1b protocols of a negotiation between two parties with
[OpenHtmlToPDF](https://github.com/openhtmltopdf/openhtmltopdf) 1.2.6 (PDFBox 3) and Thymeleaf.

```java
byte[] pdf = new ProtocolPdfGenerator().generate(negotiation);
```

- Sections: *Reason for negotiation* (mandatory), *Duties for party A/B* and *Attachments* (rendered only
  when not empty). Headings use document, checklist, and paperclip icons instead of section numbers.
- User input (reason, duties, captions) is rendered with `white-space: pre-wrap`: line breaks, empty
  lines and spaces are kept exactly as entered; long lines still wrap.
- Template: `src/main/resources/templates/protocol.html`. The red timeline is the left border of the
  sections; its black dots are centred on the headings and have a 1 mm white halo. The line starts
  below the first dot and ends above the last. At a page break it reaches the printable bottom.
  If the next page opens with a section heading, its dot has no red above it; within a continuing
  section, the line resumes at the printable top.
- Attachments (GIF/PNG/JPEG, detected by content) are flattened onto white (PDF/A-1 forbids
  transparency), converted to 8 bit sRGB, fitted into one page (never upscaled, downsampled to 300 dpi)
  and never split across pages. The attachments section does not force a new page; the section title
  is kept together with the first image, every image with the first lines of its caption.
- Font: Noto Sans (SIL OFL, see `src/main/resources/fonts/LICENSE`), sRGB output intent from the JDK.

## Checking that everything works

```shell
mvn test                    # automated checks (see below)
mvn test-compile exec:java  # sample PDFs in target/samples for a visual check
```

| Test | Verifies |
|------|----------|
| `ProtocolPdfGeneratorTest` | veraPDF PDF/A-1b validation, optional sections omitted, first attachment shares the preceding section's page when it fits, every image drawn exactly once inside the page content area (not split), no soft masks, 8 bit, aspect ratio |
| `TimelineTest` | pixel checks of the red line: nothing above the first dot, line between dots, to the page bottom across page breaks, nothing below the last dot through the final page |
| `WhitespacePreservationTest` | line breaks, empty lines, leading/repeated spaces and CR LF are kept (checked via glyph positions) |
| `AttachmentImageProcessorTest` | transparency flattening, first GIF frame, scaling/downsampling, unsupported formats |
| `NegotiationTest` | reason is mandatory |

For a manual check open the sample PDFs and validate them with the [veraPDF GUI/CLI](https://verapdf.org/software/)
(profile *PDF/A-1B*), e.g. `verapdf --flavour 1b target/samples/*.pdf`.
