package omg.depchaivl.ryause.module.clutch.classic;

import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.scaffold.classic.ScaffoldClassicModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import omg.depchaivl.ryause.util.TimerUtils;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

public class ClutchClassicModule extends Module {
    private static final long KNOCKBACK_WINDOW_MS = 500L;

    public static ClutchClassicModule instance;
    public static SliderSetting minFall, delayVal;
    public static ButtonSetting onKb, voidOnly;

    private final TimerUtils knockbackTimer = new TimerUtils();
    private final TimerUtils conditionTimer = new TimerUtils();
    private boolean enabledScaffold;

    public ClutchClassicModule(int key) {
        super("Clutch", Category.player, key);
        instance = this;
    }

    @Override
    public void link() {
        minFall = (SliderSetting) ModuleManager.setting(this, "Minimum fall distance");
        delayVal = (SliderSetting) ModuleManager.setting(this, "Enable delay");
        onKb = (ButtonSetting) ModuleManager.setting(this, "On-kb");
        voidOnly = (ButtonSetting) ModuleManager.setting(this, "Void-only");
    }

    @Override
    public void onKnockback(S12PacketEntityVelocity packet, long now) {
        this.knockbackTimer.set(now);
    }

    @Override
    public void onUpdate() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            releaseScaffold();
            return;
        }

        ScaffoldClassicModule scaffold = ScaffoldClassicModule.instance;
        if (scaffold == null) {
            throw new IllegalStateException("Clutch requires the Scaffold module");
        }

        long now = System.currentTimeMillis();
        double blockDistance = distanceToNearestBlockBelow();
        boolean fallCondition = blockDistance >= minFall.getInput();
        boolean voidCondition = !voidOnly.isToggled() || Double.isInfinite(blockDistance);
        boolean baseCondition = fallCondition && voidCondition;

        if (!baseCondition) {
            releaseScaffold();
            return;
        }

        if (this.enabledScaffold && scaffold.isEnabled()) {
            return;
        }

        boolean knockbackCondition = !onKb.isToggled()
                || now - this.knockbackTimer.get() <= KNOCKBACK_WINDOW_MS;
        if (!knockbackCondition || scaffold.isEnabled()) {
            this.conditionTimer.clear();
            return;
        }

        if (this.conditionTimer.get() == 0L) {
            this.conditionTimer.set(now);
        }
        if (now - this.conditionTimer.get() < (long) delayVal.getInput()) {
            return;
        }

        scaffold.enable();
        this.enabledScaffold = scaffold.isEnabled();
        this.conditionTimer.clear();
    }

    @Override
    public void onDisable() {
        releaseScaffold();
        this.knockbackTimer.clear();
    }

    private void releaseScaffold() {
        this.conditionTimer.clear();
        if (this.enabledScaffold) {
            ScaffoldClassicModule scaffold = ScaffoldClassicModule.instance;
            if (scaffold != null && scaffold.isEnabled()) {
                scaffold.disable();
            }
            this.enabledScaffold = false;
        }
    }

    private static double distanceToNearestBlockBelow() {
        int x = MathHelper.floor_double(mc.thePlayer.posX);
        int z = MathHelper.floor_double(mc.thePlayer.posZ);
        int feetY = MathHelper.floor_double(mc.thePlayer.posY);
        int minY = Math.max(0, feetY - 256);
        for (int y = feetY - 1; y >= minY; y--) {
            if (!mc.theWorld.isAirBlock(new BlockPos(x, y, z))) {
                return mc.thePlayer.posY - (y + 1.0);
            }
        }
        return Double.POSITIVE_INFINITY;
    }

}
