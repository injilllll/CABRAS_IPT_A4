package com.hcdc.ecomp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Customer COD checkout, vouchers, and order history. */
public class OrdersActivity extends AppCompatActivity {
    public static class State extends ViewModel {
        Task<Map<String, Object>> pending;
        Map<String, Object> data;
        Map<String, Object> quote;
        Map<String, Object> delivery;
        Bundle draft = new Bundle();
        String operation, uid, requestId, voucherCode = "", error;
        boolean confirmed;
    }
    private State state;
    private String page, selectedId;
    private LinearLayout body;
    private Task<?> observed;

    public static void open(Context context, String page) { open(context, page, ""); }
    static void open(Context context, String page, String id) {
        context.startActivity(new Intent(context, OrdersActivity.class).putExtra("page", page).putExtra("id", id));
    }
    static void checkout(Context context,int[] products,boolean buyNow){
        context.startActivity(new Intent(context,OrdersActivity.class).putExtra("page","Checkout").putExtra("products",products).putExtra("buyNow",buyNow));
    }
    private Map<String,Object> selection(){
        Map<String,Object> selected=new java.util.HashMap<>();int[] ids=getIntent().getIntArrayExtra("products");
        Map<String,Object> cart=state.data==null?args():CommerceApi.map(state.data.get("cart"));
        if(ids==null)ids=new int[]{0,1,2,3};for(int id:ids)if(id>=0&&id<4){long n=getIntent().getBooleanExtra("buyNow",false)?1:CommerceApi.number(cart,StoreData.productId(id));if(n>0)selected.put(StoreData.productId(id),n);}return selected;
    }
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        state = new ViewModelProvider(this).get(State.class);
        page = getIntent().getStringExtra("page");
        if (page == null) page = "My Orders";
        selectedId = getIntent().getStringExtra("id");
        if (selectedId == null) selectedId = "";
        if (state.uid == null) state.uid = AccountStore.uid();
        if (saved != null && state.draft.isEmpty() && state.uid.equals(saved.getString("uid"))) {
            Bundle draft = saved.getBundle("draft");
            if (draft != null) state.draft = draft;
        }
        if (page.equals("Checkout") && !state.uid.isEmpty() && state.requestId == null) {
            android.content.SharedPreferences prefs = getSharedPreferences("checkout_requests", MODE_PRIVATE);
            state.requestId = prefs.getString(state.uid, "");
            if (state.requestId.isEmpty()) {
                state.requestId = UUID.randomUUID().toString();
                // Save before sending: the same ID recovers an order after process death or a lost response.
                prefs.edit().putString(state.uid, state.requestId).commit();
            }
        }
        render();
        if (!state.uid.isEmpty() && state.data == null && state.pending == null) load();
    }
    @Override protected void onStart() {
        super.onStart();
        if (!state.uid.equals(AccountStore.uid())) { finish(); return; }
        if (state.pending != null) observe();
    }
    @Override protected void onResume() {
        super.onResume();
        if (state.pending == null && state.data != null && Arrays.asList("My Orders", "My Vouchers").contains(page)) load();
    }
    @Override protected void onStop() { observed = null; super.onStop(); }
    @Override protected void onSaveInstanceState(Bundle saved) {
        saved.putString("uid", state.uid);
        saved.putBundle("draft", state.draft);
        super.onSaveInstanceState(saved);
    }
    private void load() {
        if (state.uid.isEmpty()) return;
        switch (page) {
            case "Checkout": send("checkoutContext", args("requestId", state.requestId), "context"); break;
            case "My Orders": send("listMyOrders", args(), "list"); break;
            case "My Vouchers": send("listMyVouchers", args(), "vouchers"); break;
            case "Order details": send("getOrder", args("orderId", selectedId), "detail"); break;
            default: send("listMyOrders", args(), "list");
        }
    }
    private Map<String, Object> args(Object... values) { return CommerceApi.values(values); }
    private void send(String function, Map<String, Object> data, String operation) {
        if (state.pending != null) return;
        if(function.equals("checkoutContext")||function.equals("checkoutQuote")||function.equals("placeCodOrder")){data.put("checkoutMode",getIntent().getBooleanExtra("buyNow",false)?"buyNow":"cart");data.put("selected",selection());}
        state.error = null;
        state.operation = operation;
        state.pending = CommerceApi.call(function, data);
        render();
        if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) observe();
    }
    private void observe() {
        if (state.pending == null || observed == state.pending) return;
        observed = state.pending;
        state.pending.addOnCompleteListener(this, task -> {
            state.pending = null;
            observed = null;
            if (isFinishing() || !state.uid.equals(AccountStore.uid())) { finish(); return; }
            if (!task.isSuccessful()) {
                state.error = CommerceApi.error(task.getException());
            } else {
                Map<String, Object> result = task.getResult();
                switch (state.operation) {
                    case "quote": state.quote = result; break;
                    case "place": complete(CommerceApi.map(result.get("order"))); break;
                    case "save": finish(); return;
                    case "context":
                        if (result.get("completedOrder") instanceof Map) complete(CommerceApi.map(result.get("completedOrder")));
                        else state.data = result;
                        break;
                    case "change-status":
                        state.data = result;
                        break;
                    case "more":
                        List<Map<String, Object>> orders = CommerceApi.rows(state.data.get("orders"));
                        orders.addAll(CommerceApi.rows(result.get("orders")));
                        result.put("orders", orders);
                        state.data = result;
                        break;
                    default: state.data = result;
                }
            }
            render();
        });
    }
    private void complete(Map<String, Object> order) {
        state.data = args("order", order);
        state.quote = null;
        state.confirmed = true;
        getSharedPreferences("checkout_requests", MODE_PRIVATE).edit().remove(state.uid).commit();
    }
    private void render() {
        body = XmlViews.mount(this, R.layout.activity_orders, pageLayout(), state.confirmed ? "Order placed" : page);
        if (state.uid.isEmpty()) {
            text("Sign in to view and place orders.");
            button("Log In / Create account", () -> StoreActivity.open(this, "Log In"));
            return;
        }
        if (state.pending != null) { text("Please wait..."); return; }
        if (state.error != null) text(state.error);
        if (state.data == null && state.quote == null) { button("Retry", this::load); return; }
        if (state.confirmed) { body.removeAllViews(); confirmation(); return; }
        body.removeAllViews();
        switch (page) {
            case "Checkout": if (state.quote == null) checkout(); else review(); break;
            case "My Orders": orders(); break;
            case "My Vouchers": vouchers(); break;
            case "Order details": orderDetails(); break;
            default: text("Choose a shopping or order page.");
        }
    }
    private int pageLayout() {
        if (state.uid.isEmpty() || state.pending != null || (state.data == null && state.quote == null)) return R.layout.page_message;
        if (state.confirmed) return R.layout.page_order_confirmation;
        switch (page) {
            case "Checkout": return state.quote == null ? R.layout.page_checkout : R.layout.page_order_review;
            case "My Orders": return R.layout.page_orders;
            case "My Vouchers": return R.layout.page_vouchers;
            case "Order details": return R.layout.page_order_details;
            default: return R.layout.page_message;
        }
    }
    private void text(String message) {
        TextView view = (TextView)XmlViews.take(this, body, "ui_paragraph", R.layout.item_text);
        view.setText(message);
    }
    private void button(String caption, Runnable action) {
        MaterialButton button = (MaterialButton)XmlViews.take(this, body, "ui_action", R.layout.item_action);
        button.setText(caption);
        button.setOnClickListener(view -> action.run());
    }
    private EditText field(String key, String caption, String initial, int type) {
        EditText input = XmlViews.field(this, body, caption, state.draft.getString(key, initial), type);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { state.draft.putString(key, s.toString()); }
            public void afterTextChanged(Editable value) { }
        });
        return input;
    }
    private String value(EditText input) { return input.getText().toString().trim(); }
    private String displayDate(long millis) { return millis == 0 ? "" : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(millis)); }
    private String status(String value) { return value.replace('_', ' '); }

    private void checkout() {
        ShopUi.text(body,"Delivery address",23,true);
        Map<String,Object> saved=CommerceApi.map(state.data.get("deliveryAddress"));
        EditText name=field("name","Recipient name",CommerceApi.string(saved,"name").isEmpty()?CommerceApi.string(state.data,"displayName"):CommerceApi.string(saved,"name"),InputType.TYPE_CLASS_TEXT);
        EditText phone=field("phone","Phone number",CommerceApi.string(saved,"phone"),InputType.TYPE_CLASS_PHONE);
        EditText country=field("country","Country",CommerceApi.string(saved,"country").isEmpty()?"Philippines":CommerceApi.string(saved,"country"),InputType.TYPE_CLASS_TEXT);
        EditText region=field("region","Region / province",CommerceApi.string(saved,"region"),InputType.TYPE_CLASS_TEXT);
        EditText city=field("area","City / municipality",CommerceApi.string(saved,"area"),InputType.TYPE_CLASS_TEXT);
        EditText address=field("address","Street, barangay and postal code",CommerceApi.string(saved,"address").isEmpty()?CommerceApi.string(state.data,"address"):CommerceApi.string(saved,"address"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text("Delivery details are saved to your account when you place the order.");
        ShopUi.text(body,"Your items",22,true);long subtotal=0;
        for(Map.Entry<String,Object> item:selection().entrySet()){int id=ShopUi.product(item.getKey());long n=((Number)item.getValue()).longValue();subtotal+=n*CommerceApi.price(id);ShopUi.tile(body,id,StoreActivity.NAMES[id],n+" × "+CommerceApi.money(CommerceApi.price(id))+"\n"+CommerceApi.money(n*CommerceApi.price(id)));}
        EditText voucher=field("voucher","Voucher code (optional)","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        Runnable quote=()->{try{state.delivery=SparkStore.delivery(args("name",value(name),"phone",value(phone),"country",value(country),"region",value(region),"area",value(city),"address",value(address)));}catch(IllegalArgumentException e){AppDialogs.message(this,R.layout.dialog_message,"Check delivery details",e.getMessage());return;}state.voucherCode=value(voucher);send("checkoutQuote",args("recipient",state.delivery,"voucherCode",state.voucherCode),"quote");};
        button("Apply voucher / review total",quote);
        text("Subtotal: "+CommerceApi.money(subtotal)+"\nDiscount: calculated after applying voucher\nDelivery fee: "+CommerceApi.money(SparkStore.DELIVERY_FEE));
        text("Cash on Delivery • Demo store");
        ShopUi.total(this,"Before discount\n"+CommerceApi.money(subtotal+SparkStore.DELIVERY_FEE),"Review order",quote);
    }
    private void summary(Map<String,Object> order){
        Map<String,Object> recipient=CommerceApi.map(order.get("recipient"));
        ShopUi.text(body,"Delivery address",22,true);
        text(CommerceApi.string(recipient,"name")+"\n"+CommerceApi.string(recipient,"phone")+"\n"+CommerceApi.string(recipient,"address")+"\n"+CommerceApi.string(recipient,"area")+", "+CommerceApi.string(recipient,"region")+"\n"+CommerceApi.string(recipient,"country"));
        ShopUi.text(body,"Order items",22,true);
        for(Map<String,Object> item:CommerceApi.rows(order.get("items")))ShopUi.tile(body,ShopUi.product(CommerceApi.string(item,"productId")),CommerceApi.string(item,"name"),CommerceApi.number(item,"quantity")+" × "+CommerceApi.money(CommerceApi.number(item,"unitPriceCentavos"))+"\n"+CommerceApi.money(CommerceApi.number(item,"quantity")*CommerceApi.number(item,"unitPriceCentavos")));
        TextView totals=ShopUi.text(body,"Subtotal: "+CommerceApi.money(CommerceApi.number(order,"subtotalCentavos"))+"\nDiscount: −"+CommerceApi.money(CommerceApi.number(order,"discountCentavos"))+"\nDelivery fee: "+CommerceApi.money(CommerceApi.number(order,"shippingFeeCentavos")),17,false);totals.setPadding(0,ShopUi.dp(this,28),0,ShopUi.dp(this,16));
    }
    private void review(){
        summary(state.quote);
        button("Edit delivery details or voucher",()->{state.quote=null;state.error=null;render();});
        text("Cash on Delivery\nPay the exact amount in cash when your order arrives.\nDemo only: no payment or delivery takes place.");
        ShopUi.total(this,"Total\n"+CommerceApi.money(CommerceApi.number(state.quote,"totalCentavos")),"Place order",()->send("placeCodOrder",args("requestId",state.requestId,"recipient",state.quote.get("recipient"),"voucherCode",state.quote.get("voucherCode"),"quoteHash",state.quote.get("quoteHash")),"place"));
    }
    private void confirmation() {
        Map<String, Object> order = CommerceApi.map(state.data.get("order"));
        android.widget.ImageView check=new android.widget.ImageView(this);check.setImageResource(R.drawable.ic_order_success);check.setImageTintList(android.content.res.ColorStateList.valueOf(0xff09836e));check.setContentDescription("Order received");LinearLayout.LayoutParams checkSize=new LinearLayout.LayoutParams(ShopUi.dp(this,88),ShopUi.dp(this,88));checkSize.gravity=android.view.Gravity.CENTER_HORIZONTAL;body.addView(check,checkSize);
        TextView heading=ShopUi.text(body,"Order received",26,true);heading.setGravity(android.view.Gravity.CENTER);
        text("Your demo order was recorded. No delivery will take place.\n" + CommerceApi.string(order, "orderNumber") + "\nStatus: " + status(CommerceApi.string(order, "status")));
        String orderStatus = CommerceApi.string(order, "status");
        if (orderStatus.equals("cancelled") || orderStatus.equals("returned")) text("No COD payment is due for this order.");
        else text("Simulated Cash on Delivery\nDelivery fee: " + CommerceApi.money(CommerceApi.number(order, "shippingFeeCentavos")) + "\nDemo total: " + CommerceApi.money(CommerceApi.number(order, "totalCentavos")) + "\nNo payment is due.");
        button("View order", () -> { open(this, "Order details", CommerceApi.string(order, "id")); finish(); });
        button("My Orders", () -> { open(this, "My Orders"); finish(); });
        button("Continue shopping", () -> { startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)); finish(); });
        for(int i=0;i<body.getChildCount();i++)if(body.getChildAt(i) instanceof TextView)((TextView)body.getChildAt(i)).setGravity(android.view.Gravity.CENTER);
    }
    private void orders() {
        List<Map<String, Object>> orders = CommerceApi.rows(state.data.get("orders"));
        if (orders.isEmpty()) text("No orders yet.");
        for (Map<String, Object> order : orders) {
            for(Map<String,Object> item:CommerceApi.rows(order.get("items"))){LinearLayout info=ShopUi.tile(body,ShopUi.product(CommerceApi.string(item,"productId")),CommerceApi.string(item,"name"),CommerceApi.number(item,"quantity")+" × "+CommerceApi.money(CommerceApi.number(item,"unitPriceCentavos")));((View)info.getParent()).setOnClickListener(v->open(this,"Order details",CommerceApi.string(order,"id")));}
            button(CommerceApi.string(order, "orderNumber") + "\n" + status(CommerceApi.string(order, "status")) + " - " + CommerceApi.money(CommerceApi.number(order, "totalCentavos"))
                    + "\n" + displayDate(CommerceApi.number(order, "createdAt")), () -> open(this, "Order details", CommerceApi.string(order, "id")));
        }
        if (Boolean.TRUE.equals(state.data.get("hasMore")) && !orders.isEmpty()) {
            button("Load older orders", () -> send("listMyOrders", args("afterId", CommerceApi.string(orders.get(orders.size() - 1), "id")), "more"));
        }
        ShopUi.header(this,R.drawable.ic_refresh,"Refresh orders",this::load);
    }
    private void orderDetails() {
        Map<String, Object> order = CommerceApi.map(state.data.get("order"));
        String current = CommerceApi.string(order, "status");
        text(CommerceApi.string(order, "orderNumber") + "\nStatus: " + status(current) + "\n" + displayDate(CommerceApi.number(order, "createdAt")));
        summary(order);
        text(current.equals("cancelled") ? "Demo order cancelled. No payment is due." : "Demo order - no payment or delivery. Simulated payment status: " + status(CommerceApi.string(order, "paymentStatus")));
        text("Order updates");
        for (Map<String, Object> event : CommerceApi.rows(order.get("history"))) text(displayDate(CommerceApi.number(event, "at")) + " - " + status(CommerceApi.string(event, "status")));
        if (current.equals("pending") && state.uid.equals(CommerceApi.string(order, "userId"))) {
            ShopUi.total(this,"Total\n"+CommerceApi.money(CommerceApi.number(order,"totalCentavos")),"Cancel order",this::confirmCancellation);
        }
        ShopUi.header(this,R.drawable.ic_refresh,"Refresh order",this::load);
    }
    private void vouchers() {
        List<Map<String, Object>> vouchers = CommerceApi.rows(state.data.get("vouchers"));
        if (vouchers.isEmpty()) text("No available vouchers right now.");
        for (Map<String, Object> voucher : vouchers) {
            String code = CommerceApi.string(voucher, "code");
            long expiry = CommerceApi.number(voucher, "expiresAtMillis");
            TextView voucherTitle=ShopUi.text(body,code,26,true);voucherTitle.setPadding(20,24,20,24);ShopUi.surface(voucherTitle,0xffffe49b);
            text("Available voucher\n" + CommerceApi.money(CommerceApi.number(voucher, "discountCentavos")) + " off"
                    + "\nMinimum spend: " + CommerceApi.money(CommerceApi.number(voucher, "minSpendCentavos"))) ;
            text((expiry == 0 ? "No expiry date" : "Expires: " + displayDate(expiry)) + "\nOnce per customer. Apply the code during checkout.");
            button("Copy " + code, () -> {
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Voucher code", code));
                    android.widget.Toast.makeText(this, "Voucher code copied", android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        }
        button("Browse products", () -> StoreActivity.open(this, "Shopping"));
        ShopUi.header(this,R.drawable.ic_refresh,"Refresh vouchers",this::load);
    }
    private void confirmCancellation() {
        AppDialogs.confirm(this, R.layout.dialog_order_status, "Cancel this order?",
                "This cancels your pending order. You can place a new order at any time.", "Cancel order",
                () -> send("cancelOrder", args("orderId", selectedId), "change-status"));
    }
}
