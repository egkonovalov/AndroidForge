package app.rugone.bgcontrol;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final String[] DIAGNOSTICS = {
        "dumpsys duraspeed status",
        "pm list packages -d | grep -i duraspeed",
        "pm list packages | grep -i com.pri.screenoff.killer",
        "dumpsys activity services com.pri.screenoff.killer",
        "dumpsys activity services | grep -i MBrain"
    };
    private static final String[] APPLY = {
        "pm disable-user --user 0 com.mediatek.duraspeed",
        "dumpsys duraspeed screenoffclean false",
        "dumpsys duraspeed policylevel 1"
    };
    private static final String[] RESTORE = {
        "pm enable --user 0 com.mediatek.duraspeed",
        "dumpsys duraspeed screenoffclean true",
        "dumpsys duraspeed policylevel 6"
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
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
        intro.setText("Помощник для ADB AppControl на телефоне. Приложение подготавливает команды и копирует их в буфер обмена. Само по себе оно не получает ADB-права и не выполняет команды.");
        intro.setTextSize(14);
        intro.setPadding(0, dp(8), 0, dp(12));
        root.addView(intro);

        heading(root, "1. Диагностика");
        addButton(root, "Скопировать команды диагностики", () -> copyBlock("Диагностика", DIAGNOSTICS));
        addCommands(root, DIAGNOSTICS);

        heading(root, "2. Применить настройки DuraSpeed");
        TextView warning = new TextView(this);
        warning.setText("Команды отключают пакет DuraSpeed для пользователя 0 и меняют два параметра. Выполняй по одной команде в ADB AppControl.");
        warning.setTextSize(13);
        root.addView(warning);
        addButton(root, "Скопировать все команды применения", () -> copyBlock("Применение DuraSpeed", APPLY));
        addCommands(root, APPLY);

        heading(root, "3. Восстановить настройки");
        addButton(root, "Скопировать все команды восстановления", () -> copyBlock("Восстановление DuraSpeed", RESTORE));
        addCommands(root, RESTORE);

        heading(root, "Важно");
        TextView note = new TextView(this);
        note.setText("После копирования открой ADB AppControl и выполни команды по одной в ADB Shell. Затем вернись сюда и скопируй следующую. Значения screenoffclean и policylevel после перезагрузки могут сбрасываться. PriScreenOffKiller и MBrain приложение только проверяет — гарантированно отключить их без root нельзя. Не запускай команды восстановления, если хочешь оставить текущие настройки.");
        note.setTextSize(13);
        root.addView(note);
    }

    private void heading(LinearLayout root, String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(18);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(16), 0, dp(6));
        root.addView(t);
    }

    private void addCommands(LinearLayout root, String[] commands) {
        for (String command : commands) {
            Button b = new Button(this);
            b.setText("Копировать: " + command);
            b.setAllCaps(false);
            b.setTextSize(12);
            b.setOnClickListener(v -> copy(command));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4);
            root.addView(b, lp);
        }
    }

    private void addButton(LinearLayout root, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        root.addView(b, lp);
    }

    private void copyBlock(String label, String[] commands) {
        StringBuilder block = new StringBuilder();
        for (String command : commands) {
            if (block.length() > 0) block.append('\n');
            block.append(command);
        }
        copy(block.toString());
        Toast.makeText(this, "Скопирован список: " + label, Toast.LENGTH_SHORT).show();
    }

    private void copy(String value) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("ADB command", value));
        Toast.makeText(this, "Команда скопирована", Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
