package app.rugone.bgcontrol;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public final class MainActivity extends Activity {
    private static final int REQUEST_CODE = 4107;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LinearLayout root;
    private TextView status;
    private TextView output;
    private Runnable pendingAction;

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
        (requestCode, grantResult) -> {
            if (requestCode != REQUEST_CODE) return;
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                setStatus("Shizuku разрешён. Команды можно выполнять.");
                Runnable action = pendingAction;
                pendingAction = null;
                if (action != null) action.run();
            } else {
                pendingAction = null;
                setStatus("Разрешение Shizuku не предоставлено.");
            }
        };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Shizuku.addRequestPermissionResultListener(permissionListener);
        buildUi();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        executor.shutdownNow();
        super.onDestroy();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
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
        intro.setText("Автоматическое управление фоновыми ограничителями RugOne Xever 7. Команды выполняются самим приложением через Shizuku с ADB-привилегиями.");
        intro.setTextSize(14);
        intro.setPadding(0, dp(8), 0, dp(12));
        root.addView(intro);

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.addView(status);

        addButton("Открыть Shizuku", this::openShizuku);
        addButton("Разрешить доступ Shizuku", this::ensurePermission);
        addButton("Проверить состояние", () -> runCommands(new String[] {
            "dumpsys duraspeed status",
            "pm list packages -d | grep -i duraspeed",
            "pm list packages | grep -i com.pri.screenoff.killer",
            "dumpsys activity services com.pri.screenoff.killer",
            "dumpsys activity services | grep -i MBrain"
        }));

        heading("Отключение DuraSpeed");
        TextView warning = new TextView(this);
        warning.setText("Будут выполнены три команды: отключение пакета DuraSpeed для пользователя 0, выключение ScreenOffClean и установка PolicyLevel 1.");
        warning.setTextSize(13);
        root.addView(warning);
        addButton("Отключить DuraSpeed и применить настройки", () -> runCommands(new String[] {
            "pm disable-user --user 0 com.mediatek.duraspeed",
            "dumpsys duraspeed screenoffclean false",
            "dumpsys duraspeed policylevel 1"
        }));

        heading("Восстановление");
        addButton("Включить DuraSpeed и вернуть настройки", () -> runCommands(new String[] {
            "pm enable --user 0 com.mediatek.duraspeed",
            "dumpsys duraspeed screenoffclean true",
            "dumpsys duraspeed policylevel 6"
        }));

        heading("Результат выполнения");
        output = new TextView(this);
        output.setTextIsSelectable(true);
        output.setTextSize(12);
        output.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.addView(output, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        heading("Ограничения");
        TextView note = new TextView(this);
        note.setText("Shizuku должен быть запущен и авторизован. На Android 11+ его можно запустить через беспроводную отладку; после перезагрузки запуск обычно требуется повторить. ADB-привилегии не равны root: PriScreenOffKiller и MBrain здесь только диагностируются, их отключение не обещается. Значения ScreenOffClean и PolicyLevel на этом устройстве могут сбрасываться после перезагрузки.");
        note.setTextSize(13);
        root.addView(note);
    }

    private void refreshStatus() {
        if (status == null) return;
        if (!Shizuku.pingBinder()) {
            setStatus("Shizuku не запущен. Запусти службу в приложении Shizuku.");
        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            setStatus("Shizuku подключён: разрешение выдано.");
        } else {
            setStatus("Shizuku подключён, но приложению ещё не выдано разрешение.");
        }
    }

    private void ensurePermission() {
        if (!Shizuku.pingBinder()) {
            setStatus("Сначала запусти Shizuku. Затем вернись сюда.");
            openShizuku();
            return;
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            setStatus("Разрешение уже выдано.");
            return;
        }
        Shizuku.requestPermission(REQUEST_CODE);
        setStatus("Ожидаю подтверждение разрешения в Shizuku.");
    }

    private void runCommands(String[] commands) {
        if (!Shizuku.pingBinder()) {
            setStatus("Shizuku не запущен. Запусти его и повтори действие.");
            openShizuku();
            return;
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            pendingAction = () -> executeCommands(commands);
            ensurePermission();
            return;
        }
        executeCommands(commands);
    }

    private void executeCommands(String[] commands) {
        output.setText("Выполняю команды…");
        setStatus("Команды переданы Shizuku.");
        executor.execute(() -> {
            StringBuilder result = new StringBuilder();
            for (String command : commands) {
                result.append("$ ").append(command).append('\n');
                try {
                    Process process = startRemoteProcess(command + " 2>&1");
                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    try (InputStream in = process.getInputStream()) {
                        byte[] data = new byte[4096];
                        int count;
                        while ((count = in.read(data)) != -1) buffer.write(data, 0, count);
                    }
                    int exitCode = process.waitFor();
                    String text = buffer.toString(StandardCharsets.UTF_8.name()).trim();
                    if (!text.isEmpty()) result.append(text).append('\n');
                    result.append("Код завершения: ").append(exitCode).append("\n\n");
                } catch (Exception e) {
                    result.append("ОШИБКА: ").append(e.getClass().getSimpleName())
                        .append(": ").append(e.getMessage()).append("\n\n");
                }
            }
            runOnUiThread(() -> {
                output.setText(result.toString());
                setStatus("Выполнение завершено. Проверь вывод и коды завершения.");
            });
        });
    }


    // Shizuku API 13.1.5 keeps newProcess private; isolate the compatibility call here.
    private Process startRemoteProcess(String command) throws Exception {
        java.lang.reflect.Method method = Shizuku.class.getDeclaredMethod(
            "newProcess", String[].class, String[].class, String.class);
        method.setAccessible(true);
        return (Process) method.invoke(null,
            new String[] {"sh", "-c", command}, null, null);
    }

    private void openShizuku() {
        Intent launch = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (launch != null) {
            startActivity(launch);
        } else {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://shizuku.rikka.app/download/")));
            } catch (Exception ignored) {
                setStatus("Установи Shizuku с официального сайта shizuku.rikka.app.");
            }
        }
    }

    private void setStatus(String value) {
        if (status != null) status.setText(value);
    }

    private void heading(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(18);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(16), 0, dp(6));
        root.addView(t);
    }

    private void addButton(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        root.addView(b, lp);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}