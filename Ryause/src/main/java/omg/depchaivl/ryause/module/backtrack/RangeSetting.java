package omg.depchaivl.ryause.module.backtrack;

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
        // Round the snapped value too: 90 * 0.1 is 9.000000000000002 in binary FP.
        return Math.round(Math.round(clamped / this.step) * this.step * 1000.0) / 1000.0;
    }

    public String getDisplay() {
        return format(this.defaultMin) + "-" + format(this.defaultMax) + this.suffix;
    }

    private static String format(double value) {
        // Values loaded from profiles may carry FP residue (9.0000000004);
        // round to 3 decimals like SliderSetting so integers print cleanly.
        double d = Math.round(value * 1000.0) / 1000.0;
        return d == Math.floor(d) ? Long.toString((long) d) : Double.toString(d);
    }
}
