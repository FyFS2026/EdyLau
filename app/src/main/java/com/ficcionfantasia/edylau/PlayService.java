package com.ficcionfantasia.edylau;
import android.app.*;import android.content.Intent;import android.os.IBinder;
public class PlayService extends Service{
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int f,int id){
  getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("p","Reproducción",NotificationManager.IMPORTANCE_LOW));
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
  startForeground(1,new Notification.Builder(this,"p").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("EdyLau").setContentText("Toca para volver a tu música").setContentIntent(open).build());
  return START_NOT_STICKY;}
 public void onTaskRemoved(Intent i){stopSelf();}
}
