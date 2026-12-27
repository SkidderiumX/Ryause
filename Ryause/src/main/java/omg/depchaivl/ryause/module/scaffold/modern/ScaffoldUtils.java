package omg.depchaivl.ryause.module.scaffold.modern;

import net.minecraft.block.Block;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ChatComponentText;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** The subset of raven-bS {@code Utils} that Scaffold uses, mapped onto Ryause equivalents. */
public final class ScaffoldUtils {
    private static final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();

    private ScaffoldUtils() {
    }

    public static boolean nullCheck() {
        return mc.thePlayer != null && mc.theWorld != null;
    }

    public static void sendRawMessage(String txt) {
        if (nullCheck()) {
            mc.thePlayer.addChatMessage(new ChatComponentText(formatColor(txt)));
        }
    }

    public static String formatColor(String txt) {
        return txt.replace("&", "§");
    }

    public static boolean isBindDown(KeyBinding keyBinding) {
        int keyCode = keyBinding.getKeyCode();
        if (keyCode < 0) {
            return Mouse.isButtonDown(keyCode + 100);
        }
        return Keyboard.isKeyDown(keyCode);
    }

    public static int mergeAlpha(int color, int alpha) {
        return (color & 0xFFFFFF) | alpha << 24;
    }

    public static void switchSlot(final int slot, final boolean instant) {
        omg.depchaivl.ryause.util.PlayerUtils.setSlot(slot, instant);
    }

    public static double getHorizontalSpeed(Entity entity) {
        return Math.sqrt(entity.motionX * entity.motionX + entity.motionZ * entity.motionZ);
    }

    public static boolean canBePlaced(ItemBlock itemBlock) {
        Block block = itemBlock.getBlock();
        if (block == null) {
            return false;
        }
        if (ScaffoldBlockUtils.isInteractable(block) || block instanceof net.minecraft.block.BlockSnow
                || block instanceof net.minecraft.block.BlockWeb || block instanceof net.minecraft.block.BlockSapling
                || block instanceof net.minecraft.block.BlockDaylightDetector || block instanceof net.minecraft.block.BlockBeacon
                || block instanceof net.minecraft.block.BlockBanner || block instanceof net.minecraft.block.BlockEndPortalFrame
                || block instanceof net.minecraft.block.BlockEndPortal || block instanceof net.minecraft.block.BlockLever
                || block instanceof net.minecraft.block.BlockButton || block instanceof net.minecraft.block.BlockSkull
                || block instanceof net.minecraft.block.BlockLiquid || block instanceof net.minecraft.block.BlockCactus
                || block instanceof net.minecraft.block.BlockDoublePlant || block instanceof net.minecraft.block.BlockLilyPad
                || block instanceof net.minecraft.block.BlockCarpet || block instanceof net.minecraft.block.BlockTripWire
                || block instanceof net.minecraft.block.BlockTripWireHook || block instanceof net.minecraft.block.BlockTallGrass
                || block instanceof net.minecraft.block.BlockFlower || block instanceof net.minecraft.block.BlockFlowerPot
                || block instanceof net.minecraft.block.BlockSign || block instanceof net.minecraft.block.BlockLadder
                || block instanceof net.minecraft.block.BlockTorch || block instanceof net.minecraft.block.BlockRedstoneTorch
                || block instanceof net.minecraft.block.BlockStairs || block instanceof net.minecraft.block.BlockSlab
                || block instanceof net.minecraft.block.BlockFence || block instanceof net.minecraft.block.BlockPane
                || block instanceof net.minecraft.block.BlockStainedGlassPane || block instanceof net.minecraft.block.BlockGravel
                || block instanceof net.minecraft.block.BlockClay || block instanceof net.minecraft.block.BlockSand
                || block instanceof net.minecraft.block.BlockSoulSand || block instanceof net.minecraft.block.BlockRailBase) {
            return false;
        }
        return true;
    }
}
