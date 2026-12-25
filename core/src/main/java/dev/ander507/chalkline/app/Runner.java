package dev.ander507.chalkline.app;

import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.geom.MarkerMesher.Emphasis;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.Sequence;
import java.util.UUID;

/** Steps through an action sequence. It only ever moves when the player presses a key or button. */
public final class Runner {
    private UUID sequence;
    private int step;
    private boolean paused;
    private boolean hudHidden;

    public void start(Workspace ws, Sequence s) {
        stop(ws);
        if (s.steps().isEmpty()) return;
        sequence = s.id();
        step = 0;
        paused = false;
        hudHidden = false;
        redraw(ws);
    }

    public void stop(Workspace ws) {
        if (sequence == null) return;
        redraw(ws);
        sequence = null;
        step = 0;
        paused = false;
    }

    /** The running sequence, or null. A deleted or emptied sequence ends by itself. */
    public Sequence current(Workspace ws) {
        if (sequence == null || ws == null) return null;
        Sequence s = ws.sequence(sequence);
        if (s == null || s.steps().isEmpty()) {
            sequence = null;
            return null;
        }
        // Equal to the size means "finished"; editing may have shortened the list
        step = Math.min(step, s.steps().size());
        return s;
    }

    /** Moves by one step. Past the last step the sequence shows as finished; one more press ends it. */
    public void move(Workspace ws, int direction) {
        Sequence s = current(ws);
        if (s == null || paused) return;
        if (direction > 0 && step >= s.steps().size()) {
            stop(ws);
            return;
        }
        step = Math.max(0, Math.min(s.steps().size(), step + direction));
        redraw(ws);
    }

    public void restart(Workspace ws) {
        step = 0;
        paused = false;
        redraw(ws);
    }

    public int step() {
        return step;
    }

    public boolean paused() {
        return paused;
    }

    public void togglePause(Workspace ws) {
        paused = !paused;
        redraw(ws);
    }

    public boolean hudHidden() {
        return hudHidden;
    }

    public void toggleHud() {
        hudHidden = !hudHidden;
    }

    private void redraw(Workspace ws) {
        Sequence s = ws == null ? null : ws.sequence(sequence);
        if (s == null) return;
        for (Sequence.Step st : s.steps()) ws.redraw(ws.marker(st.markerId()));
    }

    public Emphasis emphasis(Workspace ws, Marker m) {
        if (sequence == null || paused) return Emphasis.NONE;
        Sequence s = ws.sequence(sequence);
        if (s == null) return Emphasis.NONE;
        if (step < s.steps().size() && m.id().equals(s.steps().get(step).markerId())) return Emphasis.CURRENT;
        boolean done = false;
        for (int i = 0; i < s.steps().size(); i++) {
            if (!m.id().equals(s.steps().get(i).markerId())) continue;
            if (i >= step) return Emphasis.UPCOMING;
            done = true;
        }
        return done ? Emphasis.DONE : Emphasis.NONE;
    }
}
