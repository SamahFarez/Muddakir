package com.hifzjourney.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import org.json.JSONObject;

public class WeatherCheck {
    static void run(Context c) throws Exception {
        JSONObject w = Scheduler.weather(c);
        if (!w.optBoolean("on", false) || w.isNull("lat")) return;
        double lat = w.optDouble("lat", 0), lon = w.optDouble("lon", 0);
        URL url = new URL(String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=weather_code,precipitation,wind_gusts_10m&timezone=auto",
                lat, lon));
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setConnectTimeout(7000);
        con.setReadTimeout(7000);
        StringBuilder sb = new StringBuilder();
        BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"));
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        con.disconnect();

        JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
        int code = cur.optInt("weather_code", 0);
        double pr = cur.optDouble("precipitation", 0);
        double gust = cur.optDouble("wind_gusts_10m", 0);

        String state;
        if (code >= 95) state = "thunder";
        else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82) || pr > 0.1) state = "rain";
        else state = "dry";

        SharedPreferences p = Scheduler.prefs(c);
        String prev = p.getString("wx_prev", "dry");
        long lastWind = p.getLong("wx_wind", 0);
        p.edit().putString("wx_prev", state).apply();
        if (!Scheduler.inHours(w)) return;

        String key = null;
        if (!state.equals(prev)) {
            if (state.equals("thunder")) key = "thunder";
            else if (state.equals("rain") && prev.equals("dry")) key = "rain";
            else if (state.equals("dry")) key = "after";
        }
        if (key == null && gust >= 50 && System.currentTimeMillis() - lastWind > 6L * 3600000L) {
            key = "wind";
            p.edit().putLong("wx_wind", System.currentTimeMillis()).apply();
        }
        if (key == null) return;
        JSONObject texts = w.optJSONObject("texts");
        if (texts == null) return;
        JSONObject m = texts.optJSONObject(key);
        if (m == null) return;
        Bubble.show(c, m.optString("text", ""), m.optString("sub", ""));
        Bubble.weatherNotify(c, m.optString("title", "Muddakir"), m.optString("text", ""), m.optString("sub", ""));
    }
}
