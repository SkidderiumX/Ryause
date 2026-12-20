package omg.depchaivl.ryause.module.scaffold.modern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDispenser;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDropper;
import net.minecraft.block.BlockEnchantmentTable;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockNote;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/** The subset of raven-bS {@code BlockUtils} that Scaffold uses. */
public final class ScaffoldBlockUtils {
    private static final Minecraft mc = Minecraft.getMinecraft();

    private ScaffoldBlockUtils() {
    }

    public static boolean notFull(Block block) {
        return block instanceof BlockFenceGate || block instanceof BlockLadder || block instanceof BlockFlowerPot
                || block instanceof BlockBasePressurePlate || isFluid(block) || block instanceof BlockFence
                || block instanceof BlockAnvil || block instanceof BlockEnchantmentTable || block instanceof BlockChest;
    }

    public static BlockPos offsetPos(MovingObjectPosition mop) {
        return mop.getBlockPos().offset(mop.sideHit);
    }

    public static boolean isFluid(Block block) {
        return block.getMaterial() == Material.lava || block.getMaterial() == Material.water;
    }

    public static boolean isInteractable(Block block) {
        return block instanceof BlockTrapDoor || block instanceof BlockDoor || block instanceof BlockContainer
                || block instanceof BlockJukebox || block instanceof BlockFenceGate || block instanceof BlockChest
                || block instanceof BlockEnderChest || block instanceof BlockEnchantmentTable
                || block instanceof BlockBrewingStand || block instanceof BlockBed || block instanceof BlockDropper
                || block instanceof BlockDispenser || block instanceof BlockHopper || block instanceof BlockAnvil
                || block instanceof BlockNote || block instanceof BlockWorkbench;
    }

    public static boolean isInteractable(MovingObjectPosition mv) {
        if (mv == null || mv.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || mv.getBlockPos() == null) {
            return false;
        }
        if (!mc.thePlayer.isSneaking() || mc.thePlayer.getHeldItem() == null) {
            return isInteractable(getBlock(mv.getBlockPos()));
        }
        return false;
    }

    public static Block getBlock(BlockPos blockPos) {
        return getBlockState(blockPos).getBlock();
    }

    public static Block getBlock(double x, double y, double z) {
        return getBlockState(new BlockPos(x, y, z)).getBlock();
    }

    public static Block getBlock(Vec3 position) {
        return getBlockState(new BlockPos(position.xCoord, position.yCoord, position.zCoord)).getBlock();
    }

    public static IBlockState getBlockState(BlockPos blockPos) {
        if (mc.theWorld == null || blockPos == null) {
            return Blocks.air.getDefaultState();
        }
        return mc.theWorld.getBlockState(blockPos);
    }

    public static boolean check(final BlockPos blockPos, final Block block) {
        return getBlock(blockPos) == block;
    }

    public static boolean canPlaceBlockOnSide(ItemStack stack, BlockPos pos, EnumFacing side) {
        if (stack == null || !(stack.getItem() instanceof ItemBlock)) return false;
        return ((ItemBlock) stack.getItem()).canPlaceBlockOnSide(mc.theWorld, pos, side, mc.thePlayer, stack);
    }
}
