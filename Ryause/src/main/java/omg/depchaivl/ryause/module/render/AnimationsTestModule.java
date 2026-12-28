package omg.depchaivl.ryause.module.render;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.backtrack.GroupSetting;
import omg.depchaivl.ryause.module.combat.AutoBlockModule;
import omg.depchaivl.ryause.module.combat.KillAuraModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;

/**
 * Port of OpenExpo's Animations module ({@code Expo.module.impl.visual.Animations}).
 *
 * <p>Expo patches ItemRenderer at the source level: rotation/scale/offset are applied at the
 * start of {@code renderItemInFirstPerson} (so they cover blocking, swinging/digging, eating
 * and bowing alike), the BLOCK case is replaced per-mode, EAT/BOW use their own transforms,
 * and swing speed goes through {@code getArmSwingAnimationEnd}. The same behaviour is wired
 * here through {@code MixinItemRenderer} redirects/injects and a
 * {@code MixinEntityLivingBase} swing-end inject. Later modes appended the
 * Syuto-only sequences (shared {@code clickgui$syutoSequence} helper) and
 * Miau's Stella/Shred/1.7B. Renamed from "Animations Test" to "Animations".
 */
public class AnimationsTestModule extends Module {
    /** Expo ModeSetting order: NONE, 1.7, SMOOTH, SPIN, STAB, SWONG, WOOD, SIGMA, RHYS, CHILL, EXHIBITION, KOMOREBI, ALLAH.
     *  Appended after those: Syuto modes Expo never had — ETB, DORTWARE, PLAIN, AVATAR, SWANG,
     *  SWANK, STYLES, NUDGE, PUNCH, JIGSAW, ROTATE, LUCKY, WIZZARD, LENNOX, SLIDE — then Miau's
     *  Stella, Shred and 1.7B. (Syuto VANILLA was removed; indices after it shift by one.) */
    public enum Mode {
        NONE, MODE_1_7, SMOOTH, SPIN, STAB, SWONG, WOOD, SIGMA, RHYS, CHILL, EXHIBITION, KOMOREBI, ALLAH,
        ETB, DORTWARE, PLAIN, AVATAR, SWANG, SWANK, STYLES, NUDGE, PUNCH, JIGSAW, ROTATE, LUCKY, WIZZARD, LENNOX, SLIDE,
        STELLA, SHRED, MODE_1_7B
    }

    private static final String[] MODE_NAMES = {
            "NONE", "1.7", "SMOOTH", "SPIN", "STAB", "SWONG", "WOOD",
            "SIGMA", "RHYS", "CHILL", "EXHIBITION", "KOMOREBI", "ALLAH",
            "ETB", "DORTWARE", "PLAIN", "AVATAR", "SWANG", "SWANK",
            "STYLES", "NUDGE", "PUNCH", "JIGSAW", "ROTATE", "LUCKY", "WIZZARD", "LENNOX", "SLIDE",
            "Stella", "Shred", "1.7B"
    };

    public static AnimationsTestModule instance;
    public static SliderSetting modeSetting, swingSpeedSetting,
            offsetXSetting, offsetYSetting, offsetZSetting,
            scaleXSetting, scaleYSetting, scaleZSetting,
            rotationXSetting, rotationYSetting, rotationZSetting;
    public static ButtonSetting noRotationsEffectSetting, noEquipResetSetting;

