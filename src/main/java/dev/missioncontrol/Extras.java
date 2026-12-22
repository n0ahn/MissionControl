package dev.missioncontrol;

import com.mojang.blaze3d.platform.InputConstants;
import dev.missioncontrol.mixin.KeyMappingAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLScancode;

/** Makes additional keys and combos drive the normal key mappings. */
public final class Extras {
    private static final Map<InputConstants.Key, List<KeyMapping>> HELD = new HashMap<>();

    public static boolean ctrl() { return down(SDLScancode.SDL_SCANCODE_LCTRL) || down(SDLScancode.SDL_SCANCODE_RCTRL); }
    public static boolean shift() { return down(SDLScancode.SDL_SCANCODE_LSHIFT) || down(SDLScancode.SDL_SCANCODE_RSHIFT); }
    public static boolean alt() { return down(SDLScancode.SDL_SCANCODE_LALT) || down(SDLScancode.SDL_SCANCODE_RALT); }
    private static boolean down(int code) { return InputConstants.isKeyDown(code); }

    public static InputConstants.Key key(Store.Bind b) {
        return (b.mouse() ? InputConstants.Type.MOUSE : InputConstants.Type.KEYBOARD).getOrCreate(b.code());
    }

    public static KeyMapping mapping(String name) {
        for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
            if (m.getName().equals(name)) return m;
        }
        return null;
    }

    /** Forget held extras, for when a menu has taken over the keyboard. */
    public static void clear() {
        HELD.values().forEach(list -> list.forEach(m -> m.setDown(false)));
        HELD.clear();
    }

    /** Matching combos win over plain extra keys. */
    private static List<Store.Bind> matches(InputConstants.Key key) {
        List<Store.Bind> plain = new ArrayList<>(), combos = new ArrayList<>();
        if (MissionControl.store == null) return plain;
        for (Store.Bind b : MissionControl.store.binds) {
            if (!key(b).equals(key)) continue;
            if (!b.combo()) plain.add(b);
            else if (b.ctrl() == ctrl() && b.shift() == shift() && b.alt() == alt()) combos.add(b);
        }
        return combos.isEmpty() ? plain : combos;
    }

    /** Returns true if the normal handling of this key should be skipped. */
    public static boolean click(InputConstants.Key key) {
        boolean combo = false;
        for (Store.Bind b : matches(key)) {
            KeyMapping m = mapping(b.action());
            if (m == null) continue;
            KeyMappingAccessor access = (KeyMappingAccessor) m;
            access.missioncontrol$setClicks(access.missioncontrol$getClicks() + 1);
            combo |= b.combo();
        }
        return combo;
    }

    public static boolean set(InputConstants.Key key, boolean state) {
        if (!state) {
            List<KeyMapping> held = HELD.remove(key);
            if (held != null) held.forEach(m -> m.setDown(false));
            return false;
        }
        boolean combo = false;
        for (Store.Bind b : matches(key)) {
            KeyMapping m = mapping(b.action());
            if (m == null) continue;
            List<KeyMapping> held = HELD.computeIfAbsent(key, k -> new ArrayList<>());
            if (!held.contains(m)) {
                held.add(m);
                m.setDown(true);
            }
            combo |= b.combo();
        }
        return combo;
    }
}
