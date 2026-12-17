package ua.tvbox.kino;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;

/** Головний екран: список офіційних безкоштовних джерел фільмів. */
public class MainActivity extends Activity {

    /** Назва та адреса сайту. */
    private static final String[][] SITES = {
            {"YouTube — фільми, серіали, шоу", "https://www.youtube.com/"},
            {"Instagram", "https://www.instagram.com/"},
            {"Takflix — українське кіно (є безкоштовні фільми)", "https://takflix.com/"},
            {"MEGOGO — безкоштовні фільми з рекламою", "https://megogo.net/ua"},
            {"1+1 video — серіали та шоу 1+1", "https://1plus1.video/"},
            {"СТБ — серіали та шоу", "https://stb.ua/"},
            {"ICTV — серіали та шоу", "https://ictv.ua/"},
            {"Новий канал — серіали та шоу", "https://novy.tv/"},
            {"youtv — безкоштовні канали та кіно", "https://youtv.com.ua/"},
            {"Plex — безкоштовні фільми з рекламою", "https://watch.plex.tv/"},
            {"Internet Archive — класичне кіно (суспільне надбання)",
                    "https://archive.org/details/feature_films"},
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        String[] titles = new String[SITES.length];
        for (int i = 0; i < SITES.length; i++) {
            titles[i] = SITES[i][0];
        }
        ListView list = findViewById(R.id.site_list);
        list.setAdapter(new ArrayAdapter<>(this, R.layout.item_site, titles));
        list.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(MainActivity.this, WebActivity.class);
            intent.putExtra(WebActivity.EXTRA_URL, SITES[position][1]);
            startActivity(intent);
        });
        list.requestFocus();
    }
}
