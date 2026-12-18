package com.hcdc.ecomp;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Binds the same XML controls shown in Android Studio's layout previews. */
final class XmlViews {
    static LinearLayout mount(Activity activity, int shell, int page, String title) {
        activity.setContentView(shell);
        ViewCompat.setOnApplyWindowInsetsListener(activity.findViewById(R.id.screenRoot), (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ((TextView)activity.findViewById(R.id.screenTitle)).setText(title.equals("Shopping bag") ? "Shopping cart" : title);
        activity.findViewById(R.id.screenBack).setOnClickListener(view -> activity.finish());
        ShopUi.icon(activity.findViewById(R.id.screenBack), R.drawable.ic_arrow_back);
        FrameLayout content = activity.findViewById(R.id.screenContent);
        content.removeAllViews();
        LinearLayout body = (LinearLayout)activity.getLayoutInflater().inflate(page, content, false);
        content.addView(body);
        return body;
    }
    static View take(Activity activity, LinearLayout body, String tag, int layout) {
        View view = body.findViewWithTag(tag);
        if (view == null) view = activity.getLayoutInflater().inflate(layout, body, false);
        else ((ViewGroup)view.getParent()).removeView(view);
        view.setTag(null);
        view.setVisibility(View.VISIBLE);
        body.addView(view);
        return view;
    }
    static EditText field(Activity activity, LinearLayout body, String caption, String initial, int type) {
        boolean password = (type & android.text.InputType.TYPE_MASK_CLASS) == android.text.InputType.TYPE_CLASS_TEXT
                && (type & android.text.InputType.TYPE_MASK_VARIATION) == android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD;
        View group = take(activity, body, password ? "ui_password" : "ui_field", password ? R.layout.item_password_field : R.layout.item_form_field);
        TextView label = group.findViewWithTag("form_label");
        EditText input = group.findViewWithTag("form_input");
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        label.setText(caption);
        input.setInputType(type);
        input.setText(initial);
        if (password) {
            input.setSingleLine(true);
            input.setSaveEnabled(false);
            input.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        }
        return input;
    }
}
