package com.example.theotokos;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.example.theotokos.adapter.WordChipAdapter;
import com.example.theotokos.model.Sentence;
import com.example.theotokos.viewmodel.SentenceViewModel;
import com.google.android.flexbox.FlexDirection;
import com.google.android.flexbox.FlexboxLayoutManager;
import com.google.android.flexbox.JustifyContent;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public class SentenceConstructionFragment extends Fragment {

    private SentenceViewModel viewModel;
    private WordChipAdapter sourceAdapter;
    private WordChipAdapter targetAdapter;
    private TextView tvTargetTranslation, tvFeedback;
    private Button btnCheck, btnNext;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_sentence_construction, container, false);

        tvTargetTranslation = view.findViewById(R.id.tvTargetTranslation);
        tvFeedback = view.findViewById(R.id.tvSentenceFeedback);
        btnCheck = view.findViewById(R.id.btnCheckSentence);
        btnNext = view.findViewById(R.id.btnNextSentence);

        setupRecyclerViews(view);

        return view;
    }

    private void setupRecyclerViews(View view) {
        RecyclerView rvSource = view.findViewById(R.id.rvSourceWords);
        RecyclerView rvTarget = view.findViewById(R.id.rvTargetWords);

        // Using FlexboxLayoutManager for a wrapping "chip" look
        FlexboxLayoutManager sourceLayoutManager = new FlexboxLayoutManager(getContext());
        sourceLayoutManager.setFlexDirection(FlexDirection.ROW);
        sourceLayoutManager.setJustifyContent(JustifyContent.CENTER);
        rvSource.setLayoutManager(sourceLayoutManager);

        FlexboxLayoutManager targetLayoutManager = new FlexboxLayoutManager(getContext());
        targetLayoutManager.setFlexDirection(FlexDirection.ROW);
        targetLayoutManager.setJustifyContent(JustifyContent.FLEX_START);
        rvTarget.setLayoutManager(targetLayoutManager);

        sourceAdapter = new WordChipAdapter((word, position) -> {
            viewModel.addWord(word);
            sourceAdapter.removeWord(position);
        });

        targetAdapter = new WordChipAdapter((word, position) -> {
            viewModel.removeWord(word);
            targetAdapter.removeWord(position);
            sourceAdapter.addWord(word);
        });

        rvSource.setAdapter(sourceAdapter);
        rvTarget.setAdapter(targetAdapter);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SentenceViewModel.class);

        viewModel.currentSentence.observe(getViewLifecycleOwner(), this::updateSentenceUI);
        viewModel.userOrder.observe(getViewLifecycleOwner(), words -> targetAdapter.setWords(words));
        
        viewModel.isCorrect.observe(getViewLifecycleOwner(), isCorrect -> {
            if (isCorrect != null) {
                showFeedback(isCorrect);
            }
        });

        btnCheck.setOnClickListener(v -> viewModel.checkSentence());
        btnNext.setOnClickListener(v -> viewModel.nextSentence());
    }

    private void updateSentenceUI(Sentence sentence) {
        tvTargetTranslation.setText(sentence.getTranslation());
        sourceAdapter.setWords(sentence.getShuffledWords());
        targetAdapter.setWords(new ArrayList<>());
        tvFeedback.setVisibility(View.INVISIBLE);
        btnNext.setVisibility(View.GONE);
        btnCheck.setVisibility(View.VISIBLE);
    }

    private void showFeedback(boolean isCorrect) {
        tvFeedback.setVisibility(View.VISIBLE);
        if (isCorrect) {
            tvFeedback.setText("Correct!");
            tvFeedback.setTextColor(Color.GREEN);
            btnCheck.setVisibility(View.GONE);
            btnNext.setVisibility(View.VISIBLE);
        } else {
            tvFeedback.setText("Try again!");
            tvFeedback.setTextColor(Color.RED);
        }
    }
}
