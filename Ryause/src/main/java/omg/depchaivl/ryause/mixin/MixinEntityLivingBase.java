package omg.depchaivl.ryause.mixin;

import omg.depchaivl.ryause.hook.Hooks;
import omg.depchaivl.ryause.module.render.AnimationsTest2Module;
import omg.depchaivl.ryause.module.render.AnimationsTestModule;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase {
    @Inject(method = "jump", at = @At("HEAD"), cancellable = true)
    private void clickgui$onJump(CallbackInfo ci) {
        if (Hooks.onJump((EntityLivingBase) (Object) this)) {
            ci.cancel();
        }
    }

    /** Animations Test swing speed (OpenExpo: GetArmSwingAnimationEndEvent formula).
     *  At RETURN, not HEAD: the vanilla return value must exist before it can be scaled. */
    @Inject(method = "getArmSwingAnimationEnd", at = @At("RETURN"), cancellable = true)
    private void clickgui$animationsSwingSpeed(CallbackInfoReturnable<Integer> cir) {
        if (!((Object) this instanceof EntityPlayerSP)) {
            return;
        }
        AnimationsTest2Module test2 = AnimationsTest2Module.instance;
        if (test2 != null && test2.isEnabled()) {
            cir.setReturnValue(test2.swingEnd(cir.getReturnValue()));
            return;
        }
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod != null && mod.isEnabled()) {
            cir.setReturnValue(mod.swingEnd(cir.getReturnValue()));
        }
    }
}
