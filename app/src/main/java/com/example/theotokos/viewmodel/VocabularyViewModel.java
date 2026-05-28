package com.example.theotokos.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.theotokos.model.Word;
import com.example.theotokos.util.Sm2Algorithm;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class VocabularyViewModel extends ViewModel {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MutableLiveData<List<Word>> _dueWords = new MutableLiveData<>();
    public LiveData<List<Word>> dueWords = _dueWords;

    private final MutableLiveData<Word> _currentWord = new MutableLiveData<>();
    public LiveData<Word> currentWord = _currentWord;

    private final MutableLiveData<Boolean> _isFinished = new MutableLiveData<>(false);
    public LiveData<Boolean> isFinished = _isFinished;

    private final List<Word> sessionWords = new ArrayList<>();
    private int currentIndex = 0;

    public void loadDueWords() {
        long currentTime = new Date().getTime();
        db.collection("vocabulary")
                .whereLessThanOrEqualTo("nextReviewDate", currentTime)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    sessionWords.clear();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Word word = doc.toObject(Word.class);
                        word.setId(doc.getId());
                        sessionWords.add(word);
                    }
                    if (!sessionWords.isEmpty()) {
                        currentIndex = 0;
                        _currentWord.setValue(sessionWords.get(0));
                    } else {
                        _isFinished.setValue(true);
                    }
                });
    }

    public void rateWord(int quality) {
        Word word = _currentWord.getValue();
        if (word == null) return;

        Sm2Algorithm.updateWordStats(word, quality);
        
        // Update Firestore
        db.collection("vocabulary").document(word.getId()).set(word);

        moveToNext();
    }

    private void moveToNext() {
        currentIndex++;
        if (currentIndex < sessionWords.size()) {
            _currentWord.setValue(sessionWords.get(currentIndex));
        } else {
            _isFinished.setValue(true);
        }
    }
}
