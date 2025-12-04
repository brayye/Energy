package com.example.energymonitoring; // <-- CHANGE THIS to your package name

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.TextView;

public class IntroActivity extends Activity {

    private ImageView animatedBackground;
    private ImageView particles;
    private ImageView sunIcon;
    private TextView goofyText;
    private AnimationDrawable bgAnim;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_intro);

        animatedBackground = findViewById(R.id.animatedBackground);
        particles = findViewById(R.id.particles);
        sunIcon = findViewById(R.id.sunIcon);
        goofyText = findViewById(R.id.goofyText);

        // Start gradient background animation
        animatedBackground.setBackgroundResource(R.drawable.bg_gradient_anim);
        Drawable drawable = animatedBackground.getBackground();
        if (drawable instanceof AnimationDrawable) {
            bgAnim = (AnimationDrawable) drawable;
            animatedBackground.post(bgAnim::start);
        }

        // View animations
        Animation bounce = AnimationUtils.loadAnimation(this, R.anim.bounce);
        Animation fade = AnimationUtils.loadAnimation(this, R.anim.fade_scale);
        Animation floatParticles = AnimationUtils.loadAnimation(this, R.anim.float_particles);

        sunIcon.startAnimation(bounce);
        goofyText.startAnimation(fade);
        particles.startAnimation(floatParticles);

        // Auto navigate to MainActivity
        new Handler().postDelayed(() -> {
            startActivity(new Intent(IntroActivity.this, MainActivity.class));
            finish();
        }, 3500);
    }
}
