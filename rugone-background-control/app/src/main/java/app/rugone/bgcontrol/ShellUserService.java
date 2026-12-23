package app.rugone.bgcontrol;

import android.os.RemoteException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public final class ShellUserService extends IBackgroundService.Stub {
    private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
        "id",
        "getprop ro.build.version.release",
        "dumpsys duraspeed status",
        "pm list packages -d | grep -i duraspeed",
        "pm list packages | grep -i com.pri.screenoff.killer",
        "dumpsys activity services com.pri.screenoff.killer",
        "dumpsys activity services | grep -i MBrain",
        "pm disable-user --user 0 com.mediatek.duraspeed",
        "dumpsys duraspeed screenoffclean false",
        "dumpsys duraspeed policylevel 1",
        "pm enable --user 0 com.mediatek.duraspeed",
        "dumpsys duraspeed screenoffclean true",
        "dumpsys duraspeed policylevel 6"
    ));

    public ShellUserService() { }

    @Override
    public String execute(String command) throws RemoteException {
        if (command == null || !ALLOWED.contains(command)) {
            throw new RemoteException("Command is not in the app allow-list");
        }
        Process process = null;
        try {
            process = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() < 12000) output.append(line).append('\n');
                }
            }
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "TIMEOUT: " + command;
            }
            return "$ " + command + "\n" + output + "exit=" + process.exitValue();
        } catch (Exception e) {
            return "$ " + command + "\nERROR: " + e;
        } finally {
            if (process != null) process.destroy();
        }
    }

    @Override public void destroy() { System.exit(0); }
}
