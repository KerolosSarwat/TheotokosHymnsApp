package com.example.theotokos.repository;

import android.util.Log;

import com.example.theotokos.model.Letter;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public class AlphabetRepository {
    private static final String TAG = "AlphabetRepository";
    private final FirebaseFirestore db;

    @Inject
    public AlphabetRepository(FirebaseFirestore db) {
        this.db = db;
    }

    public interface AlphabetCallback {
        void onDataLoaded(List<Letter> letters);
        void onError(Exception e);
    }

    public void fetchLetters(AlphabetCallback callback) {
        Log.d(TAG, "Fetching letters from Firestore...");
        db.collection("coptic_learning_app").document("content").collection("letters")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Letter> letters = new ArrayList<>();
                    Log.d(TAG, "Successfully fetched " + queryDocumentSnapshots.size() + " documents.");
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        Letter letter = document.toObject(Letter.class);
                        letter.setId(document.getId());
                        letters.add(letter);
                    }
                    callback.onDataLoaded(letters);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error fetching letters", e);
                    callback.onError(e);
                });
    }

    public void updateProgress(String letterId, int progress) {
        db.collection("alphabet").document(letterId)
                .update("progress", progress)
                .addOnFailureListener(e -> Log.e(TAG, "Error updating progress for " + letterId, e));
    }
}
