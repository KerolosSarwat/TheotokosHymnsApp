package com.example.theotokos.repository;

import android.util.Log;

import com.example.theotokos.Coptic;
import com.example.theotokos.FirebaseHelper;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CopticRepository {

    private Map<Integer, String> levels;

    public CopticRepository() {
        levels = new HashMap<>();
        levels.put(0, "Hadana");
        levels.put(1, "first_secondPrimary");
        levels.put(3, "third_fourthPrimary");
        levels.put(5, "fifth_sixthPrimary");
        levels.put(7, "prepAndAbove");
    }

    public interface CopticDataCallback {
        void onDataLoaded(List<Coptic> copticList);
        void onError(Exception e);
    }

    public void fetchCopticData(int level, CopticDataCallback callback) {
        String levelPath = levels.get(level);
        if (levelPath == null) {
            callback.onError(new IllegalArgumentException("Invalid level: " + level));
            return;
        }

        FirebaseHelper.getCopticDatabase().document(levelPath).collection("firstYear")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Coptic> copticList = new ArrayList<>();
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        Coptic coptic = document.toObject(Coptic.class);
                        if (coptic != null) {
                            copticList.add(coptic);
                        } else {
                            Log.e("Firestore", "Error converting document: " + document.getId());
                        }
                    }
                    Collections.sort(copticList, Comparator.comparingInt(Coptic::getSortOrder));
                    callback.onDataLoaded(copticList);
                })
                .addOnFailureListener(e -> {
                    Log.e("Firestore", "Error getting documents.", e);
                    callback.onError(e);
                });
    }
}
