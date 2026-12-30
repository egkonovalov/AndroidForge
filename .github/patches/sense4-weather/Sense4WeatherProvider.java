package io.github.neptaligonzalez7.weather4;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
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
 * Read-only HTC compatibility bridge.
 * It exposes Sense4's own cached Open-Meteo forecast in the schema consumed by
 * HTC WeatherClock. It does not make network requests itself.
 */
public final class Sense4WeatherProvider extends ContentProvider {
    public static final String AUTHORITY = "io.github.neptaligonzalez7.weather4.sense4test.provider.weather";
    private static final String TAG = "Sense4WeatherProvider";
    private static final String HTC_UPDATE_ACTION = "com.htc.widget.weatherclock.sense4test.ACTION_WEATHER_UPDATED";
    private static final String HTC_TEST_PACKAGE = "com.htc.widget.weatherclock.sense4test";
    private static final long FRESH_MS = 20L * 60L * 1000L;
    private static final long PERIODIC_MS = 60L * 60L * 1000L;
    private static final int PERIODIC_JOB_ID = 0x1131;
    private static final int IMMEDIATE_JOB_ID = 0x1132;

    private static final String[] PLACE_COLUMNS = {
        "id","latitude","longitude","is_current_position","timezone",
        "custom_name","city","district","admin2","admin1","country"
    };
    private static final String[] WEATHER_COLUMNS = {"weather"};

    @Override public boolean onCreate() {
        ensureRefreshJobs(getContext());
        return true;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        if (uri == null) return null;
        if (!isAllowedCaller()) {
            Log.w(TAG, "Rejected provider caller " + getCallingPackage());
            throw new SecurityException("Sense4 weather data is reserved for the HTC test widget");
        }
        ensureRefreshJobs(getContext());
        String path = uri.getLastPathSegment();
        if ("locations".equals(path)) return locations();
        if ("weather".equals(path)) return weather(selection, selectionArgs);
        return null;
    }

    private boolean isAllowedCaller() {
        String caller = getCallingPackage();
        if (caller != null) return HTC_TEST_PACKAGE.equals(caller);
        Context context = getContext();
        if (context == null) return false;
        String[] packages = context.getPackageManager().getPackagesForUid(Binder.getCallingUid());
        if (packages == null) return false;
        for (String name : packages) {
            if (HTC_TEST_PACKAGE.equals(name)) return true;
        }
        return false;
    }

    /** Called by Sense4 after a city list or forecast cache has changed. */
    public static void notifyWeatherUpdated(Context context) {
        if (context == null) return;
        try {
            Intent intent = new Intent(HTC_UPDATE_ACTION);
            intent.setPackage(HTC_TEST_PACKAGE);
            context.sendBroadcast(intent);
        } catch (Exception e) {
            Log.w(TAG, "Cannot notify HTC test widget", e);
        }
    }

