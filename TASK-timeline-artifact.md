# Fix the stray red timeline segment in `protocol-full.pdf`

Reproduce with `mvn test-compile exec:java` and inspect `target/samples/protocol-full.pdf`. In the existing five-page sample, a 150 dpi render shows stray red in the timeline gutter on **page 5**, around pixel rows 926–959 at x ≈ 142 (24 mm from the left). The final section dot is on page 2. The line down to the printable bottom on page 1 is intentional: it leads to the dot on page 2. Leave the unrelated red page-header rule alone.

Start in `src/main/resources/templates/protocol.html`. The section's red left border carries across page breaks; white borders on the last section's title and `.section-content.mask` hide it from the final dot onward. Check whether the last attachment caption's bottom margin extends beyond the mask. Verify the cause in the rendered output before changing the layout.

Extend `src/test/java/org/biergit/protocol/TimelineTest.java`: `nothingIsDrawnBelowTheLastDot` currently stops at page 3. Check every page after the last dot, including the final page, for red in the timeline gutter. Confirm the regression fails before the fix and passes after it.

Keep the existing behavior: no red above the first dot; the line connects dots and reaches the printable bottom when the next dot is on a later page; nothing in the timeline gutter after the last dot. Preserve attachment pagination (including tall, narrow images with long captions), user-entered whitespace, and PDF/A-1b conformance. Run `mvn test`, regenerate the sample, and inspect its final page.
