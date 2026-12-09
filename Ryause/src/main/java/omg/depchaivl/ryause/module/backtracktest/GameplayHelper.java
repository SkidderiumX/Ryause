package omg.depchaivl.ryause.module.backtracktest;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

public final class GameplayHelper {
    private static final TargetCombatStatus COMBAT = new TargetCombatStatus();

    private GameplayHelper() {
    }

    public static ClientContext context() {
        return new ClientContext(Minecraft.getMinecraft());
    }

    public static void selectTarget(ClientContext context) {
        if (context.ready()) {
            COMBAT.select(context);
        }
    }

    public static void packet(SemanticEvent event) {
        if (event.type == 2) {
            BacktrackTestModule module = BacktrackTestModule.instance;
            if (module != null && module.isEnabled()) {
                module.onNormalPacket(event);
            }
        }
    }

    public static EntityPlayer target() {
        return COMBAT.target();
    }

    public static double targetDistanceSquared() {
        return COMBAT.distanceSquared();
    }

    public static boolean hostile(EntityPlayer player) {
        BacktrackTestModule module = BacktrackTestModule.instance;
        return module != null && module.isTrackableTarget(player);
    }

    public static void clear() {
        COMBAT.clear();
    }
}
