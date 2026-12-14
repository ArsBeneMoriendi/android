package com.example.druga_gr2;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class MapaOsobyViewModel extends ViewModel {
    public enum Status { BRAK_ADRESU, WYSZUKIWANIE, WYNIK, NIEZNALEZIONY, NIEJEDNOZNACZNY, BLAD }

    public static final class Stan {
        public final Status status;
        public final String uuid;
        public final List<String> adres;
        public final WynikGeokodowania wynik;

        private Stan(Status status, String uuid, List<String> adres, WynikGeokodowania wynik) {
            this.status = status;
            this.uuid = uuid;
            this.adres = adres;
            this.wynik = wynik;
        }
    }

    private final MutableLiveData<Stan> stan = new MutableLiveData<>(
            new Stan(Status.BRAK_ADRESU, null, null, null));
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final GeokoderGUGiK geokoder = new GeokoderGUGiK();
    private Future<?> zadanie;
    private long numerZapytania;
    private String uuid;
    private Adres adres;
    private List<String> klucz;
    private boolean zamkniety;

    public LiveData<Stan> getStan() { return stan; }

    public void przyjmij(OsobyViewModel.StanOsoby osoba) {
        String noweUuid = osoba == null ? null : osoba.uuid;
        if (osoba != null && osoba.wczytywanie && Objects.equals(uuid, noweUuid)) return;
        Adres nowyAdres = osoba == null || osoba.osoba == null ? null : osoba.osoba.getAdres();
        List<String> nowyKlucz = kluczAdresu(nowyAdres);
        if (Objects.equals(uuid, noweUuid) && Objects.equals(klucz, nowyKlucz)) return;
        anuluj();
        uuid = noweUuid;
        klucz = nowyKlucz;
        adres = nowyAdres == null ? null : new Adres(nowyKlucz.get(0), nowyKlucz.get(1),
                nowyKlucz.get(2), nowyKlucz.get(3));
        rozpocznij();
    }

    public void ponow() {
        if (stan.getValue().status != Status.BLAD) return;
        anuluj();
        rozpocznij();
    }

    private void rozpocznij() {
        if (zamkniety) return;
        if (GeokoderGUGiK.formatujAdres(adres, true).isEmpty()) {
            ustaw(Status.BRAK_ADRESU, null);
            return;
        }
        ustaw(Status.WYSZUKIWANIE, null);
        long numer = numerZapytania;
        Adres zapytanie = adres;
        zadanie = executor.submit(() -> {
            Status status;
            WynikGeokodowania wynik = null;
            try {
                List<WynikGeokodowania> wyniki = geokoder.geokoduj(zapytanie);
                status = wyniki.isEmpty() ? Status.NIEZNALEZIONY
                        : wyniki.size() > 1 ? Status.NIEJEDNOZNACZNY : Status.WYNIK;
                if (status == Status.WYNIK) wynik = wyniki.get(0);
            } catch (Exception blad) {
                status = Status.BLAD;
            }
            Status koncowyStatus = status;
            WynikGeokodowania koncowyWynik = wynik;
            handler.post(() -> {
                if (!zamkniety && numer == numerZapytania) ustaw(koncowyStatus, koncowyWynik);
            });
        });
    }

    private void ustaw(Status status, WynikGeokodowania wynik) {
        stan.setValue(new Stan(status, uuid, klucz, wynik));
    }

    static List<String> kluczAdresu(Adres adres) {
        return adres == null ? null : Arrays.asList(GeokoderGUGiK.tekst(adres.getMiasto()),
                GeokoderGUGiK.tekst(adres.getUlica()), GeokoderGUGiK.tekst(adres.getNumerDomu()),
                GeokoderGUGiK.tekst(adres.getKodPocztowy()));
    }

    private void anuluj() {
        numerZapytania++;
        if (zadanie != null) zadanie.cancel(true);
        zadanie = null;
    }

    @Override protected void onCleared() {
        zamkniety = true;
        anuluj();
        executor.shutdownNow();
        handler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}
