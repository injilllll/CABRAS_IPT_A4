package com.hcdc.ecomp;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });

        BottomNavHelper.setup(this, R.id.superButtonShop);
        findViewById(R.id.search_container).setOnClickListener(v -> StoreActivity.open(this, "Shopping"));
        int[] cards = {R.id.productRam, R.id.productCpu, R.id.productMouse, R.id.productKeyboard};
        for (int i = 0; i < cards.length; i++) {
            final int productId = i;
            findViewById(cards[i]).setOnClickListener(v -> StoreActivity.product(this, productId));
        }
        findViewById(R.id.openBag).setOnClickListener(v -> StoreActivity.open(this, "Shopping bag"));
    }

    @Override protected void onResume() {
        super.onResume();
        int[] prices = {R.id.priceRam, R.id.priceCpu, R.id.priceMouse, R.id.priceKeyboard};
        for (int i = 0; i < prices.length; i++) ((android.widget.TextView)findViewById(prices[i])).setText(CommerceApi.money(CommerceApi.price(i)));
        CommerceApi.catalog().addOnSuccessListener(this, data -> {
            for (int i = 0; i < prices.length; i++) ((android.widget.TextView)findViewById(prices[i])).setText(CommerceApi.money(CommerceApi.price(i)));
        });
    }
}
