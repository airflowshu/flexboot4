package com.yunlbd.flexboot4.service.cms.impl;

import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.service.cms.CmsContentSanitizer;
import com.yunlbd.flexboot4.util.LogDesensitizationUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CmsContentSanitizerImpl implements CmsContentSanitizer {

    private static final String DUMMY_BASE_URI = "https://cms.flexboot4.local/";

    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)1\\d{10}(?!\\d)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("(?<![0-9A-Za-z])[1-9]\\d{5}(?:19|20)\\d{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\\d|3[01])\\d{3}[0-9Xx](?![0-9A-Za-z])");

    private static final Safelist CMS_HTML_SAFELIST = Safelist.relaxed()
            .preserveRelativeLinks(true)
            .addTags("section", "article", "aside", "header", "footer", "figure", "figcaption",
                    "u", "s", "del", "mark", "hr", "pre", "code", "span", "div", "br",
                    "table", "thead", "tbody", "tfoot", "tr", "th", "td", "caption")
            .addAttributes(":all", "class", "style")
            .addAttributes("a", "href", "title", "target", "rel")
            .addAttributes("img", "src", "alt", "title", "width", "height", "data-cms-file-id")
            .addAttributes("code", "class")
            .addAttributes("td", "colspan", "rowspan")
            .addAttributes("th", "colspan", "rowspan")
            .addProtocols("a", "href", "http", "https", "mailto", "tel", "#")
            .addProtocols("img", "src", "http", "https", "data");

    @Override
    public void sanitizeForPersistence(CmsArticle article) {
        if (article == null) {
            return;
        }
        if (article.getTitle() != null) {
            article.setTitle(desensitizeText(Jsoup.clean(article.getTitle(), Safelist.none())));
        }
        if (article.getSummary() != null) {
            article.setSummary(desensitizeText(Jsoup.clean(article.getSummary(), Safelist.none())));
        }
        if (article.getAuthor() != null) {
            article.setAuthor(desensitizeText(Jsoup.clean(article.getAuthor(), Safelist.none())));
        }
        if (article.getContent() != null) {
            article.setContent(sanitizeAndDesensitizeHtml(article.getContent()));
        }
    }

    private String sanitizeAndDesensitizeHtml(String html) {
        // 传入固定 baseUri 并开启 preserveRelativeLinks(true)，确保 /api/public/cms/media/... 和 /public-files/... 等相对路径不被 Jsoup 剥离
        Document.OutputSettings outputSettings = new Document.OutputSettings().prettyPrint(false);
        String cleanHtml = Jsoup.clean(html, DUMMY_BASE_URI, CMS_HTML_SAFELIST, outputSettings);
        Document document = Jsoup.parseBodyFragment(cleanHtml, DUMMY_BASE_URI);
        document.outputSettings().prettyPrint(false);
        for (Element element : document.getAllElements()) {
            if (isInsideCodeBlock(element)) {
                continue;
            }
            for (TextNode textNode : element.textNodes()) {
                textNode.text(desensitizeText(textNode.text()));
            }
        }
        return document.body().html();
    }

    private static boolean isInsideCodeBlock(Element element) {
        Element current = element;
        while (current != null) {
            String tag = current.normalName();
            if ("pre".equals(tag) || "code".equals(tag)) {
                return true;
            }
            current = current.parent();
        }
        return false;
    }

    private String desensitizeText(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String result = replaceWithMask(text, PHONE_PATTERN, LogDesensitizationUtils::maskPhone);
        result = replaceWithMask(result, EMAIL_PATTERN, LogDesensitizationUtils::maskEmail);
        result = replaceWithMask(result, ID_CARD_PATTERN, LogDesensitizationUtils::maskIdCard);
        return result;
    }

    private String replaceWithMask(String source, Pattern pattern, Masker masker) {
        Matcher matcher = pattern.matcher(source);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String match = matcher.group();
            String masked = masker.mask(match);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(masked));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    @FunctionalInterface
    private interface Masker {
        String mask(String raw);
    }
}
