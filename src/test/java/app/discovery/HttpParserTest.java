package app.discovery;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class HttpParserTest {
    @Test
    public void testTitleParsing() {
        String html = "<html><head><title>Synology DSM</title></head><body></body></html>";
        String title = app.util.HttpUtil.parseTitle(html);
        assertEquals("Synology DSM", title);
    }
    @Test
    public void testRejectGenericTitles() {
        assertTrue(app.util.HttpUtil.isGenericTitle("Index of /"));
        assertTrue(app.util.HttpUtil.isGenericTitle("Welcome"));
        assertFalse(app.util.HttpUtil.isGenericTitle("TP-Link Archer C7"));
    }
}
