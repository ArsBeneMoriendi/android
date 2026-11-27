package com.example.druga_gr2;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.appbar.MaterialToolbar;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        getSupportActionBar().setTitle(R.string.lista_osob);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if(savedInstanceState == null){
            getSupportFragmentManager()
                    .beginTransaction()
                    .setReorderingAllowed(true)
                    .replace(R.id.fragmentContainer, RecyclerOsobyFragment.class, null)
                    .commit();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        androidx.fragment.app.Fragment aktualny = getSupportFragmentManager()
                .findFragmentById(R.id.fragmentContainer);
        if (aktualny instanceof EdytujOsobaFragment
                && ((EdytujOsobaFragment) aktualny).zajety()) return true;
        if (aktualny instanceof SzczegolyOsobyFragment
                && ((SzczegolyOsobyFragment) aktualny).zajety()) return true;
        if(getSupportFragmentManager().getBackStackEntryCount() >0){
            getSupportFragmentManager().popBackStack();
            return true;
        }
        return super.onSupportNavigateUp();
    }
}
