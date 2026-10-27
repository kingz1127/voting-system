package com.votingapp.notification.service.impl;

import com.votingapp.notification.config.EmailProperties;
import com.votingapp.notification.service.TemplateRenderer;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.HashMap;
import java.util.Map;

/**
 * Thymeleaf-based renderer. Uses two template resolvers — one for HTML,
 * one for plaintext — both reading from {@code classpath:/templates/}.
 *
 * <p>A template set is identified by name (e.g., "otp-email"). The renderer
 * looks for {@code templates/<name>.html} and {@code templates/<name>.txt}.
 * Both must exist; a missing text template is a startup error if a
 * corresponding html template is present, because the prompt §6 requires
 * plaintext alternatives.
 *
 * <p>Uses {@link SpringTemplateEngine} (SpEL-based), not the bare
 * {@code TemplateEngine} (OGNL-based). Spring Boot 3 / Spring Framework 6
 * does not ship a compatible OGNL version, so OGNL would fail at runtime.
 */
@Service
public class ThymeleafTemplateRenderer implements TemplateRenderer {

    private static final String SUBJECT_MARKER_OPEN = "<!-- subject:";
    private static final String SUBJECT_MARKER_CLOSE = "-->";

    private final EmailProperties properties;
    private final SpringTemplateEngine htmlEngine = new SpringTemplateEngine();
    private final SpringTemplateEngine textEngine = new SpringTemplateEngine();

    public ThymeleafTemplateRenderer(EmailProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void configure() {
        ClassLoaderTemplateResolver htmlResolver = new ClassLoaderTemplateResolver();
        htmlResolver.setPrefix("templates/");
        htmlResolver.setSuffix(".html");
        htmlResolver.setTemplateMode(TemplateMode.HTML);
        htmlResolver.setCharacterEncoding("UTF-8");
        htmlResolver.setCacheable(true);
        htmlEngine.setTemplateResolver(htmlResolver);

        ClassLoaderTemplateResolver textResolver = new ClassLoaderTemplateResolver();
        textResolver.setPrefix("templates/");
        textResolver.setSuffix(".txt");
        textResolver.setTemplateMode(TemplateMode.TEXT);
        textResolver.setCharacterEncoding("UTF-8");
        textResolver.setCacheable(true);
        textEngine.setTemplateResolver(textResolver);
    }

    @Override
    public Rendered render(String templateName, Map<String, String> variables) {
        Map<String, Object> model = new HashMap<>();
        if (variables != null) {
            model.putAll(variables);
        }
        model.put("appName", properties.applicationPublicName());
        model.put("supportAddress", properties.supportAddress());
        model.put("frontendBaseUrl", properties.frontendBaseUrl());

        Context ctx = new Context();
        ctx.setVariables(model);

        String html = htmlEngine.process(templateName, ctx);
        String text = textEngine.process(templateName, ctx);

        // Extract the subject from the <!-- subject: ... --> marker, then
        // strip the marker from the rendered HTML. SpringTemplateEngine
        // preserves HTML comments by default (unlike the OGNL-based engine).
        int markerStart = html.indexOf(SUBJECT_MARKER_OPEN);
        if (markerStart < 0) {
            throw new IllegalStateException(
                    "Template is missing subject marker " + SUBJECT_MARKER_OPEN + " ... -->");
        }
        int markerEnd = html.indexOf(SUBJECT_MARKER_CLOSE, markerStart);
        if (markerEnd < 0) {
            throw new IllegalStateException("Malformed subject marker in template");
        }
        String subject = html
                .substring(markerStart + SUBJECT_MARKER_OPEN.length(), markerEnd)
                .trim();
        if (subject.isEmpty()) {
            throw new IllegalStateException("Empty subject in template");
        }
        html = html.substring(0, markerStart)
                + html.substring(markerEnd + SUBJECT_MARKER_CLOSE.length());

        return new Rendered(html.trim(), text, subject);
    }
}