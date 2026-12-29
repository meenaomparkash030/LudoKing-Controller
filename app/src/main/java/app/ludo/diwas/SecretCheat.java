package app.ludo.diwas;

import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Secret, local, offline-only cheat toggle for this one device's
 * pass-and-play game. Nothing here talks to another device, another app
 * or a server — it only changes which legal dice number comes up for
 * whoever is holding the phone during their own turn.
 *
 * <p>Activation gesture: hold 2 or more fingers down anywhere on the game
 * screen, continuously, for 3 seconds.</p>
 * <ul>
 *   <li>1st successful hold → ON. The player whose turn it is becomes the
 *       owner and sole beneficiary.</li>
 *   <li>Releasing fingers early does NOT turn it off.</li>
 *   <li>2nd successful hold → OFF.</li>
 *   <li>3rd → ON again, and so on, alternating every time.</li>
 *   <li>Only one toggle fires per continuous hold; gesture state resets
 *       once every finger is lifted.</li>
 *   <li>Only fires during a human player's own turn — never for a bot.</li>
 * </ul>
 */
class SecretCheat {

    interface CurrentPlayerProvider {
        /** The colour whose turn it is right now ("red", "green", ...). */
        String getCurrentPlayerColor();
        /** False while a bot is taking its turn. */
        boolean isCurrentPlayerHuman();
    }

    interface Listener {
        void onActivated(String ownerColor);
        void onDeactivated();
    }

    private static final long HOLD_MS = 3000L;
    private static final int MIN_FINGERS = 2;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Set<Integer> activePointers = new HashSet<>();
    private final Runnable holdRunnable = this::onHoldComplete;
    private final CurrentPlayerProvider provider;
    private final Listener listener;

    private boolean holdFired = false;
    private boolean on = false;
    private String ownerColor = null;
    private String beneficiaryColor = null;

    SecretCheat(CurrentPlayerProvider provider, Listener listener) {
        this.provider = provider;
        this.listener = listener;
    }

    boolean isOn() { return on; }
    String getOwnerColor() { return ownerColor; }
    String getBeneficiaryColor() { return beneficiaryColor; }

    /** Lets the player pick who the advantage applies to, if different
     *  from whoever happens to activate it (kept separate from "owner"
     *  on purpose: activating and benefiting don't have to be the same
     *  seat if the group agrees on a different arrangement). */
    void setBeneficiaryColor(String color) {
        this.beneficiaryColor = color;
    }

    void onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int idx = event.getActionIndex();
                activePointers.add(event.getPointerId(idx));
                if (activePointers.size() >= MIN_FINGERS && !holdFired) {
                    handler.removeCallbacks(holdRunnable);
                    handler.postDelayed(holdRunnable, HOLD_MS);
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int idx = event.getActionIndex();
                activePointers.remove(event.getPointerId(idx));
                if (activePointers.size() < MIN_FINGERS) {
                    handler.removeCallbacks(holdRunnable);
                }
                if (activePointers.isEmpty()) {
                    holdFired = false;
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                activePointers.clear();
                handler.removeCallbacks(holdRunnable);
                holdFired = false;
                break;
            }
            default:
                break;
        }
    }

    private void onHoldComplete() {
        if (holdFired) return;
        holdFired = true;
        if (activePointers.size() < MIN_FINGERS) return;
        if (provider == null || !provider.isCurrentPlayerHuman()) return;
        String current = provider.getCurrentPlayerColor();
        if (current == null || current.isEmpty()) return;

        if (!on) {
            on = true;
            ownerColor = current;
            beneficiaryColor = current;
            if (listener != null) listener.onActivated(current);
        } else {
            on = false;
            ownerColor = null;
            beneficiaryColor = null;
            if (listener != null) listener.onDeactivated();
        }
    }
}
