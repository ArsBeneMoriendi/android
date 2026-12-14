package com.example.druga_gr2;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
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
import com.esri.arcgisruntime.concurrent.ListenableFuture;
import com.esri.arcgisruntime.geometry.Point;
import com.esri.arcgisruntime.geometry.SpatialReferences;
import com.esri.arcgisruntime.layers.ArcGISTiledLayer;
import com.esri.arcgisruntime.loadable.LoadStatus;
import com.esri.arcgisruntime.mapping.ArcGISMap;
import com.esri.arcgisruntime.mapping.Basemap;
import com.esri.arcgisruntime.mapping.Viewpoint;
import com.esri.arcgisruntime.mapping.view.Callout;
import com.esri.arcgisruntime.mapping.view.DefaultMapViewOnTouchListener;
import com.esri.arcgisruntime.mapping.view.Graphic;
import com.esri.arcgisruntime.mapping.view.GraphicsOverlay;
import com.esri.arcgisruntime.mapping.view.IdentifyGraphicsOverlayResult;
import com.esri.arcgisruntime.mapping.view.LayerViewStateChangedListener;
import com.esri.arcgisruntime.mapping.view.LayerViewStatus;
import com.esri.arcgisruntime.mapping.view.MapView;
import com.esri.arcgisruntime.symbology.SimpleMarkerSymbol;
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
    private MapaOsobyViewModel modelMapy;
    private MapView mapView;
    private ArcGISMap mapa;
    private ArcGISTiledLayer warstwa;
    private GraphicsOverlay graphicsOverlay;
    private Graphic znacznikAdresu;
    private WynikGeokodowania wynikNaMapie;
    private TextView stanMapy;
    private ProgressBar postepMapy;
    private Button ponowMape;
    private Runnable poZaladowaniuMapy;
    private LayerViewStateChangedListener stanWarstwyListener;
    private ListenableFuture<IdentifyGraphicsOverlayResult> identyfikacja;
    private final Handler handlerMapy = new Handler(Looper.getMainLooper());
    private boolean bladWyswietlaniaMapy;

    public SzczegolyOsobyFragment() { super(R.layout.fragment_szczegoly_osoby); }

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        model = new ViewModelProvider(requireActivity()).get(OsobyViewModel.class);
        modelMapy = new ViewModelProvider(this).get(MapaOsobyViewModel.class);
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
        inicjalizujMape(view);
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
        modelMapy.getStan().observe(getViewLifecycleOwner(), ignored -> wyswietlMape());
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
        modelMapy.przyjmij(stan);
        wyswietlMape();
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

    private void inicjalizujMape(View view) {
        mapView = view.findViewById(R.id.mapView);
        stanMapy = view.findViewById(R.id.txtStanMapy);
        postepMapy = view.findViewById(R.id.postepMapy);
        ponowMape = view.findViewById(R.id.btnPonowMape);
        graphicsOverlay = new GraphicsOverlay();
        mapView.getGraphicsOverlays().add(graphicsOverlay);
        zaladujMapeBazowa();
        ponowMape.setOnClickListener(v -> {
            if (bladMapy()) zaladujMapeBazowa();
            modelMapy.ponow();
        });
        mapView.setOnTouchListener(new DefaultMapViewOnTouchListener(requireContext(), mapView) {
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                boolean obsluzono = super.onTouch(v, event);
                if ((event.getActionMasked() == MotionEvent.ACTION_UP
                        || event.getActionMasked() == MotionEvent.ACTION_CANCEL) && v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                }
                return obsluzono;
            }

            @Override public boolean onSingleTapConfirmed(MotionEvent event) {
                pokazCallout(event);
                return true;
            }
        });
    }

    private void zaladujMapeBazowa() {
        MapView widok = mapView;
        Viewpoint poprzedni = widok.getCurrentViewpoint(Viewpoint.Type.CENTER_AND_SCALE);
        odlaczListeneryMapy();
        bladWyswietlaniaMapy = false;
        ArcGISTiledLayer nowaWarstwa = new ArcGISTiledLayer(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer");
        warstwa = nowaWarstwa;
        mapa = new ArcGISMap(new Basemap(nowaWarstwa));
        poZaladowaniuMapy = () -> handlerMapy.post(() -> {
            if (mapView == widok && warstwa == nowaWarstwa) wyswietlMape();
        });
        nowaWarstwa.addDoneLoadingListener(poZaladowaniuMapy);
        stanWarstwyListener = event -> {
            if (event.getLayer() != nowaWarstwa) return;
            boolean blad = event.getLayerViewStatus().contains(LayerViewStatus.ERROR);
            handlerMapy.post(() -> {
                if (mapView != widok || warstwa != nowaWarstwa) return;
                bladWyswietlaniaMapy = blad;
                wyswietlMape();
            });
        };
        widok.addLayerViewStateChangedListener(stanWarstwyListener);
        widok.setMap(mapa);
        if (poprzedni != null) widok.setViewpoint(poprzedni);
        wyswietlMape();
    }

    private boolean bladMapy() {
        return bladWyswietlaniaMapy || (warstwa != null
                && warstwa.getLoadStatus() == LoadStatus.FAILED_TO_LOAD);
    }

    private void wyswietlMape() {
        if (mapView == null || stanMapy == null) return;
        MapaOsobyViewModel.Stan stan = modelMapy.getStan().getValue();
        OsobyViewModel.StanOsoby osoba = model.getStanOsoby().getValue();
        boolean aktualny = stan != null && osoba != null && !osoba.wczytywanie
                && osoba.osoba != null && Objects.equals(stan.uuid, osoba.uuid)
                && Objects.equals(stan.adres, MapaOsobyViewModel.kluczAdresu(osoba.osoba.getAdres()));
        if (!aktualny) {
            usunZnacznik();
            mapView.setVisibility(View.GONE);
            postepMapy.setVisibility(View.GONE);
            ponowMape.setVisibility(View.GONE);
            stanMapy.setVisibility(View.GONE);
            return;
        }
        boolean wynik = stan.status == MapaOsobyViewModel.Status.WYNIK;
        boolean maAdres = stan.status != MapaOsobyViewModel.Status.BRAK_ADRESU;
        if (!wynik) {
            usunZnacznik();
        } else if (wynikNaMapie != stan.wynik) {
            usunZnacznik();
            wynikNaMapie = stan.wynik;
            Point punkt = new Point(stan.wynik.getLongitude(), stan.wynik.getLatitude(),
                    SpatialReferences.getWgs84());
            SimpleMarkerSymbol symbol = new SimpleMarkerSymbol(SimpleMarkerSymbol.Style.CIRCLE,
                    Color.rgb(195, 40, 40), 16);
            znacznikAdresu = new Graphic(punkt, symbol);
            graphicsOverlay.getGraphics().add(znacznikAdresu);
            mapView.setViewpoint(new Viewpoint(punkt, 6000));
        }
        mapView.setVisibility(wynik ? View.VISIBLE : View.GONE);
        if (wynik && mapView.getCallout().isShowing()) aktualizujCallout();
        int komunikat;
        switch (stan.status) {
            case WYSZUKIWANIE: komunikat = R.string.wyszukiwanie_lokalizacji; break;
            case NIEZNALEZIONY: komunikat = R.string.lokalizacja_nieznaleziona; break;
            case NIEJEDNOZNACZNY: komunikat = R.string.lokalizacja_niejednoznaczna; break;
            case BLAD: komunikat = R.string.blad_geokodowania; break;
            case BRAK_ADRESU: komunikat = R.string.brak_przypisanego_adresu; break;
            default: komunikat = 0;
        }
        boolean blad = maAdres && bladMapy();
        boolean ladowanieMapy = wynik && !blad && warstwa != null
                && warstwa.getLoadStatus() != LoadStatus.LOADED;
        String tekst = komunikat == 0 ? "" : getString(komunikat);
        if (blad) tekst = tekst.isEmpty() ? getString(R.string.blad_mapy)
                : getString(R.string.stany_mapy, tekst, getString(R.string.blad_mapy));
        else if (ladowanieMapy) tekst = getString(R.string.wczytywanie_mapy);
        stanMapy.setText(tekst);
        stanMapy.setVisibility(tekst.isEmpty() ? View.GONE : View.VISIBLE);
        postepMapy.setVisibility(stan.status == MapaOsobyViewModel.Status.WYSZUKIWANIE
                || ladowanieMapy ? View.VISIBLE : View.GONE);
        ponowMape.setVisibility(stan.status == MapaOsobyViewModel.Status.BLAD || blad
                ? View.VISIBLE : View.GONE);
    }

    private void pokazCallout(MotionEvent event) {
        anulujIdentyfikacje();
        if (mapView == null) return;
        mapView.getCallout().dismiss();
        if (znacznikAdresu == null) return;
        MapView widok = mapView;
        Graphic znacznik = znacznikAdresu;
        android.graphics.Point ekran = new android.graphics.Point(Math.round(event.getX()),
                Math.round(event.getY()));
        ListenableFuture<IdentifyGraphicsOverlayResult> zadanie = widok.identifyGraphicsOverlayAsync(
                graphicsOverlay, ekran, 10, false, 1);
        identyfikacja = zadanie;
        zadanie.addDoneListener(() -> handlerMapy.post(() -> {
            if (mapView != widok || identyfikacja != zadanie || znacznikAdresu != znacznik
                    || zadanie.isCancelled()) return;
            identyfikacja = null;
            try {
                if (zadanie.get().getGraphics().contains(znacznik)) {
                    aktualizujCallout();
                    widok.getCallout().show();
                }
            } catch (Exception blad) {
                widok.getCallout().dismiss();
            }
        }));
    }

    private void aktualizujCallout() {
        OsobyViewModel.StanOsoby stan = model.getStanOsoby().getValue();
        if (mapView == null || znacznikAdresu == null || stan == null || stan.osoba == null) return;
        Osoba osoba = stan.osoba;
        TextView tresc = new TextView(requireContext());
        tresc.setTextColor(Color.BLACK);
        tresc.setTextSize(15);
        int odstep = Math.round(8 * getResources().getDisplayMetrics().density);
        tresc.setPadding(odstep, odstep, odstep, odstep);
        tresc.setMaxWidth(Math.round(260 * getResources().getDisplayMetrics().density));
        tresc.setText(getString(R.string.tresc_callout,
                getString(R.string.imie_nazwisko, GeokoderGUGiK.tekst(osoba.getImie()),
                        GeokoderGUGiK.tekst(osoba.getNazwisko())).trim(),
                GeokoderGUGiK.adresDoCallout(osoba.getAdres())));
        Callout callout = mapView.getCallout();
        callout.setLocation((Point) znacznikAdresu.getGeometry());
        callout.setContent(tresc);
    }

    private void anulujIdentyfikacje() {
        ListenableFuture<IdentifyGraphicsOverlayResult> poprzednia = identyfikacja;
        identyfikacja = null;
        if (poprzednia != null) poprzednia.cancel(true);
    }

    private void usunZnacznik() {
        anulujIdentyfikacje();
        if (mapView != null) mapView.getCallout().dismiss();
        if (graphicsOverlay != null) graphicsOverlay.getGraphics().clear();
        znacznikAdresu = null;
        wynikNaMapie = null;
    }

    private void odlaczListeneryMapy() {
        if (warstwa != null && poZaladowaniuMapy != null) {
            warstwa.removeDoneLoadingListener(poZaladowaniuMapy);
        }
        if (mapView != null && stanWarstwyListener != null) {
            mapView.removeLayerViewStateChangedListener(stanWarstwyListener);
        }
        poZaladowaniuMapy = null;
        stanWarstwyListener = null;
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
        if (mapView != null) mapView.resume();
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) {
            bar.setTitle(R.string.szczegoly_osoby);
            bar.setDisplayHomeAsUpEnabled(true);
        }
        obsluzWynik();
    }

    @Override public void onPause() {
        if (mapView != null) mapView.pause();
        super.onPause();
    }

    @Override public void onDestroyView() {
        usunZnacznik();
        odlaczListeneryMapy();
        handlerMapy.removeCallbacksAndMessages(null);
        if (mapView != null) {
            mapView.setOnTouchListener(new DefaultMapViewOnTouchListener(mapView.getContext(), mapView));
            mapView.getGraphicsOverlays().clear();
            mapView.dispose();
        }
        mapView = null;
        mapa = null;
        warstwa = null;
        graphicsOverlay = null;
        stanMapy = null;
        postepMapy = null;
        ponowMape = null;
        super.onDestroyView();
        zawartosc = polaAdresu = null;
        status = brakAdresu = imie = nazwisko = miasto = kod = ulica = numer = null;
        edytuj = usun = null;
    }
}
