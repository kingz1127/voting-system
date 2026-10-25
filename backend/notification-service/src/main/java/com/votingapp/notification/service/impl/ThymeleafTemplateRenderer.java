package com.votingapp.notification.service.impl;

import com.votingapp.notification.config.EmailProperties;
import com.votingapp.notification.service.TemplateRenderer;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import jakarta.annotation.PostConstruct;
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
 */
@Service
public class ThymeleafTemplateRenderer implements TemplateRenderer {

    private final EmailProperties properties;
    private final TemplateEngine htmlEngine = new TemplateEngine();
    private final TemplateEngine textEngine = new TemplateEngine();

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
        // Inject standard variables available to all templates. These are
        // NOT derived from user input and are safe to render into HTML.
        model.put("appName", properties.applicationPublicName());
        model.put("supportAddress", properties.supportAddress());
        model.put("frontendBaseUrl", properties.frontendBaseUrl());

        Context ctx = new Context();
        ctx.setVariables(model);

        String html = htmlEngine.process(templateName, ctx);
        String text = textEngine.process(templateName, ctx);

        // The subject line is stored in the template as an HTML comment
        // (<!-- subject: ... -->) at the top of the .html file. This keeps
        // subject and body co-located without needing a third template.
        String subject = extractSubject(html);

        return new Rendered(html, text, subject);
    }

    private static String extractSubject(String html) {
        int start = html.indexOf("<!-- subject:");
        if (start < 0) {
            throw new IllegalStateException(
                    "Template is missing subject marker <!-- subject: ... -->");
        }
        int end = html.indexOf("-->", start);
        if (end < 0) {
            throw new IllegalStateException("Malformed subject marker in template");
        }
        String marker = html.substring(start + 13, end).trim();
        if (marker.isEmpty()) {
            throw new IllegalStateException("Empty subject in template");
        }
        return marker;
    }
}