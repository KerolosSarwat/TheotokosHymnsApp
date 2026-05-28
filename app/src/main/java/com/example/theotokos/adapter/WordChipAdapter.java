package com.example.theotokos.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.theotokos.R;

import java.util.ArrayList;
import java.util.List;

public class WordChipAdapter extends RecyclerView.Adapter<WordChipAdapter.WordViewHolder> {

    private List<String> words = new ArrayList<>();
    private final OnWordClickListener listener;

    public interface OnWordClickListener {
        void onWordClick(String word, int position);
    }

    public WordChipAdapter(OnWordClickListener listener) {
        this.listener = listener;
    }

    public void setWords(List<String> words) {
        this.words = new ArrayList<>(words);
        notifyDataSetChanged();
    }

    public void addWord(String word) {
        this.words.add(word);
        notifyItemInserted(this.words.size() - 1);
    }

    public void removeWord(int position) {
        if (position >= 0 && position < words.size()) {
            this.words.remove(position);
            notifyItemRemoved(position);
        }
    }

    public List<String> getWords() {
        return words;
    }

    @NonNull
    @Override
    public WordViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_word_chip, parent, false);
        return new WordViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WordViewHolder holder, int position) {
        String word = words.get(position);
        holder.bind(word, position, listener);
    }

    @Override
    public int getItemCount() {
        return words.size();
    }

    static class WordViewHolder extends RecyclerView.ViewHolder {
        TextView tvWordChip;

        public WordViewHolder(@NonNull View itemView) {
            super(itemView);
            tvWordChip = itemView.findViewById(R.id.tvWordChip);
        }

        public void bind(String word, int position, OnWordClickListener listener) {
            tvWordChip.setText(word);
            itemView.setOnClickListener(v -> listener.onWordClick(word, position));
        }
    }
}
