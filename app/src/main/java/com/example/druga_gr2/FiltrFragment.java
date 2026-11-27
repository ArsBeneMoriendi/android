package com.example.druga_gr2;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

public class FiltrFragment extends Fragment {
    public FiltrFragment() { super(R.layout.fragment_filtr); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        OsobyViewModel model = new ViewModelProvider(requireActivity()).get(OsobyViewModel.class);
        EditText szukaj = view.findViewById(R.id.edtSzukaj);
        RadioGroup sortowanie = view.findViewById(R.id.rgSortowanie);
        ParametryFiltrowania parametry = model.getParametryFiltrowania();
        szukaj.setText(parametry.getTekst());
        sortowanie.check(parametry.isSortowanieRosnaco() ? R.id.rbRosnaco : R.id.rbMalejaco);
        view.findViewById(R.id.btnWrocFiltr).setOnClickListener(v -> getParentFragmentManager().popBackStack());
        view.findViewById(R.id.btnZastosuj).setOnClickListener(v -> {
            ParametryFiltrowania nowe = new ParametryFiltrowania();
            nowe.setTekst(szukaj.getText().toString().trim());
            nowe.setSortowanieRosnaco(sortowanie.getCheckedRadioButtonId() == R.id.rbRosnaco);
            model.setParametryFiltrowania(nowe);
            getParentFragmentManager().popBackStack();
        });
    }

    @Override public void onResume() {
        super.onResume();
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) {
            bar.setTitle(R.string.filtrowanie);
            bar.setDisplayHomeAsUpEnabled(true);
        }
    }
}
