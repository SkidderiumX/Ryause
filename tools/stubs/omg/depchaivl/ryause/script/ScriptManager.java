package omg.depchaivl.ryause.script;

import java.util.Arrays;
import java.util.HashSet;

/**
 * Stub for offline SafeCheck runs: only the BLOCKED list that ScriptText.isSafe
 * consults. Copied from ScriptManager.BLOCKED in
 * Ryause/src/main/java/omg/depchaivl/ryause/script/ScriptManager.java —
 * keep in sync whenever that list changes there.
 */
public class ScriptManager {
    public static final HashSet<String> BLOCKED = new HashSet<String>(Arrays.asList("getClass", ".getSuperclass",
            ".getStackTrace", "ClassLoader(", ".getDeclaredField", ".getField", "ProcessBuilder:", ".getDeclaredMethod",
            "java.", "Package:", "Package.", "sun.", "Runtime.", "System.", "Class:", "Runtime:", "System:", "Class.",
            "com.", ".getConstructor", "printStackTrace", ".getMethod", "Thread:", "jdk.", ".getDeclaredConstructor",
            "ClassLoader:", ".getPackage", "StackWalker:", "javax.", "ClassLoader.", "StackWalker.", "Thread.",
            "ProcessBuilder("));
}
