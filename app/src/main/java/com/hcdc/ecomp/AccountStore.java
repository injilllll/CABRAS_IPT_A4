package com.hcdc.ecomp;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.firestore.Source;

/** All private reads and writes use the authenticated UID, never an email address. */
final class AccountStore {
    private static final FirebaseFirestore DATABASE = FirebaseFirestore.getInstance();
    static {
        DATABASE.setFirestoreSettings(new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build());
    }

    interface Change { void apply(StoreData data); }
    static FirebaseFirestore database() { return DATABASE; }

    static FirebaseUser user() { return FirebaseAuth.getInstance().getCurrentUser(); }
    static String uid() {
        FirebaseUser current = user();
        return current == null ? "" : current.getUid();
    }
    static boolean isCurrent(String uid) { return !uid.isEmpty() && uid.equals(uid()); }
    private static DocumentReference document(String uid) { return DATABASE.collection("users").document(uid); }

    static Task<StoreData> load() {
        String uid = uid();
        if (uid.isEmpty()) return Tasks.forException(new IllegalStateException("Sign in to continue."));
        return document(uid).get(Source.SERVER).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            if (!isCurrent(uid)) throw new IllegalStateException("Your account has changed. Please reopen this page.");
            return StoreData.from(task.getResult().getData());
        });
    }

    // A transaction avoids losing updates when the same account uses multiple devices.
    static Task<StoreData> change(Change change) {
        String uid = uid();
        if (uid.isEmpty()) return Tasks.forException(new IllegalStateException("Sign in to continue."));
        DocumentReference document = document(uid);
        return DATABASE.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot snapshot = transaction.get(document);
            StoreData data = StoreData.from(snapshot.getData());
            if (!isCurrent(uid)) throw new IllegalStateException("Your account has changed.");
            change.apply(data);
            if (snapshot.exists()) transaction.update(document, data.fields());
            else transaction.set(document, data.fields());
            return data;
        });
    }
}
