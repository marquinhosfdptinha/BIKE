package br.nevoa.pedal;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.view.Gravity;
import android.widget.*;
import java.util.*;
import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.*;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.*;
import org.maplibre.android.style.layers.*;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Point;
import org.maplibre.geojson.Polygon;
import android.app.AlertDialog;
import android.view.WindowManager;

public class MainActivity extends Activity {
  private MapView mapa;
  private MapLibreMap map;
  private GeoJsonSource nevoa, eu;
  private Button botao;
  private boolean centrado;
  private TextView painel;
  private int desenhada = -1;

  @Override protected void onCreate(Bundle s) {
    super.onCreate(s);
    MapLibre.getInstance(this);
    Trilha.carregar(this);
    mapa = new MapView(this);
    mapa.onCreate(s);
    botao = new Button(this);
    botao.setOnClickListener(v -> alternar());
    FrameLayout raiz = new FrameLayout(this);
    raiz.setFitsSystemWindows(true);
    raiz.addView(mapa);
    painel = new TextView(this);
    painel.setTextSize(18); painel.setTextColor(Color.WHITE);
    painel.setGravity(Gravity.CENTER); painel.setPadding(24, 16, 24, 0);
    Button hist = new Button(this);
    hist.setText("Histórico");
    hist.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Pedaladas")
        .setMessage(Pedal.historico(this)).setPositiveButton("Fechar", null).show());
    CheckBox tela = new CheckBox(this);
    tela.setText("Tela ligada"); tela.setTextColor(Color.WHITE);
    tela.setOnCheckedChangeListener((v, on) -> {
      if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    });
    LinearLayout linha = new LinearLayout(this);
    linha.setGravity(Gravity.CENTER);
    linha.addView(botao); linha.addView(hist); linha.addView(tela);
    LinearLayout caixa = new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setBackgroundColor(0xDD17271F);
    caixa.addView(painel); caixa.addView(linha);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    lp.bottomMargin = (int) (40 * getResources().getDisplayMetrics().density);
    raiz.addView(caixa, lp);
    setContentView(raiz);
    mapa.getMapAsync(m -> {
      map = m;
      mapa.setMaximumFps(30);
      m.getUiSettings().setCompassFadeFacingNorth(false);
      m.setStyle("https://tiles.openfreemap.org/styles/liberty", this::montar);
    });
  }

  private void montar(Style s) {
    for (Layer l : s.getLayers()) if (l instanceof FillExtrusionLayer) s.removeLayer(l);
    s.addImage("nuvem", nuvem());
    nevoa = new GeoJsonSource("nevoa");
    eu = new GeoJsonSource("eu");
    s.addSource(nevoa);
    s.addSource(eu);
    s.addLayer(new FillLayer("nevoa", "nevoa").withProperties(
        PropertyFactory.fillPattern("nuvem"), PropertyFactory.fillOpacity(0.93f)));
    s.addLayer(new CircleLayer("eu", "eu").withProperties(
        PropertyFactory.circleRadius(8f), PropertyFactory.circleColor("#d6336c"),
        PropertyFactory.circleStrokeColor("#ffffff"), PropertyFactory.circleStrokeWidth(3f)));
    atualizar();
  }

  private void atualizar() {
    rotular();
    if (nevoa == null) return;
    if (desenhada != Trilha.versao) nevoar();
    posicionar();
  }

  private void nevoar() {
    desenhada = Trilha.versao;
    List<List<Point>> aneis = new ArrayList<>();
    aneis.add(Arrays.asList(p(-180, -85), p(180, -85), p(180, 85), p(-180, 85), p(-180, -85)));
    for (Map.Entry<Integer, TreeSet<Integer>> e : Trilha.linhas.entrySet()) {
      int y = e.getKey(), ini = 0, fim = 0;
      boolean aberto = false;
      for (int x : e.getValue()) {
        if (aberto && x != fim + 1) { aneis.add(buraco(ini, fim, y)); aberto = false; }
        if (!aberto) { ini = x; aberto = true; }
        fim = x;
      }
      if (aberto) aneis.add(buraco(ini, fim, y));
    }
    nevoa.setGeoJson(Polygon.fromLngLats(aneis));
  }

  private void posicionar() {
    if (!Trilha.temPos) return;
    eu.setGeoJson(p(Trilha.lon, Trilha.lat));
    map.moveCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder()
        .target(new LatLng(Trilha.lat, Trilha.lon))
        .zoom(centrado ? map.getCameraPosition().zoom : 16).tilt(30).bearing(Pedal.rumo).build()));
    centrado = true;
  }

  private static Point p(double x, double y) { return Point.fromLngLat(x, y); }

  // frestas de ~5 cm evitam que os buracos se toquem
  private static List<Point> buraco(int ini, int fim, int y) {
    double x0 = ini * Trilha.CEL, x1 = (fim + 1) * Trilha.CEL;
    double y0 = y * Trilha.CEL + 5e-7, y1 = (y + 1) * Trilha.CEL - 5e-7;
    return Arrays.asList(p(x0, y0), p(x0, y1), p(x1, y1), p(x1, y0), p(x0, y0));
  }

  private static Bitmap nuvem() {
    Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    c.drawColor(0xFFAAB6C2);
    Random r = new Random(7);
    Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);
    for (int i = 0; i < 60; i++) {
      int x = r.nextInt(256), y = r.nextInt(256), raio = 20 + r.nextInt(50);
      int cor = r.nextBoolean() ? 0x88FFFFFF : 0x55708090;
      for (int dx = -256; dx <= 256; dx += 256)
        for (int dy = -256; dy <= 256; dy += 256) {
          tinta.setShader(new RadialGradient(x + dx, y + dy, raio, cor, cor & 0x00FFFFFF, Shader.TileMode.CLAMP));
          c.drawCircle(x + dx, y + dy, raio, tinta);
        }
    }
    return b;
  }

  private void alternar() {
    Intent i = new Intent(this, GpsService.class);
    if (GpsService.ligado) {
      stopService(i);
      GpsService.ligado = false;
    } else if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION, "android.permission.POST_NOTIFICATIONS"}, 1);
      return;
    } else {
      Pedal.comecar();
      if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
      GpsService.ligado = true;
    }
    rotular();
  }

  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) alternar();
  }

  private void rotular() {
    botao.setText(GpsService.ligado ? "Parar" : "Iniciar");
    painel.setText(GpsService.ligado
        ? String.format(Locale.US, "%.0f km/h\n%s", Pedal.vel, Pedal.resumo())
        : "Toque em Iniciar pra pedalar");
  }

  @Override protected void onStart() {
    super.onStart();
    mapa.onStart();
    Trilha.aoMudar = this::atualizar;
    atualizar();
    rotular();
  }
  @Override protected void onResume() { super.onResume(); mapa.onResume(); }
  @Override protected void onPause() { mapa.onPause(); super.onPause(); }
  @Override protected void onStop() { Trilha.aoMudar = null; mapa.onStop(); super.onStop(); }
  @Override protected void onSaveInstanceState(Bundle s) { super.onSaveInstanceState(s); mapa.onSaveInstanceState(s); }
  @Override public void onLowMemory() { super.onLowMemory(); mapa.onLowMemory(); }
  @Override protected void onDestroy() { mapa.onDestroy(); super.onDestroy(); }
}
