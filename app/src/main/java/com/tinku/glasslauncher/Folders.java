package com.tinku.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Folder haru: naam + app (package) ko list. SharedPreferences ma JSON ko rup ma. */
final class Folders {
    private static final String KEY = "folders";

    private Folders() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("tinku", Context.MODE_PRIVATE);
    }

    private static JSONArray load(Context c) {
        try {
            return new JSONArray(sp(c).getString(KEY, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static void save(Context c, JSONArray a) {
        sp(c).edit().putString(KEY, a.toString()).apply();
    }

    static List<String> names(Context c) {
        List<String> out = new ArrayList<String>();
        JSONArray a = load(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(o.optString("n"));
        }
        return out;
    }

    static List<String> apps(Context c, String name) {
        List<String> out = new ArrayList<String>();
        JSONArray a = load(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && name.equals(o.optString("n"))) {
                JSONArray p = o.optJSONArray("p");
                if (p != null) {
                    for (int j = 0; j < p.length(); j++) out.add(p.optString(j));
                }
            }
        }
        return out;
    }

    static boolean contains(Context c, String name, String pkg) {
        return apps(c, name).contains(pkg);
    }

    /** App folder ma chhaina bhane thapne, chha bhane hatau. Khali folder aafai hatchha. */
    static void toggle(Context c, String name, String pkg) {
        write(c, name, pkg, !contains(c, name, pkg));
    }

    /** Naya folder (ya pahile nai chha bhane tyahi) ma app thapne. */
    static void add(Context c, String name, String pkg) {
        if (!contains(c, name, pkg)) write(c, name, pkg, true);
    }

    private static void write(Context c, String name, String pkg, boolean add) {
        try {
            JSONArray a = load(c);
            JSONArray res = new JSONArray();
            boolean found = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                if (name.equals(o.optString("n"))) {
                    found = true;
                    List<String> l = apps(c, name);
                    if (add) {
                        if (!l.contains(pkg)) l.add(pkg);
                    } else {
                        l.remove(pkg);
                    }
                    if (l.isEmpty()) continue;
                    JSONObject n = new JSONObject();
                    n.put("n", name);
                    n.put("p", new JSONArray(l));
                    res.put(n);
                } else {
                    res.put(o);
                }
            }
            if (!found && add) {
                JSONObject n = new JSONObject();
                n.put("n", name);
                n.put("p", new JSONArray(java.util.Collections.singletonList(pkg)));
                res.put(n);
            }
            save(c, res);
        } catch (Exception e) {
            // folder save huna sakena
        }
    }
}
