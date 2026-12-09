package omg.depchaivl.ryause.module.backtracktest;

public final class BacktrackEntityState implements IBacktrackEntityState {
    private double trueX;
    private double trueY;
    private double trueZ;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private boolean hasTruePosition;

    @Override
    public double getBacktrackTrueX() {
        return trueX;
    }

    @Override
    public void setBacktrackTrueX(double value) {
        this.trueX = value;
    }

    @Override
    public double getBacktrackTrueY() {
        return trueY;
    }

    @Override
    public void setBacktrackTrueY(double value) {
        this.trueY = value;
    }

    @Override
    public double getBacktrackTrueZ() {
        return trueZ;
    }

    @Override
    public void setBacktrackTrueZ(double value) {
        this.trueZ = value;
    }

    @Override
    public double getBacktrackLerpX() {
        return lerpX;
    }

    @Override
    public void setBacktrackLerpX(double value) {
        this.lerpX = value;
    }

    @Override
    public double getBacktrackLerpY() {
        return lerpY;
    }

    @Override
    public void setBacktrackLerpY(double value) {
        this.lerpY = value;
    }

    @Override
    public double getBacktrackLerpZ() {
        return lerpZ;
    }

    @Override
    public void setBacktrackLerpZ(double value) {
        this.lerpZ = value;
    }

    @Override
    public boolean hasBacktrackTruePosition() {
        return hasTruePosition;
    }

    @Override
    public void setBacktrackTruePosition(boolean value) {
        this.hasTruePosition = value;
    }
}
