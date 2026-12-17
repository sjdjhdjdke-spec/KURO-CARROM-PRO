package com.kuro.carrompro;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE = 41;
    private int selectedColor = Color.CYAN;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(12,12,20));
        getWindow().setNavigationBarColor(Color.rgb(12,12,20));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(20));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(10,13,27), Color.rgb(38,12,25)}));

        TextView title = new TextView(this);
        title.setText("KURO"); title.setTextColor(Color.WHITE); title.setTextSize(34);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD); title.setGravity(Gravity.CENTER);
        root.addView(title, matchWrap());
        TextView subtitle = new TextView(this);
        subtitle.setText("CARROM PRO"); subtitle.setTextColor(Color.rgb(255,65,80));
        subtitle.setTextSize(15); subtitle.setLetterSpacing(.22f); subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle, matchWrap());

        BoardPreview board = new BoardPreview();
        LinearLayout.LayoutParams bp=fullWidth(); bp.height=dp(235); bp.topMargin=dp(16); bp.bottomMargin=dp(14);
        root.addView(board,bp);

        Button launch=button("▶  OPEN CARROM POOL");
        root.addView(launch,fullWidth()); launch.setOnClickListener(v->openCarrom());

        TextView heading=new TextView(this); heading.setText("FLOATING AIM GUIDE");
        heading.setTextColor(Color.WHITE); heading.setTextSize(17); heading.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams hp=matchWrap(); hp.topMargin=dp(18); hp.bottomMargin=dp(8); root.addView(heading,hp);

        Button start=button("START SCREEN CAPTURE + OVERLAY");
        root.addView(start,fullWidth()); start.setOnClickListener(v->startCaptureFlow());

        Button stop=button("STOP AIM OVERLAY");
        root.addView(stop,fullWidth()); stop.setOnClickListener(v->{
            stopService(new Intent(this,AimOverlayService.class));
            Toast.makeText(this,"KURO overlay stopped",Toast.LENGTH_SHORT).show();
        });

        TextView colors=new TextView(this); colors.setText("AIM LINE COLOR");
        colors.setTextColor(Color.LTGRAY); colors.setTextSize(12);
        LinearLayout.LayoutParams cp=matchWrap(); cp.topMargin=dp(12); cp.bottomMargin=dp(8); root.addView(colors,cp);
        LinearLayout palette=new LinearLayout(this); palette.setGravity(Gravity.CENTER);
        int[] paletteColors={Color.RED,Color.CYAN,Color.GREEN,Color.YELLOW,Color.WHITE,Color.MAGENTA};
        for(int c:paletteColors){
            View dot=new View(this); GradientDrawable d=new GradientDrawable(); d.setColor(c);
            d.setShape(GradientDrawable.OVAL); d.setStroke(dp(2),Color.DKGRAY); dot.setBackground(d);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(32),dp(32)); p.setMargins(dp(6),0,dp(6),0);
            palette.addView(dot,p); dot.setOnClickListener(v->{selectedColor=c; AimOverlayService.setLineColor(c);});
        }
        root.addView(palette,matchWrap());

        status=new TextView(this);
        status.setText("Screen capture requires your approval. Live striker/coin/aim recognition is not yet implemented.");
        status.setTextColor(Color.rgb(205,195,205)); status.setTextSize(11); status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np=matchWrap(); np.topMargin=dp(15); root.addView(status,np);
        setContentView(root);
    }

    private void startCaptureFlow() {
        if(!Settings.canDrawOverlays(this)){
            Intent overlay=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName()));
            startActivity(overlay);
            Toast.makeText(this,"Allow KURO to display over other apps, then tap Start again.",Toast.LENGTH_LONG).show();
            return;
        }
        MediaProjectionManager mgr=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mgr.createScreenCaptureIntent(),REQUEST_CAPTURE);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==REQUEST_CAPTURE){
            if(resultCode==RESULT_OK && data!=null){
                Intent service=new Intent(this,AimOverlayService.class);
                service.putExtra(AimOverlayService.EXTRA_RESULT_CODE,resultCode);
                service.putExtra(AimOverlayService.EXTRA_RESULT_DATA,data);
                if(Build.VERSION.SDK_INT>=26) startForegroundService(service); else startService(service);
                status.setText("Screen capture approved. Overlay started; live aim recognition is still a prototype.");
            } else Toast.makeText(this,"Screen capture permission was not granted.",Toast.LENGTH_LONG).show();
        }
    }

    private void openCarrom(){
        Intent game=getPackageManager().getLaunchIntentForPackage("com.miniclip.carrom");
        if(game!=null){try{startActivity(game);return;}catch(ActivityNotFoundException ignored){}}
        Toast.makeText(this,"Carrom Pool not detected. Opening its Play Store listing.",Toast.LENGTH_LONG).show();
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.miniclip.carrom")));}
        catch(ActivityNotFoundException e){Toast.makeText(this,"Install Carrom Pool from Google Play.",Toast.LENGTH_LONG).show();}
    }
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setAllCaps(false);b.setTextSize(13);b.setBackground(panel());return b;}
    private GradientDrawable panel(){GradientDrawable d=new GradientDrawable();d.setColor(Color.rgb(42,30,43));d.setCornerRadius(dp(15));d.setStroke(dp(1),Color.rgb(180,45,65));return d;}
    private LinearLayout.LayoutParams matchWrap(){return new LinearLayout.LayoutParams(-1,-2);}
    private LinearLayout.LayoutParams fullWidth(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.bottomMargin=dp(7);return p;}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}

    private class BoardPreview extends View{
        Paint p=new Paint(3); BoardPreview(){super(MainActivity.this);setBackground(panel());}
        protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),l=dp(14),t=dp(12),r=w-l,b=h-t;
            p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(115,65,34));c.drawRoundRect(l,t,r,b,dp(18),dp(18),p);
            p.setColor(Color.rgb(205,151,91));c.drawRoundRect(l+dp(8),t+dp(8),r-dp(8),b-dp(8),dp(13),dp(13),p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(Color.rgb(125,73,42));c.drawCircle(w/2,h/2,dp(42),p);c.drawCircle(w/2,h/2,dp(24),p);
            p.setStyle(Paint.Style.FILL);float[][] a={{.38f,.42f},{.48f,.39f},{.58f,.44f},{.43f,.54f},{.55f,.57f},{.62f,.52f},{.50f,.50f}};
            int[] cs={Color.WHITE,Color.DKGRAY,Color.WHITE,Color.DKGRAY,Color.WHITE,Color.DKGRAY,Color.RED};
            for(int i=0;i<a.length;i++){p.setColor(cs[i]);c.drawCircle(l+(r-l)*a[i][0],t+(b-t)*a[i][1],dp(8),p);}
            p.setColor(Color.BLACK);c.drawCircle(l+dp(10),t+dp(10),dp(12),p);c.drawCircle(r-dp(10),t+dp(10),dp(12),p);c.drawCircle(l+dp(10),b-dp(10),dp(12),p);c.drawCircle(r-dp(10),b-dp(10),dp(12),p);
            p.setColor(Color.WHITE);c.drawCircle(w/2,b-dp(20),dp(11),p);
        }
    }
}
