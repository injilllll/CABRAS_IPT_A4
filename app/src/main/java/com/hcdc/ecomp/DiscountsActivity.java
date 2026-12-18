package com.hcdc.ecomp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Paint;
import android.os.Bundle;

import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;



public class DiscountsActivity extends AppCompatActivity {



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_discounts);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_discounts), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });

        TextView textOldPrice1 = findViewById(R.id.textOldPrice1);
        if (textOldPrice1 != null) {
            textOldPrice1.setPaintFlags(textOldPrice1.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }

        TextView textOldPrice2 = findViewById(R.id.textOldPrice2);
        if (textOldPrice2 != null) {
            textOldPrice2.setPaintFlags(textOldPrice2.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }

        Button btnCopy = findViewById(R.id.superButtonCopyVoucher);
        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("voucher", "ECOMP500"));
                    Toast.makeText(this, "Code copied!", Toast.LENGTH_SHORT).show();
                }
            });
        }

        BottomNavHelper.setup(this, R.id.superButtonDiscounts);
    }

}
