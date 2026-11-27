package com.example.druga_gr2;

import android.app.Application;
import android.util.Log;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class OsobyViewModel extends AndroidViewModel {
    public static final String ARG_UUID_OSOBY = "uuid_osoby";
    private final SavedStateHandle stan;
    private final ListaOsob lista;
    private final MutableLiveData<String> uuid;
    private final MutableLiveData<ParametryFiltrowania> parametry;
    private final MediatorLiveData<List<Osoba>> osoby = new MediatorLiveData<>();
    private final LiveData<StanOsoby> stanOsoby;
    private final LiveData<Osoba> wybranaOsoba;
    private final MutableLiveData<Boolean> usuwanie = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> bladUsuwania = new MutableLiveData<>(0);
    private List<Osoba> wszystkie = Collections.emptyList();

    public OsobyViewModel(Application application, SavedStateHandle stan) {
        super(application);
        this.stan = stan;
        lista = ListaOsob.get(application);
        uuid = stan.getLiveData("wybrana_uuid", null);
        parametry = stan.getLiveData("filtry", new ParametryFiltrowania());
        osoby.addSource(lista.obserwujOsoby(), wynik -> {
            wszystkie = wynik;
            filtruj();
        });
        osoby.addSource(parametry, ignored -> filtruj());
        stanOsoby = Transformations.switchMap(uuid, id -> {
            MediatorLiveData<StanOsoby> wynik = new MediatorLiveData<>();
            wynik.setValue(new StanOsoby(id, id != null, null));
            if (id != null) {
                wynik.addSource(lista.obserwujOsobe(id), osoba ->
                        wynik.setValue(new StanOsoby(id, false, osoba)));
            }
            return wynik;
        });
        wybranaOsoba = Transformations.map(stanOsoby, wynik -> wynik.osoba);
    }

    public LiveData<List<Osoba>> getOsoby() { return osoby; }
    public LiveData<Osoba> getWybranaOsoba() { return wybranaOsoba; }
    public LiveData<StanOsoby> getStanOsoby() { return stanOsoby; }

    public void wybierzOsobe(String id) {
        String nowy = id == null || id.isEmpty() ? null : id;
        if (!Objects.equals(uuid.getValue(), nowy)) uuid.setValue(nowy);
    }

    public ParametryFiltrowania getParametryFiltrowania() {
        ParametryFiltrowania kopia = new ParametryFiltrowania();
        ParametryFiltrowania aktualne = parametry.getValue();
        if (aktualne != null) {
            kopia.setTekst(aktualne.getTekst());
            kopia.setSortowanieRosnaco(aktualne.isSortowanieRosnaco());
        }
        return kopia;
    }

    public void setParametryFiltrowania(ParametryFiltrowania nowe) {
        ParametryFiltrowania kopia = new ParametryFiltrowania();
        if (nowe != null) {
            kopia.setTekst(nowe.getTekst());
            kopia.setSortowanieRosnaco(nowe.isSortowanieRosnaco());
        }
        parametry.setValue(kopia);
    }

    private void filtruj() {
        ParametryFiltrowania filtr = getParametryFiltrowania();
        osoby.setValue(FiltrowanieOsob.zastosuj(wszystkie, filtr.getTekst(),
                filtr.isSortowanieRosnaco()));
    }

    public void zapiszOsobe(Osoba osoba, ListaOsob.Callback<Void> callback) {
        lista.zmienOsobe(osoba, callback);
    }

    public LiveData<Boolean> getUsuwanie() { return usuwanie; }
    public LiveData<Integer> getBladUsuwania() { return bladUsuwania; }
    public LiveData<String> getUsunietaOsoba() { return stan.getLiveData("usunieta_uuid"); }

    public void usunOsobe(String id) {
        if (Boolean.TRUE.equals(usuwanie.getValue())) return;
        usuwanie.setValue(true);
        lista.usunOsobe(id, new ListaOsob.Callback<Void>() {
            @Override public void onSuccess(Void wynik) {
                stan.set("usunieta_uuid", id);
                usuwanie.setValue(false);
            }

            @Override public void onError(Exception blad) {
                Log.e("OsobyViewModel", "Nie udało się usunąć osoby", blad);
                usuwanie.setValue(false);
                bladUsuwania.setValue(R.string.blad_usuwania);
            }
        });
    }

    public void odbierzUsuniecie() { stan.set("usunieta_uuid", null); }
    public void odbierzBladUsuwania() { bladUsuwania.setValue(0); }

    public static final class StanOsoby {
        public final String uuid;
        public final boolean wczytywanie;
        public final Osoba osoba;

        StanOsoby(String uuid, boolean wczytywanie, Osoba osoba) {
            this.uuid = uuid;
            this.wczytywanie = wczytywanie;
            this.osoba = osoba;
        }
    }
}
