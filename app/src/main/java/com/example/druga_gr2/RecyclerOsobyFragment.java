package com.example.druga_gr2;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class RecyclerOsobyFragment extends Fragment {
    private RecyclerView recycler;

    public RecyclerOsobyFragment() { super(R.layout.fragment_recycler_osoby); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        OsobyViewModel model = new ViewModelProvider(requireActivity()).get(OsobyViewModel.class);
        recycler = view.findViewById(R.id.recyclerOsoby);
        TextView pustaLista = view.findViewById(R.id.txtPustaLista);
        OsobyAdapter adapter = new OsobyAdapter(osoba -> {
            if (getParentFragmentManager().isStateSaved()
                    || getParentFragmentManager().findFragmentById(R.id.fragmentContainer) != this) return;
            model.wybierzOsobe(osoba.getmIdOsoba());
            Bundle args = new Bundle();
            args.putString(OsobyViewModel.ARG_UUID_OSOBY, osoba.getmIdOsoba());
            getParentFragmentManager().beginTransaction().setReorderingAllowed(true)
                    .replace(R.id.fragmentContainer, SzczegolyOsobyFragment.class, args)
                    .addToBackStack(null).commit();
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        model.getOsoby().observe(getViewLifecycleOwner(), osoby -> {
            adapter.submitList(osoby);
            pustaLista.setText(R.string.pusta_lista);
            pustaLista.setVisibility(osoby.isEmpty() ? View.VISIBLE : View.GONE);
        });
        view.findViewById(R.id.btnDodaj).setOnClickListener(v -> otworz(DodajOsobaFragment.class));
        view.findViewById(R.id.btnFiltruj).setOnClickListener(v -> otworz(FiltrFragment.class));
    }

    private void otworz(Class<? extends Fragment> fragment) {
        if (getParentFragmentManager().isStateSaved()) return;
        getParentFragmentManager().beginTransaction().setReorderingAllowed(true)
                .replace(R.id.fragmentContainer, fragment, null).addToBackStack(null).commit();
    }

    @Override public void onResume() {
        super.onResume();
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) {
            bar.setTitle(R.string.lista_osob);
            bar.setDisplayHomeAsUpEnabled(false);
        }
    }

    @Override public void onDestroyView() {
        recycler.setAdapter(null);
        recycler = null;
        super.onDestroyView();
    }
}
