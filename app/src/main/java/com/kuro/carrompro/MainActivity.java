package com.kuro.carrompro;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private int selectedColor = Color.CYAN;
    private boolean guideOn = false;
    private TextView preview;
    private Button toggle;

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
        title.setText("KURO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("CARROM PRO");
        subtitle.setTextColor(Color.rgb(255,65,80));
        subtitle.setTextSize(15);
        subtitle.setLetterSpacing(.22f);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle, matchWrap());

        TextView intro = new TextView(this);
        intro.setText("CARROM PRACTICE COMPANION");
        intro.setTextColor(Color.LTGRAY);
        intro.setTextSize(12);
        intro.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip=matchWrap(); ip.topMargin=dp(8); ip.bottomMargin=dp(15);
        root.addView(intro,ip);

        BoardPreview board = new BoardPreview();
        LinearLayout.LayoutParams bp = fullWidth(); bp.height=dp(245); bp.bottomMargin=dp(16);
        root.addView(board,bp);

        Button launch = button("▶  OPEN CARROM POOL");
        root.addView(launch, fullWidth());
        launch.setOnClickListener(v -> openCarrom());

        TextView section = new TextView(this);
        section.setText("LIVE AIM GUIDE");
        section.setTextColor(Color.WHITE);
        section.setTextSize(17);
        section.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams sp=matchWrap(); sp.topMargin=dp(20); sp.bottomMargin=dp(10);
        root.addView(section,sp);

        preview = new TextView(this);
        preview.setText("AIM GUIDE PREVIEW\n\nChoose a line color below.");
        preview.setGravity(Gravity.CENTER);
        preview.setTextColor(selectedColor);
        preview.setTextSize(16);
        preview.setBackground(panel());
        LinearLayout.LayoutParams pp=fullWidth(); pp.height=dp(92); pp.bottomMargin=dp(10);
        root.addView(preview,pp);

        toggle=button("AIM GUIDE: OFF");
        root.addView(toggle,fullWidth());
        toggle.setOnClickListener(v->{
            guideOn=!guideOn;
            toggle.setText(guideOn?"AIM GUIDE: ON":"AIM GUIDE: OFF");
            preview.setText(guideOn?"PRACTICE PREVIEW\n\n──────────────▶":"AIM GUIDE PREVIEW\n\nChoose a line color below.");
            preview.setTextColor(selectedColor);
        });

        TextView colors=new TextView(this);
        colors.setText("LINE COLOR");
        colors.setTextColor(Color.LTGRAY);
        colors.setTextSize(12);
        LinearLayout.LayoutParams cp=matchWrap(); cp.topMargin=dp(12); cp.bottomMargin=dp(8);
        root.addView(colors,cp);

        LinearLayout palette=new LinearLayout(this);
        palette.setGravity(Gravity.CENTER);
        int[] paletteColors={Color.RED,Color.CYAN,Color.GREEN,Color.YELLOW,Color.WHITE,Color.MAGENTA};
        for(int c:paletteColors){
            View dot=new View(this);
            GradientDrawable d=new GradientDrawable(); d.setColor(c); d.setShape(GradientDrawable.OVAL);
            d.setStroke(dp(2),Color.DKGRAY); dot.setBackground(d);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(32),dp(32));
            p.setMargins(dp(6),0,dp(6),0); palette.addView(dot,p);
            dot.setOnClickListener(v->{selectedColor=c;preview.setTextColor(c);});
        }
        root.addView(palette,matchWrap());

        TextView note=new TextView(this);
        note.setText("The aim line shown here is a preview only. Live game-screen detection and a floating guide are not implemented yet.");
        note.setTextColor(Color.rgb(190,190,200));
        note.setTextSize(11);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np=matchWrap(); np.topMargin=dp(14);
        root.addView(note,np);
        setContentView(root);
    }

    private void openCarrom() {
        Intent launch = getPackageManager().getLaunchIntentForPackage("com.miniclip.carrom");
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(launch); return; }
            catch (ActivityNotFoundException ex) {
                Toast.makeText(this,"Carrom Pool could not be opened. Try updating the game.",Toast.LENGTH_LONG).show();
                return;
            }
        }
        Toast.makeText(this,"Carrom Pool is not installed. Opening its official Google Play page.",Toast.LENGTH_LONG).show();
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=com.miniclip.carrom")));
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(this,"Please install Carrom Pool from Google Play.",Toast.LENGTH_LONG).show();
        }
    }

    private Button button(String text) {
        Button b=new Button(this); b.setText(text); b.setTextColor(Color.WHITE);
        b.setAllCaps(false); b.setTextSize(14); b.setBackground(panel()); return b;
    }
    private GradientDrawable panel() {
        GradientDrawable d=new GradientDrawable(); d.setColor(Color.rgb(42,30,43));
        d.setCornerRadius(dp(16)); d.setStroke(dp(1),Color.rgb(180,45,65)); return d;
    }
    private LinearLayout.LayoutParams matchWrap(){return new LinearLayout.LayoutParams(-1,-2);}
    private LinearLayout.LayoutParams fullWidth(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.bottomMargin=dp(7);return p;}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}

    private class BoardPreview extends View {
        private final Paint paint=new Paint(3);
        BoardPreview(){super(MainActivity.this);setBackground(panel());}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float w=getWidth(),h=getHeight(),pad=dp(18);
            float left=pad,right=w-pad,top=pad,bottom=h-pad;
            paint.setColor(Color.rgb(115,65,34)); paint.setStyle(Paint.Style.FILL);
            c.drawRoundRect(left,top,right,bottom,dp(20),dp(20),paint);
            paint.setColor(Color.rgb(205,151,91)); c.drawRoundRect(left+dp(8),top+dp(8),right-dp(8),bottom-dp(8),dp(14),dp(14),paint);
            paint.setColor(Color.rgb(125,73,42)); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2));
            c.drawCircle(w/2,h/2,dp(42),paint); c.drawCircle(w/2,h/2,dp(25),paint);
            paint.setStyle(Paint.Style.FILL);
            float[][] coins={{.38f,.42f},{.48f,.39f},{.58f,.44f},{.43f,.54f},{.55f,.57f},{.62f,.52f},{.50f,.50f}};
            int[] colors={Color.WHITE,Color.DKGRAY,Color.WHITE,Color.DKGRAY,Color.WHITE,Color.DKGRAY,Color.RED};
            for(int i=0;i<coins.length;i++){paint.setColor(colors[i]);c.drawCircle(left+(right-left)*coins[i][0],top+(bottom-top)*coins[i][1],dp(8),paint);}
            paint.setColor(Color.BLACK);
            c.drawCircle(left+dp(9),top+dp(9),dp(12),paint);c.drawCircle(right-dp(9),top+dp(9),dp(12),paint);
            c.drawCircle(left+dp(9),bottom-dp(9),dp(12),paint);c.drawCircle(right-dp(9),bottom-dp(9),dp(12),paint);
            paint.setColor(Color.WHITE); c.drawCircle(w/2,bottom-dp(20),dp(11),paint);
            paint.setColor(Color.rgb(255,210,90)); paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
            c.drawCircle(w/2,bottom-dp(20),dp(16),paint);
        }
    }
}
