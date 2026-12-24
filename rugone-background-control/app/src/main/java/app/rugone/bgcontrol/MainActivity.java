package app.rugone.bgcontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.text.InputType;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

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
        intro.setText("Диагностика и адресная настройка фоновых ограничений Android. Команды выполняются через Shizuku с ADB-привилегиями; root не требуется. Доступность команд зависит от прошивки.");
        intro.setTextSize(14);
        intro.setPadding(0, dp(8), 0, dp(12));
        root.addView(intro);

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.addView(status);

        addButton("Руководство пользователя", this::showManual);
        addButton("Открыть Shizuku", this::openShizuku);
        addButton("Разрешить доступ Shizuku", this::ensurePermission);
        addButton("Проверить состояние", () -> runCommands(new String[] {
            "dumpsys duraspeed status",
            "pm list packages -d | grep -i duraspeed",
            "pm list packages | grep -i com.pri.screenoff.killer",
            "dumpsys activity services com.pri.screenoff.killer",
            "dumpsys activity services | grep -i MBrain",
            "pm list packages | grep -Ei 'sysresmon|resmon|prikill'",
            "dumpsys activity services | grep -Ei 'PrizeKillManagerService|PriKillManagerService|SysResMon'",
            "dumpsys deviceidle whitelist",
            "dumpsys deviceidle",
            "for f in /system/etc/pre_sk_list.xml /data/system/cloudlist/smartkill.xml /data/system/recenttask/locked_apps.xml; do echo === $f; if [ -r \"$f\" ]; then cat \"$f\"; else echo NO_READ_ACCESS; fi; done"
        }));

        heading("Защита выбранных приложений (Doze whitelist)");
        TextView whitelistInfo = new TextView(this);
        whitelistInfo.setText("Добавление приложения в системный список исключений Doze уменьшает ограничения Android в режиме ожидания. Это НЕ гарантирует защиту от собственных команд завершения процессов производителя, включая PriSysResMon и PriScreenOffKiller. Компоненты производителя этим разделом не отключаются.");
        whitelistInfo.setTextSize(13);
        root.addView(whitelistInfo);
        addButton("Добавить приложение в исключения Doze", () -> promptDozeWhitelist(true));
        addButton("Убрать приложение из исключений Doze", () -> promptDozeWhitelist(false));
        addButton("Проверить исключения Doze", () -> runCommands(new String[] {
            "cmd deviceidle whitelist",
            "dumpsys deviceidle whitelist"
        }));
        addButton("Защита виджетов и лаунчера", () -> startActivity(
            new Intent(this, WidgetProtectionActivity.class)));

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

        heading("PriScreenOffKiller — управление");
        TextView killerWarning = new TextView(this);
        killerWarning.setText("ВНИМАНИЕ: этот системный компонент принудительно останавливает фоновые приложения. Отключение влияет не только на другие приложения, но и на общую очистку памяти производителя. После отключения может потребоваться перезагрузка; уже запущенная служба не всегда завершается сразу.");
        killerWarning.setTextSize(13);
        root.addView(killerWarning);
        addButton("Отключить PriScreenOffKiller", () -> confirmKillerChange(
            "Отключить системный очиститель?",
            "Будет отключён пакет com.pri.screenoff.killer для пользователя 0. Это остановит его автозапуск после перезагрузки, но не гарантирует завершение уже работающей службы до перезагрузки.",
            new String[] {
                "pm disable-user --user 0 com.pri.screenoff.killer",
                "pm list packages -d | grep com.pri.screenoff.killer"
            }));
        addButton("Включить PriScreenOffKiller обратно", () -> confirmKillerChange(
            "Восстановить системный очиститель?",
            "Пакет com.pri.screenoff.killer снова станет доступен для пользователя 0.",
            new String[] {
                "pm enable --user 0 com.pri.screenoff.killer",
                "pm list packages -d | grep com.pri.screenoff.killer"
            }));
        addButton("Проверить состояние после перезагрузки", () -> runCommands(new String[] {
            "pm list packages -d | grep com.pri.screenoff.killer",
            "dumpsys activity services com.pri.screenoff.killer"
        }));
        TextView verifiedState = new TextView(this);
        verifiedState.setText("Проверено на RugOne Xever 7 после перезагрузки: пакет com.pri.screenoff.killer отображается в списке отключённых (disabled-user), а команда dumpsys activity services com.pri.screenoff.killer возвращает (nothing). Это подтверждает, что служба не запущена и не выполняет фоновые остановки приложений.");
        verifiedState.setTextSize(13);
        verifiedState.setPadding(0, dp(6), 0, dp(8));
        root.addView(verifiedState);

        heading("PriSysResMon — управление");
        TextView resmonWarning = new TextView(this);
        resmonWarning.setText("PriSysResMon — системный монитор ресурсов производителя. Он может завершать фоновые процессы через привилегированные системные вызовы. Попытка отключения обратима, но может быть запрещена прошивкой или повлиять на системное управление памятью. Перед отключением убедись, что можешь вернуть пакет кнопкой ниже.");
        resmonWarning.setTextSize(13);
        root.addView(resmonWarning);
        addButton("Проверить PriSysResMon", () -> runCommands(new String[] {
            "pm path com.pri.sysresmon",
            "pm list packages -d | grep com.pri.sysresmon",
            "dumpsys package com.pri.sysresmon | grep -Ei 'versionName|codePath|enabled|flags'",
            "dumpsys activity services | grep -Ei 'PrizeKillManagerService|PriKillManagerService|com.pri.sysresmon'",
            "getprop persist.sys.resmon.flg",
            "getprop persist.sys.resmon.flg_dbg",
            "for f in /system/etc/pre_sk_list.xml /system/etc/res_mon_cfg_override.cfg /data/system/cloudlist/smartkill.xml /data/system/recenttask/locked_apps.xml /data/system/res_mon_cfg_override_dbg.cfg /sys/devices/virtual/misc/resmon/parameters/enable /sys/devices/virtual/misc/resmon/parameters/cpuload_thresh /sys/devices/virtual/misc/resmon/parameters/io_thresh /sys/devices/virtual/misc/resmon/parameters/mem_thresh /sys/devices/virtual/misc/resmon/parameters/trigger_time; do echo === $f; if [ -r \"$f\" ]; then cat \"$f\"; else ls -l \"$f\" 2>&1; echo NO_READ_ACCESS; fi; done"
        }));
        addButton("Попытаться отключить PriSysResMon", () -> confirmKillerChange(
            "Отключить PriSysResMon?",
            "Будет выполнена команда pm disable-user --user 0 com.pri.sysresmon. Это обратимое действие для пользователя 0. На некоторых прошивках Android команда будет запрещена. Не отключай компонент, если не готов проверить работу телефона и при необходимости включить его обратно.",
            new String[] {
                "pm disable-user --user 0 com.pri.sysresmon",
                "pm list packages -d | grep com.pri.sysresmon",
                "dumpsys activity services | grep -Ei 'PrizeKillManagerService|PriKillManagerService|com.pri.sysresmon'"
            }));
        addButton("Включить PriSysResMon обратно", () -> confirmKillerChange(
            "Восстановить PriSysResMon?",
            "Пакет com.pri.sysresmon снова станет доступен для пользователя 0.",
            new String[] {
                "pm enable --user 0 com.pri.sysresmon",
                "pm list packages -d | grep com.pri.sysresmon"
            }));

        heading("Результат выполнения");
        output = new TextView(this);
        output.setTextIsSelectable(true);
        output.setTextSize(12);
        output.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.addView(output, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addButton("Скопировать результат диагностики", this::copyOutput);

        heading("Ограничения");
        TextView note = new TextView(this);
        note.setText("Shizuku должен быть запущен и авторизован. На Android 11+ его можно запустить через беспроводную отладку; после перезагрузки запуск обычно требуется повторить. ADB-привилегии не равны root: системный очиститель можно отключить для пользователя 0; MBrain остаётся диагностическим компонентом. Значения ScreenOffClean и PolicyLevel на этом устройстве могут сбрасываться после перезагрузки.");
        note.setTextSize(13);
        root.addView(note);
    }


    private void showManual() {
        String manual =
            "RugOne Background Control — руководство пользователя\\n\\n" +
            "НАЗНАЧЕНИЕ\\n" +
            "Приложение управляет настройками MediaTek DuraSpeed на RugOne Xever 7. " +
            "Оно выполняет команды автоматически через Shizuku. Root не требуется.\\n\\n" +
            "ЧТО НУЖНО ДЛЯ РАБОТЫ\\n" +
            "1. Установите Shizuku с официального сайта: https://shizuku.rikka.app/\\n" +
            "2. Включите параметры разработчика и беспроводную отладку Android.\\n" +
            "3. Откройте Shizuku, выполните сопряжение через беспроводную отладку и запустите службу. " +
            "Следуйте подсказкам самого Shizuku.\\n\\n" +
            "ПЕРВЫЙ ЗАПУСК\\n" +
            "1. Запустите RugOne Background Control.\\n" +
            "2. Нажмите «Открыть Shizuku», если служба не запущена.\\n" +
            "3. Вернитесь в это приложение и нажмите «Разрешить доступ Shizuku».\\n" +
            "4. Подтвердите разрешение в появившемся окне Shizuku.\\n" +
            "Статус должен сообщить, что Shizuku подключён и разрешение выдано.\\n\\n" +
            "ПРОВЕРКА СОСТОЯНИЯ\\n" +
            "Нажмите «Проверить состояние». Приложение проверит состояние DuraSpeed, " +
            "наличие системных компонентов управления фоновыми процессами. " +
            "Это диагностическая проверка: найденная служба не обязательно означает, что она ограничивает приложения.\\n\\n" +
            "ОТКЛЮЧЕНИЕ DURASPEED\\n" +
            "Нажмите «Отключить DuraSpeed и применить настройки». Приложение выполнит три действия: " +
            "отключит пакет com.mediatek.duraspeed для пользователя 0, установит ScreenOffClean=false " +
            "и PolicyLevel=1. Дождитесь окончания выполнения и проверьте вывод.\\n\\n" +
            "ВОССТАНОВЛЕНИЕ\\n" +
            "Нажмите «Включить DuraSpeed и вернуть настройки». Будет включён пакет DuraSpeed, " +
            "ScreenOffClean станет true, а PolicyLevel — 6.\\n\\n" +
            "РЕЗУЛЬТАТЫ\\n" +
            "В нижней части экрана отображаются выполненные команды, ответы Android и коды завершения. " +
            "Код 0 обычно означает успешное выполнение. Код 1 у диагностического поиска grep " +
            "может означать лишь, что совпадений не найдено.\\n\\n" +
            "ВАЖНЫЕ ОГРАНИЧЕНИЯ\\n" +
            "Shizuku предоставляет ADB-привилегии, но это не root. Приложение управляет только " +
            "перечисленными настройками DuraSpeed. MBrain остаётся диагностическим. Системный очиститель можно отключить для пользователя 0; после перезагрузки " +
            "проверьте пакет через pm list packages -d и отсутствие службы через dumpsys activity services. " +
            "Другие механизмы энергосбережения производителя могут продолжать работать. " +
            "На этом устройстве ScreenOffClean и PolicyLevel могут сбрасываться после перезагрузки.\\n\\n" +
            "ПОСЛЕ ПЕРЕЗАГРУЗКИ\\n" +
            "Обычно необходимо снова запустить службу Shizuku через беспроводную отладку. " +
            "Затем вернитесь в RugOne Background Control и повторите нужную операцию, если настройки сбросились.\\n\\n" +
            "ЕСЛИ КОМАНДЫ НЕ ВЫПОЛНЯЮТСЯ\\n" +
            "Проверьте, что Shizuku установлен, служба запущена и приложению выдано разрешение. " +
            "Нажмите «Проверить состояние» и повторите операцию.\\n\\n" +
            "РЕКОМЕНДАЦИИ\\n" +
            "После изменения настроек проверьте уведомления, синхронизацию и работу нужных приложений " +
            "при выключенном экране. Если результат не устраивает, используйте кнопку восстановления.";
        TextView text = new TextView(this);
        text.setText(manual);
        text.setTextSize(15);
        text.setTextIsSelectable(true);
        int padding = dp(18);
        text.setPadding(padding, padding, padding, padding);
        ScrollView manualScroll = new ScrollView(this);
        manualScroll.addView(text);
        new AlertDialog.Builder(this)
            .setTitle("Руководство пользователя")
            .setView(manualScroll)
            .setPositiveButton("Закрыть", null)
            .show();
    }


    private void copyOutput() {
        String value = output == null ? "" : output.getText().toString();
        if (value.trim().isEmpty()) {
            Toast.makeText(this, "Нет результата для копирования.", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager clipboard =
            (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("RugOne Background Control", value));
            Toast.makeText(this, "Результат скопирован в буфер обмена.", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Не удалось открыть буфер обмена.", Toast.LENGTH_SHORT).show();
        }
    }

    private void promptDozeWhitelist(boolean add) {
        EditText packageInput = new EditText(this);
        packageInput.setSingleLine(true);
        packageInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        packageInput.setHint("например, com.example.app");
        String action = add ? "Добавить" : "Убрать";
        new AlertDialog.Builder(this)
            .setTitle(action + " приложение " + (add ? "в" : "из") + " исключений Doze")
            .setMessage("Введи точное имя пакета Android. Это меняет только системный Doze whitelist и не блокирует команды производителя.")
            .setView(packageInput)
            .setNegativeButton("Отмена", null)
            .setPositiveButton(action, (dialog, which) -> {
                String packageName = packageInput.getText().toString().trim();
                if (!packageName.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) {
                    new AlertDialog.Builder(this)
                        .setMessage("Некорректное имя пакета. Используй формат com.example.app.")
                        .setPositiveButton("OK", null)
                        .show();
                    return;
                }
                String sign = add ? "+" : "-";
                runCommands(new String[] {
                    "cmd deviceidle whitelist " + sign + packageName,
                    "cmd deviceidle whitelist"
                });
            })
            .show();
    }

    private void confirmKillerChange(String title, String message, String[] commands) {
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Продолжить", (dialog, which) -> runCommands(commands))
            .show();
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