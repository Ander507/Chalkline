package dev.ander507.chalkline.model;

/** Cleans up user and imported text. Text is only ever drawn as plain characters, never parsed as chat components. */
public final class Text {
    public static final int NAME = 48;
    public static final int LABEL = 64;
    public static final int LINE = 256;
    public static final int BODY = 8192;

    private Text() { }

    public static String line(String s, int max) {
        return clean(s, max, false);
    }

    public static String body(String s, int max) {
        return clean(s, max, true);
    }

    private static String clean(String s, int max, boolean newlines) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder out = new StringBuilder(Math.min(s.length(), max));
        int count = 0;
        for (int i = 0; i < s.length() && count < max; ) {
            int c = s.codePointAt(i);
            i += Character.charCount(c);
            if (c == '\n' && newlines) {
                out.append('\n');
                count++;
                continue;
            }
            int type = Character.getType(c);
            // Drops control characters, Minecraft's formatting prefix, and invisible or direction-changing characters
            if (c == 0xA7 || type == Character.CONTROL || type == Character.FORMAT || type == Character.SURROGATE
                    || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR
                    || type == Character.UNASSIGNED || type == Character.PRIVATE_USE) {
                continue;
            }
            out.appendCodePoint(c);
            count++;
        }
        return out.toString();
    }
}
