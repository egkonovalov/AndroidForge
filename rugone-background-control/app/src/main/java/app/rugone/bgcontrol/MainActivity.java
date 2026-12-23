package app.rugone.bgcontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

public final class MainActivity extends Activity {
    private static final int REQUEST_SHIZUKU = 42;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView connection, output;
    private IBackgroundService shellService;
    private boolean binding;

    private final Shizuku.OnBinderReceivedListener binderReceived = this::refreshConnection;
    private final Shizuku.OnBinderDeadListener binderDead = () -> runOnUiThread(() -> {
        shellService = null;
        connection.setText("Shizuku отключён. Запусти службу Shizuku и подключись снова.");
    });
    private final Shizuku.OnRequestPermissionResultListener permissionListener = (requestCode, grantResult) -> {
        if (requestCode == REQUEST_SHIZUKU) {
            if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) bindShellService();
            else setStatus("Доступ Shizuku не предоставлен.");
        }
    };
    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            shellService = IBackgroundService.Stub.asInterface(service);
            binding = false;
            setStatus("Подключено через Shizuku (UID " + Shizuku.getUid() + ").");
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            shellService = null;
            binding = false;
            setStatus("Служба Shizuku отключилась.");
        }
    };

    private Shizuku.UserServiceArgs serviceArgs() {
        return new Shizuku.UserServiceArgs(new ComponentName(this, ShellUserService.class))
                .daemon(false).tag("rugone-background-control").version(1);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        Shizuku.addBinderReceivedListenerSticky(binderReceived);
        Shizuku.addBinderDeadListener(binderDead);
        Shizuku.addRequestPermissionResultListener(permissionListener);
        refreshConnection();
    }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceived);
        Shizuku.removeBinderDeadListener(binderDead);
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        if (binding) {
            try { Shizuku.unbindUserService(serviceArgs(), serviceConnection, true); }
            catch (Throwable ignored) { }
        }
        worker.shutdownNow();
        super.onDestroy();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);
        setContentView(scroll);

        TextView title = new TextView(this);
        title.setText("RugOne Background Control");
        title.setTextSize(23);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setText("Управление DuraSpeed на RugOne Xever 7. Нужна запущенная Shizuku и выданное этому приложению разрешение.");
        intro.setTextSize(14);
        intro.setPadding(0, dp(8), 0, dp(12));
        root.addView(intro);

        connection = new TextView(this);
        connection.setText("Проверка Shizuku…");
        connection.setTextSize(14);
        connection.setPadding(0, 0, 0, dp(12));
        root.addView(connection);

        addButton(root, "Подключить Shizuku", this::connectShizuku);
        addButton(root, "Проверить состояние", () -> runCommands("Диагностика", diagnosticCommands()));
        addButton(root, "Применить настройки DuraSpeed", () -> confirm(
                "Применить настройки?",
                "Отключить пакет DuraSpeed, установить ScreenOffClean=false и PolicyLevel=1. PriScreenOffKiller и MBrain не отключаются.",
                () -> runCommands("Применение настроек", applyCommands())));
        addButton(root, "Восстановить настройки DuraSpeed", () -> confirm(
                "Восстановить настройки?",
                "Включить DuraSpeed, установить ScreenOffClean=true и PolicyLevel=6 (значения по умолчанию, ранее наблюдавшиеся на этом RugOne).",
                () -> runCommands("Восстановление", restoreCommands())));

        TextView note = new TextView(this);
        note.setText("Без root приложение не может гарантировать отключение всех OEM-механизмов. PriScreenOffKiller и MBrain только диагностируются. После перезагрузки на нерутованном устройстве Shizuku обычно нужно запускать заново; команды не выполняются автоматически при загрузке.");
        note.setTextSize(13);
        note.setPadding(0, dp(12), 0, dp(12));
        root.addView(note);

        TextView logTitle = new TextView(this);
        logTitle.setText("Журнал");
        logTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        logTitle.setTextSize(18);
        root.addView(logTitle);

        output = new TextView(this);
        output.setTextIsSelectable(true);
        output.setTextSize(12);
        output.setTypeface(Typeface.MONOSPACE);
        output.setPadding(0, dp(8), 0, dp(20));
        root.addView(output);
    }

    private void addButton(LinearLayout root, String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(7);
        root.addView(button, lp);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void refreshConnection() {
        runOnUiThread(() -> {
            try {
                if (!Shizuku.pingBinder()) setStatus("Shizuku не запущен. Запусти Shizuku и вернись сюда.");
                else if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED)
                    setStatus("Shizuku доступен. Нажми «Подключить Shizuku».");
                else setStatus("Shizuku запущен, но приложению ещё не выдано разрешение.");
            } catch (Throwable e) { setStatus("Ожидаю Shizuku: " + e.getMessage()); }
        });
    }

    private void connectShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                setStatus("Сначала запусти Shizuku. Без root можно использовать беспроводную отладку.");
                return;
            }
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(REQUEST_SHIZUKU);
                setStatus("Ожидаю разрешение Shizuku…");
                return;
            }
            bindShellService();
        } catch (Throwable e) { setStatus("Ошибка Shizuku: " + e); }
    }

    private void bindShellService() {
        if (binding || shellService != null) return;
        try {
            binding = true;
            Shizuku.bindUserService(serviceArgs(), serviceConnection);
            setStatus("Подключаю shell-службу…");
        } catch (Throwable e) {
            binding = false;
            setStatus("Не удалось подключить shell-службу: " + e);
        }
    }

    private void confirm(String title, String message, Runnable yes) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Продолжить", (d, w) -> yes.run()).show();
    }

    private List<String> diagnosticCommands() {
        List<String> c = new ArrayList<>();
        c.add("id");
        c.add("getprop ro.build.version.release");
        c.add("dumpsys duraspeed status");
        c.add("pm list packages -d | grep -i duraspeed");
        c.add("pm list packages | grep -i com.pri.screenoff.killer");
        c.add("dumpsys activity services com.pri.screenoff.killer");
        c.add("dumpsys activity services | grep -i MBrain");
        return c;
    }

    private List<String> applyCommands() {
        List<String> c = new ArrayList<>();
        c.add("pm disable-user --user 0 com.mediatek.duraspeed");
        c.add("dumpsys duraspeed screenoffclean false");
        c.add("dumpsys duraspeed policylevel 1");
        return c;
    }

    private List<String> restoreCommands() {
        List<String> c = new ArrayList<>();
        c.add("pm enable --user 0 com.mediatek.duraspeed");
        c.add("dumpsys duraspeed screenoffclean true");
        c.add("dumpsys duraspeed policylevel 6");
        return c;
    }

    private void runCommands(String heading, List<String> commands) {
        if (shellService == null) {
            connectShizuku();
            setStatus("Сначала подключи Shizuku, затем повтори действие.");
            return;
        }
        setStatus("Выполняю: " + heading);
        worker.execute(() -> {
            StringBuilder result = new StringBuilder(heading).append("\n\n");
            for (String command : commands) {
                try { result.append(shellService.execute(command)).append("\n\n"); }
                catch (RemoteException e) {
                    result.append("$ ").append(command).append("\nERROR: ").append(e).append("\n\n");
                    break;
                }
            }
            String text = result.toString();
            runOnUiThread(() -> {
                output.setText(text);
                setStatus("Готово. Проверь вывод журнала.");
            });
        });
    }

    private void setStatus(String text) {
        runOnUiThread(() -> { if (connection != null) connection.setText(text); });
    }
}
