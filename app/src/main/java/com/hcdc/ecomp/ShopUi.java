package com.hcdc.ecomp;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;
import com.google.android.material.button.MaterialButton;

/** Shared spacing, cards and anchored actions for shopping screens. */
final class ShopUi {
    static int dp(Context c, int n) { return Math.round(n*c.getResources().getDisplayMetrics().density); }
    static LinearLayout column(Context c) { LinearLayout v=new LinearLayout(c); v.setOrientation(LinearLayout.VERTICAL); return v; }
    static LinearLayout row(Context c) { LinearLayout v=new LinearLayout(c); v.setGravity(android.view.Gravity.CENTER_VERTICAL); return v; }
    static void surface(View v, int color) { GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(v.getContext(),16)); v.setBackground(d); }
    static TextView text(LinearLayout parent,String value,int size,boolean bold) {
        TextView t=new TextView(parent.getContext()); t.setText(value); t.setTextSize(size); t.setTextColor(0xff123272);
        if(bold)t.setTypeface(null,Typeface.BOLD); t.setPadding(0,dp(t.getContext(),6),0,dp(t.getContext(),6)); parent.addView(t); return t;
    }
    static MaterialButton button(LinearLayout parent,String title,Runnable action) {
        MaterialButton b=new MaterialButton(parent.getContext()); b.setText(title); b.setAllCaps(false); b.setTextSize(14); b.setMinHeight(dp(parent.getContext(),48));
        b.setCornerRadius(dp(parent.getContext(),12)); b.setOnClickListener(v->action.run()); parent.addView(b);
        return b;
    }
    static MaterialButton iconButton(LinearLayout parent,int resource,String description,Runnable action){MaterialButton b=button(parent,"",action);icon(b,resource);b.setContentDescription(description);b.setMinWidth(0);b.setMinimumWidth(0);b.setLayoutParams(new LinearLayout.LayoutParams(dp(parent.getContext(),48),dp(parent.getContext(),48)));return b;}
    static void icon(MaterialButton b,int resource){b.setText("");b.setIconResource(resource);b.setIconTint(android.content.res.ColorStateList.valueOf(0xffffffff));b.setIconPadding(0);b.setIconSize(dp(b.getContext(),24));b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);b.setPadding(dp(b.getContext(),14),0,dp(b.getContext(),14),0);}
    static LinearLayout footer(Activity a) {
        LinearLayout root=a.findViewById(R.id.screenRoot); LinearLayout old=root.findViewWithTag("footer"); if(old!=null)root.removeView(old);
        LinearLayout bar=row(a); bar.setTag("footer"); bar.setPadding(dp(a,12),dp(a,8),dp(a,12),dp(a,8)); bar.setBackgroundColor(0xffffffff); bar.setElevation(dp(a,8));
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2)); return bar;
    }
    static void stretch(View v) { LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1); p.setMargins(dp(v.getContext(),4),0,dp(v.getContext(),4),0); v.setLayoutParams(p); }
    static void total(Activity a,String label,String action,Runnable run) { LinearLayout bar=footer(a); TextView t=text(bar,label,16,true);stretch(t); button(bar,action,run); }
    static void header(Activity a,int resource,String description,Runnable run) {
        LinearLayout header=(LinearLayout)a.findViewById(R.id.screenTitle).getParent(); MaterialButton b=button(header,"",run); b.setContentDescription(description); b.setTextSize(24); b.setMinimumWidth(0); b.setMinWidth(0); b.setLayoutParams(new LinearLayout.LayoutParams(dp(a,52),dp(a,52)));
        icon(b,resource);
    }
    static LinearLayout tile(LinearLayout parent,int product,String title,String detail) {
        Context c=parent.getContext(); LinearLayout row=row(c); row.setPadding(dp(c,10),dp(c,10),dp(c,10),dp(c,10)); surface(row,0xfff0f5fb);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(c,6),0,dp(c,6));parent.addView(row,p);
        ImageView image=new ImageView(c); image.setImageResource(StoreActivity.IMAGES[Math.max(0,Math.min(3,product))]); image.setContentDescription(title);image.setScaleType(ImageView.ScaleType.FIT_CENTER);row.addView(image,new LinearLayout.LayoutParams(dp(c,78),dp(c,90)));
        LinearLayout info=column(c);info.setPadding(dp(c,12),0,0,0);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));text(info,title,16,true);text(info,detail,14,false);return info;
    }
    static int product(String id) { for(int i=0;i<4;i++)if(StoreData.productId(i).equals(id))return i;return 0; }
}
