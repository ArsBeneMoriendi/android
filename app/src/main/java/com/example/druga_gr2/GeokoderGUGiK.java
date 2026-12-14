package com.example.druga_gr2;

import com.esri.arcgisruntime.geometry.GeometryEngine;
import com.esri.arcgisruntime.geometry.Point;
import com.esri.arcgisruntime.geometry.SpatialReference;
import com.esri.arcgisruntime.geometry.SpatialReferences;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public class GeokoderGUGiK {
    private static final String URL_UUG = "https://services.gugik.gov.pl/uug/";

    public List<WynikGeokodowania> geokoduj(String adres) throws Exception {
        return pobierz(adres, null);
    }

    public List<WynikGeokodowania> geokoduj(Adres adres) throws Exception {
        String zapytanie = formatujAdres(adres, true);
        List<WynikGeokodowania> wyniki = pobierz(zapytanie, adres);
        String bezKodu = formatujAdres(adres, false);
        if (wyniki.isEmpty() && !bezKodu.isEmpty() && !bezKodu.equals(zapytanie)) {
            wyniki = pobierz(bezKodu, adres);
        }
        return wyniki;
    }

    private List<WynikGeokodowania> pobierz(String adres, Adres oczekiwany) throws Exception {
        sprawdzPrzerwanie();
        if (tekst(adres).isEmpty()) return new ArrayList<>();
        URL url = new URL(URL_UUG + "?request=GetAddress&address="
                + URLEncoder.encode(adres, "UTF-8"));
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                if (connection.getErrorStream() != null) connection.getErrorStream().close();
                throw new IOException("Błąd HTTP: " + status);
            }
            StringBuilder odpowiedz = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                String linia;
                while ((linia = reader.readLine()) != null) {
                    sprawdzPrzerwanie();
                    odpowiedz.append(linia);
                }
            }
            sprawdzPrzerwanie();
            return przetworzJson(odpowiedz.toString(), oczekiwany);
        } finally {
            connection.disconnect();
        }
    }

    private List<WynikGeokodowania> przetworzJson(String json, Adres oczekiwany) throws Exception {
        List<WynikGeokodowania> wyniki = new ArrayList<>();
        JSONObject root = new JSONObject(json);
        if (root.has("error") && !root.isNull("error")) throw new IOException("Błąd usługi");
        int liczba = root.getInt("returned objects");
        if (liczba < 0) throw new IOException("Nieprawidłowa liczba wyników");
        if (liczba == 0) return wyniki;
        JSONObject results = root.getJSONObject("results");
        if (results.length() != liczba) throw new IOException("Niepełna odpowiedź usługi");
        Iterator<String> klucze = results.keys();
        while (klucze.hasNext()) {
            sprawdzPrzerwanie();
            JSONObject obiekt = results.getJSONObject(klucze.next());
            double x = obiekt.getDouble("x");
            double y = obiekt.getDouble("y");
            if (!Double.isFinite(x) || !Double.isFinite(y)) {
                throw new IOException("Nieprawidłowe współrzędne");
            }
            Point punkt1992 = new Point(x, y, SpatialReference.create(2180));
            Point punkt = (Point) GeometryEngine.project(punkt1992, SpatialReferences.getWgs84());
            if (punkt == null || punkt.isEmpty() || !Double.isFinite(punkt.getX())
                    || !Double.isFinite(punkt.getY()) || Math.abs(punkt.getX()) > 180
                    || Math.abs(punkt.getY()) > 90) {
                throw new IOException("Nieprawidłowe współrzędne WGS84");
            }
            String miasto = pole(obiekt, "city");
            String ulica = pole(obiekt, "street");
            String numer = pole(obiekt, "number");
            if (oczekiwany != null && (!pasuje(oczekiwany.getMiasto(), miasto, false)
                    || !pasuje(oczekiwany.getUlica(), ulica, true)
                    || !pasuje(oczekiwany.getNumerDomu(), numer, false))) continue;
            String etykieta = polacz(", ", miasto, polacz(" ", ulica, numer));
            if (etykieta.isEmpty()) throw new IOException("Brak adresu w odpowiedzi");
            wyniki.add(new WynikGeokodowania(etykieta, punkt.getX(), punkt.getY()));
        }
        return wyniki;
    }

    public static String formatujAdres(Adres adres, boolean zKodem) {
        if (adres == null) return "";
        return polacz(", ", polacz(" ", zKodem ? adres.getKodPocztowy() : "", adres.getMiasto()),
                polacz(" ", adres.getUlica(), adres.getNumerDomu()));
    }

    public static String adresDoCallout(Adres adres) {
        if (adres == null) return "";
        return polacz("\n", polacz(" ", adres.getUlica(), adres.getNumerDomu()),
                polacz(" ", adres.getKodPocztowy(), adres.getMiasto()));
    }

    private static String pole(JSONObject obiekt, String klucz) {
        return obiekt.isNull(klucz) ? "" : tekst(obiekt.optString(klucz, ""));
    }

    private static boolean pasuje(String oczekiwany, String znaleziony, boolean ulica) {
        String wzorzec = normalizuj(oczekiwany, ulica);
        String wynik = normalizuj(znaleziony, ulica);
        return wzorzec.isEmpty() || wzorzec.equals(wynik)
                || (ulica && wynik.endsWith(" " + wzorzec));
    }

    private static String normalizuj(String wartosc, boolean ulica) {
        String wynik = Normalizer.normalize(tekst(wartosc).toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('ł', 'l')
                .replaceAll("[.,]", " ").replaceAll("\\s+", " ").trim();
        return ulica ? wynik.replaceFirst("^(ulica|ul)\\s+", "") : wynik;
    }

    static String tekst(String wartosc) {
        return wartosc == null ? "" : wartosc.trim().replaceAll("\\s+", " ");
    }

    private static String polacz(String separator, String... elementy) {
        StringBuilder wynik = new StringBuilder();
        for (String element : elementy) {
            if (tekst(element).isEmpty()) continue;
            if (wynik.length() > 0) wynik.append(separator);
            wynik.append(element.trim());
        }
        return wynik.toString();
    }

    private static void sprawdzPrzerwanie() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Anulowano");
    }
}
