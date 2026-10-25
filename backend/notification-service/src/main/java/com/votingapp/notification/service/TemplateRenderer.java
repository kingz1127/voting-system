package com.votingapp.notification.service;

import java.util.Map;

/**
 * Renders notification templates (HTML and plaintext) to strings.
 *
 * <p>The templates live in {@code src/main/resources/templates/}. For each
 * {@code <name>.html} template there is a corresponding
 * {@code <name>.txt} plaintext alternative. Both are rendered from the same
 * {@code Map<String, String>} of variables.
 *
 * <p>Rendering never logs the variables (they may contain OTPs). It never
 * writes to disk. It returns the rendered string to the caller, who passes
 * it directly to the EmailProvider.
 */
public interface TemplateRenderer {

    Rendered render(String templateName, Map<String, String> variables);

    record Rendered(String html, String text, String subject) {
        public Rendered {
            if (html == null) throw new IllegalArgumentException("html is required");
            if (text == null) throw new IllegalArgumentException("text is required");
            if (subject == null) throw new IllegalArgumentException("subject is required");
        }
    }
}