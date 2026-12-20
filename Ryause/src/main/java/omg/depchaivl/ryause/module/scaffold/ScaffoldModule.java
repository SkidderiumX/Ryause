package omg.depchaivl.ryause.module.scaffold;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.scaffold.classic.ScaffoldClassicModule;
import omg.depchaivl.ryause.module.scaffold.modern.ScaffoldModernModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.Setting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import net.minecraft.network.Packet;
import net.minecraftforge.common.MinecraftForge;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scaffold — both scaffolds in one module, selected with the Mode slider.
 *
 * <p><b>Classic</b> is Ryause's original {@code ScaffoldModule} (with SnapScaffold); its settings
 * come from this module's {@code modules.json} entry (copied from the Scaffold entry) and are
 * shared with the classic delegate. <b>Modern</b> is the raven-bS port from Scaffold Test; its
 * settings are registered by its own constructor and shared here. Only the active mode's
 * settings are shown in the ClickGUI.
 *
 * <p>Delegates are plain {@link Module} instances that are never enabled directly: this module
 * forwards every lifecycle/rotation/input hook to the active one and registers it on the Forge
 * bus while active (for its {@code @SubscribeEvent} handlers). Switching Mode while enabled
 * disables the old delegate and enables the new one.
 *
 * <p>Known limitation: Classic and Modern both have settings named e.g. "Multi-place" or
 * "Auto swap"; profile saving keys settings by name, so those shared names save/load as one.
 */
public class ScaffoldModule extends Module {
    public static ScaffoldModule instance;

    private final ScaffoldClassicModule classic;
    private final ScaffoldModernModule modern;
    private final List<Setting> modernSettings = new ArrayList<Setting>();
    private final Map<Setting, java.util.function.BooleanSupplier> baseVisibility =
            new IdentityHashMap<Setting, java.util.function.BooleanSupplier>();
    private final Map<Setting, java.util.function.BooleanSupplier> modeWrappers =
            new IdentityHashMap<Setting, java.util.function.BooleanSupplier>();

    private SliderSetting mode;
    private int lastMode = -1;
    private boolean delegateRegistered;

    public ScaffoldModule(int key) {
        super("Scaffold", Category.player, key);
        this.lite = true;
        instance = this;
        this.classic = new ScaffoldClassicModule(key);
        this.modern = new ScaffoldModernModule(key);
        // Share Modern's setting objects: registered on the delegate in its constructor,
        // shown (mode permitting) in this module's GUI.
        for (Setting s : this.modern.getSettings()) {
            this.modernSettings.add(s);
            this.registerSetting(s);
        }
        // Classic's constructor-registered settings (Edit position) are shared the same way;
        // its modules.json settings are added to this module by ModuleManager and shared in link().
        for (Setting s : this.classic.getSettings()) {
            this.registerSetting(s);
        }
    }

    @Override
    public void link() {
        this.mode = (SliderSetting) omg.depchaivl.ryause.module.ModuleManager.setting(this, "Mode");
        // Classic's settings were registered on this module from modules.json; hand the same
        // objects to the classic delegate so its link() finds them.
        for (Setting s : new ArrayList<Setting>(this.settings)) {
            if (s != this.mode && !this.modernSettings.contains(s) && !this.classic.getSettings().contains(s)) {
                this.classic.registerSetting(s);
            }
        }
        this.classic.link();
        this.modern.link();
        this.reorderSettings();
        this.guiUpdate();
    }

    /** GUI order: Mode first, then Classic settings, then Modern settings. */
    private void reorderSettings() {
        List<Setting> ordered = new ArrayList<Setting>();
        ordered.add(this.mode);
        Setting classicEditPosition = null;
        for (Setting s : this.classic.getSettings()) {
            if ("Edit position".equals(s.getName()) && !this.modernSettings.contains(s)) {
                classicEditPosition = s;
            }
        }
        for (Setting s : this.settings) {
            if (s != this.mode && s != classicEditPosition && !this.modernSettings.contains(s) && !ordered.contains(s)) {
                ordered.add(s);
            }
        }
        if (classicEditPosition != null) {
            int showIndex = -1;
            for (int i = 0; i < ordered.size(); i++) {
                if ("Show block count".equals(ordered.get(i).getName())) {
                    showIndex = i;
                }
            }
            ordered.add(showIndex + 1, classicEditPosition);
        }
        for (Setting s : this.modernSettings) {
            if (!ordered.contains(s)) {
                ordered.add(s);
            }
        }
        for (Setting s : this.settings) {
            if (!ordered.contains(s)) {
                ordered.add(s);
            }
        }
        this.settings.clear();
        this.settings.addAll(ordered);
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
        if (wasEnabled && this.delegateRegistered) {
            Module previous = this.lastMode == 1 ? this.modern : this.classic;
            MinecraftForge.EVENT_BUS.unregister(previous);
            previous.onDisable();
            previous.enabled = false;
            this.delegateRegistered = false;
        }
        this.lastMode = current;
        if (wasEnabled) {
            Module next = this.active();
            MinecraftForge.EVENT_BUS.register(next);
            // Delegates are never enable()d (that would list them as separate modules);
            // set the flag directly so their isEnabled() checks (Modern getRotations/input) pass.
            next.enabled = true;
            next.onEnable();
            this.delegateRegistered = true;
        }
    }

    @Override
    public void onEnable() {
        this.lastMode = this.isModern() ? 1 : 0;
        Module delegate = this.active();
        MinecraftForge.EVENT_BUS.register(delegate);
        this.delegateRegistered = true;
        delegate.enabled = true;
        delegate.onEnable();
    }

    @Override
    public void onDisable() {
        Module delegate = this.active();
        if (this.delegateRegistered) {
            MinecraftForge.EVENT_BUS.unregister(delegate);
            this.delegateRegistered = false;
        }
        delegate.onDisable();
        delegate.enabled = false;
    }

    @Override
    public void onPreUpdate() {
        this.syncMode();
        this.active().onPreUpdate();
    }

    @Override
    public void onPreMotion(omg.depchaivl.ryause.event.MotionEvent e) {
        this.active().onPreMotion(e);
    }

    @Override
    public void onPostPlayerInputAlways() {
        this.active().onPostPlayerInputAlways();
    }

    @Override
    public float[] getRotations(float yaw, float pitch) {
        this.syncMode();
        return this.active().getRotations(yaw, pitch);
    }

    @Override
    public boolean onSendPacket(Packet<?> packet) {
        return this.active().onSendPacket(packet);
    }

    @Override
    public boolean isScaffolding() {
        return this.active().isScaffolding();
    }

    @Override
    public boolean allowsSafeWalk() {
        return this.active().allowsSafeWalk();
    }

    @Override
    public boolean stopsOnEdge() {
        return this.active().stopsOnEdge();
    }

    @Override
    public int spoofedSlot() {
        return this.active().spoofedSlot();
    }

    @Override
    public omg.depchaivl.ryause.util.FakeRotation fakeRotation() {
        return this.active().fakeRotation();
    }

    @Override
    public long fakeRotationStart() {
        return this.active().fakeRotationStart();
    }

    @Override
    public float fakeRotationStartPitch() {
        return this.active().fakeRotationStartPitch();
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

    /**
     * Shows only the active mode's settings. The delegate's own visibility supplier (if any)
     * is kept as the base — captured once per assignment so repeated guiUpdate() calls don't
     * nest wrappers, while Modern's fresh lambdas are picked up each pass.
     */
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
