package com.example.theotokos.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.theotokos.model.Letter;
import com.example.theotokos.repository.AlphabetRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class AlphabetViewModel extends ViewModel {
    private final AlphabetRepository repository;
    private final MutableLiveData<List<Letter>> _letters = new MutableLiveData<>();
    public LiveData<List<Letter>> letters = _letters;

    private final MutableLiveData<Letter> _currentQuizLetter = new MutableLiveData<>();
    public LiveData<Letter> currentQuizLetter = _currentQuizLetter;

    private final MutableLiveData<List<Letter>> _quizOptions = new MutableLiveData<>();
    public LiveData<List<Letter>> quizOptions = _quizOptions;

    private final MutableLiveData<Boolean> _isLoading = new MutableLiveData<>(false);
    public LiveData<Boolean> isLoading = _isLoading;

    private final MutableLiveData<String> _errorMessage = new MutableLiveData<>();
    public LiveData<String> errorMessage = _errorMessage;

    @Inject
    public AlphabetViewModel(AlphabetRepository repository) {
        this.repository = repository;
        loadLetters();
    }

    public void loadLetters() {
        _isLoading.setValue(true);
        repository.fetchLetters(new AlphabetRepository.AlphabetCallback() {
            @Override
            public void onDataLoaded(List<Letter> letters) {
                _letters.postValue(letters);
                _isLoading.postValue(false);
                if (letters.isEmpty()) {
                    _errorMessage.postValue("No letters found in the database.");
                }
            }

            @Override
            public void onError(Exception e) {
                _isLoading.postValue(false);
                _errorMessage.postValue("Error: " + e.getMessage());
            }
        });
    }

    public void generateQuiz() {
        List<Letter> allLetters = _letters.getValue();
        if (allLetters == null || allLetters.size() < 4) return;

        List<Letter> shuffled = new ArrayList<>(allLetters);
        Collections.shuffle(shuffled);

        List<Letter> options = shuffled.subList(0, 4);
        _quizOptions.setValue(options);
        
        _currentQuizLetter.setValue(options.get(new Random().nextInt(4)));
    }

    public boolean checkAnswer(Letter selected) {
        Letter correct = _currentQuizLetter.getValue();
        if (correct != null && selected.getId().equals(correct.getId())) {
            int newProgress = Math.min(100, correct.getProgress() + 10);
            repository.updateProgress(correct.getId(), newProgress);
            return true;
        }
        return false;
    }
}