    private static void ensureRefreshJobs(Context context) {
        if (context == null) return;
        try {
            JobScheduler scheduler = context.getSystemService(JobScheduler.class);
            if (scheduler == null) return;
            ComponentName service = new ComponentName(context, "io.github.neptaligonzalez7.weather4.WeatherRefreshJob");

            if (scheduler.getPendingJob(PERIODIC_JOB_ID) == null) {
                JobInfo periodic = new JobInfo.Builder(PERIODIC_JOB_ID, service)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(PERIODIC_MS)
                    .setPersisted(true)
                    .build();
                scheduler.schedule(periodic);
            }

            JSONArray cities = new JSONArray(context
                .getSharedPreferences("weather", Context.MODE_PRIVATE)
                .getString("cities", "[]"));
            long now = System.currentTimeMillis();
            boolean stale = false;
            for (int i = 0; i < cities.length(); i++) {
                JSONObject city = cities.optJSONObject(i);
                if (city == null) continue;
                File cache = forecastFile(context, city);
                if (!cache.isFile() || now - cache.lastModified() >= FRESH_MS) {
                    stale = true;
                    break;
                }
            }
            if (stale && scheduler.getPendingJob(IMMEDIATE_JOB_ID) == null) {
                JobInfo immediate = new JobInfo.Builder(IMMEDIATE_JOB_ID, service)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build();
                scheduler.schedule(immediate);
            }
        } catch (Exception e) {
            Log.w(TAG, "Cannot schedule Sense4 forecast refresh", e);
        }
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
                String id = cityKey(c);
                String name = c.optString("name", "");
                String region = c.optString("region", "");
                String timezone = timezoneForCity(getContext(), c);
                out.addRow(new Object[]{id, Double.toString(lat), Double.toString(lon),
                    here ? "1" : "0", timezone, "",
                    name, "", "", region, ""});
            }
        } catch (Exception e) {
            Log.e(TAG, "Cannot read Sense4 city list", e);
        }
        return out;
    }

    private Cursor weather(String selection, String[] selectionArgs) {
        MatrixCursor out = new MatrixCursor(WEATHER_COLUMNS);
        String id = null;
        if (selectionArgs != null && selectionArgs.length > 0) id = selectionArgs[0];
        if (id == null && selection != null && selection.startsWith("id=")) {
            id = selection.substring(3);
        }
        if (id == null || id.isEmpty()) return out;
        try {
            JSONObject city = findCity(id);
            if (city == null) return out;
            File f = forecastFile(getContext(), city);
            if (!f.isFile()) return out;
            JSONObject root = new JSONObject(read(f));
            TimeZone zone = TimeZone.getTimeZone(root.optString(
                "timezone", TimeZone.getDefault().getID()));
            JSONObject converted = convert(root, zone);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            GZIPOutputStream gzip = new GZIPOutputStream(bytes);
            gzip.write(converted.toString().getBytes(StandardCharsets.UTF_8));
            gzip.close();
            out.addRow(new Object[]{bytes.toByteArray()});
        } catch (Exception e) {
            Log.e(TAG, "Cannot convert Sense4 forecast for " + id, e);
        }
        return out;
    }

    private JSONObject findCity(String id) throws Exception {
        JSONArray a = new JSONArray(getContext()
            .getSharedPreferences("weather", Context.MODE_PRIVATE)
            .getString("cities", "[]"));
        for (int i = 0; i < a.length(); i++) {
            JSONObject c = a.optJSONObject(i);
            if (c != null && id.equals(cityKey(c))) return c;
        }
        return null;
    }

    private static String cityKey(JSONObject city) {
        if (city.optBoolean("here", false)) return "here";
        return String.format(Locale.US, "%.3f_%.3f",
            city.optDouble("lat"), city.optDouble("lon"));
    }

    private static File forecastFile(Context context, JSONObject city) {
        return new File(context.getFilesDir(), "forecast_" + cityKey(city) + ".json");
    }

    private static String timezoneForCity(Context context, JSONObject city) {
        try {
            File f = forecastFile(context, city);
            if (f.isFile()) {
                String zone = new JSONObject(read(f)).optString("timezone", "");
                if (!zone.isEmpty()) return zone;
            }
        } catch (Exception e) {
            Log.w(TAG, "Cannot read city timezone", e);
        }
        return TimeZone.getDefault().getID();
    }

    private static JSONObject boxed(double number) throws Exception {
        JSONObject value = new JSONObject();
        value.put("value", Double.isFinite(number) ? number : JSONObject.NULL);
        return value;
    }

    private static JSONObject precipitation(double probability) throws Exception {
        JSONObject result = new JSONObject();
        result.put("total", boxed(probability));
        return result;
    }

    private static String read(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private static long epoch(String iso, TimeZone zone) {
        if (iso == null || iso.isEmpty()) return 0L;
        String[] patterns = {"yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd"};
        for (String p : patterns) try {
            SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
            f.setTimeZone(zone);
            Date d = f.parse(iso);
            if (d != null) return d.getTime();
        } catch (Exception ignored) {}
        return 0L;
    }

    private static String code(int wmo) {
        if (wmo == 0) return "clear";
        if (wmo == 1 || wmo == 2) return "partly_cloudy";
        if (wmo == 3) return "cloudy";
        if (wmo == 45 || wmo == 48) return "fog";
        if (wmo == 51 || wmo == 53 || wmo == 55) return "rain";
        if (wmo == 56 || wmo == 57 || wmo == 66 || wmo == 67) return "sleet";
        if (wmo == 61 || wmo == 63 || wmo == 65) return "rain";
        if (wmo == 71 || wmo == 73 || wmo == 75 || wmo == 77) return "snow";
        if (wmo == 80 || wmo == 81 || wmo == 82) return "rain";
        if (wmo == 85 || wmo == 86) return "snow";
        if (wmo == 95 || wmo == 96 || wmo == 99) return "thunderstorm";
        return "cloudy";
    }

    private static JSONObject convert(JSONObject root, TimeZone zone) throws Exception {
        JSONObject out = new JSONObject();
        JSONObject c = root.optJSONObject("current");
        if (c == null) c = new JSONObject();

        JSONObject current = new JSONObject();
        current.put("weatherCode", code(c.optInt("weather_code", 0)));

        double temp = c.optDouble("temperature_2m", Double.NaN);
        double feels = c.optDouble("apparent_temperature", temp);
        JSONObject currentTemp = new JSONObject();
        currentTemp.put("temperature", boxed(temp));
        currentTemp.put("sourceFeelsLike", boxed(feels));
        currentTemp.put("computedApparent", boxed(feels));
        current.put("temperature", currentTemp);

        current.put("relativeHumidity", boxed(c.optDouble("relative_humidity_2m", Double.NaN)));

        JSONObject wind = new JSONObject();
        wind.put("degree", c.optDouble("wind_direction_10m", 0));
        double speedKmh = c.optDouble("wind_speed_10m", Double.NaN);
        wind.put("speed", boxed(speedKmh * 0.6213711922));
        current.put("wind", wind);

        double visibilityMeters = c.optDouble("visibility", Double.NaN);
        current.put("visibility", boxed(visibilityMeters / 1609.344));
        current.put("isDay", c.optInt("is_day", 1) == 1);
        out.put("current", current);

        JSONObject h = root.optJSONObject("hourly");
        JSONArray hours = new JSONArray();
        if (h != null) {
            JSONArray times = h.optJSONArray("time");
            JSONArray temps = h.optJSONArray("temperature_2m");
            JSONArray codes = h.optJSONArray("weather_code");
            JSONArray rain = h.optJSONArray("precipitation_probability");
            JSONArray apparent = h.optJSONArray("apparent_temperature");
            JSONArray daylight = h.optJSONArray("is_day");
            int n = times == null ? 0 : times.length();
            for (int i = 0; i < n; i++) {
                JSONObject x = new JSONObject();
                x.put("date", epoch(times.optString(i), zone));
                x.put("weatherCode", code(codes == null ? 0 : codes.optInt(i, 0)));
                JSONObject ht = new JSONObject();
                ht.put("temperature", boxed(temps == null || i >= temps.length()
                    ? Double.NaN : temps.optDouble(i)));
                double apparentValue = apparent == null || i >= apparent.length()
                    ? Double.NaN : apparent.optDouble(i);
                ht.put("sourceFeelsLike", boxed(apparentValue));
                ht.put("computedApparent", boxed(apparentValue));
                x.put("temperature", ht);
                if (rain != null && i < rain.length()) {
                    x.put("precipitationProbability", precipitation(rain.optDouble(i)));
                }
                if (daylight != null && i < daylight.length()) {
                    x.put("isDaylight", daylight.optInt(i, 1) == 1);
                }
                hours.put(x);
            }
        }
        out.put("hourly", hours);

        JSONObject d = root.optJSONObject("daily");
        JSONArray days = new JSONArray();
        if (d != null) {
            JSONArray dates = d.optJSONArray("time");
            JSONArray max = d.optJSONArray("temperature_2m_max");
            JSONArray min = d.optJSONArray("temperature_2m_min");
            JSONArray codes = d.optJSONArray("weather_code");
            JSONArray rain = d.optJSONArray("precipitation_probability_max");
            JSONArray sunrise = d.optJSONArray("sunrise");
            JSONArray sunset = d.optJSONArray("sunset");
            int n = dates == null ? 0 : dates.length();
            for (int i = 0; i < n; i++) {
                JSONObject day = new JSONObject();
                int wmo = codes == null ? 0 : codes.optInt(i, 0);
                day.put("date", epoch(dates.optString(i), zone));
                day.put("weatherCode", code(wmo));
                double probability = rain == null || i >= rain.length()
                    ? Double.NaN : rain.optDouble(i);

                JSONObject dayPart = new JSONObject();
                dayPart.put("weatherCode", code(wmo));
                JSONObject dayTemp = new JSONObject();
                dayTemp.put("temperature", boxed(max == null || i >= max.length()
                    ? Double.NaN : max.optDouble(i)));
                dayPart.put("temperature", dayTemp);
                if (Double.isFinite(probability)) {
                    dayPart.put("precipitationProbability", precipitation(probability));
                }

                JSONObject nightPart = new JSONObject();
                nightPart.put("weatherCode", code(wmo));
                JSONObject nightTemp = new JSONObject();
                nightTemp.put("temperature", boxed(min == null || i >= min.length()
                    ? Double.NaN : min.optDouble(i)));
                nightPart.put("temperature", nightTemp);
                if (Double.isFinite(probability)) {
                    nightPart.put("precipitationProbability", precipitation(probability));
                }

                day.put("day", dayPart);
                day.put("night", nightPart);
                if (sunrise != null && i < sunrise.length()) day.put("sunrise", sunrise.opt(i));
                if (sunset != null && i < sunset.length()) day.put("sunset", sunset.opt(i));
                days.put(day);
            }
        }
        out.put("daily", days);
        out.put("source", "Sense4/Open-Meteo");
        out.put("lastUpdate", System.currentTimeMillis());
        return out;
    }

    @Override public String getType(Uri uri) {
        return "vnd.android.cursor.dir/vnd.sense4.weather";
    }
    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("read only");
    }
    @Override public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException("read only");
    }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException("read only");
    }
}
