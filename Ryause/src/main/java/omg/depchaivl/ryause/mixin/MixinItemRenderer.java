package omg.depchaivl.ryause.mixin;

import omg.depchaivl.ryause.hook.Hooks;
import omg.depchaivl.ryause.module.render.AnimationsTestModule;
import omg.depchaivl.ryause.module.scaffold.IMixinItemRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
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

    @Shadow
    public abstract void doBowTransformations(float partialTicks, AbstractClientPlayer clientPlayer);

    // --- Animations Test (OpenExpo port) state ---
    private boolean blockTransformHandled;

    /** One-shot flags set by Scaffold when it swaps to its spoofed item. */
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

    // --- Animations Test (OpenExpo port) ---

    /** Expo hook start: rotation, scale and offset apply to every first-person path. */
    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void clickgui$animGlobals(CallbackInfo ci) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod == null || !mod.isEnabled()) {
            return;
        }
        GlStateManager.rotate(mod.rotationX(), 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(mod.rotationY(), 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(mod.rotationZ(), 0.0f, 0.0f, 1.0f);
        GlStateManager.scale(mod.scaleX(), mod.scaleY(), mod.scaleZ());
        GlStateManager.translate(mod.offsetX() / 100.0f, mod.offsetY() / 100.0f, mod.offsetZ() / 100.0f);
    }

    /** Expo: second scale right before the item itself is rendered (non-NONE modes only). */
    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void clickgui$animSecondScale(CallbackInfo ci) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod != null && mod.isEnabled() && mod.mode() != AnimationsTestModule.Mode.NONE) {
            GlStateManager.scale(mod.scaleX(), mod.scaleY(), mod.scaleZ());
        }
    }

    /** Expo no-rotations-effect: cancel rotateArroundXAndY's view rotations. */
    @Inject(method = "rotateArroundXAndY", at = @At("HEAD"), cancellable = true)
    private void clickgui$animNoRotations(CallbackInfo ci) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod != null && mod.isEnabled() && mod.noRotationsEffect()) {
            GlStateManager.rotate(0.0f, 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate(0.0f, 0.0f, 1.0f, 0.0f);
            ci.cancel();
        }
    }

    /** Expo no-equip-reset: zero the equip progress passed to transformFirstPersonItem. Index 1 = first arg (0 is `this`). */
    @ModifyVariable(method = "transformFirstPersonItem", at = @At("HEAD"), argsOnly = true, index = 1)
    private float clickgui$animEquipReset(float f) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        return mod != null && mod.equipResetBlocked() ? 0.0f : f;
    }

    private float clickgui$animSwing() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return 0.0f;
        }
        return mc.thePlayer.getSwingProgress(((IMinecraft) mc).getTimer().renderPartialTicks);
    }

    /** Expo Animations.f(): translate with the configured offsets added (in hundredths). */
    private void clickgui$animTranslate(AnimationsTestModule mod, double x, double y, double z) {
        GlStateManager.translate((float) (x + mod.offsetX() / 100.0f),
                (float) (y + mod.offsetY() / 100.0f), (float) (z + mod.offsetZ() / 100.0f));
    }

    /** Miau's own first-person transform (their static replacement, incl. the 0.4 scale). */
    private void clickgui$miauTransform(float equipProgress, float swingProgress) {
        GlStateManager.translate(0.56f, -0.52f, -0.72f);
        GlStateManager.translate(0.0f, equipProgress * -0.6f, 0.0f);
        GlStateManager.rotate(45.0f, 0.0f, 1.0f, 0.0f);
        float f = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
        float f1 = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * (float) Math.PI);
        GlStateManager.rotate(f * -20.0f, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(f1 * -20.0f, 0.0f, 0.0f, 1.0f);
        GlStateManager.rotate(f1 * -80.0f, 1.0f, 0.0f, 0.0f);
        GlStateManager.scale(0.4f, 0.4f, 0.4f);
    }

    /** Miau's own block pose (their static replacement for doBlockTransformations). */
    private void clickgui$miauDoBlock() {
        GlStateManager.translate(-0.5f, 0.2f, 0.0f);
        GlStateManager.rotate(30.0f, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(-80.0f, 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(60.0f, 0.0f, 1.0f, 0.0f);
    }

    /**
     * Syuto sequences for the Animations Test modes appended from Syuto's mod: each runs in
     * place of the vanilla transform; the caller then applies the vanilla block pose, exactly
     * like the source mod's inject-before-doBlock placement.
     */
    private void clickgui$syutoSequence(AnimationsTestModule.Mode mode, float f, float swingProgress) {
        float sine = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * (float) Math.PI);
        float sqrtSwing = MathHelper.sqrt_float(swingProgress);
        float sine1 = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
        switch (mode) {
            case PLAIN:
                GlStateManager.translate(0.0f, 0.05f, 0.0f);
                this.transformFirstPersonItem(f, 0.0f);
                break;
            case ETB:
                GlStateManager.translate(0.0f, -0.1f, 0.0f);
                this.transformFirstPersonItem(f, 0.0f);
                GlStateManager.translate(0.1f, 0.4f, -0.1f);
                GlStateManager.rotate(-sine * 35.0f, -8.0f, 0.0f, 9.0f);
                GlStateManager.rotate(-sine * 70.0f, 1.5f, -0.4f, 0.0f);
                break;
            case DORTWARE: {
                float altSine = MathHelper.sin(sqrtSwing * (float) Math.PI - 3.0f);
                this.transformFirstPersonItem(f, 0.0f);
                GlStateManager.rotate(-sine * 10.0f, 0.0f, 15.0f, 200.0f);
                GlStateManager.rotate(-sine * 10.0f, 300.0f, sine / 2.0f, 1.0f);
                GlStateManager.translate(3.4f, 0.3f, -0.4f);
                GlStateManager.translate(-2.10f, -0.2f, 0.1f);
                GlStateManager.rotate(altSine * 13.0f, -10.0f, -1.4f, -10.0f);
                break;
            }
            case AVATAR:
                GlStateManager.translate(0.56f, -0.52f, -0.71999997f);
                GlStateManager.rotate(45.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(sine1 * -20.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(sine * -20.0f, 0.0f, 0.0f, 1.0f);
                GlStateManager.rotate(sine * -40.0f, 1.0f, 0.0f, 0.0f);
                GlStateManager.scale(0.4f, 0.4f, 0.4f);
                break;
            case SWANG:
                this.transformFirstPersonItem(f / 2.0f, swingProgress);
                GlStateManager.rotate(sine * 15.0f, -sine, 0.0f, 9.0f);
                GlStateManager.rotate(sine * 40.0f, 1.0f, -sine / 2.0f, 0.0f);
                break;
            case SWANK:
                this.transformFirstPersonItem(f / 2.0f, swingProgress);
                GlStateManager.rotate(sine * 30.0f, -sine, 0.0f, 9.0f);
                GlStateManager.rotate(sine * 40.0f, 1.0f, -sine, 0.0f);
                break;
            case STYLES:
                this.transformFirstPersonItem(f, 0.0f);
                GlStateManager.translate(-0.05f, 0.2f, 0.0f);
                GlStateManager.rotate(-sine * 35.0f, -8.0f, 0.0f, 9.0f);
                GlStateManager.rotate(-sine * 70.0f, 1.0f, -0.4f, 0.0f);
                break;
            case NUDGE: {
                GlStateManager.translate(-0.1f, 0.09f, 0.0f);
                GlStateManager.rotate(0.0f, -320.0f, 320.0f, 0.0f);
                this.transformFirstPersonItem(0.0f, 1.0f);
                float nudgeSine1 = MathHelper.sin(sqrtSwing * 3.0f);
                float nudgeSine2 = MathHelper.sin(sqrtSwing * 4.9415927f);
                GlStateManager.rotate(-nudgeSine1 * 60.0f, -90.0f, -nudgeSine2, 10.0f);
                GlStateManager.rotate(-nudgeSine1 * 110.0f, 15.0f, nudgeSine2, 0.0f);
                break;
            }
            case PUNCH:
                this.transformFirstPersonItem(f, 0.0f);
                GlStateManager.translate(0.1f, 0.2f, 0.3f);
                GlStateManager.rotate(-sine * 30.0f, -5.0f, 0.0f, 9.0f);
                GlStateManager.rotate(-sine * 10.0f, 1.0f, -0.4f, -0.5f);
                break;
            case SLIDE: {
                GlStateManager.translate(-0.1f, 0.15f, 0.0f);
                this.transformFirstPersonItem(0.0f, 0.0f);
                float slideSine = MathHelper.sin(sqrtSwing * 2.9415927f);
                GlStateManager.translate(-0.05f, 0.0f, 0.35f);
                GlStateManager.rotate(-slideSine * 30.0f, -15.0f, slideSine, 10.0f);
                GlStateManager.rotate(-slideSine * 70.0f, 5.0f, -slideSine, 0.0f);
                break;
            }
            case JIGSAW:
                GlStateManager.translate(0.56f, -0.42f, -0.71999997f);
                GlStateManager.translate(0.1f * sine, 0.0f, -0.21999997f * sine);
                GlStateManager.translate(0.0f, sine1 * -0.15f, 0.0f);
                GlStateManager.rotate(sine1 * 45.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(sine1 * -20.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(sine * -20.0f, 0.0f, 0.0f, 1.0f);
                GlStateManager.rotate(sine * -80.0f, 1.0f, 0.0f, 0.0f);
                break;
            case WIZZARD: {
                float wizSine = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * 3.1f);
                this.transformFirstPersonItem(f / 3.0f, 0.0f);
                GlStateManager.rotate(wizSine * 30.0f, wizSine / -1.0f, 1.0f, 0.0f);
                GlStateManager.rotate(wizSine * 10.0f, -wizSine / -1.0f, 1.0f, 0.0f);
                GlStateManager.translate(0.0f, 0.4f, 0.0f);
                break;
            }
            case LENNOX: {
                float lennoxSine = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * 3.1f);
                GlStateManager.translate(0.0f, 0.125f, -0.1f);
                this.transformFirstPersonItem(f / 3.0f, 0.0f);
                GlStateManager.rotate(-lennoxSine * (75.0f / 4.5f), lennoxSine / 3.0f, -2.4f, 5.0f);
                GlStateManager.rotate(-lennoxSine * 75.0f, 1.5f, lennoxSine / 3.0f, 0.0f);
                GlStateManager.rotate(lennoxSine * (72.5f / 2.25f), lennoxSine / 3.0f, -2.7f, 5.0f);
                break;
            }
            case LUCKY: {
                this.transformFirstPersonItem(0.0f, 0.0f);
                float luckySine = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * 0.3215927f);
                GlStateManager.translate(-0.05f, 0.0f, 0.3f);
                GlStateManager.rotate(-luckySine * (60.0f / 2.0f), -15.0f, 0.0f, 9.0f);
                GlStateManager.rotate(-luckySine * 70.0f, 1.0f, -0.4f, 0.0f);
                break;
            }
            case ROTATE:
                // No case in the source switch: transform is skipped, vanilla block pose still applies.
                break;
            default:
                break;
        }
    }

    /**
     * BLOCK branch (ordinal 2): Expo mode sequences replace the vanilla
     * transform+doBlock pair; blockTransformHandled suppresses the vanilla
     * doBlockTransformations() that follows. NONE keeps vanilla behaviour.
     */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 2))
    private void clickgui$animBlockTransform(ItemRenderer self, float f, float g) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod == null || !mod.isEnabled() || mod.mode() == AnimationsTestModule.Mode.NONE) {
            this.transformFirstPersonItem(f, g);
            return;
        }
        this.blockTransformHandled = true;
        // Vanilla passes 0.0f as this call's second arg in the BLOCK branch; the real swing
        // progress must come from the player (as Syuto's inject and Expo's source patch do),
        // otherwise every swing-driven block animation evaluates sin(0) and stays frozen.
        float swingProgress = clickgui$animSwing();
        float swing = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * (float) Math.PI);
        switch (mod.mode()) {
            case MODE_1_7:
                // Expo hook's inline 1.7-style blocking pose (no transformFirstPersonItem call).
                GlStateManager.translate(0.56f, -0.52f, -0.72f);
                GlStateManager.translate(0.0f, -0.05f, 0.0f);
                GlStateManager.rotate(45.0f, 0.0f, 1.0f, 0.0f);
                float v21 = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
                float v22 = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * (float) Math.PI);
                GlStateManager.rotate(v21 * -20.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(v22 * -20.0f, 0.0f, 0.0f, 1.0f);
                GlStateManager.rotate(v22 * -80.0f, 1.0f, 0.0f, 0.0f);
                GlStateManager.scale(0.35f, 0.35f, 0.35f);
                this.doBlockTransformations();
                GlStateManager.translate(-0.5f, 0.2f, 0.0f);
                break;
            case SMOOTH: {
                this.transformFirstPersonItem(f, 0.0f);
                float v14 = -swing * 2.0f;
                clickgui$animTranslate(mod, 0.0, v14 / 10.0f + 0.1f, 0.0);
                GlStateManager.rotate(v14 * 10.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(250.0f, 0.2f, 1.0f, -0.6f);
                GlStateManager.rotate(-10.0f, 1.0f, 0.5f, 1.0f);
                GlStateManager.rotate(-v14 * 20.0f, 1.0f, 0.5f, 1.0f);
                break;
            }
            case EXHIBITION:
                this.transformFirstPersonItem(f / 2.0f, 0.0f);
                clickgui$animTranslate(mod, 0.0, 0.3f, 0.0);
                GlStateManager.rotate(-swing * 31.0f, 1.0f, 0.0f, 2.0f);
                GlStateManager.rotate(-swing * 33.0f, 1.5f, swing / 1.1f, 0.0f);
                this.doBlockTransformations();
                break;
            case STAB:
                clickgui$animTranslate(mod, 0.6f, 0.3f, -0.6f + -swing * 0.7);
                GlStateManager.rotate(6090.0f, 0.0f, 0.0f, 0.1f);
                GlStateManager.rotate(6085.0f, 0.0f, 0.1f, 0.0f);
                GlStateManager.rotate(6110.0f, 0.1f, 0.0f, 0.0f);
                this.transformFirstPersonItem(0.0f, 0.0f);
                this.doBlockTransformations();
                break;
            case SPIN:
                this.transformFirstPersonItem(f, 0.0f);
                clickgui$animTranslate(mod, 0.0, 0.2f, -1.0);
                GlStateManager.rotate(-59.0f, -1.0f, 0.0f, 3.0f);
                GlStateManager.rotate((float) -(System.currentTimeMillis() / 2L % 360L), 1.0f, 0.0f, 0.0f);
                GlStateManager.rotate(60.0f, 0.0f, 1.0f, 0.0f);
                break;
            case SIGMA:
                this.transformFirstPersonItem(f, 0.0f);
                clickgui$animTranslate(mod, 0.0, 0.1f, 0.0);
                this.doBlockTransformations();
                GlStateManager.rotate(swing * 35.0f / 2.0f, 0.0f, 1.0f, 1.5f);
                GlStateManager.rotate(-swing * 135.0f / 4.0f, 1.0f, 1.0f, 0.0f);
                break;
            case WOOD:
                this.transformFirstPersonItem(f / 2.0f, 0.0f);
                clickgui$animTranslate(mod, 0.0, 0.3f, 0.0);
                GlStateManager.rotate(-swing * 30.0f, 1.0f, 0.0f, 2.0f);
                GlStateManager.rotate(-swing * 44.0f, 1.5f, swing / 1.2f, 0.0f);
                this.doBlockTransformations();
                break;
            case SWONG:
                this.transformFirstPersonItem(f / 2.0f, swingProgress);
                GlStateManager.rotate(swing * 30.0f / 2.0f, -swing, -0.0f, 9.0f);
                GlStateManager.rotate(swing * 40.0f, 1.0f, -swing / 2.0f, -0.0f);
                clickgui$animTranslate(mod, 0.0, 0.2f, 0.0);
                this.doBlockTransformations();
                break;
            case CHILL:
                this.transformFirstPersonItem(-0.25f, 1.0f + swing / 10.0f);
                GL11.glRotated(-swing * 25.0f, 1.0, 0.0, 0.0);
                this.doBlockTransformations();
                break;
            case KOMOREBI: {
                clickgui$animTranslate(mod, 0.41f, -0.25, -0.5555557);
                clickgui$animTranslate(mod, 0.0, 0.0, 0.0);
                GlStateManager.rotate(35.0f, 0.0f, 1.5f, 0.0f);
                float v16 = MathHelper.sin(swingProgress * swingProgress / 64.0f * (float) Math.PI);
                GlStateManager.rotate(v16 * -5.0f, 0.0f, 0.0f, 0.0f);
                GlStateManager.rotate(swing * -12.0f, 0.0f, 0.0f, 1.0f);
                GlStateManager.rotate(swing * -65.0f, 1.0f, 0.0f, 0.0f);
                this.doBlockTransformations();
                break;
            }
            case RHYS:
                this.transformFirstPersonItem(f, swingProgress);
                this.doBlockTransformations();
                clickgui$animTranslate(mod, -0.3f, -0.1f, -0.0);
                break;
            case ALLAH:
                this.transformFirstPersonItem(f, 0.0f);
                this.doBlockTransformations();
                break;
            // Syuto modes appended to Animations Test (see AnimationsTestModule.Mode):
            // Syuto sequence, then the vanilla block pose as in the source mod.
            case ETB:
                clickgui$syutoSequence(AnimationsTestModule.Mode.ETB, f, swingProgress);
                this.doBlockTransformations();
                break;
            case DORTWARE:
                clickgui$syutoSequence(AnimationsTestModule.Mode.DORTWARE, f, swingProgress);
                this.doBlockTransformations();
                break;
            case PLAIN:
                clickgui$syutoSequence(AnimationsTestModule.Mode.PLAIN, f, swingProgress);
                this.doBlockTransformations();
                break;
            case AVATAR:
                clickgui$syutoSequence(AnimationsTestModule.Mode.AVATAR, f, swingProgress);
                this.doBlockTransformations();
                break;
            case SWANG:
                clickgui$syutoSequence(AnimationsTestModule.Mode.SWANG, f, swingProgress);
                this.doBlockTransformations();
                break;
            case SWANK:
                clickgui$syutoSequence(AnimationsTestModule.Mode.SWANK, f, swingProgress);
                this.doBlockTransformations();
                break;
            case STYLES:
                clickgui$syutoSequence(AnimationsTestModule.Mode.STYLES, f, swingProgress);
                this.doBlockTransformations();
                break;
            case NUDGE:
                clickgui$syutoSequence(AnimationsTestModule.Mode.NUDGE, f, swingProgress);
                this.doBlockTransformations();
                break;
            case PUNCH:
                clickgui$syutoSequence(AnimationsTestModule.Mode.PUNCH, f, swingProgress);
                this.doBlockTransformations();
                break;
            case JIGSAW:
                clickgui$syutoSequence(AnimationsTestModule.Mode.JIGSAW, f, swingProgress);
                this.doBlockTransformations();
                break;
            case ROTATE:
                clickgui$syutoSequence(AnimationsTestModule.Mode.ROTATE, f, swingProgress);
                this.doBlockTransformations();
                break;
            case LUCKY:
                clickgui$syutoSequence(AnimationsTestModule.Mode.LUCKY, f, swingProgress);
                this.doBlockTransformations();
                break;
            case WIZZARD:
                clickgui$syutoSequence(AnimationsTestModule.Mode.WIZZARD, f, swingProgress);
                this.doBlockTransformations();
                break;
            case LENNOX:
                clickgui$syutoSequence(AnimationsTestModule.Mode.LENNOX, f, swingProgress);
                this.doBlockTransformations();
                break;
            case SLIDE:
                clickgui$syutoSequence(AnimationsTestModule.Mode.SLIDE, f, swingProgress);
                this.doBlockTransformations();
                break;
            // Miau modes (idle.miau Animations): their own transform/block pose, no vanilla doBlock.
            case STELLA:
                clickgui$miauTransform(-0.1f, swingProgress);
                GlStateManager.translate(-0.5f, 0.4f, -0.2f);
                GlStateManager.rotate(32.0f, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(-70.0f, 1.0f, 0.0f, 0.0f);
                GlStateManager.rotate(40.0f, 0.0f, 1.0f, 0.0f);
                break;
            case SHRED: {
                clickgui$miauTransform(f / 2.0f, swingProgress);
                float swingSin = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
                GlStateManager.rotate(swingSin * 15.0f, -swingSin, 0.0f, 9.0f);
                GlStateManager.rotate(swingSin * 40.0f, 1.0f, -swingSin * 0.5f, 0.0f);
                clickgui$miauDoBlock();
                float sneakingOffset = Minecraft.getMinecraft().thePlayer != null
                        && Minecraft.getMinecraft().thePlayer.isSneaking() ? -0.2f : 0.0f;
                GlStateManager.translate(-0.05f, sneakingOffset, 0.1f);
                break;
            }
            case MODE_1_7B:
                clickgui$miauTransform(f, swingProgress);
                clickgui$miauDoBlock();
                break;
            default:
                this.transformFirstPersonItem(f, swingProgress);
                break;
        }
    }

    /** Suppresses the vanilla doBlockTransformations() after a handled BLOCK branch. */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;doBlockTransformations()V"))
    private void clickgui$animBlock(ItemRenderer self) {
        if (this.blockTransformHandled) {
            this.blockTransformHandled = false;
            return;
        }
        this.doBlockTransformations();
    }

    /** Expo EAT/DRINK path (ordinal 1): transform(0.2, swing) + translate up. */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 1))
    private void clickgui$animEatTransform(ItemRenderer self, float f, float g) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod == null || !mod.isEnabled() || mod.mode() == AnimationsTestModule.Mode.NONE) {
            this.transformFirstPersonItem(f, g);
            return;
        }
        this.transformFirstPersonItem(0.2f, clickgui$animSwing());
        GlStateManager.translate(0.0f, 0.3f, 0.0f);
    }

    /** Expo BOW path (ordinal 3): transform(0.2, swing); the bow lift follows in animBow. */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 3))
    private void clickgui$animBowTransform(ItemRenderer self, float f, float g) {
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod == null || !mod.isEnabled() || mod.mode() == AnimationsTestModule.Mode.NONE) {
            this.transformFirstPersonItem(f, g);
            return;
        }
        this.transformFirstPersonItem(0.2f, clickgui$animSwing());
    }

    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;doBowTransformations(FLnet/minecraft/client/entity/AbstractClientPlayer;)V"))
    private void clickgui$animBow(ItemRenderer self, float partialTicks, AbstractClientPlayer player) {
        this.doBowTransformations(partialTicks, player);
        AnimationsTestModule mod = AnimationsTestModule.instance;
        if (mod != null && mod.isEnabled() && mod.mode() != AnimationsTestModule.Mode.NONE) {
            GlStateManager.translate(0.0f, 0.2f, 0.0f);
        }
    }
}
