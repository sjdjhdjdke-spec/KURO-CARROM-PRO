package com.kuro.carrompro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PointF;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.nio.ByteBuffer;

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
    private HandlerThread visionThread;
    private Handler visionHandler;
    private long lastFrameAt;
    private BoardVision detector;

    @Override public void onCreate(){
        super.onCreate();
        createChannel();
        detector=new BoardVision();
        visionThread=new HandlerThread("kuro-vision");
        visionThread.start();
        visionHandler=new Handler(visionThread.getLooper());
    }

    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        int result=intent.getIntExtra(EXTRA_RESULT_CODE,0);
        Intent data=intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if(data==null){stopSelf();return START_NOT_STICKY;}
        startForegroundCompat();
        try{
            MediaProjectionManager manager=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection=manager.getMediaProjection(result,data);
            if(projection==null){stopSelf();return START_NOT_STICKY;}
            int width=getResources().getDisplayMetrics().widthPixels;
            int height=getResources().getDisplayMetrics().heightPixels;
            int density=getResources().getDisplayMetrics().densityDpi;
            reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3);
            reader.setOnImageAvailableListener(this::onFrameAvailable,visionHandler);
            display=projection.createVirtualDisplay("KURO-screen-capture",width,height,density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,visionHandler);
            showOverlay();
        }catch(Exception e){stopSelf();}
        return START_NOT_STICKY;
    }

    private void onFrameAvailable(ImageReader source){
        Image image=null;
        try{
            image=source.acquireLatestImage();
            if(image==null)return;
            long now=SystemClock.elapsedRealtime();
            if(now-lastFrameAt<110)return; // cap processing to about 9 fps on entry-level phones
            lastFrameAt=now;
            Bitmap frame=imageToBitmap(image);
            if(frame==null)return;
            BoardVision.Result result=detector.detect(frame);
            frame.recycle();
            if(aimView!=null)aimView.post(()->aimView.setDetection(result));
        }catch(IllegalStateException ignored){
            // Frames can be dropped when Android replaces the latest buffer.
        }finally{
            if(image!=null)image.close();
        }
    }

    private Bitmap imageToBitmap(Image image){
        Image.Plane[] planes=image.getPlanes();
        if(planes==null||planes.length==0)return null;
        Image.Plane plane=planes[0];
        ByteBuffer buffer=plane.getBuffer();
        int width=image.getWidth(),height=image.getHeight();
        int pixelStride=plane.getPixelStride(),rowStride=plane.getRowStride();
        int rowPadding=rowStride-pixelStride*width;
        Bitmap padded=Bitmap.createBitmap(width+Math.max(0,rowPadding/pixelStride),height,Bitmap.Config.ARGB_8888);
        buffer.rewind();
        padded.copyPixelsFromBuffer(buffer);
        Bitmap cropped=Bitmap.createBitmap(padded,0,0,width,height);
        padded.recycle();
        return cropped;
    }

    private void showOverlay(){
        if(!Settings.canDrawOverlays(this))return;
        windowManager=(WindowManager)getSystemService(WINDOW_SERVICE);
        aimView=new AimView();
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.START;
        windowManager.addView(aimView,params);
    }

    private class AimView extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private PointF striker,aimTip;
        private boolean aiming;
        AimView(){super(AimOverlayService.this);setLayerType(View.LAYER_TYPE_HARDWARE,null);}
        void setDetection(BoardVision.Result result){
            if(result==null||!result.boardFound||!result.aiming||result.striker==null||result.aimTip==null){
                aiming=false;striker=null;aimTip=null;
            }else{
                aiming=true;striker=result.striker;aimTip=result.aimTip;
            }
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(!aiming||striker==null||aimTip==null)return;
            // Capture and overlay use display coordinates; no game input is sent.
            paint.setColor(lineColor);paint.setStrokeWidth(5f);paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setShadowLayer(7,0,0,lineColor);
            canvas.drawLine(striker.x,striker.y,aimTip.x,aimTip.y,paint);
            paint.clearShadowLayer();paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(striker.x,striker.y,7f,paint);
        }
    }

    private void startForegroundCompat(){
        Notification notification=buildNotification();
        if(Build.VERSION.SDK_INT>=29)
            startForeground(77,notification,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        else startForeground(77,notification);
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel channel=new NotificationChannel("kuro_capture","KURO screen capture",NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }
    private Notification buildNotification(){
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"kuro_capture"):new Notification.Builder(this);
        return b.setContentTitle("KURO Aim Guide").setContentText("Screen analysis is active. Tap Stop in KURO to end.")
                .setSmallIcon(android.R.drawable.ic_menu_compass).setOngoing(true).build();
    }
    @Override public void onDestroy(){
        if(reader!=null){reader.setOnImageAvailableListener(null,null);reader.close();}
        if(display!=null)display.release();
        if(projection!=null)projection.stop();
        if(windowManager!=null&&aimView!=null){try{windowManager.removeView(aimView);}catch(Exception ignored){}}
        if(visionThread!=null){visionThread.quitSafely();visionThread=null;}
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}