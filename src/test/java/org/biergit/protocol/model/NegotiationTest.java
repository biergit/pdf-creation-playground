package org.biergit.protocol.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NegotiationTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void reasonIsMandatory(String reason) {
        assertThatThrownBy(() -> new Negotiation("Title", LocalDate.now(), null, new Party("A", null),
                new Party("B", null), reason, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
