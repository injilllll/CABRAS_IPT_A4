package com.hcdc.ecomp;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import java.util.Collections;
import java.util.Locale;

/** Original profile cards and menu, bound to the signed-in account. */
public class ProfileActivity extends AppCompatActivity {
    private int generation;
    private String profileError, overviewError;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_profile), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
        BottomNavHelper.setup(this, R.id.superButtonProfile);
        click(R.id.superButtonEdit, () -> StoreActivity.open(this, "Edit profile"));
        click(R.id.profileOrders, () -> OrdersActivity.open(this, "My Orders"));
        click(R.id.profileOrdersStat, () -> OrdersActivity.open(this, "My Orders"));
        click(R.id.profileWishlist, () -> StoreActivity.open(this, "Wishlist"));
        click(R.id.profileWishlistStat, () -> StoreActivity.open(this, "Wishlist"));
        click(R.id.profileVouchers, () -> OrdersActivity.open(this, "My Vouchers"));
        click(R.id.profileVouchersStat, () -> OrdersActivity.open(this, "My Vouchers"));
        click(R.id.profileAddress, () -> StoreActivity.open(this, "Saved Addresses"));
        click(R.id.profileSecurity, () -> StoreActivity.open(this, "Account settings"));
        click(R.id.retryProfile, this::load);
        click(R.id.superButtonLogout, () -> {
            if (AccountStore.user() == null) StoreActivity.open(this, "Log In");
            else { FirebaseAuth.getInstance().signOut(); load(); }
        });
    }
    private void click(int id, Runnable action) {
        View view = findViewById(id);
        view.setFocusable(true);
        view.setOnClickListener(ignored -> action.run());
    }
    @Override protected void onResume() { super.onResume(); load(); }

    private void load() {
        int currentGeneration = ++generation;
        String uid = AccountStore.uid();
        boolean guest = uid.isEmpty();
        findViewById(R.id.superButtonEdit).setVisibility(guest ? View.GONE : View.VISIBLE);
        profileError = overviewError = null;
        status();
        ((TextView)findViewById(R.id.profileName)).setText(guest ? "Guest" : "Your account");
        ((TextView)findViewById(R.id.profileEmail)).setText(guest ? getString(R.string.profile_email) : AccountStore.user().getEmail());
        ((TextView)findViewById(R.id.avatarInitial)).setText(guest ? "G" : "E");
        ((TextView)findViewById(R.id.orderCount)).setText(guest ? "0" : "\u2014");
        ((TextView)findViewById(R.id.wishCount)).setText(guest ? "0" : "\u2014");
        ((TextView)findViewById(R.id.voucherCount)).setText(guest ? "0" : "\u2014");
        ((Button)findViewById(R.id.superButtonLogout)).setText(guest ? "Log In / Create account" : "Log Out");
        if (guest) return;

        AccountStore.load().addOnCompleteListener(this, task -> {
            if (!current(uid, currentGeneration)) return;
            if (task.isSuccessful()) {
                StoreData account = task.getResult();
                String name = account.displayName.trim();
                ((TextView)findViewById(R.id.profileName)).setText(name.isEmpty() ? "Your account" : name);
                ((TextView)findViewById(R.id.avatarInitial)).setText(initials(name));
                ((TextView)findViewById(R.id.wishCount)).setText(String.valueOf(account.wishlist.size()));
            } else profileError = StoreActivity.error(task.getException());
            status();
        });
        CommerceApi.call("profileOverview", Collections.emptyMap()).addOnCompleteListener(this, task -> {
            if (!current(uid, currentGeneration)) return;
            if (task.isSuccessful()) {
                ((TextView)findViewById(R.id.orderCount)).setText(String.valueOf(CommerceApi.number(task.getResult(), "orderCount")));
                ((TextView)findViewById(R.id.voucherCount)).setText(String.valueOf(CommerceApi.number(task.getResult(), "voucherCount")));
            } else overviewError = "Order and voucher counts could not be loaded. " + CommerceApi.error(task.getException());
            status();
        });
    }
    private boolean current(String uid, int requestGeneration) {
        return !isFinishing() && generation == requestGeneration && AccountStore.isCurrent(uid);
    }
    private void status() {
        String message = profileError != null ? profileError : overviewError;
        TextView status = findViewById(R.id.profileStatus);
        status.setText(message == null ? "" : message);
        status.setVisibility(message == null ? View.GONE : View.VISIBLE);
        findViewById(R.id.retryProfile).setVisibility(message == null ? View.GONE : View.VISIBLE);
    }
    private String initials(String name) {
        if (name.isEmpty()) return "E";
        String[] parts = name.split("\\s+");
        String first = parts[0].substring(0, parts[0].offsetByCodePoints(0, 1));
        String last = parts.length < 2 ? "" : parts[parts.length - 1].substring(0, parts[parts.length - 1].offsetByCodePoints(0, 1));
        return (first + last).toUpperCase(Locale.ROOT);
    }
}
