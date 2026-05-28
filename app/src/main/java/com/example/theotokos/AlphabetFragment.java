package com.example.theotokos;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.theotokos.adapter.LetterAdapter;
import com.example.theotokos.model.Letter;
import com.example.theotokos.viewmodel.AlphabetViewModel;

import dagger.hilt.android.AndroidEntryPoint;

@AndroidEntryPoint
public class AlphabetFragment extends Fragment implements LetterAdapter.OnLetterClickListener {

    private AlphabetViewModel viewModel;
    private LetterAdapter adapter;
    private RecyclerView rvAlphabet;
    private ProgressBar pbLoading;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_alphabet, container, false);
        
        rvAlphabet = view.findViewById(R.id.rvAlphabet);
        pbLoading = view.findViewById(R.id.pbLoading);
        
        setupRecyclerView();
        
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AlphabetViewModel.class);
        
        viewModel.letters.observe(getViewLifecycleOwner(), letters -> {
            if (letters != null && !letters.isEmpty()) {
                adapter.setLetters(letters);
            }
        });
        
        viewModel.isLoading.observe(getViewLifecycleOwner(), isLoading -> {
            pbLoading.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        });

        viewModel.errorMessage.observe(getViewLifecycleOwner(), error -> {
            if (error != null) {
                Toast.makeText(getContext(), error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setupRecyclerView() {
        adapter = new LetterAdapter(this);
        rvAlphabet.setLayoutManager(new GridLayoutManager(getContext(), 4));
        rvAlphabet.setAdapter(adapter);
    }

    @Override
    public void onLetterClick(Letter letter) {
        // Handle navigation to Detail View (Tracing/Quiz)
    }
}
