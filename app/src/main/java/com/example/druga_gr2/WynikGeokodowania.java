package com.example.druga_gr2;

public class WynikGeokodowania {

    private final String adres;
    private final double longitude;
    private final double latitude;

    public WynikGeokodowania(
            String adres,
            double longitude,
            double latitude) {

        this.adres = adres;
        this.longitude = longitude;
        this.latitude = latitude;
    }

    public String getAdres() {
        return adres;
    }

    public double getLongitude() {
        return longitude;
    }

    public double getLatitude() {
        return latitude;
    }
}
