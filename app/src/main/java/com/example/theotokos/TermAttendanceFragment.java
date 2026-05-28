package com.example.theotokos;

import android.os.Bundle;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;

public class TermAttendanceFragment extends Fragment {

    private static final String ARG_ATTENDANCE_LIST = "attendance_list";
    private static final String ARG_TERM_DEGREES = "term_degrees";

    private ArrayList<String> attendanceList;
    private Term termDegrees;

    public TermAttendanceFragment() {
        // Required empty public constructor
    }

    public static TermAttendanceFragment newInstance(ArrayList<String> attendanceList, Term term) {
        TermAttendanceFragment fragment = new TermAttendanceFragment();
        Bundle args = new Bundle();
        args.putStringArrayList(ARG_ATTENDANCE_LIST, attendanceList);
        args.putSerializable(ARG_TERM_DEGREES, term);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            attendanceList = getArguments().getStringArrayList(ARG_ATTENDANCE_LIST);
            termDegrees = (Term) getArguments().getSerializable(ARG_TERM_DEGREES);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_term_attendance, container, false);
        RecyclerView recyclerView = view.findViewById(R.id.attendanceRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        AttendanceAdapter adapter = new AttendanceAdapter(attendanceList);
        recyclerView.setAdapter(adapter);

        if (termDegrees != null) {
            TextView agbyaTextView = view.findViewById(R.id.agbyaTextView);
            TextView copticTextView = view.findViewById(R.id.copticTextView);
            TextView hymnsTextView = view.findViewById(R.id.hymnsTextView);
            TextView taksTextView = view.findViewById(R.id.taksTextView);
            TextView attendanceScoreTextView = view.findViewById(R.id.attendanceScoreTextView);
            TextView totalScoreTextView = view.findViewById(R.id.totalScoreTextView);

            agbyaTextView.setText("أجبية: " + termDegrees.getAgbya() + "/15");
            copticTextView.setText("قبطي: " + termDegrees.getCoptic() + "/20");
            hymnsTextView.setText("ألحان: " + termDegrees.getHymns() + "/30");
            taksTextView.setText("طقس: " + termDegrees.getTaks() + "/20");
            attendanceScoreTextView.setText("غياب: " + termDegrees.getAttencance() + "/15");
            totalScoreTextView.setText("المجموع: " + termDegrees.getResult() + "/100");
        }

        return view;
    }
}
