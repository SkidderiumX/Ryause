package omg.depchaivl.ryause.module.backtrack;

public final strictfp class BacktrackMath {
    private BacktrackMath() {
    }

    public static strictfp float floatDistance(float first, float second) {
        int a = Float.floatToRawIntBits(first) & 2147483647;
        int b = Float.floatToRawIntBits(second) & 2147483647;
        if (a == 2139095040 || b == 2139095040) {
            return Float.POSITIVE_INFINITY;
        }
        if (a <= 2139095040 && b <= 2139095040) {
            double x = (double) first;
            double y = (double) second;
            return (float) Math.sqrt(x * x + y * y);
        }
        return Float.NaN;
    }

    public static strictfp int truncateInt(float value) {
        return !Float.isNaN(value) && !(value >= 2.1474836E9F) && !(value < -2.1474836E9F)
                ? (int) value : Integer.MIN_VALUE;
    }

    public static strictfp int truncateInt(double value) {
        return !Double.isNaN(value) && !(value >= 2.1474836E9F) && !(value < -2.1474836E9F)
                ? (int) value : Integer.MIN_VALUE;
    }

    public static strictfp long truncateLong(float value) {
        return !Float.isNaN(value) && !((double) value >= 9.223372E18F) && !((double) value < -9.223372E18F)
                ? (long) value : Long.MIN_VALUE;
    }

    public static strictfp long truncateLong(double value) {
        return !Double.isNaN(value) && !(value >= 9.223372E18F) && !(value < -9.223372E18F)
                ? (long) value : Long.MIN_VALUE;
    }

    public static strictfp float ceiling(float value) {
        return (float) Math.ceil(value);
    }
}
