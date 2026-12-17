package com.kuro.carrompro;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
        root.setPadding(dp(22), dp(28), dp(22), dp(24));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(12,15,29), Color.rgb(35,12,22)}));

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
        intro.setText("A clean companion for your carrom practice");
        intro.setTextColor(Color.LTGRAY);
        intro.setTextSize(14);
        intro.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = matchWrap(); ip.topMargin = dp(18); ip.bottomMargin = dp(26);
        root.addView(intro, ip);

        Button launch = button("OPEN CARROM POOL");
        root.addView(launch, fullWidth());
        launch.setOnClickListener(v -> openCarrom());

        TextView section = new TextView(this);
        section.setText("PRACTICE AIM GUIDE");
        section.setTextColor(Color.WHITE);
        section.setTextSize(17);
        section.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams sp = matchWrap(); sp.topMargin=dp(30); sp.bottomMargin=dp(12);
        root.addView(section, sp);

        preview = new TextView(this);
        preview.setText("Aim-line preview\n\nSelect a color, then turn the guide on.");
        preview.setGravity(Gravity.CENTER);
        preview.setTextColor(selectedColor);
        preview.setTextSize(17);
        preview.setBackground(panel());
        LinearLayout.LayoutParams pp = fullWidth(); pp.height=dp(150); pp.bottomMargin=dp(14);
        root.addView(preview, pp);

        toggle = button("AIM GUIDE: OFF");
        root.addView(toggle, fullWidth());
        toggle.setOnClickListener(v -> {
            guideOn = !guideOn;
            toggle.setText(guideOn ? "AIM GUIDE: ON" : "AIM GUIDE: OFF");
            preview.setText(guideOn ? "PRACTICE PREVIEW\n\n──────────────▶" : "Aim-line preview\n\nSelect a color, then turn the guide on.");
            preview.setTextColor(selectedColor);
        });

        TextView colors = new TextView(this);
        colors.setText("LINE COLOR");
        colors.setTextColor(Color.LTGRAY);
        colors.setTextSize(13);
        LinearLayout.LayoutParams cp=matchWrap(); cp.topMargin=dp(20); cp.bottomMargin=dp(10);
        root.addView(colors,cp);
        LinearLayout palette = new LinearLayout(this);
        palette.setGravity(Gravity.CENTER);
        int[] paletteColors={Color.RED,Color.CYAN,Color.GREEN,Color.YELLOW,Color.WHITE,Color.MAGENTA};
        for (int c:paletteColors) {
            View dot=new View(this);
            GradientDrawable d=new GradientDrawable(); d.setColor(c); d.setShape(GradientDrawable.OVAL);
            d.setStroke(dp(2),Color.DKGRAY); dot.setBackground(d);
            LinearLayout.LayoutParams dp=new LinearLayout.LayoutParams(dp(34),dp(34)); dp.setMargins(dp(7),0,dp(7),0);
            palette.addView(dot,dp);
            dot.setOnClickListener(v->{selectedColor=c; preview.setTextColor(c);});
        }
        root.addView(palette,matchWrap());

        TextView note = new TextView(this);
        note.setText("Note: Aim Guide is currently an in-app practice preview. It does not read or draw over the live Carrom Pool game, and it never plays shots automatically.");
        note.setTextColor(Color.rgb(190,190,200));
        note.setTextSize(12);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np=matchWrap(); np.topMargin=dp(24);
        root.addView(note,np);
        setContentView(root);
    }

    private void openCarrom() {
        String[] packages={"com.miniclip.carrom"};
        for(String p:packages) {
            Intent i=getPackageManager().getLaunchIntentForPackage(p);
            if(i!=null){startActivity(i);return;}
        }
        Toast.makeText(this,"Carrom Pool was not found. Install it from Google Play first.",Toast.LENGTH_LONG).show();
    }
    private Button button(String text) {
        Button b=new Button(this); b.setText(text); b.setTextColor(Color.WHITE);
        b.setAllCaps(false); b.setTextSize(15); b.setBackground(panel()); return b;
    }
    private GradientDrawable panel() {
        GradientDrawable d=new GradientDrawable(); d.setColor(Color.rgb(42,30,43));
        d.setCornerRadius(dp(16)); d.setStroke(dp(1),Color.rgb(180,45,65)); return d;
    }
    private LinearLayout.LayoutParams matchWrap(){return new LinearLayout.LayoutParams(-1,-2);}
    private LinearLayout.LayoutParams fullWidth(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.bottomMargin=dp(8);return p;}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
}
