package br.nevoa.pedal;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.*;
import android.os.*;

public class GpsService extends Service implements LocationListener {
  static boolean ligado;

  @Override public void onCreate() {
    super.onCreate();
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      getSystemService(NotificationManager.class).createNotificationChannel(
          new NotificationChannel("gps", "Pedal", NotificationManager.IMPORTANCE_LOW));
      b = new Notification.Builder(this, "gps");
    } else b = new Notification.Builder(this);
    Notification n = b.setSmallIcon(android.R.drawable.ic_menu_mylocation)
        .setContentTitle("Pedal em andamento")
        .setContentIntent(PendingIntent.getActivity(this, 0,
            new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
        .build();
    if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
    else startForeground(1, n);
    Trilha.emendar = false;
    Pedal.comecar();
    try {
      getSystemService(LocationManager.class)
          .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
      ligado = true;
    } catch (SecurityException | IllegalArgumentException e) { stopSelf(); }
  }
  @Override public int onStartCommand(Intent i, int f, int id) { return START_NOT_STICKY; }
  @Override public void onLocationChanged(Location l) {
    if (l.hasAccuracy() && l.getAccuracy() > 35) return;
    Pedal.ponto(l);
    Trilha.andar(this, l.getLatitude(), l.getLongitude());
  }
  @Override public void onStatusChanged(String p, int s, Bundle e) {}
  @Override public void onProviderEnabled(String p) {}
  @Override public void onProviderDisabled(String p) {}
  @Override public void onDestroy() {
    getSystemService(LocationManager.class).removeUpdates(this);
    Pedal.salvar(this);
    ligado = false;
  }
  @Override public IBinder onBind(Intent i) { return null; }
}
