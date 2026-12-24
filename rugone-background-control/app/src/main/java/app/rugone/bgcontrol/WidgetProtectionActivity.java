package app.rugone.bgcontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import rikka.shizuku.Shizuku;

public final class WidgetProtectionActivity extends Activity {
    private static final int REQUEST_CODE = 4118;
    private final ArrayList<String> packages = new ArrayList<>();
    private final ArrayList<String> labels = new ArrayList<>();
    private TextView report;
    private Runnable pending;

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
        (requestCode, grantResult) -> {
            if (requestCode != REQUEST_CODE) return;
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                Runnable task = pending;
                pending = null;
                if (task != null) task.run();
            } else {
                pending = null;
                Toast.makeText(this, "Разрешение Shizuku не предоставлено", Toast.LENGTH_LONG).show();
            }
        };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Shizuku.addRequestPermissionResultListener(permissionListener);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        root.setPadding(p, p, p, p);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        TextView intro = new TextView(this);
        intro.setText("Поиск установленных поставщиков виджетов и домашнего лаунчера. Можно выбрать нужные пакеты и добавить их в Doze whitelist. Это снижает ограничения Android, но не запрещает OEM-службам завершать процессы.");
        intro.setTextSize(14);
        root.addView(intro);

        Button scan = new Button(this);
        scan.setText("Обнаружить виджеты и лаунчер");
        scan.setAllCaps(false);
        scan.setOnClickListener(v -> discover());
        root.addView(scan);

        Button protect = new Button(this);
        protect.setText("Добавить выбранные пакеты в Doze");
        protect.setAllCaps(false);
        protect.setOnClickListener(v -> choosePackages());
        root.addView(protect);

        Button diagnostics = new Button(this);
        diagnostics.setText("Проверить Doze и список PriSysResMon");
        diagnostics.setAllCaps(false);
        diagnostics.setOnClickListener(v -> run(new String[] {
            "cmd deviceidle whitelist",
            "if [ -r /system/etc/pre_sk_list.xml ]; then cat /system/etc/pre_sk_list.xml; else echo NO_READ_ACCESS:/system/etc/pre_sk_list.xml; fi",
            "dumpsys activity services | grep -Ei 'PrizeKillManagerService|PriKillManagerService|SysResMon'"
        }));
        root.addView(diagnostics);

        Button exitAudit = new Button(this);
        exitAudit.setText("Снимок ограничений и причин завершения");
        exitAudit.setAllCaps(false);
        exitAudit.setOnClickListener(v -> choosePackagesForExitAudit());
        root.addView(exitAudit);

        Button htcAudit = new Button(this);
        htcAudit.setText("Проверить защиту HTC-виджетов");
        htcAudit.setAllCaps(false);
        htcAudit.setOnClickListener(v -> auditHtcWidgets());
        root.addView(htcAudit);

        Button disableScreenOffKiller = new Button(this);
        disableScreenOffKiller.setText("Отключить PriScreenOffKiller для защиты виджетов");
        disableScreenOffKiller.setAllCaps(false);
        disableScreenOffKiller.setOnClickListener(v -> confirmDisableScreenOffKiller());
        root.addView(disableScreenOffKiller);

        TextView killerNote = new TextView(this);
        killerNote.setText("На этом устройстве Android зафиксировал принудительное завершение HTC Weather Clock процессом PriScreenOffKiller. Отключение пакета для пользователя 0 блокирует его обычный запуск после перезагрузки, но не гарантирует защиту от других системных механизмов. После перезагрузки проверьте состояние кнопкой выше.");
        killerNote.setTextSize(13);
        killerNote.setPadding(0, dp(4), 0, dp(8));
        root.addView(killerNote);

        Button strengthen = new Button(this);
        strengthen.setText("Применить расширенную защиту фона");
        strengthen.setAllCaps(false);
        strengthen.setOnClickListener(v -> choosePackagesForPolicy(1));
        root.addView(strengthen);

        Button checkBackground = new Button(this);
        checkBackground.setText("Проверить ограничения фоновой работы");
        checkBackground.setAllCaps(false);
        checkBackground.setOnClickListener(v -> choosePackagesForPolicy(2));
        root.addView(checkBackground);

        Button resetBackground = new Button(this);
        resetBackground.setText("Вернуть app-ops к стандартным значениям");
        resetBackground.setAllCaps(false);
        resetBackground.setOnClickListener(v -> choosePackagesForPolicy(3));
        root.addView(resetBackground);

        TextView policyNote = new TextView(this);
        policyNote.setText("Расширенная защита разрешает RUN_IN_BACKGROUND и RUN_ANY_IN_BACKGROUND и переводит выбранные приложения в bucket active. Это помогает против стандартных ограничений Android, но не отменяет принудительное завершение процессов службами производителя. Настройки app-ops можно вернуть к default; производитель может менять bucket повторно.");
        policyNote.setTextSize(13);
        policyNote.setPadding(0, dp(4), 0, dp(8));
        root.addView(policyNote);

        report = new TextView(this);
        report.setTextSize(13);
        report.setTextIsSelectable(true);
        report.setPadding(0, dp(12), 0, dp(12));
        root.addView(report, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button close = new Button(this);
        close.setText("Назад");
        close.setAllCaps(false);
        close.setOnClickListener(v -> finish());
        root.addView(close);
        discover();
    }

    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        super.onDestroy();
    }

    private void discover() {
        packages.clear();
        labels.clear();
        LinkedHashMap<String, String> found = new LinkedHashMap<>();

        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(this);
            for (AppWidgetProviderInfo info : manager.getInstalledProviders()) {
                if (info == null || info.provider == null) continue;
                String pkg = info.provider.getPackageName();
                String label;
                try {
                    CharSequence value = info.loadLabel(getPackageManager());
                    label = value == null ? pkg : value.toString();
                } catch (Exception e) {
                    label = pkg;
                }
                found.put(pkg, label + " — поставщик виджета");
            }
        } catch (Exception e) {
            report.setText("Не удалось получить список поставщиков виджетов: " + e.getMessage());
        }

        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ActivityInfo activity = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                .activityInfo;
            if (activity != null) {
                String pkg = activity.packageName;
                String old = found.get(pkg);
                found.put(pkg, (old == null ? appLabel(pkg) : old) + " — домашний лаунчер");
            }
        } catch (Exception e) {
            report.append("\nНе удалось определить лаунчер: " + e.getMessage());
        }

        for (Map.Entry<String, String> entry : found.entrySet()) {
            packages.add(entry.getKey());
            labels.add(entry.getValue() + "\n" + entry.getKey());
        }

        if (packages.isEmpty()) {
            report.setText("Поставщики виджетов не обнаружены. Проверь разрешения/видимость пакетов Android.");
        } else {
            StringBuilder b = new StringBuilder("Найдено пакетов: ").append(packages.size()).append("\n\n");
            for (String label : labels) b.append("• ").append(label).append("\n\n");
            b.append("Это все обнаруженные установленные поставщики виджетов, а не только виджеты, уже размещённые на рабочем столе.");
            report.setText(b.toString());
        }
    }

    private String appLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(
                getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private void choosePackages() {
        if (packages.isEmpty()) {
            discover();
            if (packages.isEmpty()) return;
        }
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = true;
        new AlertDialog.Builder(this)
            .setTitle("Какие пакеты защитить?")
            .setMultiChoiceItems(labels.toArray(new String[0]), checked,
                (dialog, which, isChecked) -> checked[which] = isChecked)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Добавить", (dialog, which) -> {
                ArrayList<String> selected = new ArrayList<>();
                for (int i = 0; i < checked.length; i++) if (checked[i]) selected.add(packages.get(i));
                if (selected.isEmpty()) {
                    Toast.makeText(this, "Ничего не выбрано", Toast.LENGTH_SHORT).show();
                    return;
                }
                ArrayList<String> commands = new ArrayList<>();
                for (String pkg : selected) {
                    if (!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) continue;
                    commands.add("cmd deviceidle whitelist +" + pkg);
                    commands.add("echo '--- PriSysResMon entry: " + pkg + " ---'; if [ -r /system/etc/pre_sk_list.xml ]; then grep -n -F '" + pkg + "' /system/etc/pre_sk_list.xml || echo NOT_FOUND_IN_DEFAULT_LIST; else echo NO_READ_ACCESS; fi");
                }
                commands.add("cmd deviceidle whitelist");
                run(commands.toArray(new String[0]));
            })
            .show();
    }

    private void choosePackagesForExitAudit() {
        if (packages.isEmpty()) discover();
        if (packages.isEmpty()) return;
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = true;
        new AlertDialog.Builder(this)
            .setTitle("Для каких пакетов снять диагностику?")
            .setMessage("Снимок покажет текущие ограничения и сохранённые системой причины недавнего завершения процессов, если прошивка предоставляет эти данные. Ничего не изменяет.")
            .setMultiChoiceItems(labels.toArray(new String[0]), checked,
                (dialog, which, isChecked) -> checked[which] = isChecked)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Снять", (dialog, which) -> {
                ArrayList<String> selected = new ArrayList<>();
                for (int i = 0; i < checked.length; i++) if (checked[i]) selected.add(packages.get(i));
                if (selected.isEmpty()) {
                    Toast.makeText(this, "Ничего не выбрано", Toast.LENGTH_SHORT).show();
                    return;
                }
                ArrayList<String> commands = new ArrayList<>();
                commands.add("echo '=== СНИМОК ОГРАНИЧЕНИЙ ФОНОВОЙ РАБОТЫ ==='");
                commands.add("date");
                commands.add("echo '=== Doze whitelist ==='; cmd deviceidle whitelist");
                commands.add("echo '=== Состояние Doze ==='; dumpsys deviceidle");
                commands.add("echo '=== PriSysResMon service ==='; dumpsys activity services com.pri.sysresmon");
                commands.add("echo '=== PriScreenOffKiller service ==='; dumpsys activity services com.pri.screenoff.killer");
                for (String pkg : selected) {
                    if (!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) continue;
                    commands.add("echo '=== ПАКЕТ: " + pkg + " ==='");
                    commands.add("echo '-- app-ops --'; cmd appops get " + pkg);
                    commands.add("echo '-- standby bucket --'; am get-standby-bucket " + pkg);
                    commands.add("echo '-- exit-info (история завершений) --'; dumpsys activity exit-info " + pkg);
                    commands.add("echo '-- package state --'; dumpsys package " + pkg + " | grep -Ei 'versionName|versionCode|enabled=|stopped=|suspended=|hidden=|instantApp|User 0:'");
                    commands.add("echo '-- текущие процессы/службы --'; dumpsys activity processes | grep -F -B 2 -A 5 '" + pkg + "'");
                }
                commands.add("echo '=== Конец снимка. Отсутствие exit-info не означает отсутствие завершений: OEM может не сохранять или скрывать историю. ==='");
                run(commands.toArray(new String[0]));
            })
            .show();
    }

    private void auditHtcWidgets() {
        run(new String[] {
            "echo '=== ПРОВЕРКА ЗАЩИТЫ HTC-ВИДЖЕТОВ ==='",
            "date",
            "echo '=== Состояние PriScreenOffKiller (disabled packages) ==='; pm list packages -d | grep -F 'com.pri.screenoff.killer' || echo PACKAGE_NOT_IN_DISABLED_LIST",
            "echo '=== Служба PriScreenOffKiller ==='; dumpsys activity services com.pri.screenoff.killer",
            "echo '=== HTC Weather Clock: последние завершения ==='; dumpsys activity exit-info com.htc.widget.weatherclock",
            "echo '=== HTC Calendar Widget: последние завершения ==='; dumpsys activity exit-info com.htc.calendarwidget",
            "echo '=== Конец проверки. Сравнивай timestamp записей с моментом отключения пакета ==='"
        });
    }

    private void confirmDisableScreenOffKiller() {
        new AlertDialog.Builder(this)
            .setTitle("Отключить PriScreenOffKiller?")
            .setMessage("На этом устройстве Android записал завершения HTC Weather Clock, инициированные com.pri.screenoff.killer. Будет отключён пакет для пользователя 0, затем проверены его состояние, служба и история завершений обоих HTC-виджетов. Это обратимо, но может повлиять на очистку памяти производителя. Отключение не гарантирует защиту от других системных компонентов.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Отключить и проверить", (dialog, which) -> run(new String[] {
                "echo '=== Отключение PriScreenOffKiller ==='",
                "pm disable-user --user 0 com.pri.screenoff.killer",
                "echo '=== Проверка disabled-user ==='; pm list packages -d | grep -F 'com.pri.screenoff.killer' || echo PACKAGE_NOT_IN_DISABLED_LIST",
                "echo '=== Проверка службы ==='; dumpsys activity services com.pri.screenoff.killer",
                "echo '=== HTC Weather Clock exit-info ==='; dumpsys activity exit-info com.htc.widget.weatherclock",
                "echo '=== HTC Calendar Widget exit-info ==='; dumpsys activity exit-info com.htc.calendarwidget",
                "echo '=== После перезагрузки снова нажмите «Проверить защиту HTC-виджетов» ==='"
            }))
            .show();
    }

    private void choosePackagesForPolicy(int action) {
        if (packages.isEmpty()) discover();
        if (packages.isEmpty()) return;
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < checked.length; i++) checked[i] = true;
        String title = action == 1 ? "Для каких приложений применить защиту?"
            : action == 2 ? "Для каких приложений проверить ограничения?"
            : "Для каких приложений вернуть app-ops?";
        String positive = action == 1 ? "Применить" : action == 2 ? "Проверить" : "Вернуть";
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMultiChoiceItems(labels.toArray(new String[0]), checked,
                (dialog, which, isChecked) -> checked[which] = isChecked)
            .setNegativeButton("Отмена", null)
            .setPositiveButton(positive, (dialog, which) -> {
                ArrayList<String> selected = new ArrayList<>();
                for (int i = 0; i < checked.length; i++) if (checked[i]) selected.add(packages.get(i));
                if (selected.isEmpty()) {
                    Toast.makeText(this, "Ничего не выбрано", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (action == 1) applyBackgroundPolicy(selected);
                else if (action == 2) checkBackgroundPolicy(selected);
                else resetBackgroundPolicy(selected);
            })
            .show();
    }

    private void applyBackgroundPolicy(ArrayList<String> targets) {
        ArrayList<String> commands = new ArrayList<>();
        commands.add("echo '=== Применение расширенной защиты фоновой работы ==='");
        for (String pkg : targets) {
            if (!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) continue;
            commands.add("echo '--- " + pkg + " ---'");
            commands.add("cmd deviceidle whitelist +" + pkg);
            commands.add("cmd appops set " + pkg + " RUN_IN_BACKGROUND allow");
            commands.add("cmd appops set " + pkg + " RUN_ANY_IN_BACKGROUND allow");
            commands.add("am set-standby-bucket " + pkg + " active");
            commands.add("cmd appops get " + pkg + " RUN_IN_BACKGROUND");
            commands.add("cmd appops get " + pkg + " RUN_ANY_IN_BACKGROUND");
            commands.add("am get-standby-bucket " + pkg);
        }
        commands.add("echo '=== Итоговый Doze whitelist ==='");
        commands.add("cmd deviceidle whitelist");
        run(commands.toArray(new String[0]));
    }

    private void resetBackgroundPolicy(ArrayList<String> targets) {
        ArrayList<String> commands = new ArrayList<>();
        commands.add("echo '=== Возврат app-ops к стандартным значениям ==='");
        for (String pkg : targets) {
            if (!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) continue;
            commands.add("echo '--- " + pkg + " ---'");
            commands.add("cmd appops set " + pkg + " RUN_IN_BACKGROUND default");
            commands.add("cmd appops set " + pkg + " RUN_ANY_IN_BACKGROUND default");
            commands.add("cmd appops get " + pkg + " RUN_IN_BACKGROUND");
            commands.add("cmd appops get " + pkg + " RUN_ANY_IN_BACKGROUND");
        }
        run(commands.toArray(new String[0]));
    }

    private void checkBackgroundPolicy(ArrayList<String> targets) {
        ArrayList<String> commands = new ArrayList<>();
        for (String pkg : targets) {
            if (!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) continue;
            commands.add("echo '--- " + pkg + " ---'");
            commands.add("cmd appops get " + pkg + " RUN_IN_BACKGROUND");
            commands.add("cmd appops get " + pkg + " RUN_ANY_IN_BACKGROUND");
            commands.add("am get-standby-bucket " + pkg);
            commands.add("cmd deviceidle whitelist | grep -F '" + pkg + "'");
        }
        run(commands.toArray(new String[0]));
    }

    private void run(String[] commands) {
        if (!Shizuku.pingBinder()) {
            report.setText("Shizuku не запущен. Запусти Shizuku и повтори действие.");
            return;
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            pending = () -> execute(commands);
            Shizuku.requestPermission(REQUEST_CODE);
            report.setText("Ожидаю разрешение Shizuku.");
            return;
        }
        execute(commands);
    }

    private void execute(String[] commands) {
        report.setText("Выполняю команды…");
        new Thread(() -> {
            StringBuilder out = new StringBuilder();
            for (String command : commands) {
                out.append("$ ").append(command).append("\n");
                try {
                    java.lang.reflect.Method method = Shizuku.class.getDeclaredMethod(
                        "newProcess", String[].class, String[].class, String.class);
                    method.setAccessible(true);
                    Process process = (Process) method.invoke(null,
                        new String[] {"sh", "-c", command + " 2>&1"}, null, null);
                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    try (InputStream in = process.getInputStream()) {
                        byte[] data = new byte[4096];
                        int n;
                        while ((n = in.read(data)) != -1) buffer.write(data, 0, n);
                    }
                    int code = process.waitFor();
                    String value = buffer.toString(StandardCharsets.UTF_8.name()).trim();
                    if (!value.isEmpty()) out.append(value).append("\n");
                    out.append("Код завершения: ").append(code).append("\n\n");
                } catch (Exception e) {
                    out.append("ОШИБКА: ").append(e.getClass().getSimpleName())
                        .append(": ").append(e.getMessage()).append("\n\n");
                }
            }
            runOnUiThread(() -> report.setText(out.toString()));
        }).start();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
