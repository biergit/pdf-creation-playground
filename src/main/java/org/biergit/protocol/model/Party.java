package org.biergit.protocol.model;

import java.util.Objects;

public record Party(String name, String representative) {

    public Party {
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Party name must not be blank");
        }
    }
}
