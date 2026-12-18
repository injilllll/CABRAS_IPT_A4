package com.hcdc.ecomp;

import android.app.Activity;
import android.content.Intent;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class BottomNavHelper {

    public static void setup(final Activity activity, int selectedId) {
        BottomNavigationView nav = activity.findViewById(R.id.superButtonBottomNav);
        if (nav == null) {
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(nav, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });

        nav.setSelectedItemId(selectedId);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == selectedId) {
                return true;
            }

            Class<?> target = id == R.id.superButtonShop ? MainActivity.class :
                    id == R.id.superButtonDiscounts ? DiscountsActivity.class :
                    id == R.id.superButtonHelp ? HelpActivity.class :
                    ProfileActivity.class;

            activity.startActivity(new Intent(activity, target));
            activity.overridePendingTransition(0, 0);
            activity.finish();
            return true;
        });
    }
}
