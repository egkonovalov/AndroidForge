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
        String manual = """
                RUGONE BACKGROUND CONTROL — РУКОВОДСТВО ПОЛЬЗОВАТЕЛЯ

                НАЗНАЧЕНИЕ
                Приложение диагностирует и изменяет отдельные механизмы фоновых ограничений Android.
                Команды выполняются через Shizuku с полномочиями ADB shell. Root не требуется.
                Программа не гарантирует полную защиту от всех механизмов Android и производителя.

                ПЕРВЫЙ ЗАПУСК И SHIZUKU
                1. Установи Shizuku с официального сайта https://shizuku.rikka.app/
                2. Включи параметры разработчика и беспроводную отладку Android.
                3. Запусти службу Shizuku по инструкции приложения.
                4. Вернись в RugOne Background Control.
                5. Нажми «Разрешить доступ Shizuku» и подтверди запрос.
                Индикатор сверху должен сообщить, что Shizuku подключён и разрешение выдано.
                После перезагрузки службу Shizuku обычно нужно запустить повторно.

                ГЛАВНЫЙ ЭКРАН
                «Руководство пользователя» — открывает эту справку.
                «Открыть Shizuku» — запускает приложение Shizuku или предлагает открыть его сайт.
                «Разрешить доступ Shizuku» — запрашивает разрешение на выполнение команд.
                «Проверить состояние» — проверяет DuraSpeed, системные службы фонового управления,
                MBrain, PriScreenOffKiller, PriSysResMon, Doze и доступность ряда файлов.
                Проверка не отключает найденные компоненты. Наличие службы само по себе не
                доказывает, что она остановила конкретное приложение.

                ЗАЩИТА ПРИЛОЖЕНИЙ: DOZE WHITELIST
                «Добавить приложение в исключения Doze» — введи точное имя пакета Android,
                например com.example.app. Приложение добавит его в системный список исключений.
                «Убрать приложение из исключений Doze» — удалит указанный пакет.
                «Проверить исключения Doze» — покажет текущий список.
                Исключение уменьшает ограничения Android Doze, но не запрещает OEM-службам
                принудительно завершать процессы и не отключает PriSysResMon или
                PriScreenOffKiller.

                ЗАЩИТА HTC-ВИДЖЕТОВ ОТ PRI-SCREEN-OFF-KILLER
                На экране «Защита виджетов и лаунчера» доступны кнопки «Проверить защиту HTC-виджетов»
                и «Отключить PriScreenOffKiller для защиты виджетов». Проверка показывает, отключён ли
                пакет com.pri.screenoff.killer, запущена ли его служба и какие причины завершения
                Android сохранил для com.htc.widget.weatherclock и com.htc.calendarwidget.
                Отключение выполняется только после подтверждения и только для пользователя 0.
                После перезагрузки повторите проверку. Это блокирует обычный запуск отключённого
                пакета, но не является системной гарантией: прошивка может повторно включить пакет,
                а другие компоненты производителя также могут завершать приложения. Если в exit-info
                после отключения появится новая запись от другого процесса, это отдельный источник.

                НОВАЯ ДИАГНОСТИКА: СНИМОК ОГРАНИЧЕНИЙ И ПРИЧИН ЗАВЕРШЕНИЯ
                На экране «Защита виджетов и лаунчера» нажми «Снимок ограничений и причин завершения».
                Выбери пакеты виджетов и лаунчер. Отчёт собирает время снимка, состояние Doze,
                whitelist, app-ops, standby bucket, доступные Android сведения о недавних
                завершениях процессов (dumpsys activity exit-info), состояние пакетов и признаки
                текущих процессов. Команды только читают данные и не меняют настройки.
                Если exit-info недоступен или пуст, это не доказывает, что процесс не завершался:
                прошивка может не предоставлять историю. Сравни снимок до и после очередной
                ночной заморозки. Сам по себе снимок не устанавливает виновника; важны причины
                завершения, время и повторяемость.

                ЗАЩИТА ВИДЖЕТОВ И ЛАУНЧЕРА
                Открой этот экран кнопкой «Защита виджетов и лаунчера».
                «Обнаружить виджеты и лаунчер» — ищет установленных поставщиков виджетов
                и определяет домашний лаунчер. Список включает все обнаруженные установленные
                поставщики, а не только виджеты, размещённые на рабочем столе.
                «Добавить выбранные пакеты в Doze» — открывает список «Какие пакеты защитить?».
                По умолчанию выбраны все найденные пакеты. Сними отметки с ненужных приложений,
                нажми «Добавить» или «Отмена».
                Для выбранных пакетов приложение включает Doze whitelist, проверяет точное
                совпадение package ID в /system/etc/pre_sk_list.xml и затем показывает whitelist.
                «Проверить Doze и список PriSysResMon» — показывает whitelist, доступное
                содержимое pre_sk_list.xml и признаки активных служб PriSysResMon.
                «Применить расширенную защиту фона» — предлагает выбрать обнаруженные пакеты
                (по умолчанию выбраны все), разрешает для выбранных RUN_IN_BACKGROUND и
                RUN_ANY_IN_BACKGROUND, запрашивает standby bucket active и проверяет результат.
                «Проверить ограничения фоновой работы» — предлагает выбрать пакеты и показывает
                для них app-ops, standby bucket и наличие в Doze whitelist.
                Число 5 в выводе am get-standby-bucket означает категорию EXEMPTED (исключённое
                приложение), а не ACTIVE. Это допустимая системная категория; Android или
                прошивка могут назначить её самостоятельно. Проверяй также app-ops и Doze whitelist.
                «Вернуть app-ops к стандартным значениям» — предлагает выбрать пакеты и
                возвращает для них оба app-op в default.
                Doze whitelist при этом сохраняется. Android может автоматически изменить
                standby bucket. Эти действия не отключают OEM-службы и не гарантируют
                защиту от принудительного завершения процессов производителем.
                «Назад» возвращает на главный экран.
                NOT_FOUND_IN_DEFAULT_LIST означает, что пакет не найден в проверяемом файле.
                NO_READ_ACCESS означает отсутствие права чтения, а не отсутствие файла.
                Doze whitelist не гарантирует защиту от OEM-механизмов завершения процессов.

                DURASPEED
                «Отключить DuraSpeed и применить настройки» выполняет для пользователя 0:
                отключение com.mediatek.duraspeed, ScreenOffClean=false и PolicyLevel=1.
                «Включить DuraSpeed и вернуть настройки» включает пакет и устанавливает
                ScreenOffClean=true, PolicyLevel=6. Эти значения могут сбрасываться после
                перезагрузки. Изменение влияет на системное управление фоновыми приложениями.

                PRISCREENOFFKILLER
                «Отключить PriScreenOffKiller» открывает диалог подтверждения. «Продолжить»
                отключает пакет com.pri.screenoff.killer для пользователя 0 и проверяет его статус.
                «Отмена» закрывает диалог без изменений.
                «Включить PriScreenOffKiller обратно» возвращает пакет в доступное состояние
                после подтверждения.
                «Проверить состояние после перезагрузки» проверяет отключён ли пакет и работает
                ли его служба. Уже запущенная служба может остановиться только после перезагрузки.
                Отключение может повлиять на общую очистку памяти и другие приложения.

                PRISYSRESMON
                «Проверить PriSysResMon» проверяет путь APK, состояние пакета, версию,
                активные службы, системные XML-файлы и параметры ResMon, если они доступны.
                «Попытаться отключить PriSysResMon» открывает предупреждение и после
                подтверждения пытается выполнить отключение com.pri.sysresmon для пользователя 0.
                Прошивка может запретить эту команду.
                «Включить PriSysResMon обратно» восстанавливает доступность пакета после
                подтверждения.
                Отключение может повлиять на системное управление памятью. Не выполняй его,
                если не готов проверить телефон и при необходимости включить компонент обратно.
                Сам факт работы службы не доказывает, что она завершает конкретные приложения.

                РЕЗУЛЬТАТ ВЫПОЛНЕНИЯ
                В нижней части главного экрана отображаются команды, ответы системы и коды.
                «Скопировать результат диагностики» копирует текущий отчёт в буфер обмена.
                Код 0 обычно означает успешное выполнение. Код 1 у grep может означать,
                что совпадений нет. Оценивай код вместе с текстом ответа.
                На экране защиты виджетов отчёт отображается под кнопками; его можно выделить.

                БЕЗОПАСНОСТЬ И ОГРАНИЧЕНИЯ
                Shizuku — это не root. Команды и их результат зависят от прошивки.
                Изменения системных пакетов применяются для пользователя 0.
                Doze whitelist не отключает все механизмы энергосбережения.
                Не отключай неизвестные системные пакеты и не редактируй защищённые файлы.
                После изменений проверь уведомления, синхронизацию и работу виджетов.

                РЕКОМЕНДУЕМЫЙ ПОРЯДОК ДЛЯ ВИДЖЕТОВ
                1. Запусти Shizuku и выдай приложению разрешение.
                2. Нажми «Проверить состояние» и сохрани исходный отчёт.
                3. Открой «Защита виджетов и лаунчера».
                4. Обнаружь пакеты и выбери поставщиков нужных виджетов и домашний лаунчер.
                5. Добавь выбранные пакеты в Doze и проверь результат.
                6. Наблюдай за работой виджетов после ночного простоя.
                Если зависание повторяется, исключение Doze не устанавливает причину —
                используй диагностику и сопоставляй результат с поведением прошивки.
                """;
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