package com.smartpark.domain.notification.email;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class EmailTemplateRenderer {
    public String html(String template, Map<String, String> values) {
        return render("templates/mail/" + template + ".html", values, true);
    }

    public String text(String template, Map<String, String> values) {
        return render("templates/mail/" + template + ".txt", values, false);
    }

    private String render(String path, Map<String, String> values, boolean html) {
        try (var input = new ClassPathResource(path).getInputStream()) {
            String result = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            for (var entry : values.entrySet()) {
                String value = entry.getValue() == null ? "" : entry.getValue();
                if (html && !entry.getKey().endsWith("Html")) value = HtmlUtils.htmlEscape(value);
                result = result.replace("{{" + entry.getKey() + "}}", value);
            }
            if (result.matches("(?s).*\\{\\{[A-Za-z0-9]+}}.*")) {
                throw new IllegalStateException("Mail template contains unresolved placeholders");
            }
            return result;
        } catch (EmailDeliveryException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new EmailDeliveryException("EMAIL_TEMPLATE_ERROR", false, "Email template could not be rendered", exception);
        }
    }
}
