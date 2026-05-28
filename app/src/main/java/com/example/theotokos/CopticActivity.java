package com.example.theotokos;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ExpandableListView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.theotokos.viewmodel.CopticViewModel;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


public class CopticActivity extends BaseActivity {

    private final String[] studentLevels = {"حضانة", "أولى و تانية ابتدائى", "ثالثة و رابعة ابتدائى", "خامسة و سادسة ابتدائى", "اعدادى فما فوق"};
    private ProgressBar progressBar;
    private ExpandableListView expandableListView;
    private AutoCompleteTextView spStudentLevel;
    private CustomExpandableListAdapter<Coptic> adapter;
    private List<String> groupList;
    private Map<String, List<Coptic>> childMap;
    private CopticViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coptic);
        EdgeToEdge.enable(this);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        viewModel = new ViewModelProvider(this).get(CopticViewModel.class);

        expandableListView = findViewById(R.id.expandableListView);
        progressBar = findViewById(R.id.progressBar2);
        spStudentLevel = findViewById(R.id.spStudentLevel);

        setupLevelSpinner();
        setupObservers();

        expandableListView.setOnChildClickListener((parent, v, groupPosition, childPosition, id) -> {
            Coptic selectedCopticLesson = adapter.getChild(groupPosition, childPosition);
            Intent intent = new Intent(this, CopticLetterActivity.class).putExtra("coptic", (Serializable) selectedCopticLesson);
            startActivity(intent);
            return true;
        });
    }

    private void setupLevelSpinner() {
        ArrayAdapter<String> levelAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, studentLevels);
        spStudentLevel.setAdapter(levelAdapter);
        spStudentLevel.setOnItemClickListener((adapterView, view1, i, l) -> {
            int levelValue = 0;
            switch (i) {
                case 0: levelValue = 0; break;
                case 1: levelValue = 1; break;
                case 2: levelValue = 3; break;
                case 3: levelValue = 5; break;
                case 4: levelValue = 7; break;
            }
            viewModel.loadCopticData(levelValue);
        });
    }

    private void setupObservers() {
        viewModel.copticData.observe(this, copticList -> {
            if (copticList != null) {
                prepareData(copticList);
                adapter = new CustomExpandableListAdapter<>(this, groupList, childMap);
                expandableListView.setAdapter(adapter);
            }
        });

        viewModel.isLoading.observe(this, isLoading -> {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        });

        viewModel.error.observe(this, errorMessage -> {
            if (errorMessage != null) {
                Toast.makeText(this, "Error: " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void prepareData(List<Coptic> copticList) {
        groupList = new ArrayList<>();
        childMap = new HashMap<>();

        groupList.add("الترم الأول");
        groupList.add("الترم الثانى");
        groupList.add("الترم الثالث");

        try {
            List<Coptic> firstTermItems = copticList.stream().filter(agb -> agb.getTerm() == 1).collect(Collectors.toList());
            List<Coptic> secondTermItems = copticList.stream().filter(agb -> agb.getTerm() == 2).collect(Collectors.toList());
            List<Coptic> thirdTermItems = copticList.stream().filter(agb -> agb.getTerm() == 3).collect(Collectors.toList());

            childMap.put(groupList.get(0), firstTermItems);
            childMap.put(groupList.get(1), secondTermItems);
            childMap.put(groupList.get(2), thirdTermItems);
        } catch (Exception exception) {
            Log.e("CopticActivity", "prepareData: " + exception.getMessage());
        }
    }

    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }
}
