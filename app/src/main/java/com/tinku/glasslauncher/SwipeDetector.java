package com.tinku.glasslauncher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Kunai pani view ma left -> right swipe chinne. Swipe pugepachhi view ko aafno click / scroll /
 * long-press cancel hunchha (tesaile app khuldaina), ra callback ek patak matra chalchha.
 * Tala/mathi scroll garda yo kehi pani gardaina.
 */
final class SwipeDetector implements View.OnTouchListener {
    interface Callback {
        /** downX / downY: view ko aafno coordinate ma, thichna suru gareko thau. */
        void onSwipe(View v, float downX, float downY);
    }

    private final Callback cb;
    private final float slop;
    private final float trigger;
    private float downX;
    private float downY;
    private boolean ignore;
    private boolean consumed;
    private boolean fired;

    SwipeDetector(Context c, Callback cb) {
        this.cb = cb;
        this.slop = ViewConfiguration.get(c).getScaledTouchSlop();
        this.trigger = 64f * c.getResources().getDisplayMetrics().density;
    }

    @Override
    public boolean onTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                ignore = false;
                consumed = false;
                fired = false;
                return false;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                if (consumed) {
                    if (!fired && dx >= trigger) {
                        fired = true;
                        cb.onSwipe(v, downX, downY);
                    }
                    return true;
                }
                if (ignore) return false;
                if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) {
                    ignore = true;
                    return false;
                }
                if (dx > slop * 1.5f && dx > 1.6f * Math.abs(dy)) {
                    consumed = true;
                    MotionEvent c = MotionEvent.obtain(e);
                    c.setAction(MotionEvent.ACTION_CANCEL);
                    v.onTouchEvent(c);
                    c.recycle();
                    if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean was = consumed;
                if (consumed && !fired && e.getX() - downX >= trigger * 0.8f) {
                    cb.onSwipe(v, downX, downY);
                }
                consumed = false;
                return was;
            }
            default:
                return false;
        }
    }
}
