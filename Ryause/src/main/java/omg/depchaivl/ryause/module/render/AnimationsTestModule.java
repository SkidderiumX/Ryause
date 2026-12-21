package omg.depchaivl.ryause.module.render;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.backtrack.GroupSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;

/**
 * Port of OpenAstolfo's Animations module ({@code astolfo.module.visuals.Animations}).
 *
 * <p>Astolfo patches its bundled Minecraft at the source level: the BLOCK branch of
 * {@code ItemRenderer.renderItemInFirstPerson} switches on the animation mode, and
 * {@code EntityLivingBase.getArmSwingAnimationEnd} returns the configured swing speed.
 * Here the same code runs from mixins instead: {@code MixinItemRenderer} redirects the
 * BLOCK branch's {@code transformFirstPersonItem} call (ordinal 2) into the mode
 * sequences, suppressing the vanilla {@code doBlockTransformations()} that would
 * otherwise run twice, and {@code MixinEntityLivingBase} overrides the swing end.
 * Settings below mirror Astolfo's exactly (mode/spin/speed/position X,Y,Z).
 */
public class AnimationsTestModule extends Module {
    public enum Mode {
        DEFAULT, ASTOLFO, POINT, DOWN, DOWN_2, OLD, WINGY, PLAIN, SPIN, SPINNY, BLICKY, FRONT, DASH, EDIT
    }

    private static final String[] MODE_NAMES = {
            "DEFAULT", "ASTOLFO", "POINT", "DOWN", "DOWN_2", "OLD", "WINGY",
            "PLAIN", "SPIN", "SPINNY", "BLICKY", "FRONT", "DASH", "EDIT"
    };

    public static AnimationsTestModule instance;
    public static SliderSetting modeSetting, spinSetting, speedSetting, posXSetting, posYSetting, posZSetting;

    public AnimationsTestModule(int key) {
        super("Animations Test", Category.render, key);
        this.lite = true;
        instance = this;
        this.registerSetting(modeSetting = new SliderSetting("Mode", "", "", 0, 0, MODE_NAMES.length - 1, 1, MODE_NAMES, null));
        this.registerSetting(spinSetting = new SliderSetting("Spin", "", "", 2.0, 0.0, 10.0, 0.1, null, null));
        this.registerSetting(speedSetting = new SliderSetting("Speed", "", "", 6, 1, 15, 1, null, null));
        this.registerSetting(new GroupSetting("Position"));
        this.registerSetting(posXSetting = new SliderSetting("X", "", "", 0.0, -2.0, 2.0, 0.01, null, null));
        this.registerSetting(posYSetting = new SliderSetting("Y", "", "", 0.0, -2.0, 2.0, 0.01, null, null));
        this.registerSetting(posZSetting = new SliderSetting("Z", "", "", 0.0, -2.0, 2.0, 0.01, null, null));
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }

    public Mode mode() {
        if (modeSetting == null) {
            return Mode.DEFAULT;
        }
        int index = (int) Math.max(0, Math.min(Mode.values().length - 1, Math.round(modeSetting.getInput())));
        return Mode.values()[index];
    }

    public float spin() {
        return spinSetting == null ? 2.0f : (float) spinSetting.getInput();
    }

    public int speed() {
        return speedSetting == null ? 6 : (int) Math.round(speedSetting.getInput());
    }

    public float posX() {
        return posXSetting == null ? 0.0f : (float) posXSetting.getInput();
    }

    public float posY() {
        return posYSetting == null ? 0.0f : (float) posYSetting.getInput();
    }

    public float posZ() {
        return posZSetting == null ? 0.0f : (float) posZSetting.getInput();
    }
}
