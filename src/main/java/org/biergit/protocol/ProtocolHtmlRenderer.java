package org.biergit.protocol;

import org.biergit.protocol.image.AttachmentImageProcessor;
import org.biergit.protocol.image.PreparedImage;
import org.biergit.protocol.model.Negotiation;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders a {@link Negotiation} into well-formed XHTML using Thymeleaf. Only sections with content
 * are rendered; they are numbered consecutively.
 */
public class ProtocolHtmlRenderer {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final TemplateEngine templateEngine;
    private final AttachmentImageProcessor imageProcessor;

    public ProtocolHtmlRenderer() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        // XML mode guarantees well-formed XHTML output as required by OpenHtmlToPDF.
        resolver.setTemplateMode(TemplateMode.XML);
        resolver.setCharacterEncoding("UTF-8");
        templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(resolver);
        imageProcessor = new AttachmentImageProcessor(ProtocolLayout.MAX_IMAGE_WIDTH_MM, ProtocolLayout.MAX_IMAGE_HEIGHT_MM);
    }

    public String render(Negotiation negotiation) {
        Context context = new Context(Locale.ENGLISH);
        context.setVariable("n", negotiation);
        context.setVariable("date", DATE_FORMAT.format(negotiation.date()));
        context.setVariable("author", negotiation.partyA().name() + ", " + negotiation.partyB().name());
        context.setVariable("sections", sections(negotiation));
        return templateEngine.process("protocol", context);
    }

    List<SectionView> sections(Negotiation n) {
        List<SectionView> sections = new ArrayList<>();
        sections.add(SectionView.text("reason", "Reason for negotiation", userText(n.reason())));
        if (!n.dutiesPartyA().isEmpty()) {
            sections.add(SectionView.list("duties-a", "Duties for " + n.partyA().name(), userTexts(n.dutiesPartyA())));
        }
        if (!n.dutiesPartyB().isEmpty()) {
            sections.add(SectionView.list("duties-b", "Duties for " + n.partyB().name(), userTexts(n.dutiesPartyB())));
        }
        if (!n.attachments().isEmpty()) {
            List<AttachmentView> attachments = n.attachments().stream()
                    .map(a -> AttachmentView.of(a.fileName(), userText(a.caption()), imageProcessor.prepare(a.data())))
                    .toList();
            sections.add(SectionView.attachments("attachments", "Attachments", attachments));
        }
        return sections;
    }

    private static List<String> userTexts(List<String> texts) {
        return texts.stream().map(ProtocolHtmlRenderer::userText).toList();
    }

    /**
     * User input is rendered with {@code white-space: pre-wrap}, so line breaks and spaces are kept
     * exactly as entered. Only line endings are normalised (XML parsing would turn CR LF into LF anyway).
     */
    static String userText(String text) {
        return text == null ? null : text.replaceAll("\\R", "\n");
    }

    public enum SectionKind { TEXT, LIST, ATTACHMENTS }

    /** View model for the template (JavaBean getters for Thymeleaf/OGNL). */
    public static final class SectionView {
        private final String id;
        private final String title;
        private final SectionKind kind;
        private final String text;
        private final List<String> items;
        private final List<AttachmentView> attachments;

        private SectionView(String id, String title, SectionKind kind, String text,
                            List<String> items, List<AttachmentView> attachments) {
            this.id = id;
            this.title = title;
            this.kind = kind;
            this.text = text;
            this.items = items;
            this.attachments = attachments;
        }

        static SectionView text(String id, String title, String text) {
            return new SectionView(id, title, SectionKind.TEXT, text, List.of(), List.of());
        }

        static SectionView list(String id, String title, List<String> items) {
            return new SectionView(id, title, SectionKind.LIST, null, items, List.of());
        }

        static SectionView attachments(String id, String title, List<AttachmentView> attachments) {
            return new SectionView(id, title, SectionKind.ATTACHMENTS, null, List.of(), attachments);
        }

        public String getId() { return id; }
        public String getTitle() { return title; }
        public SectionKind getKind() { return kind; }
        public String getText() { return text; }
        public List<String> getItems() { return items; }
        public List<AttachmentView> getAttachments() { return attachments; }
    }

    public static final class AttachmentView {
        private final String fileName;
        private final String caption;
        private final String src;
        private final String style;

        private AttachmentView(String fileName, String caption, String src, String style) {
            this.fileName = fileName;
            this.caption = caption;
            this.src = src;
            this.style = style;
        }

        static AttachmentView of(String fileName, String caption, PreparedImage image) {
            String style = String.format(Locale.ROOT, "width: %.2fmm; height: %.2fmm;", image.widthMm(), image.heightMm());
            return new AttachmentView(fileName, caption == null ? fileName : caption, image.dataUri(), style);
        }

        public String getFileName() { return fileName; }
        public String getCaption() { return caption; }
        public String getSrc() { return src; }
        public String getStyle() { return style; }
    }
}
