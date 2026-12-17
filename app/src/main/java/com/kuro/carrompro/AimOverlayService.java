package com.kuro.carrompro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class AimOverlayService extends Service {
    public static final String EXTRA_RESULT_CODE="projection_result_code";
    public static final String EXTRA_RESULT_DATA="projection_result_data";
    private static volatile int lineColor=Color.CYAN;
    public static void setLineColor(int color){lineColor=color;}
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private WindowManager windowManager;
    private AimView aimView;

    @Override public void onCreate(){super.onCreate();createChannel();}

    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        int result=intent.getIntExtra(EXTRA_RESULT_CODE,0);
        Intent data=intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if(data==null){stopSelf();return START_NOT_STICKY;}
        Notification notification=buildNotification();
        if(Build.VERSION.SDK_INT>=29)startForeground(77,notification,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        else startForeground(77,notification);
        try{
            MediaProjectionManager manager=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection=manager.getMediaProjection(result,data);
            int width=getResources().getDisplayMetrics().widthPixels;
            int height=getResources().getDisplayMetrics().heightPixels;
            int density=getResources().getDisplayMetrics().densityDpi;
            reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2);
            display=projection.createVirtualDisplay("KURO-screen-capture",width,height,density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,null);
            showOverlay();
        }catch(Exception e){stopSelf();}
        return START_NOT_STICKY;
    }

    private void showOverlay(){
        if(!Settings.canDrawOverlays(this))return;
        windowManager=(WindowManager)getSystemService(WINDOW_SERVICE);
        aimView=new AimView();
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.START;
        windowManager.addView(aimView,params);
    }

    private class AimView extends View{
        private final Paint paint=new Paint(3);
        private float angle=-90f;
        private float downX,downY;
        AimView(){super(AimOverlayService.this);setLayerType(View.LAYER_TYPE_HARDWARE,null);}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            // Deliberately a manual prototype guide, not game-state detection.
            float cx=getWidth()/2f,cy=getHeight()*0.78f;
            float length=Math.min(getWidth(),getHeight())*.42f;
            double rad=Math.toRadians(angle);
            paint.setColor(lineColor);paint.setStrokeWidth(5f);paint.setStyle(Paint.Style.STROKE);
            paint.setShadowLayer(8,0,0,lineColor);
            canvas.drawLine(cx,cy,cx+(float)Math.cos(rad)*length,cy+(float)Math.sin(rad)*length,paint);
            paint.clearShadowLayer();paint.setStyle(Paint.Style.FILL);canvas.drawCircle(cx,cy,9,paint);
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            float cx=getWidth()/2f,cy=getHeight()*.78f;
            if(event.getAction()==MotionEvent.ACTION_DOWN){downX=event.getX();downY=event.getY();return true;}
            if(event.getAction()==MotionEvent.ACTION_MOVE){
                angle=(float)Math.toDegrees(Math.atan2(event.getY()-cy,event.getX()-cx));invalidate();return true;
            }
            return true;
        }
    }

    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel channel=new NotificationChannel("kuro_capture","KURO screen capture",NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }
    private Notification buildNotification(){
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"kuro_capture"):new Notification.Builder(this);
        return b.setContentTitle("KURO Aim Guide").setContentText("Screen capture is active. Tap Stop in KURO to end.")
                .setSmallIcon(android.R.drawable.ic_menu_compass).setOngoing(true).build();
    }
    @Override public void onDestroy(){
        if(windowManager!=null&&aimView!=null){try{windowManager.removeView(aimView);}catch(Exception ignored){}}
        if(display!=null)display.release();
        if(reader!=null)reader.close();
        if(projection!=null)projection.stop();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}