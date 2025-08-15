package app.util;

public class HttpUtil {
    public static String parseTitle(String html) {
        if (html == null) return null;
        int i = html.indexOf("<title>");
        int j = html.indexOf("</title>");
        if (i >= 0 && j > i) {
            return html.substring(i+7, j).trim();
        }
        return null;
    }
    public static boolean isGenericTitle(String title) {
        if (title == null) return true;
        String t = title.toLowerCase();
        return t.startsWith("index of") || t.startsWith("welcome") || t.equals("home") || t.equals("login") || t.equals("untitled");
    }
}
