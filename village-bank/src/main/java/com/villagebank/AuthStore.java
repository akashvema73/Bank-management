package com.villagebank;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
/** Simple in-memory login tokens with 30 minute idle timeout (session timeout). */
public class AuthStore {
    static final Map<String, long[]> M = new ConcurrentHashMap<>();
    public static String create(Long uid) {
        String t = UUID.randomUUID().toString();
        M.put(t, new long[]{uid, System.currentTimeMillis()});
        return t;
    }
    public static Long get(String t) {
        if (t == null) return null;
        long[] v = M.get(t);
        if (v == null) return null;
        long now = System.currentTimeMillis();
        if (now - v[1] > 30L * 60 * 1000) { M.remove(t); return null; }
        v[1] = now;
        return v[0];
    }
}
