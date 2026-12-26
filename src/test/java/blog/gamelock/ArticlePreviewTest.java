package blog.gamelock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ArticlePreviewTest {
    @Test
    void preservesOnlyBlockKindsAndApproximateWidths() {
        String html = "<h2>Secret</h2><p><a href='/private'>Hidden</a></p>"
            + "<p><img src='/private.png' alt='secret'></p>"
            + "<blockquote><p>quotation</p></blockquote><pre>123</pre>"
            + "<script>private()</script>";
        assertEquals("h8,p8,m0,q8,c8", ArticlePreview.layout(html));
        assertEquals("", ArticlePreview.layout(null));
        assertEquals(24, ArticlePreview.layout("<p>sample</p>".repeat(100)).split(",").length);
    }
}
