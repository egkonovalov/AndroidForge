package io.github.neptaligonzalez7.weather4;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.zip.GZIPOutputStream;

/**
 * Read-only compatibility bridge for HTC WeatherClock.
 * Reads Sense4's existing private cache; it never performs network requests.
 */
public final class Sense4WeatherProvider extends ContentProvider {
    public static final String AUTHORITY = "io.github.neptaligonzalez7.weather4.provider.weather";
    private static final String TAG = "Sense4WeatherProvider";
    private static final String[] PLACE_COLUMNS = {
        "id","latitude","longitude","is_current_position","timezone",
        "custom_name","city","district","admin2","admin1","country"
    };
    private static final String[] WEATHER_COLUMNS = {"weather"};

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        if (uri == null) return null;
        String path = uri.getLastPathSegment();
        if ("locations".equals(path)) return locations();
        if ("weather".equals(path)) return weather(selection, selectionArgs);
        return null;
    }

    private Cursor locations() {
        MatrixCursor out = new MatrixCursor(PLACE_COLUMNS);
        try {
            JSONArray cities = new JSONArray(getContext()
                .getSharedPreferences("weather", Context.MODE_PRIVATE)
                .getString("cities", "[]"));
            for (int i = 0; i < cities.length() && i < 50; i++) {
                JSONObject c = cities.optJSONObject(i);
                if (c == null) continue;
                double lat = c.optDouble("lat", Double.NaN);
                double lon = c.optDouble("lon", Double.NaN);
                if (!Double.isFinite(lat) || !Double.isFinite(lon)) continue;
                boolean here = c.optBoolean("here", false);
                String id = here ? "here" : String.format(Locale.US, "%.3f_%.3f", lat, lon);
                String name = c.optString("name", "");
                String region = c.optString("region", "");
                out.addRow(new Object[]{id, Double.toString(lat), Double.toString(lon),
                    here ? "1" : "0", TimeZone.getDefault().getID(), "",
                    name, "", "", region, ""});
            }
        } catch (Exception e) { Log.e(TAG, "Cannot read Sense4 city list", e); }
        return out;
    }

    private Cursor weather(String selection, String[] selectionArgs) {
        MatrixCursor out = new MatrixCursor(WEATHER_COLUMNS);
        String id = null;
        if (selectionArgs != null && selectionArgs.length > 0) id = selectionArgs[0];
        if (id == null && selection != null && selection.startsWith("id=")) id = selection.substring(3);
        if (id == null || id.isEmpty()) return out;
        try {
            JSONObject city = findCity(id);
            if (city == null) return out;
            String key = "here".equals(id) || city.optBoolean("here", false)
                ? "here" : String.format(Locale.US, "%.3f_%.3f",
                    city.optDouble("lat"), city.optDouble("lon"));
            File f = new File(getContext().getFilesDir(), "forecast_" + key + ".json");
            if (!f.isFile()) return out;
            String raw = read(f);
            JSONObject converted = convert(new JSONObject(raw));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            GZIPOutputStream gzip = new GZIPOutputStream(bytes);
            gzip.write(converted.toString().getBytes(StandardCharsets.UTF_8));
            gzip.close();
            out.addRow(new Object[]{bytes.toByteArray()});
        } catch (Exception e) { Log.e(TAG, "Cannot convert Sense4 forecast for " + id, e); }
        return out;
    }

    private JSONObject findCity(String id) throws Exception {
        JSONArray a = new JSONArray(getContext()
            .getSharedPreferences("weather", Context.MODE_PRIVATE)
            .getString("cities", "[]"));
        for (int i=0; i<a.length(); i++) {
            JSONObject c = a.optJSONObject(i);
            if (c == null) continue;
            double lat=c.optDouble("lat"), lon=c.optDouble("lon");
            String key=c.optBoolean("here", false) ? "here"
                : String.format(Locale.US, "%.3f_%.3f", lat, lon);
            if (id.equals(key)) return c;
        }
        return null;
    }

    private static String read(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n=in.read(b))>0) out.write(b,0,n);
        in.close();
        return out.toString("UTF-8");
    }

    private static long epoch(String iso) {
        if (iso == null || iso.isEmpty()) return 0L;
        String[] patterns = {"yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd"};
        for (String p : patterns) try {
            SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
            f.setTimeZone(TimeZone.getDefault());
            Date d=f.parse(iso); if (d!=null) return d.getTime();
        } catch (Exception ignored) {}
        return 0L;
    }

    private static String code(int wmo) {
        if (wmo == 0) return "clear";
        if (wmo == 1 || wmo == 2) return "partly_cloudy";
        if (wmo == 3) return "cloudy";
        if (wmo == 45 || wmo == 48) return "fog";
        if (wmo == 51 || wmo == 53 || wmo == 55 || wmo == 56 || wmo == 57) return "drizzle";
        if (wmo == 61 || wmo == 63 || wmo == 65 || wmo == 66 || wmo == 67) return "rain";
        if (wmo == 71 || wmo == 73 || wmo == 75 || wmo == 77) return "snow";
        if (wmo == 80 || wmo == 81 || wmo == 82) return "rain";
        if (wmo == 85 || wmo == 86) return "snow";
        if (wmo == 95 || wmo == 96 || wmo == 99) return "thunderstorm";
        return "cloudy";
    }

    private static JSONObject convert(JSONObject root) throws Exception {
        JSONObject out = new JSONObject();
        JSONObject c = root.optJSONObject("current");
        if (c == null) c = new JSONObject();
        JSONObject current = new JSONObject();
        double temp=c.optDouble("temperature_2m", Double.NaN);
        double feels=c.optDouble("apparent_temperature", temp);
        current.put("weatherCode", code(c.optInt("weather_code", 0)));
        JSONObject currentTemp = new JSONObject();
        currentTemp.put("temperature", temp);
        currentTemp.put("sourceFeelsLike", feels);
        currentTemp.put("computedApparent", feels);
        current.put("temperature", currentTemp);
        current.put("relativeHumidity", c.optInt("relative_humidity_2m", -1));
        current.put("windSpeed", c.optDouble("wind_speed_10m", Double.NaN));
        current.put("windDirection", c.optInt("wind_direction_10m", 0));
        current.put("visibility", c.optDouble("visibility", Double.NaN));
        current.put("isDay", c.optInt("is_day", 1) == 1);
        out.put("current", current);

        JSONObject h=root.optJSONObject("hourly");
        JSONArray hours=new JSONArray();
        if (h!=null) {
            JSONArray times=h.optJSONArray("time"), temps=h.optJSONArray("temperature_2m");
            JSONArray codes=h.optJSONArray("weather_code"), rain=h.optJSONArray("precipitation_probability");
            JSONArray apparent=h.optJSONArray("apparent_temperature");
            JSONArray daylight=h.optJSONArray("is_day");
            int n=times==null?0:times.length();
            for(int i=0;i<n;i++) {
                JSONObject x=new JSONObject();
                x.put("date", epoch(times.optString(i)));
                x.put("weatherCode", code(codes==null?0:codes.optInt(i,0)));
                JSONObject ht = new JSONObject();
                if(temps!=null && i<temps.length()) ht.put("temperature",temps.optDouble(i));
                if(apparent!=null && i<apparent.length()) {
                    ht.put("sourceFeelsLike",apparent.optDouble(i));
                    ht.put("computedApparent",apparent.optDouble(i));
                }
                x.put("temperature", ht);
                if(rain!=null && i<rain.length()) x.put("precipitationProbability",rain.optInt(i));
                if(daylight!=null && i<daylight.length()) x.put("isDaylight",daylight.optInt(i,1)==1);
                hours.put(x);
            }
        }
        out.put("hourly", hours);

        JSONObject d=root.optJSONObject("daily");
        JSONArray days=new JSONArray();
        if(d!=null) {
            JSONArray dates=d.optJSONArray("time"), max=d.optJSONArray("temperature_2m_max");
            JSONArray min=d.optJSONArray("temperature_2m_min"), codes=d.optJSONArray("weather_code");
            JSONArray rain=d.optJSONArray("precipitation_probability_max");
            JSONArray sunrise=d.optJSONArray("sunrise"), sunset=d.optJSONArray("sunset");
            int n=dates==null?0:dates.length();
            for(int i=0;i<n;i++) {
                JSONObject day=new JSONObject();
                int wmo=codes==null?0:codes.optInt(i,0);
                day.put("date",epoch(dates.optString(i)));
                day.put("weatherCode",code(wmo));
                day.put("precipitationProbability",rain==null?JSONObject.NULL:rain.opt(i));
                day.put("sunrise",sunrise==null?JSONObject.NULL:sunrise.opt(i));
                day.put("sunset",sunset==null?JSONObject.NULL:sunset.opt(i));
                JSONObject dayPart=new JSONObject(); dayPart.put("weatherCode",code(wmo));
                JSONObject dayTemp=new JSONObject();
                if(max!=null && i<max.length()) dayTemp.put("temperature",max.optDouble(i));
                dayPart.put("temperature",dayTemp);
                JSONObject nightPart=new JSONObject(); nightPart.put("weatherCode",code(wmo));
                JSONObject nightTemp=new JSONObject();
                if(min!=null && i<min.length()) nightTemp.put("temperature",min.optDouble(i));
                nightPart.put("temperature",nightTemp);
                day.put("day",dayPart); day.put("night",nightPart);
                days.put(day);
            }
        }
        out.put("daily", days);
        out.put("source", "Sense4/Open-Meteo");
        out.put("lastUpdate", System.currentTimeMillis());
        return out;
    }

    @Override public String getType(Uri uri) { return "vnd.android.cursor.dir/vnd.sense4.weather"; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException("read only"); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException("read only"); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException("read only"); }
}