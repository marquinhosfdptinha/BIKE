package br.nevoa.pedal;

import android.content.Context;
import android.location.Location;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.*;
import java.security.KeyStore;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Pedal {
  static double vel, velMax, dist, altMax = Double.NaN;
  static float rumo;
  static long inicio;
  private static Location ant;

  static void comecar() {
    vel = velMax = dist = 0; altMax = Double.NaN; ant = null;
    inicio = System.currentTimeMillis();
  }

  static void ponto(Location l) {
    vel = l.hasSpeed() && l.getSpeed() > 0.8f ? l.getSpeed() * 3.6 : 0;
    boolean bom = l.getAccuracy() <= 20;
    if (bom && vel < 120) velMax = Math.max(velMax, vel);
    if (bom && l.hasAltitude() && !(l.getAltitude() <= altMax)) altMax = l.getAltitude();
    if (ant != null && vel > 0) dist += ant.distanceTo(l);
    if (vel > 0 && l.hasBearing()) rumo = l.getBearing();
    ant = l;
  }

  static String resumo() {
    long s = (System.currentTimeMillis() - inicio) / 1000;
    return String.format(new Locale("pt", "BR"),
        "%.2f km, tempo %d:%02d h\nmáx %.1f km/h, média %.1f km/h\naltitude máx %s",
        dist / 1000, s / 3600, s / 60 % 60, velMax, s > 0 ? dist / s * 3.6 : 0,
        Double.isNaN(altMax) ? "sem sinal" : Math.round(altMax) + " m");
  }

  private static SecretKey chave() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    if (!ks.containsAlias("pedal")) {
      KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
      g.init(new KeyGenParameterSpec.Builder("pedal",
              KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
          .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
      g.generateKey();
    }
    return (SecretKey) ks.getKey("pedal", null);
  }

  static void salvar(Context c) {
    if (inicio == 0) return;
    try {
      String texto = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(inicio))
          + "\n" + resumo();
      Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
      ci.init(Cipher.ENCRYPT_MODE, chave());
      String linha = Base64.encodeToString(ci.getIV(), Base64.NO_WRAP) + ":"
          + Base64.encodeToString(ci.doFinal(texto.getBytes("UTF-8")), Base64.NO_WRAP) + "\n";
      try (FileOutputStream f = c.openFileOutput("pedaladas.txt", Context.MODE_APPEND)) {
        f.write(linha.getBytes("UTF-8"));
      }
    } catch (Exception e) { android.util.Log.e("Pedal", "salvar", e); }
    inicio = 0;
  }

  static String historico(Context c) {
    StringBuilder t = new StringBuilder();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(c.openFileInput("pedaladas.txt")))) {
      String s;
      while ((s = r.readLine()) != null) {
        try {
          String[] p = s.split(":");
          Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
          ci.init(Cipher.DECRYPT_MODE, chave(), new GCMParameterSpec(128, Base64.decode(p[0], 0)));
          t.insert(0, new String(ci.doFinal(Base64.decode(p[1], 0)), "UTF-8") + "\n\n");
        } catch (Exception e) { t.insert(0, "Registro alterado ou ilegível\n\n"); }
      }
    } catch (IOException e) { return "Nenhuma pedalada salva ainda."; }
    return t.toString();
  }
}
