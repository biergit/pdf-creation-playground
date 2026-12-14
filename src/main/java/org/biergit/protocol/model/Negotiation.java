package org.biergit.protocol.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Protocol of a negotiation between two parties. Only {@code reason} is mandatory; empty duty lists
 * and an empty attachment list cause the corresponding section to be omitted.
 */
public record Negotiation(
        String title,
        LocalDate date,
        String location,
        Party partyA,
        Party partyB,
        String reason,
        List<String> dutiesPartyA,
        List<String> dutiesPartyB,
        List<Attachment> attachments) {

    public Negotiation {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(partyA, "partyA");
        Objects.requireNonNull(partyB, "partyB");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("The reason for the negotiation is mandatory");
        }
        dutiesPartyA = dutiesPartyA == null ? List.of() : List.copyOf(dutiesPartyA);
        dutiesPartyB = dutiesPartyB == null ? List.of() : List.copyOf(dutiesPartyB);
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }
}
