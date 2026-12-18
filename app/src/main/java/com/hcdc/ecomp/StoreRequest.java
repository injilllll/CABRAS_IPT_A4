package com.hcdc.ecomp;

import androidx.lifecycle.ViewModel;
import com.google.android.gms.tasks.Task;

/** Retains one in-flight operation across screen rotation. Never stores passwords. */
public class StoreRequest extends ViewModel {
    Task<?> task;
    String operation;
    String uid;
    String message;
    int[] checkoutProducts;
}
