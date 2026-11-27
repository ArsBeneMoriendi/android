package com.example.druga_gr2;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

public class EdytujOsobaFragment extends Fragment {
    private OsobyViewModel wspolny;
    private EdytujOsobaViewModel model;
    private EditText[] pola;
    private final String[] klucze = {"imie", "nazwisko", "miasto", "kod", "ulica", "numer"};
    private Button zapisz, anuluj, usunAdres;
    private TextView status;
    private boolean renderowanie;
    private boolean nawigacja;

    public EdytujOsobaFragment() { super(R.layout.fragment_edytuj_osoba); }

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        wspolny = new ViewModelProvider(requireActivity()).get(OsobyViewModel.class);
        model = new ViewModelProvider(this).get(EdytujOsobaViewModel.class);
        if (getArguments() != null && getArguments().containsKey(OsobyViewModel.ARG_UUID_OSOBY)) {
            wspolny.wybierzOsobe(getArguments().getString(OsobyViewModel.ARG_UUID_OSOBY));
        }
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        nawigacja = false;
        pola = new EditText[]{view.findViewById(R.id.edtImie), view.findViewById(R.id.edtNazwisko),
                view.findViewById(R.id.edtMiasto), view.findViewById(R.id.edtKodPocztowy),
                view.findViewById(R.id.edtUlica), view.findViewById(R.id.edtNumerDomu)};
        zapisz = view.findViewById(R.id.btnZapisz);
        anuluj = view.findViewById(R.id.btnAnuluj);
        usunAdres = view.findViewById(R.id.btnUsunAdres);
        status = view.findViewById(R.id.txtStanEdycji);
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!renderowanie) zapamietaj();
            }
            @Override public void afterTextChanged(Editable s) { }
        };
        for (EditText pole : pola) {
            pole.setSaveEnabled(false);
            pole.addTextChangedListener(watcher);
        }
        zapisz.setOnClickListener(v -> {
            zapamietaj();
            model.zapisz(wspolny);
        });
        anuluj.setOnClickListener(v -> wroc());
        usunAdres.setOnClickListener(v -> model.usunAdres());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { wroc(); }
                });
        model.getZmiany().observe(getViewLifecycleOwner(), ignored -> wyswietl());
        wspolny.getStanOsoby().observe(getViewLifecycleOwner(), model::przyjmij);
        wyswietl();
    }

    public boolean zajety() { return model != null && model.zajety(); }

    private void zapamietaj() {
        if (pola == null) return;
        model.ustawPola(pola[0].getText().toString(), pola[1].getText().toString(),
                pola[2].getText().toString(), pola[3].getText().toString(),
                pola[4].getText().toString(), pola[5].getText().toString());
    }

    private void wyswietl() {
        if (pola == null) return;
        renderowanie = true;
        for (int i = 0; i < pola.length; i++) {
            String tekst = model.pole(klucze[i]);
            if (!pola[i].getText().toString().equals(tekst)) pola[i].setText(tekst);
            pola[i].setEnabled(model.moznaEdytowac());
        }
        renderowanie = false;
        zapisz.setEnabled(model.moznaEdytowac());
        anuluj.setEnabled(!model.zajety());
        usunAdres.setEnabled(model.moznaEdytowac());
        usunAdres.setVisibility(model.maAdres() ? View.VISIBLE : View.GONE);
        OsobyViewModel.StanOsoby stan = wspolny.getStanOsoby().getValue();
        boolean dostepna = stan != null && !stan.wczytywanie && stan.osoba != null;
        status.setVisibility(dostepna && !model.zajety() ? View.GONE : View.VISIBLE);
        status.setText(model.zajety() ? R.string.zapisywanie : stan == null || stan.wczytywanie
                ? R.string.wczytywanie : stan.uuid == null
                ? R.string.brak_wybranej_osoby : R.string.osoba_nie_istnieje);
        obsluzWynik();
    }

    private void wroc() {
        if (model.zajety() || nawigacja || getParentFragmentManager().isStateSaved()) return;
        nawigacja = true;
        getParentFragmentManager().popBackStack();
    }

    private void obsluzWynik() {
        if (getView() == null || !isResumed() || nawigacja
                || getParentFragmentManager().isStateSaved()
                || getParentFragmentManager().findFragmentById(R.id.fragmentContainer) != this) return;
        int komunikat = model.odbierzKomunikat();
        if (komunikat != 0) Toast.makeText(requireContext(), komunikat, Toast.LENGTH_LONG).show();
        if (model.ukonczono()) wroc();
    }

    @Override public void onResume() {
        super.onResume();
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) {
            bar.setTitle(R.string.edytuj_osobe);
            bar.setDisplayHomeAsUpEnabled(true);
        }
        obsluzWynik();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
        zapamietaj();
        super.onSaveInstanceState(outState);
    }

    @Override public void onDestroyView() {
        zapamietaj();
        super.onDestroyView();
        pola = null;
        zapisz = anuluj = usunAdres = null;
        status = null;
    }
}
