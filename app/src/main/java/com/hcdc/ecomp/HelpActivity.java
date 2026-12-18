package com.hcdc.ecomp;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class HelpActivity extends AppCompatActivity {
    private String supportEmail = "";
    private String supportPhone = "";
    private String storePolicy = "The store policy is not available yet.";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_help);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_help), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
        findViewById(R.id.superButtonChat).setOnClickListener(view -> contactSupport());
        findViewById(R.id.helpOrderTopic).setOnClickListener(view -> OrdersActivity.open(this, "My Orders"));
        findViewById(R.id.helpPaymentTopic).setOnClickListener(view -> message("Cash on Delivery", "Pay the confirmed order total in cash when your order arrives. Your order details show the amount due."));
        findViewById(R.id.helpPolicyTopic).setOnClickListener(view -> message("Return and warranty policy", storePolicy));
        findViewById(R.id.helpContactTopic).setOnClickListener(view -> contactSupport());
        findViewById(R.id.search_help_container).setOnClickListener(view -> searchHelp());
        BottomNavHelper.setup(this, R.id.superButtonHelp);
    }
    @Override protected void onResume() {
        super.onResume();
        CommerceApi.catalog().addOnSuccessListener(this, data -> {
            java.util.Map<String, Object> settings = CommerceApi.map(data.get("settings"));
            supportEmail = CommerceApi.string(settings, "supportEmail");
            supportPhone = CommerceApi.string(settings, "supportPhone");
            String policy = CommerceApi.string(settings, "returnPolicy");
            if (!policy.isEmpty()) storePolicy = policy;
            ((android.widget.TextView)findViewById(R.id.helpPolicySummary)).setText("View store policy");
            ((android.widget.TextView)findViewById(R.id.helpContactDetails)).setText("Chat with Ecomp Support for help with orders, delivery, vouchers and your account.");
        });
    }
    private void message(String title, String details) {
        AppDialogs.message(this, R.layout.dialog_help_topic, title, details);
    }
    private void contactSupport() {
        startActivity(new android.content.Intent(this, SupportActivity.class));
    }
    private void searchHelp() {
        java.util.ArrayList<String> entries = new java.util.ArrayList<>();
        collectHelp(findViewById(R.id.helpContent), entries);
        android.view.View content = getLayoutInflater().inflate(R.layout.dialog_search_help, null);
        android.widget.SearchView search = content.findViewById(R.id.helpSearchInput);
        android.widget.ListView list = content.findViewById(R.id.helpSearchResults);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this, R.layout.item_choice, entries);
        list.setAdapter(adapter);
        search.setOnQueryTextListener(new android.widget.SearchView.OnQueryTextListener() {
            public boolean onQueryTextSubmit(String query) { return true; }
            public boolean onQueryTextChange(String query) { adapter.getFilter().filter(query); return true; }
        });
        list.setOnItemClickListener((parent, view, position, id) ->
                AppDialogs.message(this, R.layout.dialog_help_topic, "Help", adapter.getItem(position)));
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this).setView(content).create();
        content.findViewById(R.id.dialogNegative).setOnClickListener(view -> dialog.dismiss());
        dialog.show();
    }

    private static void collectHelp(android.view.View view, java.util.List<String> entries) {
        if (view instanceof android.widget.TextView) {
            String text = ((android.widget.TextView)view).getText().toString().trim();
            if (!text.isEmpty()) entries.add(text);
        } else if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) collectHelp(group.getChildAt(i), entries);
        }
    }
}

