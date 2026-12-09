package omg.depchaivl.ryause.module.backtracktest;

import omg.depchaivl.ryause.client.Profiles;
import omg.depchaivl.ryause.module.setting.Setting;

public class RangeSetting extends Setting {
    public String prefix;
    public String suffix;
    public double min;
    public double max;
    public double defaultMin;
    public double defaultMax;
    public double step;
    public String desc;

    public RangeSetting(String name, String suffix, double min, double max,
                        double defaultMin, double defaultMax, double step, String desc) {
        super(name);
        this.prefix = "";
        this.suffix = suffix == null ? "" : suffix;
        this.min = min;
        this.max = max;
        this.defaultMin = defaultMin;
        this.defaultMax = defaultMax;
        this.step = step <= 0.0D ? 0.1D : step;
        this.desc = desc;
    }

    public double getMinimum() {
        return this.defaultMin;
    }

    public double getMaximum() {
        return this.defaultMax;
    }

    public void setMinimum(double value) {
        this.defaultMin = this.snap(Math.min(value, this.defaultMax));
        Profiles.markModified();
    }

    public void setMaximum(double value) {
        this.defaultMax = this.snap(Math.max(value, this.defaultMin));
        Profiles.markModified();
    }

    public void set(double minimum, double maximum) {
        double low = Math.min(minimum, maximum);
        double high = Math.max(minimum, maximum);
        this.defaultMin = this.snap(Math.max(this.min, low));
        this.defaultMax = this.snap(Math.min(this.max, high));
        Profiles.markModified();
    }

    public double getMin() {
        return this.min;
    }

    public double getMax() {
        return this.max;
    }

    private double snap(double value) {
        double clamped = Math.max(this.min, Math.min(this.max, value));
        return Math.round(clamped / this.step) * this.step;
    }

    public String getDisplay() {
        return format(this.defaultMin) + "-" + format(this.defaultMax) + this.suffix;
    }

    private static String format(double value) {
        return value == Math.floor(value) ? Long.toString((long) value) : Double.toString(value);
    }
}
