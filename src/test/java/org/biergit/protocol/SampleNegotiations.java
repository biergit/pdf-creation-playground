package org.biergit.protocol;

import org.biergit.protocol.model.Attachment;
import org.biergit.protocol.model.Negotiation;
import org.biergit.protocol.model.Party;

import java.time.LocalDate;
import java.util.List;

public final class SampleNegotiations {

    private SampleNegotiations() {
    }

    static final String REASON = """
            The parties met to settle the open questions regarding the delivery of 2,500 control units \
            ordered in March. Party B reported repeated delays and quality issues of the first two \
            batches, while Party A pointed out late changes to the technical specification.

            Open issues:
              - delays of batch 1 and 2
              - quality of the housings
                  (see test report QR-2026-11)


            Both parties expressed their interest in continuing the cooperation & agreed to define \
            clear duties for the next quarter. The following points were agreed upon <unanimously>.""";

    public static Negotiation full() {
        return new Negotiation("Negotiation protocol – Delivery of control units",
                LocalDate.of(2026, 12, 14), "Munich, meeting room 3",
                new Party("ACME Components GmbH", "Jane Doe"),
                new Party("Globex Industries AG", "John Roe"),
                REASON,
                List.of("Deliver the remaining 1,800 units in three batches until 31 March 2027.",
                        "Provide a quality report for every batch, including:\n  a) test protocols\n  b) photos of defective units",
                        "Replace defective units of the first two batches free of charge within four weeks.",
                        "Name a technical contact person who is available during business hours."),
                List.of("Freeze the technical specification; further changes require a written change request.",
                        "Pay the outstanding invoices within 14 days after delivery of each batch.",
                        "Inspect delivered batches within ten working days and report defects in writing."),
                List.of(new Attachment("site-overview.jpg", "Site overview", TestImages.largeLandscapeJpeg()),
                        new Attachment("diagram.png", "Diagram with transparency", TestImages.transparentPng()),
                        new Attachment("status.gif", "Animated status indicator", TestImages.smallAnimatedGif()),
                        new Attachment("rack.jpg", "Rack front view (very tall)", TestImages.tallPortraitJpeg()),
                        new Attachment("batch-report.png", "Batch report", TestImages.mediumPng())));
    }

    public static Negotiation minimal() {
        return new Negotiation("Negotiation protocol – Kick-off", LocalDate.of(2026, 12, 1), null,
                new Party("ACME Components GmbH", null), new Party("Globex Industries AG", null),
                "Kick-off meeting to agree on the agenda of the upcoming negotiations.", null, null, null);
    }

    /** Duties spanning several pages to show that the timeline continues across page breaks. */
    public static Negotiation longDuties() {
        Negotiation full = full();
        List<String> duties = java.util.stream.IntStream.rangeClosed(1, 45)
                .mapToObj(i -> "Duty number " + i + ": deliver the agreed documentation and confirm completion in writing.")
                .toList();
        return new Negotiation(full.title(), full.date(), full.location(), full.partyA(), full.partyB(),
                full.reason(), duties, full.dutiesPartyB(), List.of(full.attachments().get(4)));
    }

    public static Negotiation withoutAttachments() {
        Negotiation full = full();
        return new Negotiation(full.title(), full.date(), full.location(), full.partyA(), full.partyB(),
                full.reason(), full.dutiesPartyA(), List.of(), List.of());
    }
}
