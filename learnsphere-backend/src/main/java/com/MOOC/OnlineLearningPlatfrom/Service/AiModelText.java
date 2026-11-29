package com.MOOC.OnlineLearningPlatfrom.Service;

import java.util.regex.Pattern;

/** W8-01/W8-02: text hygiene around external model calls. */
public final class AiModelText {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{7,}\\d");

    private AiModelText() {}

    /** Strips contact details before text is sent to the model. */
    public static String redact(String text) {
        String out = EMAIL.matcher(text).replaceAll("[email]");
        return PHONE.matcher(out).replaceAll("[phone]");
    }

    /** Removes a surrounding Markdown code fence (```json ... ```) from model output. */
    public static String stripCodeFences(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            cleaned = firstNewline < 0 ? "" : cleaned.substring(firstNewline + 1);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        return cleaned.trim();
    }
}
