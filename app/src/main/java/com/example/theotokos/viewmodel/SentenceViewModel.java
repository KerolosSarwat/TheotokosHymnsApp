package com.example.theotokos.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.theotokos.model.Sentence;
import com.example.theotokos.repository.SentenceRepository;

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class SentenceViewModel extends ViewModel {
    private final SentenceRepository repository;
    private final MutableLiveData<List<Sentence>> _sentences = new MutableLiveData<>();
    public LiveData<List<Sentence>> sentences = _sentences;

    private final MutableLiveData<Sentence> _currentSentence = new MutableLiveData<>();
    public LiveData<Sentence> currentSentence = _currentSentence;

    private final MutableLiveData<List<String>> _userOrder = new MutableLiveData<>(new ArrayList<>());
    public LiveData<List<String>> userOrder = _userOrder;

    private final MutableLiveData<Boolean> _isCorrect = new MutableLiveData<>();
    public LiveData<Boolean> isCorrect = _isCorrect;

    private int currentIndex = 0;

    @Inject
    public SentenceViewModel(SentenceRepository repository) {
        this.repository = repository;
        loadSentences();
    }

    public void loadSentences() {
        repository.fetchSentences(new SentenceRepository.SentenceCallback() {
            @Override
            public void onDataLoaded(List<Sentence> sentences) {
                _sentences.postValue(sentences);
                if (!sentences.isEmpty()) {
                    _currentSentence.postValue(sentences.get(0));
                }
            }

            @Override
            public void onError(Exception e) {
                // Handle error
            }
        });
    }

    public void addWord(String word) {
        List<String> current = _userOrder.getValue();
        if (current != null) {
            current.add(word);
            _userOrder.setValue(current);
        }
    }

    public void removeWord(String word) {
        List<String> current = _userOrder.getValue();
        if (current != null) {
            current.remove(word);
            _userOrder.setValue(current);
        }
    }

    public void checkSentence() {
        Sentence sentence = _currentSentence.getValue();
        List<String> user = _userOrder.getValue();
        if (sentence != null && user != null) {
            _isCorrect.setValue(user.equals(sentence.getCorrectOrder()));
        }
    }

    public void nextSentence() {
        List<Sentence> all = _sentences.getValue();
        if (all != null && currentIndex < all.size() - 1) {
            currentIndex++;
            _currentSentence.setValue(all.get(currentIndex));
            _userOrder.setValue(new ArrayList<>());
            _isCorrect.setValue(null);
        }
    }
}
