package com.example.theotokos;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class StudentAdapter extends RecyclerView.Adapter<StudentAdapter.StudentViewHolder> implements Filterable {

    private final List<User> studentList;
    private final List<User> studentListFiltered; // Filtered list
    private final Context context;

    public StudentAdapter(List<User> studentList, Context context) {
        this.studentList = studentList;
        this.studentListFiltered = new ArrayList<>(studentList); // Initialize filtered list
        this.context = context;
    }

    @NonNull
    @Override
    public StudentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.student_item, parent, false);
        return new StudentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StudentViewHolder holder, int position) {
        User student = studentListFiltered.get(position);

        holder.fullNameTextView.setText(student.getFullName());
        holder.codeTextView.setText(student.getCode());

        String todayDate = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(new Date());

        List<String> attendance = student.getAttendance();
        boolean isPresent = attendance != null && attendance.contains(todayDate);

        // Remove listener before setting checked state to avoid unwanted triggers
        holder.attendanceCheckBox.setOnCheckedChangeListener(null);
        holder.attendanceCheckBox.setChecked(isPresent);

        holder.attendanceCheckBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                submitAttendanceToFirebase(student);
            } else {
                removeAttendanceFromFirebase(student);
            }
        });
    }

    @Override
    public int getItemCount() {
        return studentListFiltered.size();
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                List<User> filteredList = new ArrayList<>();
                if (constraint == null || constraint.length() == 0) {
                    // If the search query is empty, show the full list
                    filteredList.addAll(studentList);
                } else {
                    String filterPattern = constraint.toString().toLowerCase().trim();
                    for (User student : studentList) {
                        // Check if the student's full name is not null and contains the filter pattern
                        if (student.getFullName() != null && student.getFullName().toLowerCase().contains(filterPattern)) {
                            filteredList.add(student);
                        }
                    }
                }
                FilterResults results = new FilterResults();
                results.values = filteredList;
                results.count = filteredList.size(); // Set the count of filtered items
                return results;
            }

            @SuppressWarnings("unchecked")
            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                studentListFiltered.clear();
                if (results.values != null) {
                    studentListFiltered.addAll((List<User>) results.values);
                }
                notifyDataSetChanged();
            }
        };
    }

    public static class StudentViewHolder extends RecyclerView.ViewHolder {
        TextView fullNameTextView, codeTextView;
        CheckBox attendanceCheckBox;

        public StudentViewHolder(@NonNull View itemView) {
            super(itemView);
            fullNameTextView = itemView.findViewById(R.id.fullNameTextView);
            codeTextView = itemView.findViewById(R.id.codeTextView);
            attendanceCheckBox = itemView.findViewById(R.id.attendanceCheckBox);
        }
    }

    private void submitAttendanceToFirebase(User student) {
        String currentDate = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(new Date());

        List<String> attendance = student.getAttendance();
        if (attendance == null) {
            attendance = new ArrayList<>();
            student.setAttendance(attendance);
        }

        if (!attendance.contains(currentDate)) {
            attendance.add(currentDate);

            // Get a reference to the student's node in Firebase
            DatabaseReference studentRef = FirebaseDatabase.getInstance().getReference("users")
                    .child(student.getCode());

            // Update the student's attendance data in Firebase
            studentRef.child("attendance").setValue(attendance)
                    .addOnSuccessListener(aVoid -> Toast.makeText(context, "Attendance saved for " + student.getFullName(), Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(context, "Failed to save attendance: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        } else {
            Toast.makeText(context, "هذا الطالب مسجل بالفعل", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeAttendanceFromFirebase(User student) {
        String currentDate = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(new Date());

        List<String> attendance = student.getAttendance();
        if (attendance != null && attendance.contains(currentDate)) {
            attendance.remove(currentDate);

            DatabaseReference studentRef = FirebaseDatabase.getInstance().getReference("users")
                    .child(student.getCode());

            studentRef.child("attendance").setValue(attendance)
                    .addOnSuccessListener(aVoid -> Toast.makeText(context, "Attendance removed for " + student.getFullName(), Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(context, "Failed to remove attendance: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }
}
