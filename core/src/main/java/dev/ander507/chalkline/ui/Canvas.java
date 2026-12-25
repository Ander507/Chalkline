package dev.ander507.chalkline.ui;

/** The few drawing operations the interface needs. Coordinates are GUI pixels, colours ARGB. One adapter per Minecraft generation. */
public interface Canvas {
    void fill(int x0, int y0, int x1, int y1, int argb);

    /** Vertical gradient. */
    void gradient(int x0, int y0, int x1, int y1, int top, int bottom);

    /** Draws plain text; formatting codes were already stripped from anything the user typed. */
    void text(String s, int x, int y, int argb, boolean shadow);

    int textWidth(String s);

    /** Clips to a rectangle, intersected with the current clip. */
    void pushClip(int x0, int y0, int x1, int y1);

    void popClip();

    /** Moves and scales everything drawn until {@link #popTransform}. */
    void pushTransform(float x, float y, float scale);

    void popTransform();

    /** Screen pixels per GUI pixel (Minecraft's current GUI scale). */
    int guiScale();

    /** Everything drawn after this call lies above everything drawn before it, text included. */
    void nextLayer();
}
