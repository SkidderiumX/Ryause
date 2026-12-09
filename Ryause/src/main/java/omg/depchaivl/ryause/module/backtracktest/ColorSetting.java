package omg.depchaivl.ryause.module.backtracktest;

import omg.depchaivl.ryause.client.Profiles;
import omg.depchaivl.ryause.module.setting.Setting;

public class ColorSetting extends Setting {
    public int red;
    public int green;
    public int blue;
    public int alpha;

    public ColorSetting(String name, int red, int green, int blue) {
        this(name, red, green, blue, 255);
    }

    public ColorSetting(String name, int red, int green, int blue, int alpha) {
        super(name);
        this.set(red, green, blue, alpha);
    }

    public ColorSetting(GroupSetting group, String name, int red, int green, int blue) {
        this(name, red, green, blue, 255);
    }

    public ColorSetting(GroupSetting group, String name, int red, int green, int blue, int alpha) {
        this(name, red, green, blue, alpha);
    }

    public void set(int red, int green, int blue, int alpha) {
        this.red = clamp(red);
        this.green = clamp(green);
        this.blue = clamp(blue);
        this.alpha = clamp(alpha);
    }

    public void setChannel(int channel, int value) {
        value = clamp(value);
        if (channel == 0) {
            this.red = value;
        } else if (channel == 1) {
            this.green = value;
        } else if (channel == 2) {
            this.blue = value;
        } else {
            this.alpha = value;
        }
        Profiles.markModified();
    }

    public int getChannel(int channel) {
        return channel == 0 ? this.red : channel == 1 ? this.green : channel == 2 ? this.blue : this.alpha;
    }

    public int getRed() {
        return this.red;
    }

    public int getGreen() {
        return this.green;
    }

    public int getBlue() {
        return this.blue;
    }

    public int getAlpha() {
        return this.alpha;
    }

    public int getRGB() {
        return this.alpha << 24 | this.red << 16 | this.green << 8 | this.blue;
    }

    public void setRGB(int rgb) {
        this.set(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, rgb >>> 24);
    }

    public String getDisplay() {
        return String.format("%02X%02X%02X", this.red, this.green, this.blue);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
