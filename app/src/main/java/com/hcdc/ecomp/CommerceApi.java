package com.hcdc.ecomp;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Spark-compatible Firestore operations, validated by security rules. */
final class CommerceApi {
    private static final long[] PRICES = {1511600, 722500, 55000, 640000};

    static Map<String, Object> values(Object... pairs) {
        Map<String, Object> result = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) result.put((String)pairs[i], pairs[i + 1]);
        return result;
    }
    @SuppressWarnings("unchecked") static Map<String, Object> map(Object value) {
        return value instanceof Map ? (Map<String, Object>)value : new HashMap<>();
    }
    static List<Map<String, Object>> rows(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List) for (Object item : (List<?>)value) if (item instanceof Map) result.add(map(item));
        return result;
    }
    static String string(Map<String, Object> value, String key) {
        Object item = value.get(key);
        return item instanceof String ? (String)item : "";
    }
    static long number(Map<String, Object> value, String key) {
        Object item = value.get(key);
        return item instanceof Number ? ((Number)item).longValue() : 0;
    }
    static String money(long centavos) { return String.format(Locale.US, "\u20b1%,.2f", centavos / 100.0); }
    static long price(int id) { return PRICES[id]; }

    static Task<Map<String, Object>> call(String name, Map<String, Object> data) {
        return SparkStore.call(name, data);
    }
    static Task<Map<String, Object>> catalog() {
        return call("storeCatalog", Collections.emptyMap()).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            Map<String, Object> data = task.getResult();
            for (Map<String, Object> product : rows(data.get("products"))) {
                String id = string(product, "id");
                for (int i = 0; i < 4; i++) if (id.equals(StoreData.productId(i))) {
                    PRICES[i] = number(product, "priceCentavos");
                }
            }
            return data;
        });
    }
    static String error(Exception error) {
        if (error instanceof IllegalArgumentException) return error.getMessage();
        if (error != null && error.getCause() instanceof IllegalArgumentException) return error.getCause().getMessage();
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException)error).getCode()) {
                case PERMISSION_DENIED: return "This action is not available for your account. Check that the latest Firestore rules are published and retry.";
                case UNAVAILABLE: case DEADLINE_EXCEEDED:
                    return "Cannot reach the store. Check your connection and retry. If you were placing an order, use the same checkout to recover its result.";
                case INTERNAL: return "The store could not complete this request. Please retry shortly.";
                default: return "The request could not be completed. Refresh the page and try again.";
            }
        }
        return StoreActivity.error(error);
    }
}
