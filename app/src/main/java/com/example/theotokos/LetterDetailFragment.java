package com.example.theotokos;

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
import androidx.core.content.res.ResourcesCompat;

import com.example.theotokos.model.Letter;
import com.example.theotokos.ui.CopticTracingView;

import java.io.IOException;

public class LetterDetailFragment extends Fragment {

    private Letter letter;
    private CopticTracingView tracingView;
    private MediaPlayer mediaPlayer;

    public static LetterDetailFragment newInstance(Letter letter) {
        LetterDetailFragment fragment = new LetterDetailFragment();
        Bundle args = new Bundle();
        args.putSerializable("letter", letter);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            letter = (Letter) getArguments().getSerializable("letter");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_letter_detail, container, false);

        TextView tvCoptic = view.findViewById(R.id.tvDetailCoptic);
        TextView tvName = view.findViewById(R.id.tvDetailName);
        ImageButton btnPlay = view.findViewById(R.id.btnPlayAudio);
        tracingView = view.findViewById(R.id.tracingView);
        Button btnAnimate = view.findViewById(R.id.btnAnimate);
        Button btnClear = view.findViewById(R.id.btnClearTrace);

        if (letter != null) {
            tvCoptic.setTypeface(ResourcesCompat.getFont(requireContext(), R.font.avva_shenouda));
            tvCoptic.setText(letter.getCopticChar());
            tvName.setText(letter.getName() + " (" + letter.getPhonetic() + ")");
            tracingView.setLetter(letter.getCopticChar());
        }

        btnPlay.setOnClickListener(v -> playPronunciation());
        btnAnimate.setOnClickListener(v -> tracingView.startAnimation());
        btnClear.setOnClickListener(v -> tracingView.clear());

        return view;
    }

    private void playPronunciation() {
        if (letter == null || letter.getAudioUrl() == null || letter.getAudioUrl().isEmpty()) {
            Toast.makeText(getContext(), "Audio not available", Toast.LENGTH_SHORT).show();
            return;
        }

        if (mediaPlayer != null) {
            mediaPlayer.release();
        }

        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(letter.getAudioUrl());
            mediaPlayer.setOnPreparedListener(MediaPlayer::start);
            mediaPlayer.prepareAsync();
        } catch (IOException e) {
            Toast.makeText(getContext(), "Error playing audio", Toast.LENGTH_SHORT).show();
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
