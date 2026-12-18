package com.hcdc.ecomp;

import android.content.*;
import android.os.Bundle;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.Locale;

/** Product browsing and account screens for Ecomp. */
public class StoreActivity extends AppCompatActivity {
    static final String[] NAMES={"Kingston Fury Beast DDR4 2666MHz 32GB", "AMD Ryzen 5 5500GT", "AULA SC900 Gaming Mouse", "GravaStar Mercury K1 Pro Keyboard"};
    static final int[] IMAGES={R.drawable.ram1,R.drawable.cpu,R.drawable.mouse,R.drawable.keyboard};
    static final String[] DETAILS={"Kingston FURY Beast DDR4 memory kit\nCapacity: 32GB (2 x 16GB)\nSpeed: 2666MHz\nModel: KF426C16BBK2/32\nCheck your motherboard's DDR4 compatibility.","AMD Ryzen 5 5500GT desktop processor\nBase clock: 3.6GHz; boost clock: up to 4.4GHz\nCheck motherboard and BIOS compatibility.","AULA SC900 gaming mouse\nDesigned for gaming and everyday computer use.\nCheck connection and system compatibility before choosing.","GravaStar Mercury K1 Pro mechanical keyboard\nLayout: 75%\nConnections: USB-C, Bluetooth and 2.4GHz wireless."};
    LinearLayout body;
    String page;
    int product;
    StoreData account = new StoreData();
    boolean ready, loading;
    StoreRequest request;
    String accountUid = "";
    String loadError;
    Bundle draft = new Bundle();
    final java.util.Set<Integer> selected = new java.util.HashSet<>();
    boolean selectionInitialized;
    final java.util.Map<String, EditText> inputs = new java.util.HashMap<>();

