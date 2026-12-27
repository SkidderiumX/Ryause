import omg.depchaivl.ryause.script.ScriptText;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Offline check: does Ryause's script safety scan (ScriptText.isSafe) accept a script?
 *
 * Usage: java SafeCheck <script.java> [script.java ...]
 * Exit code 0 = every file safe, 1 = at least one blocked (or bad usage).
 * Normally run via check-safe.ps1, which compiles this against the real
 * ScriptText.java from the client sources plus the stub in stubs/.
 */
public class SafeCheck {
    public static void main(String[] a) throws Exception {
        if (a.length == 0) {
            System.err.println("usage: SafeCheck <script.java> [script.java ...]");
            System.exit(1);
        }
        boolean allSafe = true;
        for (String p : a) {
            String s = new String(Files.readAllBytes(Paths.get(p)), StandardCharsets.UTF_8);
            boolean safe = ScriptText.isSafe(s, false);
            System.out.println(p + " -> isSafe=" + safe);
            if (!safe) allSafe = false;
        }
        if (!allSafe) System.exit(1);
    }
}
