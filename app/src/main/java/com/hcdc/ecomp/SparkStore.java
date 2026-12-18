package com.hcdc.ecomp;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import static com.hcdc.ecomp.CommerceApi.*;

/** Spark-only shopping data. Firestore rules independently validate amounts and changes. */
final class SparkStore {
    static final long DELIVERY_FEE = 12500;
    private static final FirebaseFirestore DB = AccountStore.database();
    private static final String VOUCHER = "ECOMP500";

    static Task<Map<String, Object>> call(String operation, Map<String, Object> data) {
        try {
            if (operation.equals("storeCatalog")) return Tasks.forResult(catalogData());
            String uid = AccountStore.uid();
            if (uid.isEmpty()) throw bad("Sign in to continue.");
            switch (operation) {
                case "listMyVouchers": return vouchers(uid).continueWith(task -> values("vouchers", result(task)));
                case "profileOverview": return overview(uid);
                case "checkoutContext": return context(uid, data);
                case "checkoutQuote": return DB.runTransaction(tx -> displayQuote(quote(tx, uid, data)));
                case "placeCodOrder": return place(uid, data);
                case "listMyOrders": return orders(uid, data);
                case "getOrder": return checkedOrder(string(data, "orderId")).get(Source.SERVER).continueWith(task -> {
                    DocumentSnapshot order = result(task);
                    if (!order.exists()) throw bad("Order not found.");
                    return values("order", displayOrder(order));
                });
                case "cancelOrder": return cancel(uid, data);
                case "deleteCustomerAccount": return removeAccount(uid);
                default: throw bad("This shopping action is unavailable.");
            }
        } catch (Exception exception) { return Tasks.forException(exception); }
    }
    private static <T> T result(Task<T> task) throws Exception {
        if (!task.isSuccessful()) throw task.getException();
        return task.getResult();
    }
    private static IllegalArgumentException bad(String message) { return new IllegalArgumentException(message); }
    private static DocumentReference ref(String path) { return DB.document(path); }
    private static DocumentReference redemption(String uid) { return ref("users/" + uid + "/vouchers/" + VOUCHER); }
    private static String text(Object raw, String label, int min, int max) {
        if (!(raw instanceof String)) throw bad(label + " is required.");
        String value = ((String)raw).trim();
        if (value.length() < min || value.length() > max) throw bad(label + " must contain " + min + "-" + max + " characters.");
        return value;
    }
    private static Map<String, Object> settings() {
        return values("shippingFeeCentavos", DELIVERY_FEE, "supportEmail", "", "supportPhone", "",
                "supportHours", "Demo store: live support is unavailable.", "returnPolicy", "Contact support for faulty or incorrect items. Keep your order number and receipt. Product warranty terms apply.");
    }
    private static Map<String, Object> catalogData() {
        List<Map<String, Object>> products = new ArrayList<>();
        for (int i = 0; i < 4; i++) products.add(values("id", StoreData.productId(i), "name", StoreActivity.NAMES[i], "priceCentavos", price(i)));
        return values("products", products, "settings", settings());
    }
    private static Task<List<Map<String, Object>>> vouchers(String uid) {
        return redemption(uid).get(Source.SERVER).continueWith(task -> result(task).exists() ? Collections.emptyList()
                : Collections.singletonList(values("code", VOUCHER, "discountCentavos", 50000L, "minSpendCentavos", 500000L, "expiresAtMillis", 0L)));
    }
    private static Task<Map<String, Object>> overview(String uid) {
        Task<DocumentSnapshot> account = ref("users/" + uid).get(Source.SERVER);
        Task<List<Map<String, Object>>> vouchers = vouchers(uid);
        return Tasks.whenAll(account, vouchers).continueWith(done -> {
            result(done);
            return values("orderCount", number(map(account.getResult().getData()), "orderCount"), "voucherCount", vouchers.getResult().size());
        });
    }
    private static String hash(String input) {
        try {
            StringBuilder output = new StringBuilder();
            for (byte part : MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8))) output.append(String.format(Locale.US, "%02x", part & 255));
            return output.toString();
        } catch (Exception exception) { throw new IllegalStateException(exception); }
    }
    private static String canonical(Object object) {
        if (object instanceof Map) {
            List<String> pairs = new ArrayList<>();
            for (Map.Entry<String, Object> entry : new TreeMap<>(map(object)).entrySet()) pairs.add(org.json.JSONObject.quote(entry.getKey()) + ":" + canonical(entry.getValue()));
            return "{" + android.text.TextUtils.join(",", pairs) + "}";
        }
        if (object instanceof List) {
            List<String> items = new ArrayList<>(); for (Object item : (List<?>)object) items.add(canonical(item));
            return "[" + android.text.TextUtils.join(",", items) + "]";
        }
        return object instanceof String ? org.json.JSONObject.quote((String)object) : String.valueOf(object);
    }
    private static String orderId(String uid, Map<String, Object> data) {
        String request = text(data.get("requestId"), "Checkout request", 36, 36);
        if (!request.matches("[a-fA-F0-9-]{36}")) throw bad("Invalid checkout request. Reopen checkout.");
        return hash(uid + ":" + request);
    }
    private static DocumentReference checkedOrder(String id) {
        if (!id.matches("[a-f0-9]{64}")) throw bad("Invalid order ID.");
        return ref("orders/" + id);
    }
    private static Task<Map<String, Object>> context(String uid, Map<String, Object> data) {
        return ref("orders/" + orderId(uid, data)).get(Source.SERVER).onSuccessTask(previous -> {
            if (previous.exists()) return Tasks.forResult(values("completedOrder", displayOrder(previous)));
            return ref("users/" + uid).get(Source.SERVER).continueWith(task -> {
                Map<String, Object> account = map(result(task).getData());
                if (!string(data,"checkoutMode").equals("buyNow") && map(account.get("cart")).isEmpty()) throw bad("Your shopping cart is empty.");
                return values("displayName", string(account, "displayName"), "address", string(account, "address"), "settings", settings(), "deliveryAddress", map(account.get("deliveryAddress")), "cart", map(account.get("cart")));
            });
        });
    }
    private static Map<String, Object> quote(Transaction tx, String uid, Map<String, Object> data) throws com.google.firebase.firestore.FirebaseFirestoreException {
        if (tx.get(ref("accountClosures/" + uid)).exists()) throw bad("This account is being removed.");
        Map<String, Object> account = map(tx.get(ref("users/" + uid)).getData());
        Map<String,Object> recipient=delivery(map(data.get("recipient")));
        Map<String,Object> cart=map(account.get("cart"));
        Map<String,Object> selected=map(data.get("selected"));
        String mode=string(data,"checkoutMode");
        if(!mode.equals("cart")&&!mode.equals("buyNow"))throw bad("Reopen checkout to choose products.");
        List<Map<String, Object>> items = new ArrayList<>(); long subtotal = 0;
        for (int i = 0; i < 4; i++) {
            long quantity = number(selected, StoreData.productId(i));
            if(mode.equals("cart") && quantity>number(cart,StoreData.productId(i)))throw bad("Your cart changed. Reopen checkout.");
            if (quantity < 0 || quantity > 99) throw bad("Update the quantity in your bag and retry.");
            items.add(values("productId", StoreData.productId(i), "name", StoreActivity.NAMES[i], "unitPriceCentavos", price(i), "quantity", quantity));
            subtotal += quantity * price(i);
        }
        if (subtotal == 0) throw bad("Your shopping bag is empty.");
        String code = string(data, "voucherCode").trim().toUpperCase(Locale.ROOT); long discount = 0;
        if (!code.isEmpty()) {
            if (!code.equals(VOUCHER)) throw bad("This voucher code is unavailable.");
            if (redemptionRead(tx, uid).exists()) throw bad("You have already used this voucher.");
            if (subtotal < 500000) throw bad("Spend at least " + money(500000) + " to use this voucher.");
            discount = 50000;
        }
        Map<String, Object> quote = values("items", items, "recipient", recipient, "voucherCode", code, "subtotalCentavos", subtotal,
                "discountCentavos", discount, "shippingFeeCentavos", DELIVERY_FEE, "totalCentavos", subtotal - discount + DELIVERY_FEE,
                "paymentMethod", "cod", "checkoutMode", mode, "storePolicy", string(settings(), "returnPolicy"));
        quote.put("quoteHash", hash(canonical(quote)));
        return quote;
    }
    static Map<String,Object> delivery(Map<String,Object> raw){
        String phone=text(raw.get("phone"),"Phone",7,25).replaceAll("[ ()-]","");
        if(!phone.matches("[+]?[0-9]{10,15}"))throw bad("Enter a valid phone number.");
        return values("name",text(raw.get("name"),"Recipient name",2,100),"phone",phone,
            "country",text(raw.get("country"),"Country",1,100),"region",text(raw.get("region"),"Region",1,100),
            "area",text(raw.get("area"),"City",1,100),"address",text(raw.get("address"),"Street address",10,500));
    }
    private static DocumentSnapshot redemptionRead(Transaction tx, String uid) throws com.google.firebase.firestore.FirebaseFirestoreException { return tx.get(redemption(uid)); }
    private static Task<Map<String, Object>> place(String uid, Map<String, Object> data) {
        String id = orderId(uid, data); DocumentReference orderRef = ref("orders/" + id);
        return DB.runTransaction(tx -> {
            if (tx.get(orderRef).exists()) return null;
            Map<String, Object> quote = quote(tx, uid, data);
            if (!string(quote, "quoteHash").equals(string(data, "quoteHash"))) throw bad("Your bag changed. Review the order again.");
            DocumentReference accountRef = ref("users/" + uid); Map<String, Object> account = map(tx.get(accountRef).getData());
            Map<String, Object> order = new HashMap<>(quote); order.remove("quoteHash");
            order.putAll(values("userId", uid, "requestId", string(data, "requestId"), "orderNumber", "EC-" + id.substring(0, 12).toUpperCase(Locale.ROOT),
                    "status", "pending", "paymentStatus", "unpaid", "createdAt", FieldValue.serverTimestamp(), "updatedAt", FieldValue.serverTimestamp(),
                    "revision", 0L, "personalDataRemoved", false, "history", values("0", values("status", "pending", "at", FieldValue.serverTimestamp()))));
            tx.set(orderRef, order);
            Map<String,Object> remaining=new HashMap<>(map(account.get("cart")));
            if(string(quote,"checkoutMode").equals("cart"))for(Map<String,Object> item:rows(quote.get("items"))){String key=string(item,"productId");long left=number(remaining,key)-number(item,"quantity");if(left==0)remaining.remove(key);else remaining.put(key,left);}
            tx.update(accountRef, values("cart", remaining, "deliveryAddress", quote.get("recipient"), "activeOrderCount", number(account, "activeOrderCount") + 1,
                    "orderCount", number(account, "orderCount") + 1, "lastOrderId", id));
            if (!string(quote, "voucherCode").isEmpty()) tx.set(redemption(uid), values("orderId", id));
            return null;
        }).onSuccessTask(ignored -> orderRef.get(Source.SERVER)).continueWith(task -> values("order", displayOrder(result(task))));
    }
    private static Task<Map<String, Object>> orders(String uid, Map<String, Object> data) {
        Query query = DB.collection("orders").whereEqualTo("userId", uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(50);
        Query first = query; String after = string(data, "afterId");
        Task<QuerySnapshot> read = after.isEmpty() ? query.get(Source.SERVER) : checkedOrder(after).get(Source.SERVER).onSuccessTask(snapshot -> {
            if (!snapshot.exists()) throw bad("This order page is unavailable. Refresh orders.");
            return first.startAfter(snapshot).get(Source.SERVER);
        });
        return read.continueWith(task -> {
            QuerySnapshot snapshots = result(task); List<Map<String, Object>> orders = new ArrayList<>();
            for (DocumentSnapshot snapshot : snapshots) orders.add(displayOrder(snapshot));
            return values("orders", orders, "hasMore", snapshots.size() == 50);
        });
    }
    private static Task<Map<String, Object>> cancel(String uid, Map<String, Object> data) {
        DocumentReference orderRef = checkedOrder(string(data, "orderId"));
        return DB.runTransaction(tx -> {
            DocumentSnapshot snapshot = tx.get(orderRef); if (!snapshot.exists()) throw bad("Order not found.");
            Map<String, Object> order = snapshot.getData(); String status = string(order, "status");
            if (!uid.equals(string(order, "userId"))) throw bad("This is not your order.");
            if (status.equals("cancelled")) return null;
            if (!status.equals("pending")) throw bad("This order can no longer be cancelled.");
            DocumentReference accountRef = ref("users/" + uid); Map<String, Object> account = map(tx.get(accountRef).getData());
            DocumentSnapshot redemption = string(order, "voucherCode").isEmpty() ? null : tx.get(redemption(uid));
            long revision = number(order, "revision") + 1;
            tx.update(orderRef, values("status", "cancelled", "updatedAt", FieldValue.serverTimestamp(), "revision", revision,
                    "history." + revision, values("status", "cancelled", "at", FieldValue.serverTimestamp())));
            tx.update(accountRef, values("activeOrderCount", number(account, "activeOrderCount") - 1, "lastOrderId", snapshot.getId()));
            if (redemption != null && redemption.exists() && snapshot.getId().equals(redemption.getString("orderId"))) tx.delete(redemption.getReference());
            return null;
        }).onSuccessTask(ignored -> orderRef.get(Source.SERVER)).continueWith(task -> values("order", displayOrder(result(task))));
    }
    private static Map<String, Object> displayQuote(Map<String, Object> source) {
        Map<String, Object> result = new HashMap<>(source); List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> item : rows(source.get("items"))) if (number(item, "quantity") > 0) items.add(item);
        result.put("items", items); return result;
    }
    private static Object plain(Object value) {
        if (value instanceof Timestamp) return ((Timestamp)value).toDate().getTime();
        if (value instanceof List) { List<Object> output = new ArrayList<>(); for (Object item : (List<?>)value) output.add(plain(item)); return output; }
        if (value instanceof Map) { Map<String, Object> output = new HashMap<>(); for (Map.Entry<String, Object> entry : map(value).entrySet()) output.put(entry.getKey(), plain(entry.getValue())); return output; }
        return value;
    }
    private static Map<String, Object> displayOrder(DocumentSnapshot snapshot) {
        Map<String, Object> data = displayQuote(map(plain(snapshot.getData()))); data.put("id", snapshot.getId());
        Map<String, Object> history = map(data.get("history")); List<Map<String, Object>> events = new ArrayList<>();
        for (int i = 0; i <= number(data, "revision"); i++) if (history.get(String.valueOf(i)) instanceof Map) events.add(map(history.get(String.valueOf(i))));
        data.put("history", events); return data;
    }
    private static Task<Map<String, Object>> removeAccount(String uid) {
        FirebaseUser user = AccountStore.user();
        return DB.runTransaction(tx -> {
            DocumentReference closureRef = ref("accountClosures/" + uid);
            if (tx.get(closureRef).exists()) return null;
            DocumentReference accountRef = ref("users/" + uid); DocumentSnapshot account = tx.get(accountRef);
            if (number(map(account.getData()), "activeOrderCount") != 0) throw bad("Cancel your pending orders before deleting this account.");
            tx.set(closureRef, values("requestedAt", FieldValue.serverTimestamp()));
            if (account.exists()) tx.delete(accountRef);
            return null;
        }).onSuccessTask(ignored -> redactPage(uid)).onSuccessTask(ignored -> redemption(uid).delete()).onSuccessTask(ignored -> {
            if (!AccountStore.isCurrent(uid)) throw bad("Your account has changed.");
            return user.delete();
        }).continueWith(task -> { result(task); return values("deleted", true); });
    }
    private static Task<Void> redactPage(String uid) {
        return redactPage(uid, null);
    }
    private static Task<Void> redactPage(String uid, DocumentSnapshot after) {
        Query query = DB.collection("orders").whereEqualTo("userId", uid).limit(200);
        if (after != null) query = query.startAfter(after);
        return query.get(Source.SERVER).onSuccessTask(snapshots -> {
            if (snapshots.isEmpty()) return Tasks.forResult(null);
            WriteBatch batch = DB.batch();
            for (DocumentSnapshot order : snapshots) if (!Boolean.TRUE.equals(order.get("personalDataRemoved")))
                batch.update(order.getReference(), values("recipient", values("name", "Removed account", "phone", "", "area", "", "address", "", "country", "", "region", ""), "personalDataRemoved", true));
            DocumentSnapshot last = snapshots.getDocuments().get(snapshots.size() - 1);
            return batch.commit().onSuccessTask(ignored -> snapshots.size() < 200 ? Tasks.forResult(null) : redactPage(uid, last));
        });
    }
}
