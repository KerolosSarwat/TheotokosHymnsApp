package com.example.theotokos.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.theotokos.Coptic;
import com.example.theotokos.repository.CopticRepository;

import java.util.List;

public class CopticViewModel extends ViewModel {

    private final CopticRepository repository;
    private final MutableLiveData<List<Coptic>> _copticData = new MutableLiveData<>();
    public LiveData<List<Coptic>> copticData = _copticData;

    private final MutableLiveData<Boolean> _isLoading = new MutableLiveData<>(false);
    public LiveData<Boolean> isLoading = _isLoading;

    private final MutableLiveData<String> _error = new MutableLiveData<>();
    public LiveData<String> error = _error;

    public CopticViewModel() {
        this.repository = new CopticRepository();
    }

    public void loadCopticData(int level) {
        _isLoading.setValue(true);
        repository.fetchCopticData(level, new CopticRepository.CopticDataCallback() {
            @Override
            public void onDataLoaded(List<Coptic> copticList) {
                _copticData.postValue(copticList);
                _isLoading.postValue(false);
            }

            @Override
            public void onError(Exception e) {
                _error.postValue(e.getMessage());
                _isLoading.postValue(false);
            }
        });
    }
}
