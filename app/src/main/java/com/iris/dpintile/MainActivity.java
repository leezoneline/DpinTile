package com.iris.dpintile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity implements Shell.Listener {
    private Button enterButton;
    private Button recoverButton;
    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getActionBar() != null) getActionBar().hide();
        int pad = dp(20);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, pad, pad, pad);

        content.addView(textView(R.string.main_title, 26, true), matchWrap());
        TextView subtitle = textView(R.string.main_subtitle, 16, false);
        content.addView(subtitle, margins(0, 4, 0, 16));
        content.addView(textView(R.string.main_desc, 15, false), matchWrap());

        enterButton = new Button(this);
        enterButton.setText(R.string.main_enter);
        enterButton.setOnClickListener(v -> trigger());
        content.addView(enterButton, margins(0, 20, 0, 8));

        statusView = textView(R.string.main_status_ready, 14, false);
        content.addView(statusView, matchWrap());
        content.addView(textView(R.string.main_tile_hint, 14, false), margins(0, 20, 0, 0));
        content.addView(textView(R.string.main_note, 13, false), margins(0, 12, 0, 0));

        recoverButton = new Button(this);
        recoverButton.setText(R.string.recover);
        recoverButton.setFilterTouchesWhenObscured(true);
        recoverButton.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.confirm_title)
                .setMessage(R.string.confirm_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.confirm_reboot, (dialog, which) -> {
                    busy();
                    statusView.setText(R.string.restarting);
                    Shell.recover(this, this);
                }).show());
        content.addView(recoverButton, margins(0, 20, 0, 8));

        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            content.addView(textView((CharSequence) getString(R.string.version_fmt, info.versionName, info.getLongVersionCode()), 12, false),
                    margins(0, 24, 0, 0));
        } catch (Exception ignored) {
            // version label is optional
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        if (Shell.join(this)) busy();
    }

    private TextView textView(int resId, float sizeSp, boolean bold) {
        return textView((CharSequence) getString(resId), sizeSp, bold);
    }

    private TextView textView(CharSequence text, float sizeSp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams margins(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return lp;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void busy() {
        recoverButton.setEnabled(false);
        enterButton.setEnabled(false);
        statusView.setText(R.string.main_working);
    }

    private void trigger() {
        busy();
        Shell.start(this, this);
    }

    @Override public void onDestroy() {
        Shell.detach(this);
        super.onDestroy();
    }

    @Override public void finished(int result) {
        if (isFinishing() || isDestroyed()) return;
        enterButton.setEnabled(true);
        recoverButton.setEnabled(true);
        statusView.setText(result);
        Toast.makeText(this, statusView.getText(), Toast.LENGTH_SHORT).show();
    }
}