    public AnimationsTestModule(int key) {
        super("Animations", Category.render, key);
        this.lite = true;
        instance = this;
        this.registerSetting(modeSetting = new SliderSetting("Mode", "", "", 0, 0, MODE_NAMES.length - 1, 1, MODE_NAMES, null));
        this.registerSetting(noRotationsEffectSetting = new ButtonSetting("No rot effect", true));
        this.registerSetting(noEquipResetSetting = new ButtonSetting("No equip reset", true));
        this.registerSetting(swingSpeedSetting = new SliderSetting("Swing speed", "", "", 1.0, 0.0, 1.33, 0.01, null, null));
        this.registerSetting(new GroupSetting("Offset settings"));
        this.registerSetting(offsetXSetting = new SliderSetting("Offset X", "", "", 0.0, -500.0, 500.0, 1.0, null, null));
        this.registerSetting(offsetYSetting = new SliderSetting("Offset Y", "", "", 0.0, -500.0, 500.0, 1.0, null, null));
        this.registerSetting(offsetZSetting = new SliderSetting("Offset Z", "", "", 0.0, -500.0, 500.0, 1.0, null, null));
        this.registerSetting(new GroupSetting("Scale settings"));
        this.registerSetting(scaleXSetting = new SliderSetting("Scale X", "", "", 1.0, 0.0, 2.0, 0.01, null, null));
        this.registerSetting(scaleYSetting = new SliderSetting("Scale Y", "", "", 1.0, 0.0, 2.0, 0.01, null, null));
        this.registerSetting(scaleZSetting = new SliderSetting("Scale Z", "", "", 1.0, 0.0, 2.0, 0.01, null, null));
        this.registerSetting(new GroupSetting("Rotation settings"));
        this.registerSetting(rotationXSetting = new SliderSetting("Rotation X", "", "", 0.0, -180.0, 180.0, 1.0, null, null));
        this.registerSetting(rotationYSetting = new SliderSetting("Rotation Y", "", "", 0.0, -180.0, 180.0, 1.0, null, null));
        this.registerSetting(rotationZSetting = new SliderSetting("Rotation Z", "", "", 0.0, -180.0, 180.0, 1.0, null, null));
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }

    public Mode mode() {
        if (modeSetting == null) {
            return Mode.NONE;
        }
        int index = (int) Math.max(0, Math.min(Mode.values().length - 1, Math.round(modeSetting.getInput())));
        return Mode.values()[index];
    }

    public boolean noRotationsEffect() {
        return noRotationsEffectSetting != null && noRotationsEffectSetting.isToggled();
    }

    public boolean noEquipReset() {
        return noEquipResetSetting != null && noEquipResetSetting.isToggled();
    }

    /** Expo: KillAura blocking || BlockHit || Scaffold active (their ModuleManager.I). */
    public boolean equipResetBlocked() {
        if (!active() || !noEquipReset()) {
            return false;
        }
        if (KillAuraModule.fakeBlocking || AutoBlockModule.fakeBlocking) {
            return true;
        }
        Module scaffold = ModuleManager.enabled("Scaffold");
        return scaffold != null && scaffold.isScaffolding();
    }

    /** Expo formula: end * (-(swingSpeed mapped through d(s)=s*200-200)/100 + 1). */
    public int swingEnd(int vanillaEnd) {
        float s = swingSpeedSetting == null ? 1.0f : (float) swingSpeedSetting.getInput();
        float mapped = s / 2.0f * 400.0f - 200.0f;
        return (int) (vanillaEnd * (-mapped / 100.0f + 1.0f));
    }

    public float offsetX() { return offsetXSetting == null ? 0.0f : (float) offsetXSetting.getInput(); }
    public float offsetY() { return offsetYSetting == null ? 0.0f : (float) offsetYSetting.getInput(); }
    public float offsetZ() { return offsetZSetting == null ? 0.0f : (float) offsetZSetting.getInput(); }
    public float scaleX() { return scaleXSetting == null ? 1.0f : (float) scaleXSetting.getInput(); }
    public float scaleY() { return scaleYSetting == null ? 1.0f : (float) scaleYSetting.getInput(); }
    public float scaleZ() { return scaleZSetting == null ? 1.0f : (float) scaleZSetting.getInput(); }
    public float rotationX() { return rotationXSetting == null ? 0.0f : (float) rotationXSetting.getInput(); }
    public float rotationY() { return rotationYSetting == null ? 0.0f : (float) rotationYSetting.getInput(); }
    public float rotationZ() { return rotationZSetting == null ? 0.0f : (float) rotationZSetting.getInput(); }
}
