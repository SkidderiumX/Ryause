package omg.depchaivl.ryause.mixin;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accessors for EntityLivingBase fields that SimulatedPlayer (Scaffold Test) needs.
 * jumpTicks is protected in EntityLivingBase, so the accessor methods are public
 * (mixin accessor methods may widen access).
 */
@Mixin(EntityLivingBase.class)
public interface IAccessorEntityLivingBase {
    @Accessor("jumpTicks")
    int getJumpTicks();
}
