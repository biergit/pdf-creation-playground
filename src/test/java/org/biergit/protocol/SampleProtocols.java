package org.biergit.protocol;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes sample protocols to {@code target/samples}: {@code mvn test-compile exec:java}. */
public final class SampleProtocols {

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "target/samples");
        Files.createDirectories(dir);
        ProtocolPdfGenerator generator = new ProtocolPdfGenerator();
        Files.write(dir.resolve("protocol-full.pdf"), generator.generate(SampleNegotiations.full()));
        Files.write(dir.resolve("protocol-minimal.pdf"), generator.generate(SampleNegotiations.minimal()));
        Files.write(dir.resolve("protocol-no-attachments.pdf"), generator.generate(SampleNegotiations.withoutAttachments()));
        Files.write(dir.resolve("protocol-long-duties.pdf"), generator.generate(SampleNegotiations.longDuties()));
        System.out.println("Sample protocols written to " + dir.toAbsolutePath());
    }
}
