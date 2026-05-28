package com.example.theotokos;

import android.animation.AnimatorInflater;
import android.animation.AnimatorSet;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.theotokos.model.Word;
import com.example.theotokos.viewmodel.VocabularyViewModel;
import com.google.android.material.card.MaterialCardView;

public class VocabularyFragment extends Fragment {

    private VocabularyViewModel viewModel;
    private MaterialCardView cardFront, cardBack;
    private TextView tvCoptic, tvArabic;
    private ImageView ivWordImage;
    private LinearLayout llRatingButtons;
    private boolean isFlipped = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_flashcard, container, false);

        cardFront = view.findViewById(R.id.cardFront);
        cardBack = view.findViewById(R.id.cardBack);
        tvCoptic = view.findViewById(R.id.tvWordCoptic);
        tvArabic = view.findViewById(R.id.tvWordArabic);
        ivWordImage = view.findViewById(R.id.ivWordImage);
        llRatingButtons = view.findViewById(R.id.llRatingButtons);

        setupClickListeners(view);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(VocabularyViewModel.class);

        viewModel.currentWord.observe(getViewLifecycleOwner(), this::displayWord);
        viewModel.isFinished.observe(getViewLifecycleOwner(), finished -> {
            if (finished) {
                Toast.makeText(getContext(), "All caught up!", Toast.LENGTH_LONG).show();
                // Navigate back or show completion screen
            }
        });

        viewModel.loadDueWords();
    }

    private void setupClickListeners(View view) {
        view.findViewById(R.id.cardContainer).setOnClickListener(v -> flipCard());

        view.findViewById(R.id.btnAgain).setOnClickListener(v -> viewModel.rateWord(0));
        view.findViewById(R.id.btnHard).setOnClickListener(v -> viewModel.rateWord(3));
        view.findViewById(R.id.btnGood).setOnClickListener(v -> viewModel.rateWord(4));
        view.findViewById(R.id.btnEasy).setOnClickListener(v -> viewModel.rateWord(5));
    }

    private void displayWord(Word word) {
        resetCard();
        tvCoptic.setText(word.getCoptic());
        tvArabic.setText(word.getArabic());
        if (word.getImageUrl() != null) {
            Glide.with(this).load(word.getImageUrl()).into(ivWordImage);
        }
    }

    private void flipCard() {
        if (isFlipped) return;

        AnimatorSet outAnim = (AnimatorSet) AnimatorInflater.loadAnimator(getContext(), R.animator.card_flip_right_out);
        AnimatorSet inAnim = (AnimatorSet) AnimatorInflater.loadAnimator(getContext(), R.animator.card_flip_right_in);

        outAnim.setTarget(cardFront);
        inAnim.setTarget(cardBack);

        outAnim.start();
        inAnim.start();

        cardBack.setVisibility(View.VISIBLE);
        llRatingButtons.setVisibility(View.VISIBLE);
        isFlipped = true;
    }

    private void resetCard() {
        cardFront.setAlpha(1.0f);
        cardFront.setRotationY(0);
        cardBack.setVisibility(View.GONE);
        cardBack.setRotationY(-180);
        llRatingButtons.setVisibility(View.GONE);
        isFlipped = false;
    }
}
