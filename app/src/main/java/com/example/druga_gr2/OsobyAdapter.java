package com.example.druga_gr2;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import java.util.Objects;

public class OsobyAdapter extends ListAdapter<Osoba, OsobyAdapter.OsobaViewHolder> {
    private final OnOsobaClickListener listener;
    private static final DiffUtil.ItemCallback<Osoba> ROZNICE = new DiffUtil.ItemCallback<Osoba>() {
        @Override public boolean areItemsTheSame(@NonNull Osoba stara, @NonNull Osoba nowa) {
            return Objects.equals(stara.getmIdOsoba(), nowa.getmIdOsoba());
        }

        @Override public boolean areContentsTheSame(@NonNull Osoba stara, @NonNull Osoba nowa) {
            return Objects.equals(stara.getImie(), nowa.getImie())
                    && Objects.equals(stara.getNazwisko(), nowa.getNazwisko())
                    && Objects.equals(miasto(stara), miasto(nowa));
        }
    };

    public OsobyAdapter(OnOsobaClickListener listener) {
        super(ROZNICE);
        this.listener = listener;
        setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
    }

    @NonNull @Override public OsobaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new OsobaViewHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_osoba, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull OsobaViewHolder holder, int position) {
        Osoba osoba = getItem(position);
        String imie = osoba.getImie() == null ? "" : osoba.getImie();
        String nazwisko = osoba.getNazwisko() == null ? "" : osoba.getNazwisko();
        holder.nazwa.setText(holder.itemView.getContext()
                .getString(R.string.imie_nazwisko, imie, nazwisko).trim());
        String miejscowosc = miasto(osoba);
        holder.miasto.setText(miejscowosc);
        holder.miasto.setVisibility(miejscowosc == null || miejscowosc.isEmpty() ? View.GONE : View.VISIBLE);
        holder.itemView.setOnClickListener(v -> {
            int aktualna = holder.getBindingAdapterPosition();
            if (aktualna != RecyclerView.NO_POSITION) listener.onOsobaClick(getItem(aktualna));
        });
    }

    private static String miasto(Osoba osoba) {
        return osoba.getAdres() == null ? null : osoba.getAdres().getMiasto();
    }

    static class OsobaViewHolder extends RecyclerView.ViewHolder {
        final TextView nazwa;
        final TextView miasto;

        OsobaViewHolder(View widok) {
            super(widok);
            nazwa = widok.findViewById(R.id.txtImieNazwisko);
            miasto = widok.findViewById(R.id.txtMiejscowosc);
        }
    }

    public interface OnOsobaClickListener {
        void onOsobaClick(Osoba osoba);
    }
}
