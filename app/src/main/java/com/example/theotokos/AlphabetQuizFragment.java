package com.example.theotokos;

import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.theotokos.model.Letter;
import com.example.theotokos.viewmodel.AlphabetViewModel;
import com.google.android.material.card.MaterialCardView;

import java.io.IOException;
import java.util.List;

public class AlphabetQuizFragment extends Fragment {

    private AlphabetViewModel viewModel;
    private ImageButton btnReplay;
    private TextView tvFeedback;
    private Button btnNext;
    private MaterialCardView[] optionCards = new MaterialCardView[4];
    private TextView[] optionTexts = new TextView[4];
    private MediaPlayer mediaPlayer;
    private Letter currentCorrectLetter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_alphabet_quiz, container, false);

        btnReplay = view.findViewById(R.id.btnReplayAudio);
        tvFeedback = view.findViewById(R.id.tvFeedback);
        btnNext = view.findViewById(R.id.btnNext);

        optionCards[0] = view.findViewById(R.id.cardOption1);
        optionCards[1] = view.findViewById(R.id.cardOption2);
        optionCards[2] = view.findViewById(R.id.cardOption3);
        optionCards[3] = view.findViewById(R.id.cardOption4);

        optionTexts[0] = view.findViewById(R.id.tvOption1);
        optionTexts[1] = view.findViewById(R.id.tvOption2);
        optionTexts[2] = view.findViewById(R.id.tvOption3);
        optionTexts[3] = view.findViewById(R.id.tvOption4);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(AlphabetViewModel.class);

        viewModel.quizOptions.observe(getViewLifecycleOwner(), this::updateUIWithOptions);
        viewModel.currentQuizLetter.observe(getViewLifecycleOwner(), letter -> {
            this.currentCorrectLetter = letter;
            playPronunciation(letter.getAudioUrl());
        });

        btnReplay.setOnClickListener(v -> {
            if (currentCorrectLetter != null) playPronunciation(currentCorrectLetter.getAudioUrl());
        });

        btnNext.setOnClickListener(v -> {
            resetOptionsUI();
            viewModel.generateQuiz();
            btnNext.setVisibility(View.GONE);
            tvFeedback.setVisibility(View.INVISIBLE);
        });

        setupOptionClickListeners();
        
        // Start first quiz if letters are loaded
        if (viewModel.letters.getValue() != null) {
            viewModel.generateQuiz();
        }
    }

    private void updateUIWithOptions(List<Letter> options) {
        for (int i = 0; i < 4; i++) {
            optionTexts[i].setText(options.get(i).getCopticChar());
            optionCards[i].setTag(options.get(i));
            optionCards[i].setClickable(true);
        }
    }

    private void setupOptionClickListeners() {
        for (int i = 0; i < 4; i++) {
            final int index = i;
            optionCards[i].setOnClickListener(v -> {
                Letter selected = (Letter) v.getTag();
                boolean isCorrect = viewModel.checkAnswer(selected);
                handleAnswerFeedback(index, isCorrect);
            });
        }
    }

    private void handleAnswerFeedback(int clickedIndex, boolean isCorrect) {
        // Disable all cards after one click
        for (MaterialCardView card : optionCards) card.setClickable(false);

        if (isCorrect) {
            optionCards[clickedIndex].setStrokeColor(Color.GREEN);
            optionCards[clickedIndex].setStrokeWidth(8);
            tvFeedback.setText("Correct! Well done.");
            tvFeedback.setTextColor(Color.GREEN);
        } else {
            optionCards[clickedIndex].setStrokeColor(Color.RED);
            optionCards[clickedIndex].setStrokeWidth(8);
            tvFeedback.setText("Not quite. Try again!");
            tvFeedback.setTextColor(Color.RED);
            
            // Show correct answer
            for (int i = 0; i < 4; i++) {
                Letter l = (Letter) optionCards[i].getTag();
                if (l.getId().equals(currentCorrectLetter.getId())) {
                    optionCards[i].setStrokeColor(Color.GREEN);
                    optionCards[i].setStrokeWidth(8);
                }
            }
        }
        tvFeedback.setVisibility(View.VISIBLE);
        btnNext.setVisibility(View.VISIBLE);
    }

    private void resetOptionsUI() {
        for (MaterialCardView card : optionCards) {
            card.setStrokeWidth(0);
            card.setClickable(true);
        }
    }

    private void playPronunciation(String url) {
        if (url == null || url.isEmpty()) return;
        if (mediaPlayer != null) mediaPlayer.release();
        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(url);
            mediaPlayer.setOnPreparedListener(MediaPlayer::start);
            mediaPlayer.prepareAsync();
        } catch (IOException e) {
            Toast.makeText(getContext(), "Audio error", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
