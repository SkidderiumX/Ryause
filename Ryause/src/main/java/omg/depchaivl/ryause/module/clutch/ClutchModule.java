package omg.depchaivl.ryause.module.clutch;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.clutch.classic.ClutchClassicModule;
import omg.depchaivl.ryause.module.clutch.modern.ClutchModernModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.Setting;
import omg.depchaivl.ryause.module.setting.SliderSetting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Clutch — both clutches in one module, selected with the Mode slider (same pattern as Scaffold).
 *
 * <p><b>Classic</b> is the original Clutch: it enables Scaffold when a fall reaches the configured
 * distance. <b>Modern</b> is the Breeze port formerly known as Clutch Test: it aims and places a
 * clutch block itself through {@code getRotations()}. All settings live in this module's
 * {@code modules.json} entry (Mode first, then Classic's, then Modern's) and are shared with the
 * delegates; only the active mode's settings are shown.
 */
public class ClutchModule extends Module {
    public static ClutchModule instance;

    private static final Set<String> CLASSIC_SETTINGS = new HashSet<String>(Arrays.asList(
            "Enables Scaffold when a fall reaches the configured distance.",
            "Minimum fall distance", "Enable delay", "On-kb", "Void-only"));
    private static final Set<String> MODERN_SETTINGS = new HashSet<String>(Arrays.asList(
            "Automatically block clutches for you to prevent falling off.",
            "Reach", "Look", "SafeWalk"));

    private final ClutchClassicModule classic;
    private final ClutchModernModule modern;
    private final Map<Setting, java.util.function.BooleanSupplier> baseVisibility =
            new IdentityHashMap<Setting, java.util.function.BooleanSupplier>();
    private final Map<Setting, java.util.function.BooleanSupplier> modeWrappers =
            new IdentityHashMap<Setting, java.util.function.BooleanSupplier>();

    private SliderSetting mode;
    private int lastMode = -1;

    public ClutchModule(int key) {
        super("Clutch", Category.player, key);
        this.lite = true;
        instance = this;
        this.classic = new ClutchClassicModule(key);
        this.modern = new ClutchModernModule(key);
    }

    @Override
    public void link() {
        this.mode = (SliderSetting) ModuleManager.setting(this, "Mode");
        for (Setting s : new ArrayList<Setting>(this.settings)) {
            if (CLASSIC_SETTINGS.contains(s.getName())) {
                this.classic.registerSetting(s);
            } else if (MODERN_SETTINGS.contains(s.getName())) {
                this.modern.registerSetting(s);
            }
        }
        this.classic.link();
        this.modern.link();
        this.guiUpdate();
    }

    private boolean isModern() {
        return this.mode != null && (int) Math.round(this.mode.getInput()) == 1;
    }

    private Module active() {
        return this.isModern() ? this.modern : this.classic;
    }

    /** Switches the live delegate when the Mode slider changes while enabled. */
    private void syncMode() {
        int current = this.isModern() ? 1 : 0;
        if (current == this.lastMode) {
            return;
        }
        boolean wasEnabled = this.isEnabled();
        if (wasEnabled && this.lastMode >= 0) {
            Module previous = this.lastMode == 1 ? this.modern : this.classic;
            previous.onDisable();
            previous.enabled = false;
        }
        this.lastMode = current;
        if (wasEnabled) {
            // Delegates are never enable()d (that would list them as separate modules);
            // set the flag directly so their isEnabled() checks pass.
            Module next = this.active();
            next.enabled = true;
            next.onEnable();
        }
    }

    @Override
    public void onEnable() {
        this.lastMode = this.isModern() ? 1 : 0;
        Module delegate = this.active();
        delegate.enabled = true;
        delegate.onEnable();
    }

    @Override
    public void onDisable() {
        Module delegate = this.active();
        delegate.onDisable();
        delegate.enabled = false;
    }

    @Override
    public void onPreUpdate() {
        this.syncMode();
        this.active().onPreUpdate();
    }

    @Override
    public void onUpdate() {
        this.syncMode();
        this.active().onUpdate();
    }

    @Override
    public void onKnockback(net.minecraft.network.play.server.S12PacketEntityVelocity packet, long now) {
        this.active().onKnockback(packet, now);
    }

    @Override
    public float[] getRotations(float yaw, float pitch) {
        this.syncMode();
        return this.active().getRotations(yaw, pitch);
    }

    @Override
    public String getInfo() {
        return this.active().getInfo();
    }

    @Override
    public void guiButtonToggled(ButtonSetting b) {
        this.active().guiButtonToggled(b);
        super.guiButtonToggled(b);
    }

    @Override
    public void guiUpdate() {
        this.active().guiUpdate();
        boolean modernMode = this.isModern();
        this.applyModeVisibility(this.classic.getSettings(), false, modernMode);
        this.applyModeVisibility(this.modern.getSettings(), true, modernMode);
    }

    private void applyModeVisibility(List<Setting> settings, boolean requireModern, boolean modernMode) {
        boolean show = requireModern == modernMode;
        for (Setting s : settings) {
            java.util.function.BooleanSupplier current = s.visibility;
            if (current != this.modeWrappers.get(s)) {
                this.baseVisibility.put(s, current);
            }
            final java.util.function.BooleanSupplier base = this.baseVisibility.get(s);
            java.util.function.BooleanSupplier wrapper =
                    () -> show && (base == null || base.getAsBoolean());
            this.modeWrappers.put(s, wrapper);
            s.visibility = wrapper;
        }
    }
}
