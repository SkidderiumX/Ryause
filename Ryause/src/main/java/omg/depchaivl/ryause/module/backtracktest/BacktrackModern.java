package omg.depchaivl.ryause.module.backtracktest;

import java.awt.Color;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.util.Vec3;
import omg.depchaivl.ryause.module.HudModule;
import omg.depchaivl.ryause.module.setting.ButtonSetting;
import omg.depchaivl.ryause.module.setting.Setting;
import omg.depchaivl.ryause.module.setting.SliderSetting;

public final strictfp class BacktrackModern {
    private final WeaponPolicy weapons = WeaponPolicy.SHARED;
    private final BacktrackTestModule owner;
    private EntityPlayer target;
    private boolean active;
    private boolean disableOnHit;
    private boolean absolute;
    private boolean hasYaw;
    private boolean render;
    private int targetId;
    private int selfId;
    private int cooldown;
    private int delayedSequence;
    private int releasedSequence;
    private int teleportSequence;
    private int interpolation;
    private long delay;
    private Vec3 offset = zero();
    private Vec3 previous = zero();
    private Vec3 current = zero();
    private Vec3 desired = zero();
    private float delayedYaw;
    private float previousYaw;
    private float currentYaw;
    private float desiredYaw;

    private final SliderSetting minDelay = slider("Min Delay", "ms", 100.0D, 10.0D, 1000.0D, 1.0D);
    private final SliderSetting maxDelay = slider("Max Delay", "ms", 100.0D, 10.0D, 1000.0D, 1.0D);
    private final RangeSetting activeRange =
            new RangeSetting("Active Range", "", 0.0D, 12.0D, 2.0D, 5.0D, 0.1D, "Target distance");
    private final SliderSetting maxHurtTime = slider("Maximum hurt time", "", 10.0D, 1.0D, 10.0D, 1.0D);
    private final SliderSetting cooldownSetting = slider("Cooldown", "ms", 250.0D, 0.0D, 5000.0D, 50.0D);
    private final ButtonSetting flushWhenHit = new ButtonSetting("Flush when hit", false);
    private final GroupSetting indicator = new GroupSetting("Indicator");
    private final ButtonSetting renderPosition = new ButtonSetting("Enabled", false);
    private final SliderSetting colorMode = mode("Color mode", 1, new String[]{"Custom", "HUD"});
    private final ColorSetting indicatorColor = new ColorSetting("Indicator color", 252, 252, 252, 255);
    private final GroupSetting conditions = new GroupSetting("Conditions");
    private final ButtonSetting mousePressed = new ButtonSetting("Left Click", false);
    private final ButtonSetting holdingWeapon = new ButtonSetting("Holding weapon", false);

    public BacktrackModern(BacktrackTestModule owner) {
        this.owner = owner;
        owner.registerSetting(this.minDelay);
        owner.registerSetting(this.maxDelay);
        owner.registerSetting(this.activeRange);
        owner.registerSetting(this.maxHurtTime);
        owner.registerSetting(this.cooldownSetting);
        owner.registerSetting(this.flushWhenHit);
        owner.registerSetting(this.indicator);
        owner.registerSetting(this.renderPosition);
        owner.registerSetting(this.colorMode);
        owner.registerSetting(this.indicatorColor);
        owner.registerSetting(this.conditions);
        owner.registerSetting(this.mousePressed);
        owner.registerSetting(this.holdingWeapon);
    }

    public void setSettingsVisible(final boolean visible) {
        Setting[] settings = this.settings();
        for (Setting setting : settings) {
            setting.visibility = () -> visible;
        }
        this.colorMode.visibility = () -> visible && this.renderPosition.isToggled();
        this.indicatorColor.visibility = () -> visible && this.renderPosition.isToggled()
                && (int) this.colorMode.getInput() == 0;
    }

    private Setting[] settings() {
        return new Setting[]{this.minDelay, this.maxDelay, this.activeRange, this.maxHurtTime,
                this.cooldownSetting, this.flushWhenHit, this.indicator, this.renderPosition,
                this.colorMode, this.indicatorColor, this.conditions, this.mousePressed, this.holdingWeapon};
    }

    int getIndicatorColor() {
        return (int) this.colorMode.getInput() == 1
                ? HudModule.theme.getRGB(0.0D)
                : this.indicatorColor.getRGB();
    }

    public synchronized boolean isActive() {
        return this.active;
    }

    public EntityPlayer getTarget() {
        return this.active ? this.target : null;
    }

    public Vec3 getTargetPosition() {
        return this.active ? this.desired : null;
    }

    public synchronized int getCurrentDelay() {
        return this.active ? (int) this.delay : (int) Math.max(this.minDelay.getInput(), this.maxDelay.getInput());
    }

    public String getInfo() {
        return this.getCurrentDelay() + "ms";
    }

    public synchronized void reset(boolean replay) {
        this.clear();
        this.target = null;
        BacktrackTestModule.shouldLag = false;
        this.owner.packetQueue().clear(replay);
    }

    private float number(String key) {
        if ("max_hurt_time".equals(key)) {
            return (float) this.maxHurtTime.getInput();
        }
        if ("cooldown".equals(key)) {
            return (float) (this.cooldownSetting.getInput() / 50.0D);
        }
        throw new IllegalArgumentException(key);
    }

    private boolean flag(String key) {
        if ("require_mouse_pressed".equals(key)) {
            return this.mousePressed.isToggled();
        }
        if ("require_weapon".equals(key)) {
            return this.holdingWeapon.isToggled();
        }
        if ("flush_on_hit".equals(key)) {
            return this.flushWhenHit.isToggled();
        }
        if ("render_remote_pos".equals(key)) {
            return this.renderPosition.isToggled();
        }
        throw new IllegalArgumentException(key);
    }

    public strictfp boolean listens(int type) {
        return type == 2 || type == 6 || type == 18;
    }

    public strictfp synchronized void onEvent(ClientContext context, SemanticEvent event) {
        if (event.type == 2) {
            this.packet(event);
            return;
        }
        if (event.type == 6) {
            if (this.render) {
                RemoteBoxRenderer.draw(event, this.previous, this.current,
                        this.previousYaw, this.currentYaw, true, true, 1.0F,
                        new Color(this.getIndicatorColor()));
            }
            return;
        }
        if (this.cooldown <= 0 || --this.cooldown == 0) {
            EntityPlayer target = GameplayHelper.target();
            this.target = target;
            float low = (float) this.activeRange.getMinimum();
            float high = (float) this.activeRange.getMaximum();
            boolean allowed = context.inputReady()
                    && (!this.flag("require_mouse_pressed") || AttackInput.pressed(context))
                    && (!this.flag("require_weapon") || this.weapons.isWeapon(context.player()))
                    && context.player().ticksExisted - context.player().getLastAttackerTime() <= 20
                    && target != null
                    && !((float) target.hurtTime > this.number("max_hurt_time"))
                    && !((double) (low * low) > GameplayHelper.targetDistanceSquared())
                    && !(GameplayHelper.targetDistanceSquared() > (double) (high * high));
            if (!allowed) {
                if (this.active) {
                    this.cooldown = MiauMath.truncateInt(this.number("cooldown"));
                }
                this.active = this.render = false;
                return;
            }
            Vec3 self = TimingAccess.position(context.player());
            Vec3 server = TimingAccess.server(target);
            int oldId = this.targetId;
            this.targetId = target.getEntityId();
            this.selfId = context.player().getEntityId();
            this.disableOnHit = this.flag("flush_on_hit");
            if (!this.active) {
                if (!(0.01D < RotationMath.distance(self, server)
                        - RotationMath.distance(self, TimingAccess.position(target)))) {
                    this.render = false;
                } else {
                    this.rollDelay();
                    this.active = true;
                    this.offset = zero();
                    this.absolute = this.hasYaw = false;
                    this.previous = this.current = this.desired = TimingAccess.position(target);
                    this.previousYaw = this.currentYaw = this.desiredYaw = target.rotationYaw;
                    this.render = this.flag("render_remote_pos");
                }
            } else {
                Vec3 candidate = this.absolute ? this.offset : this.offset.add(server);
                if (!(-0.05D > metric(self, server, candidate)) && oldId == this.targetId) {
                    this.updatePosition(candidate, this.hasYaw ? this.delayedYaw : target.rotationYaw);
                } else {
                    this.offset = zero();
                    this.absolute = this.hasYaw = false;
                    this.active = this.render = false;
                    this.cooldown = MiauMath.truncateInt(this.number("cooldown"));
                }
            }
        }
    }

    private void rollDelay() {
        int minimum = (int) Math.min(this.minDelay.getInput(), this.maxDelay.getInput());
        int maximum = (int) Math.max(this.minDelay.getInput(), this.maxDelay.getInput());
        this.delay = minimum == maximum
                ? minimum
                : minimum + (int) (Math.random() * (maximum - minimum + 1));
    }

    public static strictfp double metric(Vec3 self, Vec3 server, Vec3 delayed) {
        return RotationMath.distance(self, delayed) - RotationMath.distance(self, server);
    }

    public synchronized strictfp void packet(SemanticEvent event) {
        if (!this.active) {
            return;
        }
        if (event.packet instanceof S19PacketEntityStatus) {
            if (PacketAccess.statusId((S19PacketEntityStatus) event.packet) == this.targetId) {
                event.dispatchMode = 3;
                return;
            }
        } else if (event.packet instanceof S06PacketUpdateHealth
                || event.packet instanceof S29PacketSoundEffect) {
            event.dispatchMode = 3;
            return;
        }
        if (event.packet instanceof S12PacketEntityVelocity) {
            if (this.disableOnHit && ((S12PacketEntityVelocity) event.packet).getEntityID() == this.selfId) {
                this.active = false;
                return;
            }
        } else if (event.packet instanceof S08PacketPlayerPosLook) {
            this.active = false;
            return;
        }
        if (event.packetAgeMillis <= this.delay) {
            event.dispatchMode = 1;
            if (event.packetSequence > this.delayedSequence) {
                this.delayedSequence = event.packetSequence;
                this.publish(event, false);
            }
        } else if (event.dispatchMode == 0 && event.packetSequence > this.releasedSequence) {
            this.publish(event, true);
            this.releasedSequence = event.packetSequence;
        }
    }

    private strictfp void publish(SemanticEvent event, boolean reconcile) {
        if (!reconcile || this.teleportSequence <= event.packetSequence) {
            boolean relative = event.packet instanceof S14PacketEntity;
            if (relative || event.packet instanceof S18PacketEntityTeleport) {
                S14PacketEntity move = relative ? (S14PacketEntity) event.packet : null;
                S18PacketEntityTeleport teleport = relative ? null : (S18PacketEntityTeleport) event.packet;
                if ((relative ? PacketAccess.relativeId(move) : teleport.getEntityId()) == this.targetId) {
                    Vec3 value = relative
                            ? new Vec3(move.func_149062_c() * 0.03125D,
                            move.func_149061_d() * 0.03125D,
                            move.func_149064_e() * 0.03125D)
                            : new Vec3(teleport.getX() * 0.03125D,
                            teleport.getY() * 0.03125D,
                            teleport.getZ() * 0.03125D);
                    if (reconcile) {
                        this.offset = this.offset.subtract(value);
                        if (!relative) {
                            this.absolute = false;
                        }
                    } else {
                        if (relative) {
                            this.offset = this.offset.add(value);
                            if (!move.func_149060_h()) {
                                return;
                            }
                        } else {
                            this.offset = value;
                            this.absolute = true;
                        }
                        this.delayedYaw = (float) (relative ? move.func_149066_f() : teleport.getYaw())
                                * 360.0F * 0.00390625F;
                        this.hasYaw = true;
                        if (!relative) {
                            this.teleportSequence = event.packetSequence;
                        }
                    }
                }
            }
        }
    }

    private strictfp void updatePosition(Vec3 position, float yaw) {
        if (!sameBits(this.desired, position) || yaw != this.desiredYaw) {
            this.interpolation = 3;
        }
        this.desired = position;
        this.previous = this.current;
        this.previousYaw = this.currentYaw;
        this.desiredYaw = yaw;
        if (this.interpolation < 1) {
            this.current = position;
        } else {
            double fraction = 1.0D / this.interpolation;
            this.current = this.current.add(PredictionGeometry.scale(position.subtract(this.current), fraction));
            yaw = (float) (RotationMath.wrap(this.desiredYaw - this.currentYaw) * fraction) + this.currentYaw;
            this.interpolation--;
        }
        this.currentYaw = yaw;
    }

    private static strictfp boolean sameBits(Vec3 first, Vec3 second) {
        return Double.doubleToRawLongBits(first.xCoord) == Double.doubleToRawLongBits(second.xCoord)
                && Double.doubleToRawLongBits(first.yCoord) == Double.doubleToRawLongBits(second.yCoord)
                && Double.doubleToRawLongBits(first.zCoord) == Double.doubleToRawLongBits(second.zCoord);
    }

    private static strictfp Vec3 zero() {
        return new Vec3(0.0D, 0.0D, 0.0D);
    }

    public strictfp synchronized void onWorldUnload(ClientContext context) {
        this.clear();
    }

    private strictfp void clear() {
        this.active = this.disableOnHit = this.absolute = this.hasYaw = this.render = false;
        this.targetId = this.selfId = this.cooldown = this.delayedSequence = 0;
        this.releasedSequence = this.teleportSequence = this.interpolation = 0;
        this.delay = 0L;
        this.offset = this.previous = this.current = this.desired = zero();
        this.delayedYaw = this.previousYaw = this.currentYaw = this.desiredYaw = 0.0F;
    }

    private static SliderSetting slider(String name, String suffix, double value,
                                        double min, double max, double step) {
        return new SliderSetting(name, "", suffix, value, min, max, step, null, null);
    }

    private static SliderSetting mode(String name, int value, String[] options) {
        return new SliderSetting(name, "", "", value, 0, options.length - 1, 1, options, null);
    }
}
