package com.uniwork.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dịch vụ chuyển ngữ HTML sang Tiếng Anh dựa trên 2 file từ điển cấu hình:
 * - classpath:i18n/en_exact.txt   (khớp chính xác 100%)
 * - classpath:i18n/en_phrases.txt (cụm từ ghép, sắp theo độ dài giảm dần)
 */
@Service("englishTranslationService")
@Slf4j
public class EnglishTranslationService {

    private static final Pattern VIETNAMESE_CHARS = Pattern.compile("[\\u00C0-\\u1EF9]");
    private static final Pattern VISIBLE_ATTRS = Pattern.compile(
            "(\\b(?:placeholder|title|aria-label|alt)\\s*=\\s*\")([^\"]*)(\")",
            Pattern.CASE_INSENSITIVE
    );

    private final Map<String, String> exactMap = new LinkedHashMap<>();
    private final List<Map.Entry<String, String>> phraseList = new ArrayList<>();

    @PostConstruct
    void loadDictionaries() {
        loadFile("i18n/en_exact.txt", true);
        loadFile("i18n/en_phrases.txt", false);
        phraseList.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
        log.info("Đã nạp từ điển EN: {} mục khớp chính xác, {} cụm từ ghép.", exactMap.size(), phraseList.size());
    }

    private void loadFile(String classpathLocation, boolean isExact) {
        try {
            ClassPathResource resource = new ClassPathResource(classpathLocation);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    int sep = trimmed.indexOf("|||");
                    if (sep <= 0) {
                        continue;
                    }
                    String vi = trimmed.substring(0, sep).trim();
                    String en = trimmed.substring(sep + 3).trim();
                    if (isExact) {
                        exactMap.put(vi, en);
                    } else {
                        phraseList.add(Map.entry(vi, en));
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Không thể đọc file từ điển {}: {}", classpathLocation, ex.getMessage());
        }
    }

    /**
     * Dịch các text node và thuộc tính hiển thị (placeholder, title, aria-label, alt).
     * Bỏ qua hoàn toàn <script>, <style> và giữ nguyên value/href/action/name của form.
     */
    public String translateHtml(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }

        StringBuilder out = new StringBuilder(html.length() + 512);
        int i = 0;
        int len = html.length();

        while (i < len) {
            int tagStart = html.indexOf('<', i);
            if (tagStart == -1) {
                out.append(translateTextNode(html.substring(i)));
                break;
            }
            if (tagStart > i) {
                out.append(translateTextNode(html.substring(i, tagStart)));
            }
            if (html.startsWith("<!--", tagStart)) {
                int commentEnd = html.indexOf("-->", tagStart + 4);
                if (commentEnd == -1) {
                    out.append(html.substring(tagStart));
                    break;
                }
                out.append(html, tagStart, commentEnd + 3);
                i = commentEnd + 3;
                continue;
            }

            int tagEnd = findTagEnd(html, tagStart);
            if (tagEnd == -1) {
                out.append(html.substring(tagStart));
                break;
            }

            String tag = html.substring(tagStart, tagEnd + 1);
            String lower = tag.toLowerCase(Locale.ROOT);
            if (lower.startsWith("<html") && tag.contains("lang=\"vi\"")) {
                tag = tag.replace("lang=\"vi\"", "lang=\"en\"");
            }

            // Giữ nguyên nội dung trong thẻ <script> và <style>
            if ((lower.startsWith("<script") || lower.startsWith("<style")) && !lower.endsWith("/>")) {
                String closeTag = lower.startsWith("<script") ? "</script>" : "</style>";
                out.append(tag);
                int closeIdx = indexOfIgnoreCase(html, closeTag, tagEnd + 1);
                if (closeIdx == -1) {
                    out.append(html.substring(tagEnd + 1));
                    break;
                }
                out.append(html, tagEnd + 1, closeIdx + closeTag.length());
                i = closeIdx + closeTag.length();
                continue;
            }

            out.append(!tag.startsWith("</") && !tag.startsWith("<!") ? translateVisibleAttrs(tag) : tag);
            i = tagEnd + 1;
        }
        return out.toString();
    }

    public String translatePlainText(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String trimmed = text.trim();
        String exact = exactMap.get(trimmed);
        if (exact != null) {
            return exact;
        }
        if (!needsTranslation(trimmed)) {
            return text;
        }
        String result = trimmed;
        for (Map.Entry<String, String> entry : phraseList) {
            if (result.contains(entry.getKey())) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
        }
        // Chuẩn hóa đơn vị tiền tệ "23.000đ - 28.000 VND" hoặc "499.000đ"
        result = result.replaceAll("(\\d)đ\\s*-\\s*", "$1 - ");
        result = result.replaceAll("(\\d)đ(?![\\p{L}])", "$1 VND");
        return result;
    }

    private String translateTextNode(String raw) {
        int start = 0;
        int end = raw.length();
        while (start < end && Character.isWhitespace(raw.charAt(start))) start++;
        while (end > start && Character.isWhitespace(raw.charAt(end - 1))) end--;
        if (start >= end) {
            return raw;
        }

        String core = raw.substring(start, end);
        String decoded = core.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"");
        if (!needsTranslation(decoded) && !exactMap.containsKey(decoded)) {
            return raw;
        }

        String translated = translatePlainText(decoded);
        if (translated.equals(decoded)) {
            return raw;
        }
        return raw.substring(0, start) + translated.replace("&", "&amp;") + raw.substring(end);
    }

    private String translateVisibleAttrs(String tag) {
        if (!tag.contains("placeholder") && !tag.contains("title") && !tag.contains("aria-label") && !tag.contains("alt")) {
            return tag;
        }
        Matcher m = VISIBLE_ATTRS.matcher(tag);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String decoded = m.group(2).replace("&amp;", "&");
            String encoded = translatePlainText(decoded).replace("&", "&amp;").replace("\"", "&quot;");
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + encoded + m.group(3)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private boolean needsTranslation(String s) {
        return VIETNAMESE_CHARS.matcher(s).find() || s.contains("TP.HCM") || s.contains("Ca ");
    }

    private int findTagEnd(String html, int from) {
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = from + 1; i < html.length(); i++) {
            char c = html.charAt(i);
            if (c == '"' && !inSingle) inDouble = !inDouble;
            else if (c == '\'' && !inDouble) inSingle = !inSingle;
            else if (c == '>' && !inSingle && !inDouble) return i;
        }
        return -1;
    }

    private int indexOfIgnoreCase(String haystack, String needle, int fromIndex) {
        int max = haystack.length() - needle.length();
        for (int i = fromIndex; i <= max; i++) {
            if (haystack.regionMatches(true, i, needle, 0, needle.length())) {
                return i;
            }
        }
        return -1;
    }
}
