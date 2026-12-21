package omg.depchaivl.ryause.mixin;

import omg.depchaivl.ryause.hook.Hooks;
import omg.depchaivl.ryause.module.render.AnimationsTestModule;
import omg.depchaivl.ryause.module.scaffold.IMixinItemRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer implements IMixinItemRenderer {
    @Shadow
    private ItemStack itemToRender;

    @Shadow
    private float equippedProgress;

    @Shadow
    private float prevEquippedProgress;

    @Shadow
    public abstract void transformFirstPersonItem(float f, float g);

    @Shadow
    public abstract void doBlockTransformations();

    // --- Animations Test (OpenAstolfo port) state ---
    private float spinAngle;
    private boolean blockTransformHandled;

    public float updateSpinAngle(float f) {
        this.spinAngle += f;
        if (this.spinAngle > 360.0f) {
            this.spinAngle -= 360.0f;
        }
        return this.spinAngle;
    }

    private void transformFirstPersonItemAstolfo(float f, float g) {
        GlStateManager.translate(0.56f, -0.52f, -0.71999997f);
        GlStateManager.translate(0.0f, f * -0.6f, 0.0f);
        GlStateManager.rotate(45.0f, 0.0f, 1.0f, 0.0f);
        float h = MathHelper.sin(g * g * (float) Math.PI);
        float f2 = MathHelper.sin(MathHelper.sqrt_float(g) * (float) Math.PI);
        GlStateManager.rotate(h * -20.0f, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(f2 * -1.0f, 0.0f, 0.0f, 1.0f);
        GlStateManager.rotate(f2 * -45.0f, 1.0f, 0.0f, 0.0f);
        GlStateManager.scale(0.4f, 0.4f, 0.4f);
    }

    private void doSpinTransformations(AnimationsTestModule mod) {
        GlStateManager.translate(0.5f, 0.1f, 0.0f);
        GlStateManager.rotate(10.0f, -2.0f, 1.0f, 0.0f);
        GlStateManager.rotate(this.updateSpinAngle(mod.spin()), 0.0f, 1.0f, 0.0f);
    }

    /**
     * Astolfo's BLOCK branch, replacing the vanilla transformFirstPersonItem(f, g) call
     * (ordinal 2 = the BLOCK case in renderItemInFirstPerson). The mode sequences call
     * doBlockTransformations themselves (except SPINNY, which skips it like Astolfo);
     * blockTransformHandled suppresses the vanilla call that follows.
     */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 2))
    private void clickgui$animationsBlockTransform(ItemRenderer self, float f, float g) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod == null || !mod.isEnabled()) {
            this.transformFirstPersonItem(f, g);
            return;
        }
        this.blockTransformHandled = true;
        float f3 = MathHelper.sin((float) (MathHelper.sqrt_float(g) * 3.1));
        float f4 = MathHelper.sin((float) (MathHelper.sqrt_float(g) * Math.PI));
        GL11.glTranslatef(mod.posX(), mod.posY(), mod.posZ());
        float f5 = g;
        float f6 = f;
        switch (mod.mode()) {
            case DEFAULT:
                this.transformFirstPersonItem(f, g);
                this.doBlockTransformations();
                break;
            case ASTOLFO:
                this.transformFirstPersonItemAstolfo(f, g);
                GlStateManager.rotate(-f4 * 25.0f, -8.0f, -0.2f, 9.0f);
                GlStateManager.rotate(-f3 * 30.0f, 1.0f, f3 / 2.0f, -0.0f);
                this.doBlockTransformations();
                break;
            case POINT:
                this.transformFirstPersonItem(f6 / 4.0f, 0.0f);
                GlStateManager.rotate(-f4 * 40.0f / 2.0f, f4 / 2.0f, -0.0f, 9.0f);
                GlStateManager.rotate(-f4 * 30.0f, 1.0f, f4 / 2.0f, -0.0f);
                this.doBlockTransformations();
                break;
            case DOWN:
                GlStateManager.translate(0.0, 0.15f, 0.0);
                this.transformFirstPersonItem(0.1f, 0.0f);
                this.doBlockTransformations();
                GlStateManager.translate(-0.1f, 0.2f, 0.0f);
                GlStateManager.rotate(-f4 * 80.0f / 2.0f, -8.0f, -0.0f, 9.0f);
                GlStateManager.rotate(-f4 * 80.0f, 1.0f, -0.4f, -0.0f);
                break;
            case OLD:
                GlStateManager.translate(0.08f, -0.027f, -0.33f);
                this.transformFirstPersonItem(f, g);
                this.doBlockTransformations();
                break;
            case WINGY:
                GlStateManager.translate(0.1f, 0.09f, 0.1f);
                GlStateManager.rotate(-f4 * 25.0f, -8.0f, -0.2f, 9.0f);
                this.transformFirstPersonItem(f, g);
                this.doBlockTransformations();
                break;
            case PLAIN:
                GlStateManager.translate(0.0f, 0.1f, 0.0f);
                this.transformFirstPersonItem(f, 0.0f);
                this.doBlockTransformations();
                break;
            case SPIN:
                GlStateManager.rotate(this.updateSpinAngle(mod.spin()), 0.0f, 1.0f, 5.0f);
                this.transformFirstPersonItem(f, 0.0f);
                this.doBlockTransformations();
                break;
            case SPINNY:
                this.transformFirstPersonItem(f, 0.0f);
                this.doSpinTransformations(mod);
                break;
            case BLICKY:
                this.transformFirstPersonItem(f6 / 2.0f, f5);
                float f7 = MathHelper.sin(MathHelper.sqrt_float(g) * (float) Math.PI);
                GlStateManager.rotate(f7 * 30.0f / 2.0f, -f7, -0.0f, 9.0f);
                GlStateManager.rotate(f7 * 40.0f, 1.0f, -f7 / 2.0f, -0.0f);
                this.doBlockTransformations();
                break;
            case FRONT:
                this.transformFirstPersonItem(f6 / 2.0f, 0.0f);
                float f8 = MathHelper.sin(f5 * f5 * (float) Math.PI);
                GlStateManager.rotate(-f8 * 40.0f / 2.0f, f8 / 2.0f, -0.0f, 9.0f);
                GlStateManager.rotate(-f8 * 30.0f, 1.0f, f8 / 2.0f, -0.0f);
                this.doBlockTransformations();
                break;
            case DOWN_2:
                this.transformFirstPersonItem(f6, 0.0f);
                this.doBlockTransformations();
                GlStateManager.rotate(-f4 * 70.0f / 2.0f, -8.0f, -0.0f, 9.0f);
                GlStateManager.rotate(-f4 * 70.0f, 1.5f, -0.4f, -0.0f);
                break;
            case DASH:
                this.transformFirstPersonItem(f6 / 2.0f, 0.0f);
                GlStateManager.rotate(-f4 * 30.0f, 9.0f, -0.2f, 9.0f);
                GlStateManager.rotate(-f4 * 45.0f / 2.0f, f4, -0.0f, 9.0f);
                GlStateManager.rotate(-f4 * 30.0f, f4, f4 / 2.0f, -0.0f);
                this.doBlockTransformations();
                break;
            case EDIT:
                this.transformFirstPersonItem(f6 / 2.0f, f5);
                float f9 = MathHelper.sin(MathHelper.sqrt_float(f5) * (float) Math.PI);
                GlStateManager.rotate(f9 * 30.0f, -f9, -0.0f, 9.0f);
                GlStateManager.rotate(f9 * 40.0f, 1.0f, -f9, -0.0f);
                this.doBlockTransformations();
                break;
        }
    }

    /** Suppresses the vanilla doBlockTransformations() after a handled BLOCK branch. */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;doBlockTransformations()V"))
    private void clickgui$animationsBlock(ItemRenderer self) {
        if (this.blockTransformHandled) {
            this.blockTransformHandled = false;
            return;
        }
        this.doBlockTransformations();
    }

    /** One-shot flags set by Scaffold Test when it swaps to its spoofed item. */
    public boolean cancelUpdate;
    public boolean cancelReset;

    @Override
    public void setCancelUpdate(boolean cancel) {
        this.cancelUpdate = cancel;
    }

    @Override
    public void setCancelReset(boolean reset) {
        this.cancelReset = reset;
    }

    @Inject(method = "updateEquippedItem", at = @At("HEAD"), cancellable = true)
    private void clickgui$cancelUpdate(CallbackInfo ci) {
        if (this.cancelUpdate) {
            this.cancelUpdate = false;
            this.equippedProgress = 1.0f;
            this.prevEquippedProgress = 1.0f;
            ci.cancel();
        }
    }

    @Inject(method = "resetEquippedProgress", at = @At("HEAD"), cancellable = true)
    private void clickgui$cancelReset(CallbackInfo ci) {
        if (this.cancelReset) {
            this.cancelReset = false;
            this.equippedProgress = 1.0f;
            this.prevEquippedProgress = 1.0f;
            ci.cancel();
        }
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/ItemRenderer;itemToRender:Lnet/minecraft/item/ItemStack;", opcode = 180, ordinal = 0))
    private void clickgui$itemToRender(float partialTicks, CallbackInfo ci) {
        this.itemToRender = Hooks.getItemToRender(this.itemToRender);
    }

    @ModifyVariable(method = "renderItemInFirstPerson", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/ItemRenderer;itemToRender:Lnet/minecraft/item/ItemStack;", opcode = 180, ordinal = 0), index = 2)
    private float clickgui$animationProgress(float f) {
        return Hooks.setAnimationProgress(f);
    }
}
