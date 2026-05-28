package com.example.theotokos.repository;

import com.example.theotokos.model.Sentence;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public class SentenceRepository {
    private final FirebaseFirestore db;

    @Inject
    public SentenceRepository(FirebaseFirestore db) {
        this.db = db;
    }

    public interface SentenceCallback {
        void onDataLoaded(List<Sentence> sentences);
        void onError(Exception e);
    }

    public void fetchSentences(SentenceCallback callback) {
        db.collection("sentences")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Sentence> sentences = new ArrayList<>();
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        Sentence sentence = document.toObject(Sentence.class);
                        sentence.setId(document.getId());
                        sentences.add(sentence);
                    }
                    callback.onDataLoaded(sentences);
                })
                .addOnFailureListener(callback::onError);
    }
}
