package Layanan;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

/**
 * Pakai library Gson (Apache 2.0) - https://github.com/google/gson
 *
 * @author Mikhael
 */
public class Json {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .create();

    public static String tulis(Object obj) {
        return GSON.toJson(obj);
    }

    public static Object baca(String teks) {
        try {
            return GSON.fromJson(teks, Object.class);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("Format JSON rusak: " + e.getMessage(), e);
        }
    }
}
