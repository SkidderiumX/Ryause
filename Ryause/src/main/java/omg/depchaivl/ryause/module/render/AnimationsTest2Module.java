package omg.depchaivl.ryause.module.render;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.setting.SliderSetting;

/**
 * Port of Syuto's Animations mod (github.com/SyutoBestCoder/animations, v1.6).
 *
 * <p>The source mod is a standalone Forge mod: its {@code MixinItemRenderer} skips the
 * vanilla second {@code transformFirstPersonItem} call in the BLOCK branch, injects before
 * {@code doBlockTransformations()} to apply a per-mode GL sequence, scales uniformly before
 * {@code renderItem}, and overwrites {@code getArmSwingAnimationEnd} from a percent slider.
 * The same points are wired here through {@code MixinItemRenderer}'s existing BLOCK redirect
 * (Test 2 runs its sequence there and leaves the following vanilla block transform in place)
 * and {@code MixinEntityLivingBase}'s swing-end inject. GUI/command/config-file handling of
 * the source mod is replaced by normal Ryause settings.
 *
 * <p>Precedence: when Animations Test 2 is enabled it owns the BLOCK transform, the
 * pre-render scale and swing speed; Animations Test's global rotation/offset/scale are then
 * skipped. Source defaults are kept (Mode VANILLA, Scale 100%, Swing speed 1), as is the
 * source quirk that ROTATE has no transform case.
 */
public class AnimationsTest2Module extends Module {
    /** Syuto AnimationMode enum order (ROTATE included; the source switch has no ROTATE case). */
    public enum Mode {
        VANILLA, EXHIBITION, ETB, SIGMA, DORTWARE, PLAIN, SPIN, AVATAR, SWONG, SWANG,
        SWANK, STYLES, NUDGE, PUNCH, JIGSAW, ROTATE, LUCKY, WIZZARD, LENNOX, SLIDE
    }

    private static final String[] MODE_NAMES = {
            "VANILLA", "EXHIBITION", "ETB", "SIGMA", "DORTWARE", "PLAIN", "SPIN", "AVATAR",
            "SWONG", "SWANG", "SWANK", "STYLES", "NUDGE", "PUNCH", "JIGSAW", "ROTATE",
            "LUCKY", "WIZZARD", "LENNOX", "SLIDE"
    };

    public static AnimationsTest2Module instance;
    public static SliderSetting modeSetting, scaleSetting, swingSpeedSetting;

    /** SPIN mode state, updated per frame exactly like the source mod's mixin field. */
    public float spin;

    public AnimationsTest2Module(int key) {
        super("Animations Test 2", Category.render, key);
        this.lite = true;
        instance = this;
        this.registerSetting(modeSetting = new SliderSetting("Mode", "", "", 0, 0, MODE_NAMES.length - 1, 1, MODE_NAMES, null));
        this.registerSetting(scaleSetting = new SliderSetting("Scale", "", "%", 100, 1, 100, 1, null, null));
        this.registerSetting(swingSpeedSetting = new SliderSetting("Swing speed", "", "%", 1, 1, 100, 1, null, null));
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }

    public Mode mode() {
        if (modeSetting == null) {
            return Mode.VANILLA;
        }
        int index = (int) Math.max(0, Math.min(Mode.values().length - 1, Math.round(modeSetting.getInput())));
        return Mode.values()[index];
    }

    public float scale() {
        return scaleSetting == null ? 1.0f : (float) (scaleSetting.getInput() / 100.0);
    }

    /** Syuto formula: clamp(0..100) percent mapped onto swing-end ticks 6..20 (vanilla end ignored). */
    public int swingEnd(int vanillaEnd) {
        double percentage = swingSpeedSetting == null ? 1.0 : Math.max(0, Math.min(100, swingSpeedSetting.getInput()));
        return (int) (6 + ((percentage / 100.0) * (20 - 6)));
    }
}
