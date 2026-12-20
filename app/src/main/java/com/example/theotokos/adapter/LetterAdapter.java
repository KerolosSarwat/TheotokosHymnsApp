package com.example.theotokos.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.core.content.res.ResourcesCompat;

import com.example.theotokos.R;
import com.example.theotokos.model.Letter;

import java.util.ArrayList;
import java.util.List;

public class LetterAdapter extends RecyclerView.Adapter<LetterAdapter.LetterViewHolder> {

    private List<Letter> letters = new ArrayList<>();
    private final OnLetterClickListener listener;

    public interface OnLetterClickListener {
        void onLetterClick(Letter letter);
    }

    public LetterAdapter(OnLetterClickListener listener) {
        this.listener = listener;
    }

    public void setLetters(List<Letter> letters) {
        this.letters = letters;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public LetterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_letter, parent, false);
        return new LetterViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull LetterViewHolder holder, int position) {
        Letter letter = letters.get(position);
        holder.bind(letter, listener);
    }

    @Override
    public int getItemCount() {
        return letters.size();
    }

    static class LetterViewHolder extends RecyclerView.ViewHolder {
        TextView tvCopticLetter, tvLetterName;
        ProgressBar pbLetterProgress;

        public LetterViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCopticLetter = itemView.findViewById(R.id.tvCopticLetter);
            tvLetterName = itemView.findViewById(R.id.tvLetterName);
            pbLetterProgress = itemView.findViewById(R.id.pbLetterProgress);
        }

        public void bind(Letter letter, OnLetterClickListener listener) {
            tvCopticLetter.setTypeface(ResourcesCompat.getFont(itemView.getContext(), R.font.avva_shenouda));
            tvCopticLetter.setText(letter.getCopticChar());
            tvLetterName.setText(letter.getName());
            pbLetterProgress.setProgress(letter.getProgress());
            itemView.setOnClickListener(v -> listener.onLetterClick(letter));
        }
    }
}
