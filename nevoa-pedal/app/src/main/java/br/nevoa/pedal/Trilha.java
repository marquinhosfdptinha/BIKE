package br.nevoa.pedal;

import android.content.Context;
import java.io.*;
import java.util.*;

final class Trilha {
  static final double CEL = 0.00025; // ~25 m
  static final TreeMap<Integer, TreeSet<Integer>> linhas = new TreeMap<>();
  static Runnable aoMudar;
  static double lat, lon;
  static boolean temPos, emendar;
  static int versao;
  private static boolean lido;
  private static double ax, ay;

  static void carregar(Context c) {
    if (lido) return;
    lido = true;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(c.openFileInput("trilha")))) {
      String s;
      while ((s = r.readLine()) != null) {
        String[] p = s.split(" ");
        if (p.length != 2) continue;
        int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]);
        marcar(x, y);
        lon = x * CEL; lat = y * CEL; temPos = true;
      }
    } catch (IOException | NumberFormatException e) { android.util.Log.w("Trilha", e); }
  }

  private static boolean marcar(int x, int y) {
    return linhas.computeIfAbsent(y, k -> new TreeSet<>()).add(x);
  }

  static void andar(Context c, double la, double lo) {
    carregar(c);
    double x = lo / CEL, y = la / CEL, d = Math.hypot(x - ax, y - ay);
    boolean perto = emendar && d < 12;
    int n = perto ? (int) d + 1 : 1;
    StringBuilder novas = new StringBuilder();
    for (int k = 1; k <= n; k++) {
      int cx = (int) Math.floor(perto ? ax + (x - ax) * k / n : x);
      int cy = (int) Math.floor(perto ? ay + (y - ay) * k / n : y);
      for (int i = -2; i <= 2; i++)
        for (int j = -2; j <= 2; j++)
          if (i * i + j * j <= 4 && marcar(cx + i, cy + j))
            novas.append(cx + i).append(' ').append(cy + j).append('\n');
    }
    ax = x; ay = y; lat = la; lon = lo; temPos = true; emendar = true;
    if (novas.length() > 0) versao++;
    if (novas.length() > 0)
      try (FileOutputStream f = c.openFileOutput("trilha", Context.MODE_APPEND)) {
        f.write(novas.toString().getBytes());
      } catch (IOException e) { android.util.Log.w("Trilha", e); }
    if (aoMudar != null) aoMudar.run();
  }
}
