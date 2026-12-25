package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ander507.chalkline.app.Action;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;

/** One vanilla key mapping per {@link Action}. The loader registers them; rebinding happens in Controls. */
public final class Keys {
    /** Also the translation key of the heading in Controls. */
    public static final String CATEGORY = "key.category.chalkline.main";

    private final Map<Action, KeyMapping> mappings = new EnumMap<>(Action.class);

    public Keys(String category) {
        for (Action action : Action.values()) {
            int code = switch (action.defaultKey) {
                case J -> InputConstants.KEY_J;
                case I -> InputConstants.KEY_I;
                case LEFT_ALT -> InputConstants.KEY_LALT;
                case NONE -> InputConstants.UNKNOWN.getValue();
            };
            mappings.put(action, new KeyMapping(action.key(), InputConstants.Type.KEYSYM, code, category));
        }
    }

    public Collection<KeyMapping> all() {
        return Collections.unmodifiableCollection(mappings.values());
    }

    public KeyMapping mapping(Action action) {
        return mappings.get(action);
    }

    boolean consume(Action action) {
        KeyMapping mapping = mappings.get(action);
        boolean pressed = false;
        while (mapping.consumeClick()) pressed = true;
        return pressed;
    }

    boolean isDown(Action action) {
        return mappings.get(action).isDown();
    }

    String name(Action action) {
        KeyMapping mapping = mappings.get(action);
        return mapping.isUnbound() ? "" : mapping.getTranslatedKeyMessage().getString();
    }

    List<Action> matching(int code, int scanCode) {
        List<Action> out = new ArrayList<>(1);
        mappings.forEach((action, mapping) -> {
            if (mapping.matches(code, scanCode)) out.add(action);
        });
        return out;
    }

    List<Action> matchingMouse(int button) {
        List<Action> out = new ArrayList<>(1);
        mappings.forEach((action, mapping) -> {
            if (mapping.matchesMouse(button)) out.add(action);
        });
        return out;
    }
}
