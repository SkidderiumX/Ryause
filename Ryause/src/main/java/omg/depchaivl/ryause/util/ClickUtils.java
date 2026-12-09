package omg.depchaivl.ryause.util;

import omg.depchaivl.ryause.client.MiddleClickFriends;
import net.minecraftforge.client.event.MouseEvent;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.List;

public final class ClickUtils {
    private static final List<Long> leftClicks = new ArrayList<Long>();
    private static final List<Long> attackClicks = new ArrayList<Long>();
    private static final List<Long> rightClicks = new ArrayList<Long>();
    private static final List<Long> useClicks = new ArrayList<Long>();
    public static final TimerUtils leftClickTimer = new TimerUtils();
    public static final TimerUtils attackClickTimer = new TimerUtils();
    public static final TimerUtils rightClickTimer = new TimerUtils();
    public static final TimerUtils useClickTimer = new TimerUtils();

    private ClickUtils() {
    }

    public static void onMouse(MouseEvent e) {
        if (!e.buttonstate) {
            return;
        }
        if (e.button == 0) {
            onLeftClick();
        } else if (e.button == 1) {
            onRightClick();
        } else {
            MiddleClickFriends.onMouse(e);
        }
    }

    public static void onLeftClick() {
        leftClickTimer.reset();
        leftClicks.add(leftClickTimer.get());
    }

    public static void onAttackClick() {
        attackClickTimer.reset();
        attackClicks.add(attackClickTimer.get());
    }

    public static void onRightClick() {
        rightClickTimer.reset();
        rightClicks.add(rightClickTimer.get());
    }

    public static void onUseClick() {
        useClickTimer.reset();
        useClicks.add(useClickTimer.get());
    }

    public static boolean leftDown() {
        return Mouse.isButtonDown(0) || !attackClickTimer.passed(50L);
    }

    public static boolean rightDown() {
        return Mouse.isButtonDown(1) || !useClickTimer.passed(50L);
    }

    public static int leftCps() {
        prune(leftClicks);
        return leftClicks.size();
    }

    public static int totalLeftCps() {
        prune(leftClicks);
        prune(attackClicks);
        return leftClicks.size() + attackClicks.size();
    }

    public static int rightCps() {
        prune(rightClicks);
        return rightClicks.size();
    }

    public static int totalRightCps() {
        prune(rightClicks);
        prune(useClicks);
        return rightClicks.size() + useClicks.size();
    }

    private static void prune(List<Long> list) {
        long l = System.currentTimeMillis() - 1000L;
        list.removeIf(t -> t < l);
    }
}
