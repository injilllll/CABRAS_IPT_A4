package com.hcdc.ecomp;

import android.app.Activity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;

/** Dialog content comes from previewable XML layouts. */
final class AppDialogs {
    interface Choice { void selected(int index); }
    static AlertDialog message(Activity activity, int layout, String title, String message) {
        return message(activity, layout, title, message, null);
    }
    static AlertDialog message(Activity activity, int layout, String title, String message, Runnable dismissed) {
        View content = activity.getLayoutInflater().inflate(layout, null);
        ((TextView)content.findViewById(R.id.dialogTitle)).setText(title);
        ((TextView)content.findViewById(R.id.dialogMessage)).setText(message);
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(content).create();
        content.findViewById(R.id.dialogPositive).setOnClickListener(view -> dialog.dismiss());
        if (dismissed != null) dialog.setOnDismissListener(ignored -> dismissed.run());
        dialog.show();
        return dialog;
    }
    static AlertDialog confirm(Activity activity, int layout, String title, String message, String confirm, Runnable accepted) {
        View content = activity.getLayoutInflater().inflate(layout, null);
        ((TextView)content.findViewById(R.id.dialogTitle)).setText(title);
        ((TextView)content.findViewById(R.id.dialogMessage)).setText(message);
        ((TextView)content.findViewById(R.id.dialogPositive)).setText(confirm);
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(content).create();
        content.findViewById(R.id.dialogPositive).setOnClickListener(view -> { dialog.dismiss(); accepted.run(); });
        content.findViewById(R.id.dialogNegative).setOnClickListener(view -> dialog.dismiss());
        dialog.show();
        return dialog;
    }
    static void choices(Activity activity, String title, java.util.List<String> choices, Choice selected) {
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_support_options, null);
        ((TextView)content.findViewById(R.id.dialogTitle)).setText(title);
        ListView list = content.findViewById(R.id.dialogChoices);
        list.setAdapter(new ArrayAdapter<>(activity, R.layout.item_choice, choices));
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(content).create();
        list.setOnItemClickListener((parent, view, position, id) -> { dialog.dismiss(); selected.selected(position); });
        content.findViewById(R.id.dialogNegative).setOnClickListener(view -> dialog.dismiss());
        dialog.show();
    }
}
