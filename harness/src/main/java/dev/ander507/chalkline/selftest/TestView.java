package dev.ander507.chalkline.selftest;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.ui.Canvas;
import dev.ander507.chalkline.ui.Key;
import dev.ander507.chalkline.ui.View;
import java.util.ArrayList;
import java.util.List;

/** Exercises every canvas operation and records the events it receives. */
final class TestView implements View {
    final List<String> events = new ArrayList<>();
    private String typed = "";

    @Override
    public String title() {
        return "Chalkline test view";
    }

    @Override
    public void resize(Canvas measure, int width, int height) {
        events.add("resize");
    }

    @Override
    public void render(Canvas c, int mouseX, int mouseY) {
        c.fill(10, 10, 230, 150, 0xE0101113);
        c.text("Plain \u00a74text <b> " + typed, 16, 16, 0xFFF8FAFC, true);
        c.gradient(16, 30, 116, 60, 0xFF22C55E, 0x0022C55E);
        c.pushClip(16, 66, 76, 90);
        c.fill(0, 0, 400, 300, 0xFF3B82F6);
        c.text("clipped clipped clipped", 18, 70, 0xFFFFFFFF, false);
        c.popClip();
        c.pushTransform(100, 66, 4f / 3f);
        c.pushClip(0, 0, 60, 18);
        c.fill(0, 0, 200, 100, 0xFFEF4444);
        c.text("scaled 4/3 clip", 2, 4, 0xFFFFFFFF, false);
        c.popClip();
        c.popTransform();
        c.nextLayer();
        c.fill(16, 100, 116, 120, 0xFFF59E0B);
        c.text("top layer, scale " + c.guiScale() + ", w " + c.textWidth("width"), 18, 106, 0xFF000000, false);
    }

    @Override
    public boolean mouseDown(double x, double y, int button) {
        events.add("down " + button);
        return true;
    }

    @Override
    public void mouseUp(double x, double y, int button) {
        events.add("up " + button);
    }

    @Override
    public void mouseDrag(double x, double y, int button) { }

    @Override
    public void scroll(double x, double y, double amount) {
        events.add("scroll");
    }

    @Override
    public boolean keyDown(Key key, boolean shift, boolean ctrl, boolean alt) {
        events.add("key " + key + (ctrl ? " ctrl" : ""));
        return key != Key.ESCAPE;
    }

    @Override
    public void actionReleased(Action action) {
        events.add("released " + action);
    }

    @Override
    public void charTyped(int codePoint) {
        typed += Character.toString(codePoint);
    }

    @Override
    public void closed() {
        events.add("closed");
    }
}
