package dev.ander507.chalkline.app;

import java.util.Locale;

/** Everything that can be put on a key. Only the first three have default keys. */
public enum Action {
    MARK(DefaultKey.J), WHEEL(DefaultKey.LEFT_ALT), MENU(DefaultKey.I),
    TOGGLE_OVERLAYS, FACE_MODE, POINT_MODE, NEXT_TYPE, PREVIOUS_TYPE, BRUSH, PICK_STYLE, EDIT_MARKER, UNDO, REDO,
    ROUTE_POINT, ROUTE_FINISH, SEQUENCE_NEXT, SEQUENCE_PREVIOUS, SEQUENCE_RESTART, SEQUENCE_PAUSE, SEQUENCE_HUD,
    RECORDING, NEXT_PROFILE, STOPWATCH, STOPWATCH_LAP, STOPWATCH_RESET, PRACTICE_SUCCESS, PRACTICE_FAIL,
    PRESET_1, PRESET_2, PRESET_3, PRESET_4, PRESET_5,
    WAYPOINT_QUICK, WAYPOINT_EDITOR, WAYPOINT_MANAGER, WAYPOINTS_TOGGLE, WAYPOINT_SELECTED_TOGGLE, WAYPOINT_SELECTED_DELETE;

    public enum DefaultKey { NONE, J, I, LEFT_ALT }

    public final DefaultKey defaultKey;

    Action() {
        this(DefaultKey.NONE);
    }

    Action(DefaultKey defaultKey) {
        this.defaultKey = defaultKey;
    }

    /** Translation key, also the name stored in Minecraft's options.txt. Never change these. */
    public String key() {
        return "key.chalkline." + name().toLowerCase(Locale.ROOT);
    }

    /** Fires every tick while held instead of once per press. */
    public boolean held() {
        return this == BRUSH;
    }
}
