package com.hcdc.ecomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Private account data. Prices and order status never come from this document. */
final class StoreData {
    String displayName = "";
    String address = "";
    Map<String,Object> deliveryAddress = new HashMap<>();
    final Map<String, Long> cart = new HashMap<>();
    final List<String> wishlist = new ArrayList<>();

    static String productId(int index) { return "product-" + index; }

    static StoreData from(Map<String, Object> fields) {
        StoreData result = new StoreData();
        if (fields == null) return result;
        if (fields.get("displayName") instanceof String) result.displayName = (String) fields.get("displayName");
        if (fields.get("address") instanceof String) result.address = (String) fields.get("address");
        result.deliveryAddress = new HashMap<>(CommerceApi.map(fields.get("deliveryAddress")));
        Object rawCart = fields.get("cart");
        Object rawWishlist = fields.get("wishlist");
        for (int i = 0; i < 4; i++) {
            String id = productId(i);
            Object quantity = rawCart instanceof Map ? ((Map<?, ?>) rawCart).get(id) : null;
            if (quantity instanceof Number && ((Number) quantity).longValue() > 0)
                result.cart.put(id, Math.min(99, ((Number) quantity).longValue()));
            if (rawWishlist instanceof List && ((List<?>) rawWishlist).contains(id)) result.wishlist.add(id);
        }
        return result;
    }

    int quantity(int index) { return cart.getOrDefault(productId(index), 0L).intValue(); }
    boolean wished(int index) { return wishlist.contains(productId(index)); }
    Map<String, Object> fields() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("displayName", displayName);
        fields.put("address", address);
        fields.put("deliveryAddress", new HashMap<>(deliveryAddress));
        fields.put("cart", new HashMap<>(cart));
        fields.put("wishlist", new ArrayList<>(wishlist));
        return fields;
    }
}
