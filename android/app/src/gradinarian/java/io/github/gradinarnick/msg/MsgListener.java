package io.github.gradinarnick.msg;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MsgListener extends NotificationListenerService {
    static final String API = "https://gradinarity-msg.gradinarnick.workers.dev/ingest";
    static final String PREFS = "msg";

    static String appOf(String pkg) {
        switch (pkg) {
            case "com.whatsapp":
            case "com.whatsapp.w4b": return "whatsapp";
            case "com.viber.voip": return "viber";
            case "org.telegram.messenger":
            case "org.telegram.messenger.web":
            case "org.telegram.plus":
            case "org.thunderdog.challegram": return "telegram";
            case "com.vkontakte.android":
            case "com.vk.im": return "vk";
            default: return null;
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            String app = appOf(sbn.getPackageName());
            if (app == null) return;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            Bundle ex = n.extras;
            String title = str(ex.getCharSequence(Notification.EXTRA_TITLE));
            String conv = str(ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
            String text = str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
            if (text.isEmpty()) text = str(ex.getCharSequence(Notification.EXTRA_TEXT));
            String sender = title;
            Parcelable[] ms = ex.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (ms != null && ms.length > 0 && ms[ms.length - 1] instanceof Bundle) {
                Bundle b = (Bundle) ms[ms.length - 1];
                String t = str(b.getCharSequence("text"));
                if (!t.isEmpty()) text = t;
                String s = str(b.getCharSequence("sender"));
                if (!s.isEmpty()) sender = s;
            }
            if (text.isEmpty()) return;
            // служебные «Проверка новых сообщений», «N новых сообщений»
            String low = text.toLowerCase();
            if (low.contains("проверка новых сообщений") || low.matches("^\\d+ (нов|new).*")) return;
            long ts = sbn.getPostTime();
            JSONObject o = new JSONObject();
            o.put("app", app);
            o.put("chat", conv.isEmpty() ? title : conv);
            o.put("sender", sender);
            o.put("text", text);
            o.put("ts", ts);
            o.put("key", app + "|" + (conv.isEmpty() ? title : conv) + "|" + ts + "|" + Integer.toHexString(text.hashCode()));
            enqueue(this, o);
            flush(this);
        } catch (Throwable ignored) { }
    }

    static String str(CharSequence c) { return c == null ? "" : c.toString().trim(); }

    static synchronized void enqueue(Context c, JSONObject o) throws Exception {
        SharedPreferences p = c.getSharedPreferences(PREFS, MODE_PRIVATE);
        JSONArray q = new JSONArray(p.getString("queue", "[]"));
        q.put(o);
        JSONArray cut = new JSONArray();
        for (int i = Math.max(0, q.length() - 300); i < q.length(); i++) cut.put(q.get(i));
        p.edit().putString("queue", cut.toString()).apply();
    }

    static void flush(final Context c) {
        new Thread(new Runnable() {
            @Override public void run() { doFlush(c); }
        }).start();
    }

    static synchronized void doFlush(Context c) {
        try {
            SharedPreferences p = c.getSharedPreferences(PREFS, MODE_PRIVATE);
            String token = p.getString("token", "");
            if (token.isEmpty()) return;
            String raw = p.getString("queue", "[]");
            JSONArray q = new JSONArray(raw);
            if (q.length() == 0) return;
            JSONObject body = new JSONObject();
            body.put("items", q);
            HttpURLConnection h = (HttpURLConnection) new URL(API).openConnection();
            h.setRequestMethod("POST");
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            h.setDoOutput(true);
            h.setRequestProperty("content-type", "application/json");
            h.setRequestProperty("authorization", "Bearer " + token);
            OutputStream os = h.getOutputStream();
            os.write(body.toString().getBytes("UTF-8"));
            os.close();
            int code = h.getResponseCode();
            p.edit().putInt("lastCode", code).putLong("lastTry", System.currentTimeMillis()).apply();
            if (code == 200) {
                // убираем только отправленное: новые, пришедшие за это время, остаются
                JSONArray now = new JSONArray(p.getString("queue", "[]"));
                JSONArray rest = new JSONArray();
                for (int i = q.length(); i < now.length(); i++) rest.put(now.get(i));
                p.edit().putString("queue", rest.toString()).putLong("lastOk", System.currentTimeMillis()).apply();
            }
        } catch (Throwable t) {
            // отправим со следующим сообщением
        }
    }

    @Override
    public void onListenerConnected() { flush(this); }
}