    public static void open(Context context, String page) {
        context.startActivity(new Intent(context, StoreActivity.class).putExtra("page", page));
    }
    public static void product(Context context, int id) {
        context.startActivity(new Intent(context, StoreActivity.class).putExtra("page", "Product details").putExtra("product", id));
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        request = new androidx.lifecycle.ViewModelProvider(this).get(StoreRequest.class);
        if (saved != null && saved.getString("draftUid", "").equals(AccountStore.uid()) && saved.getBundle("draft") != null) draft = saved.getBundle("draft");
        page = saved == null ? getIntent().getStringExtra("page") : saved.getString("page");
        if (page == null) page = "Shopping";
        product = Math.max(0, Math.min(NAMES.length - 1, getIntent().getIntExtra("product", 0)));
        if(saved!=null){ selectionInitialized=saved.getBoolean("selectionInitialized"); int[] ids=saved.getIntArray("selected"); if(ids!=null)for(int id:ids)selected.add(id); }
        render();
    }
    @Override protected void onSaveInstanceState(Bundle saved) {
        for (java.util.Map.Entry<String, EditText> entry : inputs.entrySet()) {
            if (!entry.getKey().contains("password") && !entry.getKey().contains("Password"))
                draft.putString(entry.getKey(), entry.getValue().getText().toString());
        }
        saved.putBoolean("selectionInitialized",selectionInitialized);
        saved.putIntArray("selected",selected.stream().mapToInt(Integer::intValue).toArray());
        saved.putString("draftUid", AccountStore.uid());
        saved.putBundle("draft", draft);
        saved.putString("page", page);
        super.onSaveInstanceState(saved);
    }
    @Override protected void onResume() {
        super.onResume();
        if (page.equals("Account settings") && request.task == null) { render(); return; }
        if (page.equals("Shopping") || page.equals("Product details") || page.equals("Shopping bag") || page.equals("Wishlist")) {
            CommerceApi.catalog().addOnSuccessListener(this, data -> {
                if (!isFinishing() && request.task == null) {
                    for (java.util.Map.Entry<String, EditText> entry : inputs.entrySet()) draft.putString(entry.getKey(), entry.getValue().getText().toString());
                    render();
                }
            });
        }
        if (request.task != null) { observeRequest(); return; }
        if (page.equals("Log In") || page.equals("Create account")) {
            if (AccountStore.user() != null) render();
        } else if (!page.equals("Shopping")) {
            boolean editing = page.equals("Edit profile") || page.equals("Saved Addresses");
            if (!editing || !ready || !accountUid.equals(AccountStore.uid())) reload();
        }
    }
    void reload() {
        accountUid = AccountStore.uid();
        account = new StoreData();
        ready = false;
        loadError = null;
        loading = !accountUid.isEmpty();
        render();
        if (!loading) return;
        final String requestedUid = accountUid;
        AccountStore.load().addOnCompleteListener(this, task -> {
            if (!AccountStore.isCurrent(requestedUid) || isFinishing()) return;
            loading = false;
            ready = task.isSuccessful();
            if (ready) account = task.getResult();
            else loadError = error(task.getException());
            render();
        });
    }
    boolean requireAccount() {
        if (AccountStore.user() == null) {
            text("Sign in to save your bag, wishlist and delivery details.");
            button("Log In / Create account", () -> open(this, "Log In"));
            return false;
        }
        if (loading) { text("Loading your account..."); return false; }
        if (!ready) {
            text(loadError == null ? "Your account data has not loaded." : loadError);
            button("Retry", this::reload);
            return false;
        }
        return true;
    }
    void change(AccountStore.Change update, boolean close) {
        if (request.task != null || !requireAccount()) return;
        request.uid = accountUid;
        request.operation = close ? "save-close" : "save";
        request.task = AccountStore.change(update);
        observeRequest();
    }
    void observeRequest() {
        enable(body, false);
        View footer=findViewById(R.id.screenRoot).findViewWithTag("footer");if(footer!=null)enable(footer,false);
        request.task.addOnCompleteListener(this, task -> {
            String operation = request.operation;
            String uid = request.uid;
            request.task = null;
            if (isFinishing()) return;
            if ((operation.startsWith("save") || operation.equals("checkout-cart") || operation.equals("delete-account")) && !AccountStore.isCurrent(uid)) { finish(); return; }
            enable(body, true);
            View currentFooter=findViewById(R.id.screenRoot).findViewWithTag("footer");if(currentFooter!=null)enable(currentFooter,true);
            if (task.isSuccessful()) {
                if (operation.equals("delete-account")) {
                    getSharedPreferences("checkout_requests", MODE_PRIVATE).edit().remove(uid).apply();
                    FirebaseAuth.getInstance().signOut();
                    finish();
                    return;
                }
                if (operation.equals("notice")) {
                    render();
                    AppDialogs.message(this, R.layout.dialog_message, "Account", request.message);
                    return;
                }
                if (operation.equals("checkout-cart")) { account=(StoreData)task.getResult(); render(); OrdersActivity.checkout(this,request.checkoutProducts,false); return; }
                if (operation.equals("auth") || operation.equals("save-close")) { finish(); return; }
                if (operation.equals("reset")) {
                    AppDialogs.message(this, R.layout.dialog_password_reset, "Password reset", "If this email has an account, a reset link will be sent. Check your inbox and spam folder.");
                } else {
                    account = (StoreData)task.getResult();
                    accountUid = uid;
                    ready = true;
                    loading = false;
                    render();
                }
            } else if (operation.equals("auth") && AccountStore.user() != null) {
                AppDialogs.message(this, R.layout.dialog_account_created, "Account created", "Your account is ready, but your name could not be saved. Open Edit profile to retry. " + error(task.getException()), this::finish);
            } else {
                AppDialogs.message(this, R.layout.dialog_request_error, "Could not complete request", error(task.getException()));
            }
        });
    }
    static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) enable(group.getChildAt(i), enabled);
        }
    }
    static String error(Exception exception) {
        if (exception instanceof IllegalArgumentException) return exception.getMessage();
        if (exception instanceof FirebaseNetworkException) return "Cannot connect. Check your internet connection and try again.";
        if (exception instanceof FirebaseAuthWeakPasswordException) return "Choose a stronger password that meets the account password policy.";
        if (exception instanceof FirebaseAuthUserCollisionException) return "An account already uses this email. Log in or reset your password.";
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) exception).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return "Account data is unavailable. Contact support if retrying does not resolve this.";
            return "Could not reach your account data. Check your connection and retry.";
        }
        return "The request could not be completed. Check your details and connection, then try again.";
    }

    void render() {
        inputs.clear();
        body = XmlViews.mount(this, R.layout.activity_store, pageLayout(), page);
        switch (page) {
            case "Product details": details(); break;
            case "Shopping": catalog(false); break;
            case "Wishlist": if (requireAccount()) catalog(true); break;
            case "Shopping bag": if (requireAccount()) bag(); break;
            case "Log In": auth(false); break;
            case "Create account": auth(true); break;
            case "Edit profile": if (requireAccount()) edit(); break;
            case "Saved Addresses": if (requireAccount()) address(); break;
            case "Account settings":
                if (AccountStore.user() != null) security();
                else button("Log In / Create account", () -> open(this, "Log In"));
                break;
            default: text("Browse computer parts and accessories."); button("Browse products", () -> open(this, "Shopping"));
        }
        if (request.task != null) { enable(body, false); View footer=findViewById(R.id.screenRoot).findViewWithTag("footer");if(footer!=null)enable(footer,false); }
    }
    private int pageLayout() {
        switch (page) {
            case "Log In": return R.layout.page_login;
            case "Create account": return R.layout.page_register;
            case "Shopping": return R.layout.page_catalog;
            case "Product details": return R.layout.page_product_details;
            case "Account settings": return AccountStore.user() == null ? R.layout.page_message : R.layout.page_account_settings;
        }
        if (!ready || AccountStore.user() == null) return R.layout.page_message;
        switch (page) {
            case "Wishlist": return R.layout.page_wishlist;
            case "Shopping bag": return R.layout.page_shopping_bag;
            case "Edit profile": return R.layout.page_edit_profile;
            case "Saved Addresses": return R.layout.page_saved_address;
            default: return R.layout.page_message;
        }
    }
    TextView label(String value, int size, int color, boolean bold) {
        TextView label = (TextView)getLayoutInflater().inflate(R.layout.item_text, body, false);
        label.setVisibility(View.VISIBLE);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return label;
    }
    void text(String value) {
        TextView paragraph = (TextView)XmlViews.take(this, body, "ui_paragraph", R.layout.item_text);
        paragraph.setText(value);
    }
    void button(String caption, Runnable action) { addButton(caption, action, true); }
    void secondary(String caption, Runnable action) { addButton(caption, action, false); }
    void addButton(String caption, Runnable action, boolean primary) {
        MaterialButton button = (MaterialButton)XmlViews.take(this, body, "ui_action", R.layout.item_action);
        button.setText(caption);
        button.setTextColor(primary ? Color.WHITE : 0xff123272);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary ? 0xff123272 : 0xffe9f2f9));
        button.setOnClickListener(view -> action.run());
    }
    EditText field(String caption, String value, int type) {
        String key = page + ":" + caption;
        EditText input = XmlViews.field(this, body, caption, draft.getString(key, value), type);
        inputs.put(key, input);
        return input;
    }

    void catalog(boolean wishlist) {
        ShopUi.header(this,R.drawable.ic_cart,"Shopping cart",()->open(this,"Shopping bag"));
        LinearLayout results = body.findViewById(R.id.catalogResults);
        String initialQuery = "";
        if (!wishlist) {
            EditText search = field("Search products", "", android.text.InputType.TYPE_CLASS_TEXT);
            search.setSingleLine(true);
            initialQuery = search.getText().toString();
            search.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                public void onTextChanged(CharSequence s, int start, int before, int count) { fillCatalog(results, false, s.toString()); }
                public void afterTextChanged(android.text.Editable value) { }
            });
        }
        XmlViews.take(this, body, "ui_catalogResults", R.layout.item_catalog_results);
        fillCatalog(results, wishlist, initialQuery);
    }
    void fillCatalog(LinearLayout results, boolean wishlist, String query) {
        results.removeAllViews();
        for (int i = 0; i < NAMES.length; i++) {
            if (wishlist && !account.wished(i)) continue;
            if (!NAMES[i].toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT))) continue;
            final int id = i;
            LinearLayout row = (LinearLayout)getLayoutInflater().inflate(R.layout.item_product, results, false);
            ImageView photo = row.findViewById(R.id.productPhoto);
            photo.setImageResource(IMAGES[i]);
            TextView info = row.findViewById(R.id.productInfo);
            info.setText(NAMES[i] + "\n" + CommerceApi.money(CommerceApi.price(i)));
            row.setFocusable(true);
            ShopUi.surface(row,0xfff0f5fb);
            LinearLayout.LayoutParams tileSpace=new LinearLayout.LayoutParams(-1,-2);tileSpace.setMargins(0,ShopUi.dp(this,6),0,ShopUi.dp(this,6));row.setLayoutParams(tileSpace);row.setPadding(12,16,12,16);
            row.setContentDescription(NAMES[i] + ", " + CommerceApi.money(CommerceApi.price(i)) + ". View product details");
            row.setOnClickListener(view -> product(this, id));
            results.addView(row);
        }
        if (results.getChildCount() == 0) results.addView(label(wishlist ? "Your wishlist is empty. Save products from their details page." : "No matching products.", 16, 0xff33445a, false));
    }
    void details() {
        body.removeAllViews();
        ImageView image=new ImageView(this);image.setImageResource(IMAGES[product]);image.setContentDescription(NAMES[product]);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout root=findViewById(R.id.screenRoot);
        root.addView(image,1,new LinearLayout.LayoutParams(-1,ShopUi.dp(this,190)));
        ShopUi.text(body,NAMES[product],24,true);
        TextView price=ShopUi.text(body,CommerceApi.money(CommerceApi.price(product)),23,true);price.setTextColor(0xff096c67);
        ShopUi.text(body,DETAILS[product],16,false);
        if(requireAccount()){
            LinearLayout footer=ShopUi.footer(this);
            MaterialButton wish=ShopUi.iconButton(footer,account.wished(product)?R.drawable.ic_wishlist_filled:R.drawable.ic_wishlist,"Save to wishlist",()->change(data->{String id=StoreData.productId(product);if(data.wishlist.contains(id))data.wishlist.remove(id);else data.wishlist.add(id);},false));
            wish.setContentDescription(account.wished(product)?"Remove from wishlist":"Save to wishlist");wish.setMinWidth(0);wish.setMinimumWidth(0);wish.setLayoutParams(new LinearLayout.LayoutParams(ShopUi.dp(this,52),ShopUi.dp(this,52)));
            ShopUi.stretch(ShopUi.button(footer,"Add to cart",()->change(data->{int n=data.quantity(product);if(n>=99)throw new IllegalArgumentException("Maximum quantity is 99.");data.cart.put(StoreData.productId(product),(long)n+1);},false)));
            ShopUi.stretch(ShopUi.button(footer,"Buy now",()->OrdersActivity.checkout(this,new int[]{product},true)));
        }
    }
    void bag() {
        body.removeAllViews();
        java.util.Map<Integer,EditText> quantities=new java.util.HashMap<>();
        if(!selectionInitialized){for(int i=0;i<4;i++)if(account.quantity(i)>0)selected.add(i);selectionInitialized=true;}
        selected.removeIf(i->account.quantity(i)==0);
        CheckBox all=new CheckBox(this);all.setText("Select all");all.setChecked(!account.cart.isEmpty() && selected.size()==account.cart.size());body.addView(all);
        all.setOnClickListener(v->{selected.clear();if(all.isChecked())for(int i=0;i<4;i++)if(account.quantity(i)>0)selected.add(i);render();});
        long total=0;
        for(int i=0;i<4;i++){
            int qty=account.quantity(i);if(qty==0)continue;final int id=i;if(selected.contains(i))total+=qty*CommerceApi.price(i);
            LinearLayout info=ShopUi.tile(body,i,NAMES[i],CommerceApi.money(CommerceApi.price(i))+" each • "+CommerceApi.money(CommerceApi.price(i)*qty));
            CheckBox check=new CheckBox(this);check.setContentDescription("Select "+NAMES[i]);check.setChecked(selected.contains(i));((LinearLayout)info.getParent()).addView(check,0,new LinearLayout.LayoutParams(ShopUi.dp(this,40),-2));check.setOnClickListener(v->{if(check.isChecked())selected.add(id);else selected.remove(id);render();});
            LinearLayout controls=ShopUi.row(this);info.addView(controls);
            ShopUi.iconButton(controls,R.drawable.ic_remove,"Decrease quantity",()->setQuantity(id,qty-1));
            EditText count=new EditText(this);count.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);count.setSingleLine(true);count.setGravity(android.view.Gravity.CENTER);count.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);count.setText(String.valueOf(qty));count.setContentDescription("Quantity for "+NAMES[i]);controls.addView(count,new LinearLayout.LayoutParams(0,-2,1));quantities.put(i,count);
            count.setOnEditorActionListener((v,action,event)->{try{int n=Integer.parseInt(count.getText().toString());if(n<1||n>99)throw new NumberFormatException();setQuantity(id,n);}catch(NumberFormatException e){count.setError("Enter 1–99");}return true;});
            count.setOnFocusChangeListener((v,has)->{if(!has && request.task==null){try{int n=Integer.parseInt(count.getText().toString());if(n<1||n>99)throw new NumberFormatException();if(n!=qty)setQuantity(id,n);}catch(NumberFormatException e){count.setError("Enter 1–99");}}});
            ShopUi.iconButton(controls,R.drawable.ic_add,"Increase quantity",()->setQuantity(id,Math.min(99,qty+1)));
        }
        if(account.cart.isEmpty())ShopUi.text(body,"Your shopping cart is empty.",18,true);
        else ShopUi.button(body,"Delete selected",()->{java.util.Set<Integer> ids=new java.util.HashSet<>(selected);change(data->{for(int id:ids)data.cart.remove(StoreData.productId(id));},false);}).setEnabled(!selected.isEmpty());
        ShopUi.text(body,"Delivery and voucher discounts are calculated at checkout.",14,false);
        LinearLayout footer=ShopUi.footer(this);ShopUi.stretch(ShopUi.text(footer,"Subtotal\n"+CommerceApi.money(total),17,true));
        ShopUi.button(footer,"Checkout",()->{
            if(request.task!=null)return;
            java.util.Map<Integer,Integer> values=new java.util.HashMap<>();
            for(int id:selected){EditText field=quantities.get(id);try{int n=Integer.parseInt(field.getText().toString());if(n<1||n>99)throw new NumberFormatException();values.put(id,n);}catch(NumberFormatException e){field.setError("Enter 1–99");field.requestFocus();return;}}
            request.uid=accountUid;request.operation="checkout-cart";request.checkoutProducts=selected.stream().mapToInt(Integer::intValue).toArray();
            request.task=AccountStore.change(data->{for(java.util.Map.Entry<Integer,Integer> item:values.entrySet())data.cart.put(StoreData.productId(item.getKey()),item.getValue().longValue());});
            enable(footer,false);observeRequest();
        }).setEnabled(!selected.isEmpty());
    }
    void setQuantity(int id,int quantity){
        change(data->{if(quantity<=0)data.cart.remove(StoreData.productId(id));else data.cart.put(StoreData.productId(id),(long)quantity);},false);
    }
    void auth(boolean create) {
        if (AccountStore.user() != null) {
            text("You are signed in as " + AccountStore.user().getEmail());
            button("Back to shopping", this::finish);
            return;
        }
        EditText name = create ? field("Full name", "", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS) : null;
        EditText email = field("Email", "", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = field("Password", "", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setSaveEnabled(false);
        EditText confirm = create ? field("Confirm password", "", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) : null;
        if (confirm != null) confirm.setSaveEnabled(false);
        TextView status = label("", 15, 0xffa52b30, false);
        body.addView(status);
        button(create ? "Create account" : "Log In", () -> {
            if (request.task != null) return;
            String mail = email.getText().toString().trim();
            String secret = password.getText().toString();
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) { email.setError("Enter a valid email"); return; }
            if (secret.isEmpty() || (create && secret.length() < 8)) { password.setError(create ? "Use at least 8 characters" : "Enter your password"); return; }
            String fullName = create ? name.getText().toString().trim() : "";
            if (create && (fullName.isEmpty() || fullName.length() > 100)) { name.setError("Enter a name of 1-100 characters"); return; }
            if (create && !secret.equals(confirm.getText().toString())) { confirm.setError("Passwords must match"); return; }
            enable(body, false);
            status.setText(create ? "Creating account..." : "Signing in...");
            FirebaseAuth auth = FirebaseAuth.getInstance();
            com.google.android.gms.tasks.Task<com.google.firebase.auth.AuthResult> signing = create
                    ? auth.createUserWithEmailAndPassword(mail, secret) : auth.signInWithEmailAndPassword(mail, secret);
            // This continuation survives Activity recreation and completes the profile write.
            com.google.android.gms.tasks.Task<StoreData> completion = signing.continueWithTask(task -> {
                if (!task.isSuccessful()) throw task.getException();
                if (!AccountStore.isCurrent(task.getResult().getUser().getUid()))
                    throw new IllegalStateException("Your account has changed. Please sign in again.");
                return create ? AccountStore.change(state -> state.displayName = fullName)
                        : com.google.android.gms.tasks.Tasks.forResult(new StoreData());
            });
            request.operation = "auth";
            request.task = completion;
            observeRequest();
        });
        secondary(create ? "Already have an account? Log In" : "Create account", () -> {
            page = create ? "Log In" : "Create account";
            render();
        });
        if (!create) secondary("Reset password", () -> {
            if (request.task != null) return;
            String mail = email.getText().toString().trim();
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) { email.setError("Enter your email first"); return; }
            enable(body, false);
            request.operation = "reset";
            request.task = FirebaseAuth.getInstance().sendPasswordResetEmail(mail);
            observeRequest();
        });
    }
    void edit() {
        EditText name = field("Full name", account.displayName, android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        text(AccountStore.user().getEmail());
        button("Save profile", () -> {
            String value = name.getText().toString().trim();
            if (value.isEmpty() || value.length() > 100) { name.setError("Enter a name of 1-100 characters"); return; }
            change(state -> state.displayName = value, true);
        });
    }
    void address() {
        body.removeAllViews();ShopUi.text(body,"Delivery address",24,true);
        java.util.Map<String,EditText> fields=new java.util.LinkedHashMap<>();
        String[] keys={"name","phone","country","region","area","address"};String[] captions={"Recipient name","Phone number","Country","Region / province","City / municipality","Street, barangay and postal code"};
        for(int i=0;i<keys.length;i++){String initial=CommerceApi.string(account.deliveryAddress,keys[i]);if(initial.isEmpty()&&keys[i].equals("address"))initial=account.address;if(initial.isEmpty()&&keys[i].equals("country"))initial="Philippines";fields.put(keys[i],field(captions[i],initial,keys[i].equals("phone")?android.text.InputType.TYPE_CLASS_PHONE:android.text.InputType.TYPE_CLASS_TEXT));}
        button("Save address",()->{java.util.Map<String,Object> value=new java.util.HashMap<>();for(String key:keys)value.put(key,fields.get(key).getText().toString().trim());try{value=SparkStore.delivery(value);}catch(IllegalArgumentException e){AppDialogs.message(this,R.layout.dialog_message,"Check address",e.getMessage());return;}final java.util.Map<String,Object> saved=value;change(data->{data.deliveryAddress=saved;data.address=CommerceApi.string(saved,"address");},true);});
        secondary("Delete saved address",()->AppDialogs.confirm(this,R.layout.dialog_delete_address,"Delete saved address?","Remove saved delivery details?","Delete",()->change(data->{data.address="";data.deliveryAddress.clear();},true)));
    }
    void security() {
        com.google.firebase.auth.FirebaseUser user = AccountStore.user();
        text(user.getEmail());
        text(user.isEmailVerified() ? "Email verified" : "Email not yet verified");
        if (!user.isEmailVerified()) button("Send verification email", () -> notice(user.sendEmailVerification(), "Verification email sent. Check your inbox and spam folder."));
        secondary("Refresh verification status", () -> notice(user.reload(), "Account information refreshed."));
        secondary("Reset password", () -> notice(FirebaseAuth.getInstance().sendPasswordResetEmail(user.getEmail()), "A password reset link has been requested. Check your inbox and spam folder."));
        text("Account deletion removes your sign-in, profile, bag, wishlist, and delivery details. Completed order records are retained without your recipient name, phone, or delivery address. Outstanding orders must be completed or cancelled first.");
        MaterialButton delete=ShopUi.button(body,"Delete my account",()->{
            LinearLayout content=ShopUi.column(this);content.setPadding(24,16,24,16);
            ShopUi.text(content,"Are you sure you want to delete your account? Enter your password to confirm deletion.",16,false);
            EditText password=XmlViews.field(this,content,"Password","",android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            androidx.appcompat.app.AlertDialog dialog=new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Delete account").setView(content).setNegativeButton("Keep account",null).setPositiveButton("Delete",null).create();
            dialog.setOnShowListener(ignored->{dialog.getButton(-1).setTextColor(0xffb3261e);dialog.getButton(-1).setOnClickListener(v->{
                String secret=password.getText().toString();if(secret.isEmpty()){password.setError("Enter your password");return;}if(request.task!=null)return;
                String uid=user.getUid();request.uid=uid;request.operation="delete-account";
                request.task=user.reauthenticate(com.google.firebase.auth.EmailAuthProvider.getCredential(user.getEmail(),secret)).continueWithTask(task->{if(!task.isSuccessful())throw task.getException();if(!AccountStore.isCurrent(uid))throw new IllegalStateException("Account changed");return user.getIdToken(true);}).continueWithTask(task->{if(!task.isSuccessful())throw task.getException();if(!AccountStore.isCurrent(uid))throw new IllegalStateException("Account changed");return CommerceApi.call("deleteCustomerAccount",java.util.Collections.emptyMap());});
                password.setText("");dialog.dismiss();observeRequest();
            });});dialog.show();
        });delete.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffb3261e));
    }
    private void notice(com.google.android.gms.tasks.Task<?> task, String message) {
        if (request.task != null) return;
        request.operation = "notice";
        request.message = message;
        request.task = task;
        observeRequest();
    }
}
