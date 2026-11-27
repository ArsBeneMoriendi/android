package com.example.druga_gr2;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import java.util.Objects;

public class SzczegolyOsobyFragment extends Fragment {
    private OsobyViewModel model;
    private View zawartosc;
    private View polaAdresu;
    private TextView status;
    private TextView brakAdresu;
    private TextView imie, nazwisko, miasto, kod, ulica, numer;
    private Button edytuj, usun;
    private boolean nawigacja;

    public SzczegolyOsobyFragment() { super(R.layout.fragment_szczegoly_osoby); }

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        model = new ViewModelProvider(requireActivity()).get(OsobyViewModel.class);
        if (getArguments() != null && getArguments().containsKey(OsobyViewModel.ARG_UUID_OSOBY)) {
            model.wybierzOsobe(getArguments().getString(OsobyViewModel.ARG_UUID_OSOBY));
        }
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        nawigacja = false;
        zawartosc = view.findViewById(R.id.daneOsoby);
        polaAdresu = view.findViewById(R.id.polaAdresu);
        status = view.findViewById(R.id.txtStanOsoby);
        brakAdresu = view.findViewById(R.id.txtBrakAdresu);
        imie = view.findViewById(R.id.txtImie);
        nazwisko = view.findViewById(R.id.txtNazwisko);
        miasto = view.findViewById(R.id.txtMiasto);
        kod = view.findViewById(R.id.txtKodPocztowy);
        ulica = view.findViewById(R.id.txtUlica);
        numer = view.findViewById(R.id.txtNumerDomu);
        edytuj = view.findViewById(R.id.btnEdytuj);
        usun = view.findViewById(R.id.btnUsunOsobe);
        edytuj.setOnClickListener(v -> {
            Osoba osoba = model.getWybranaOsoba().getValue();
            if (osoba == null || zajety() || nawigacja || getParentFragmentManager().isStateSaved()) return;
            nawigacja = true;
            Bundle args = new Bundle();
            args.putString(OsobyViewModel.ARG_UUID_OSOBY, osoba.getmIdOsoba());
            getParentFragmentManager().beginTransaction().setReorderingAllowed(true)
                    .replace(R.id.fragmentContainer, EdytujOsobaFragment.class, args)
                    .addToBackStack(null).commit();
        });
        usun.setOnClickListener(v -> {
            Osoba osoba = model.getWybranaOsoba().getValue();
            if (osoba == null || zajety()) return;
            new AlertDialog.Builder(requireContext()).setTitle(R.string.usun_osobe)
                    .setMessage(R.string.potwierdz_usuniecie_osoby)
                    .setNegativeButton(R.string.anuluj, null)
                    .setPositiveButton(R.string.usun_osobe, (dialog, which) -> {
                        if (getView() != null && isResumed()) model.usunOsobe(osoba.getmIdOsoba());
                    }).show();
        });
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        if (!zajety()) getParentFragmentManager().popBackStack();
                    }
                });
        model.getWybranaOsoba().observe(getViewLifecycleOwner(), ignored -> wyswietl());
        model.getStanOsoby().observe(getViewLifecycleOwner(), ignored -> wyswietl());
        model.getUsuwanie().observe(getViewLifecycleOwner(), ignored -> wyswietl());
        model.getUsunietaOsoba().observe(getViewLifecycleOwner(), ignored -> obsluzWynik());
        model.getBladUsuwania().observe(getViewLifecycleOwner(), ignored -> obsluzWynik());
        wyswietl();
    }

    public boolean zajety() { return model != null && Boolean.TRUE.equals(model.getUsuwanie().getValue()); }

    private void wyswietl() {
        if (status == null) return;
        OsobyViewModel.StanOsoby stan = model.getStanOsoby().getValue();
        Osoba osoba = stan == null ? null : stan.osoba;
        boolean dostepna = osoba != null && !stan.wczytywanie;
        status.setVisibility(dostepna && !zajety() ? View.GONE : View.VISIBLE);
        status.setText(zajety() ? R.string.usuwanie : stan == null || stan.wczytywanie
                ? R.string.wczytywanie : stan.uuid == null
                ? R.string.brak_wybranej_osoby : R.string.osoba_nie_istnieje);
        zawartosc.setVisibility(dostepna ? View.VISIBLE : View.GONE);
        edytuj.setEnabled(dostepna && !zajety());
        usun.setEnabled(dostepna && !zajety());
        if (!dostepna) return;
        imie.setText(osoba.getImie());
        nazwisko.setText(osoba.getNazwisko());
        Adres adres = osoba.getAdres();
        brakAdresu.setVisibility(adres == null ? View.VISIBLE : View.GONE);
        polaAdresu.setVisibility(adres == null ? View.GONE : View.VISIBLE);
        if (adres != null) {
            miasto.setText(adres.getMiasto());
            kod.setText(adres.getKodPocztowy());
            ulica.setText(adres.getUlica());
            numer.setText(adres.getNumerDomu());
        }
    }

    private void obsluzWynik() {
        if (getView() == null || !isResumed() || nawigacja
                || getParentFragmentManager().isStateSaved()
                || getParentFragmentManager().findFragmentById(R.id.fragmentContainer) != this) return;
        Integer blad = model.getBladUsuwania().getValue();
        if (blad != null && blad != 0) {
            model.odbierzBladUsuwania();
            Toast.makeText(requireContext(), blad, Toast.LENGTH_LONG).show();
        }
        OsobyViewModel.StanOsoby stan = model.getStanOsoby().getValue();
        String usunieta = model.getUsunietaOsoba().getValue();
        if (usunieta != null && stan != null && Objects.equals(usunieta, stan.uuid)) {
            nawigacja = true;
            model.odbierzUsuniecie();
            getParentFragmentManager().popBackStack();
        }
    }

    @Override public void onResume() {
        super.onResume();
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) {
            bar.setTitle(R.string.szczegoly_osoby);
            bar.setDisplayHomeAsUpEnabled(true);
        }
        obsluzWynik();
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        zawartosc = polaAdresu = null;
        status = brakAdresu = imie = nazwisko = miasto = kod = ulica = numer = null;
        edytuj = usun = null;
    }
}
