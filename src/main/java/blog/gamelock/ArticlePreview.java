package blog.gamelock;

import java.util.StringJoiner;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

/**
 * 生成毛玻璃下的排版轮廓。只输出块类型和粗略宽度，不传出正文、属性和媒体链接。
 * 例如 h8,p32,m0 分别代表标题、段落和媒体占位，前端用无关文字填充。
 */
final class ArticlePreview {
    private static final int MAX_HTML_LENGTH = 16_384;
    private static final int MAX_BLOCKS = 24;
    private static final int WIDTH_STEP = 8;
    private static final int MAX_WIDTH = 360;
    private static final String BLOCKS = "h1,h2,h3,h4,h5,h6,p,li,blockquote,pre,img,video,table";
    private static final String CONTAINERS = "li,blockquote,pre,table";

    private ArticlePreview() {
    }

    static String layout(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }

        // 只解析开头的有限片段，避免长文拖慢未解锁页面。
        String fragment = html.substring(0, Math.min(html.length(), MAX_HTML_LENGTH));
        var body = Jsoup.parseBodyFragment(fragment).body();
        body.select("script,style,noscript,template,svg").remove();

        var blocks = new StringJoiner(",");
        int count = 0;
        for (Element block : body.select(BLOCKS)) {
            if (count++ >= MAX_BLOCKS) {
                break;
            }
            // 引用、列表项等容器已经包含子段落的文字，不能重复计入。
            if (block.parent() != null && block.parent().closest(CONTAINERS) != null) {
                continue;
            }
            String kind = blockType(block);
            if ("m".equals(kind)) {
                blocks.add("m0");
                continue;
            }
            int width = roundedWidth(block.text());
            if (width > 0) {
                blocks.add(kind + width);
            }
        }
        return blocks.toString();
    }

    private static String blockType(Element block) {
        return switch (block.normalName()) {
            case "h1", "h2", "h3", "h4", "h5", "h6" -> "h";
            case "img", "video" -> "m";
            case "li" -> "l";
            case "blockquote" -> "q";
            case "pre", "table" -> "c";
            default -> "p";
        };
    }

    private static int roundedWidth(String text) {
        // ASCII 近似占半个汉字，按每 8 个汉字一档向上取整。
        int halfWidths = text.codePoints().map(codePoint -> codePoint < 128 ? 1 : 2).sum();
        int buckets = Math.ceilDiv(halfWidths, WIDTH_STEP * 2);
        return Math.min(MAX_WIDTH, buckets * WIDTH_STEP);
    }
}
