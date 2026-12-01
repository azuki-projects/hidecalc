package com.azuki.mazeescape;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private int level = 1;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        getWindow().setFlags(1024,1024);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(32,20,32,20);
        root.setBackgroundColor(Color.rgb(8,12,16));
        TextView title = new TextView(this);
        title.setText("MAZE  //  ESCAPE");
        title.setTextColor(Color.rgb(190,225,207));
        title.setTextSize(36);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = new TextView(this);
        sub.setText("DON'T LET THE MAZE FIND YOU");
        sub.setTextColor(Color.rgb(122,150,139));
        sub.setTextSize(13);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1,-2);
        sp.setMargins(0,12,0,35);
        root.addView(sub,sp);
        TextView levelText = new TextView(this);
        levelText.setText("CURRENT LEVEL  •  " + level + "\nEndless procedural corridors");
        levelText.setTextColor(Color.WHITE);
        levelText.setTextSize(18);
        levelText.setGravity(Gravity.CENTER);
        root.addView(levelText);
        Button play = button("ENTER THE MAZE");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(280,64);
        bp.setMargins(0,35,0,12);
        root.addView(play,bp);
        play.setOnClickListener(v -> {
            Intent i = new Intent(this, MazeActivity.class);
            i.putExtra("level",level);
            startActivityForResult(i,10);
        });
        TextView help = new TextView(this);
        help.setText("LEFT SIDE: MOVE     •     RIGHT SIDE: LOOK\nJUMP: TAP THE BUTTON     •     FIND THE EXIT");
        help.setTextColor(Color.rgb(116,132,129));
        help.setTextSize(12);
        help.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1,-2);
        hp.setMargins(0,25,0,0);
        root.addView(help,hp);
        setContentView(root);
    }
    private Button button(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(Color.WHITE); b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.rgb(34,91,69)); d.setCornerRadius(18);
        b.setBackground(d);
        return b;
    }
    @Override protected void onActivityResult(int r,int c,Intent d) {
        super.onActivityResult(r,c,d);
        if(r==10 && c==RESULT_OK && d!=null) {
            level = d.getIntExtra("nextLevel",level+1);
            recreate();
        }
    }
}