package omg.depchaivl.ryause.module.combat;

import omg.depchaivl.ryause.util.PlayerUtils;
import omg.depchaivl.ryause.util.TimerUtils;
import omg.depchaivl.ryause.event.MotionEvent;
import omg.depchaivl.ryause.client.Chat;
import omg.depchaivl.ryause.module.Category;
import omg.depchaivl.ryause.module.Module;
import omg.depchaivl.ryause.module.ModuleManager;
import omg.depchaivl.ryause.module.SettingsModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class WTapModule extends Module {
    public static WTapModule instance;
    public static SliderSetting chance, delayBetweenReset, delayUntilReset;
    public static ButtonSetting disableWhileChasing, playersOnly, silent;
    private static boolean pending;
    public static boolean reset;
    private static final TimerUtils hitTimer = new TimerUtils();
    private static final TimerUtils resetTimer = new TimerUtils();

    public WTapModule(int key) {
        super("WTap", Category.combat, key);
        instance = this;
    }

    public void link() {
        chance = (SliderSetting) ModuleManager.setting(this, "Chance");
        delayBetweenReset = (SliderSetting) ModuleManager.setting(this, "Delay between reset");
        delayUntilReset = (SliderSetting) ModuleManager.setting(this, "Delay until reset");
        disableWhileChasing = (ButtonSetting) ModuleManager.setting(this, "Disable while chasing");
        playersOnly = (ButtonSetting) ModuleManager.setting(this, "Players only");
        silent = (ButtonSetting) ModuleManager.setting(this, "Silent");
    }

    @Override
    public void onPreUpdate() {
        if (pending) {
            if ((double) hitTimer.elapsed() < delayUntilReset.getInput() - 20.0) {
                return;
            }
            pending = false;
            resetTimer.reset();
            reset = true;
        }
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (pending) {
            return;
        }
        if (JumpResetModule.pending) {
            return;
        }
        if (!Chat.inWorld() || e.entityPlayer != mc.thePlayer || !mc.thePlayer.isSprinting()) {
            return;
        }
        if (playersOnly.enabled) {
            if (!(e.target instanceof EntityPlayer)) {
                return;
            }
            if ((double) ((EntityPlayer) e.target).hurtTime > SettingsModule.hittableHurtTime.getInput()) {
                return;
            }
        } else if (!(e.target instanceof EntityLivingBase)) {
            return;
        }
        EntityLivingBase target = (EntityLivingBase) e.target;
        if (target.deathTime != 0) {
            return;
        }
        if (disableWhileChasing.enabled && PlayerUtils.awayFromPlayer(target)) {
            return;
        }
        if (chance.getInput() != 100.0 && !(Math.random() < chance.getInput() / 100.0)) {
            return;
        }
        if ((double) resetTimer.elapsed() < delayBetweenReset.getInput() - 20.0) {
            return;
        }
        hitTimer.reset();
        pending = true;
    }

    @Override
    public void onDisable() {
        pending = false;
        reset = false;
    }

    @Override
    public void onPreMotion(MotionEvent e) {
        if (silent.enabled && reset) {
            reset = false;
            e.sprinting = false;
        }
    }

    @Override
    public boolean onSendPacket(net.minecraft.network.Packet<?> packet) {
        if (packet instanceof C0BPacketEntityAction && ((C0BPacketEntityAction) packet).getAction() == C0BPacketEntityAction.Action.START_SPRINTING) {
            resetTimer.reset(-50L);
        }
        return true;
    }
}
