package com.example.druga_gr2;

import android.util.Log;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import java.util.Objects;
import java.util.UUID;

public class EdytujOsobaViewModel extends ViewModel {
    private final SavedStateHandle stan;
    private final MutableLiveData<Integer> zmiany = new MutableLiveData<>(0);
    private boolean zapisywanie;
    private boolean dostepna;
    private int komunikat;

    public EdytujOsobaViewModel(SavedStateHandle stan) {
        this.stan = stan;
    }

    public void przyjmij(OsobyViewModel.StanOsoby dane) {
        dostepna = dane != null && !dane.wczytywanie && dane.osoba != null
                && (!gotowe() || Objects.equals(uuid(), dane.uuid));
        if (dostepna && !gotowe()) {
            Osoba osoba = dane.osoba;
            stan.set("uuid", osoba.getmIdOsoba());
            stan.set("imie", tekst(osoba.getImie()));
            stan.set("nazwisko", tekst(osoba.getNazwisko()));
            Adres adres = osoba.getAdres();
            stan.set("adres_uuid", adres == null ? null : adres.getIdAdres());
            stan.set("ma_adres", adres != null);
            stan.set("miasto", adres == null ? "" : tekst(adres.getMiasto()));
            stan.set("kod", adres == null ? "" : tekst(adres.getKodPocztowy()));
            stan.set("ulica", adres == null ? "" : tekst(adres.getUlica()));
            stan.set("numer", adres == null ? "" : tekst(adres.getNumerDomu()));
            stan.set("gotowe", true);
        }
        powiadom();
    }

    public LiveData<Integer> getZmiany() { return zmiany; }
    public String uuid() { return stan.get("uuid"); }
    public String pole(String klucz) { return tekst(stan.get(klucz)); }
    public boolean gotowe() { return Boolean.TRUE.equals(stan.get("gotowe")); }
    public boolean ukonczono() { return Boolean.TRUE.equals(stan.get("ukonczono")); }
    public boolean zajety() { return zapisywanie; }
    public boolean moznaEdytowac() { return gotowe() && dostepna && !zapisywanie && !ukonczono(); }
    public boolean maAdres() { return Boolean.TRUE.equals(stan.get("ma_adres")); }

    public void ustawPola(String imie, String nazwisko, String miasto, String kod,
                          String ulica, String numer) {
        if (!moznaEdytowac()) return;
        stan.set("imie", imie);
        stan.set("nazwisko", nazwisko);
        stan.set("miasto", miasto);
        stan.set("kod", kod);
        stan.set("ulica", ulica);
        stan.set("numer", numer);
    }

    public void usunAdres() {
        if (!moznaEdytowac()) return;
        stan.set("ma_adres", false);
        stan.set("miasto", "");
        stan.set("kod", "");
        stan.set("ulica", "");
        stan.set("numer", "");
        powiadom();
    }

    public void zapisz(OsobyViewModel wspolny) {
        if (!moznaEdytowac()) return;
        Osoba osoba = new Osoba();
        osoba.setmIdOsoba(uuid());
        osoba.setImie(pole("imie"));
        osoba.setNazwisko(pole("nazwisko"));
        boolean wypelnionyAdres = !pole("miasto").trim().isEmpty() || !pole("kod").trim().isEmpty()
                || !pole("ulica").trim().isEmpty() || !pole("numer").trim().isEmpty();
        if (maAdres() || wypelnionyAdres) {
            String adresUuid = stan.get("adres_uuid");
            if (adresUuid == null) {
                adresUuid = UUID.randomUUID().toString();
                stan.set("adres_uuid", adresUuid);
            }
            Adres adres = new Adres(pole("miasto"), pole("ulica"), pole("numer"), pole("kod"));
            adres.setIdAdres(adresUuid);
            osoba.setAdres(adres);
        }
        zapisywanie = true;
        powiadom();
        wspolny.zapiszOsobe(osoba, new ListaOsob.Callback<Void>() {
            @Override public void onSuccess(Void wynik) {
                zapisywanie = false;
                stan.set("ukonczono", true);
                powiadom();
            }

            @Override public void onError(Exception blad) {
                Log.e("EdytujOsoba", "Nie udało się zapisać osoby", blad);
                zapisywanie = false;
                komunikat = R.string.blad_zapisu;
                powiadom();
            }
        });
    }

    public int odbierzKomunikat() {
        int wynik = komunikat;
        komunikat = 0;
        return wynik;
    }

    private static String tekst(String wartosc) { return wartosc == null ? "" : wartosc; }
    private void powiadom() { zmiany.setValue(zmiany.getValue() + 1); }
}
