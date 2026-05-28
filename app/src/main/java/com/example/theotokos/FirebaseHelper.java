package com.example.theotokos;
import android.util.Log;

import androidx.annotation.Keep;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

@Keep
public class FirebaseHelper {
    //private static final String USERS_NODE =;
    private static CollectionReference HymnsDatabase, CopticDatabase, AgbyaDatabase, TaksDatabase, bannerDatabase;

    private static void initialize() {
        if (HymnsDatabase == null) {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            HymnsDatabase = db.collection("hymns");
            CopticDatabase = db.collection("coptic");
            AgbyaDatabase = db.collection("agbya");
            TaksDatabase = db.collection("taks");
            bannerDatabase = db.collection("banner");
            FirebaseMessaging.getInstance().subscribeToTopic("all_users")
                    .addOnCompleteListener(task -> {
                        String msg = "Subscribed to broadcast notifications";
                        if (!task.isSuccessful()) {
                            msg = "Subscribe failed";
                        }
                        Log.d("FCM", msg);
                    });
        }
    }

    public static CollectionReference getHymnsDatabase() {
        initialize();
        return HymnsDatabase;
    }

    public static CollectionReference getCopticDatabase() {
        initialize();
        return CopticDatabase;
    }

    public static CollectionReference getAgbyaDatabase() {
        initialize();
        return AgbyaDatabase;
    }

    public static CollectionReference getTaksDatabase() {
        initialize();
        return TaksDatabase;
    }

    public static CollectionReference getBannerDatabase() {
        initialize();
        return bannerDatabase;
    }

    /**
     * Accesses the nested 'letters' subcollection within the 'coptic_learning_app' root hierarchy.
     * Path: coptic_learning_app (collection) -> letters (document) -> letters (subcollection)
     */
    public static CollectionReference getCopticLettersDatabase() {
        return FirebaseFirestore.getInstance()
                .collection("coptic_learning_app")
                .document("content")
                .collection("letters");
    }
}
