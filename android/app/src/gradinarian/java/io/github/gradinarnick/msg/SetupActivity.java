package io.github.gradinarnick.msg;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SetupActivity extends Activity {
    TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        handle(getIntent());
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 96, 48, 48);
        l.setBackgroundColor(0xFF0F0F12);
        TextView h = new TextView(this);
        h.setText("Сообщения в Gradinarian");
        h.setTextSize(22);
        h.setTextColor(0xFFFFFFFF);
        l.addView(h);
        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(0xFFCCCCCC);
        status.setPadding(0, 32, 0, 32);
        l.addView(status);
        Button acc = new Button(this);
        acc.setText("Разрешить доступ к уведомлениям");
        acc.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });
        l.addView(acc);
        Button open = new Button(this);
        open.setText("Открыть Gradinarian");
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://gradinarnick.github.io/planirovshchik/"));
                i.setPackage(getPackageName());
                try { startActivity(i); } catch (Throwable t) {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://gradinarnick.github.io/planirovshchik/")));
                }
                finish();
            }
        });
        l.addView(open);
        setContentView(l);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
        MsgListener.flush(this);
    }

    void handle(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u != null && "gradinarian-msg".equals(u.getScheme())) {
            String t = u.getQueryParameter("token");
            if (t != null && t.length() > 10) {
                getSharedPreferences(MsgListener.PREFS, MODE_PRIVATE).edit().putString("token", t.trim()).apply();
            }
        }
    }

    boolean listenerOn() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) return false;
        return flat.contains(new ComponentName(this, MsgListener.class).flattenToString())
            || flat.contains(getPackageName());
    }

    void draw() {
        SharedPreferences p = getSharedPreferences(MsgListener.PREFS, MODE_PRIVATE);
        boolean tok = !p.getString("token", "").isEmpty();
        long ok = p.getLong("lastOk", 0);
        String s = "Ключ из Gradinarian: " + (tok ? "сохранён ✓" : "не получен. Откройте Gradinarian → Сообщения → Подключить телефон.")
            + "\nДоступ к уведомлениям: " + (listenerOn() ? "включён ✓" : "выключен. Нажмите кнопку ниже и включите Gradinarian.")
            + "\nПоследняя отправка: " + (ok == 0 ? "ещё не было" : new java.text.SimpleDateFormat("dd.MM HH:mm").format(new java.util.Date(ok)))
            + "\nВ очереди: " + queueSize(p);
        status.setText(s);
    }

    int queueSize(SharedPreferences p) {
        try { return new org.json.JSONArray(p.getString("queue", "[]")).length(); } catch (Throwable t) { return 0; }
    }
}
